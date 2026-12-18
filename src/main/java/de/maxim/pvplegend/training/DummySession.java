package de.maxim.pvplegend.training;

import de.maxim.pvplegend.common.Difficulty;
import de.maxim.pvplegend.common.PvpMode;
import de.maxim.pvplegend.entity.BotPattern;
import de.maxim.pvplegend.entity.BotRole;
import de.maxim.pvplegend.entity.PvpBot;
import de.maxim.pvplegend.net.SessionResult.Stat;
import de.maxim.pvplegend.net.TrainingRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.entity.vehicle.minecart.MinecartTNT;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * Timed technique drills against a practice dummy that never dies: combos, strafing, shield breaking, stun slams,
 * crystal / anchor / cart speed and pot healing. Every drill gives live feedback and a result with one concrete tip.
 */
final class DummySession extends TrainingSession {
	enum Drill {
		COMBO("Combo-Drill", "Volle Schläge, Krits und Combos auf den Dummy", PvpMode.SWORD),
		STRAFE("Strafe-Drill", "Der Dummy weicht aus: bleib dran und triff trotzdem", PvpMode.SWORD),
		SHIELD("Schild brechen", "Axt auf den Schild, dann sofort mit dem Schwert nachsetzen", PvpMode.AXE),
		STUNSLAM("Stun-Slam", "Schild mit der Axt brechen und direkt mit dem Streitkolben slammen", PvpMode.MACE),
		CRYSTAL("Kristall-Speed", "Obsidian, Kristall, zünden: so schnell wie möglich", PvpMode.CRYSTAL),
		ANCHOR("Anker-Drill", "Anker setzen, mit Glowstone laden und zünden", PvpMode.CRYSTAL),
		CART("Cart-Drill", "Schiene, TNT-Lore und Flammenpfeil", PvpMode.CART),
		POT("Pot-Heilen", "Du verlierst ständig Leben: heil dich mit Wurftränken wieder hoch", PvpMode.POT);

		final String title;
		final String goal;
		final PvpMode defaultKit;

		Drill(String title, String goal, PvpMode defaultKit) {
			this.title = title;
			this.goal = goal;
			this.defaultKit = defaultKit;
		}

		static Drill byName(String name) {
			for (Drill drill : values()) {
				if (drill.name().equalsIgnoreCase(name)) {
					return drill;
				}
			}
			return COMBO;
		}

		boolean explosive() {
			return this == CRYSTAL || this == ANCHOR || this == CART;
		}
	}

	private static final int DURATION = 45 * 20;

	private final Drill drill;
	private final PvpMode kit;
	private final Difficulty difficulty;
	private final HitTracker hits = new HitTracker();
	private int drillTicks;
	private boolean done;
	private int lastDisableTick = -1000;
	private int disables;
	private int followUps;
	private int followUpTicksTotal;
	private int stunSlams;
	private int smashes;
	private int placed;
	private float blastDamage;
	private int kills;
	private int pops;
	private int selfKills;
	private int potsThrown;
	private float healed;
	private float lastHealth = -1.0F;
	private double healthSum;
	private int healthSamples;
	private float lowestHealth = Float.MAX_VALUE;
	private int nextPain = 60;

	DummySession(ServerPlayer player, TrainingRequest request) {
		super(player, request);
		this.drill = Drill.byName(request.variant());
		PvpMode requested = request.mode().isEmpty() ? null : PvpMode.byName(request.mode());
		boolean meleeDrill = this.drill == Drill.COMBO || this.drill == Drill.STRAFE;
		this.kit = meleeDrill && requested != null && requested.botFights ? requested : this.drill.defaultKit;
		this.difficulty = Difficulty.byIndex(request.difficulty());
	}

	@Override
	public String kind() {
		return "drill";
	}

	private String key() {
		String base = "drill:" + this.drill.name().toLowerCase(Locale.ROOT);
		return this.drill == Drill.COMBO || this.drill == Drill.STRAFE ? base + ":" + this.kit.name().toLowerCase(Locale.ROOT) : base;
	}

	@Override
	protected boolean begin(ServerPlayer player) {
		this.takeSnapshot(player);
		Arena arena = this.buildArena(player, 10, this.drill.explosive() ? Arena.Style.BLAST_PROOF : Arena.Style.GLASS);
		if (arena == null) {
			return false;
		}
		prepare(player, GameType.SURVIVAL);
		Kits.give(player, this.kit);
		Vec3 center = arena.center();
		this.teleport(player, center.add(0.0, 0.0, -4.0), 0.0F, 0.0F);
		if (this.drill != Drill.POT) {
			BotRole role = this.drill == Drill.SHIELD || this.drill == Drill.STUNSLAM ? BotRole.SHIELD : BotRole.DUMMY;
			BotPattern pattern = this.drill == Drill.STRAFE ? BotPattern.STRAFE : BotPattern.STILL;
			Vec3 spot = center.add(0.0, 0.0, this.drill.explosive() ? 3.0 : 1.0);
			PvpBot dummy = this.spawnBot(player, role, this.difficulty, pattern, 0, 1, spot, 180.0F, spot, arena.roamRadius());
			dummy.equipFor(this.drill.explosive() ? PvpMode.CRYSTAL : this.kit);
		}
		this.startCountdown(player, 3);
		return true;
	}

	@Override
	protected void tickSession(ServerPlayer player) {
		if (!this.inCountdown() && !this.done) {
			this.drillTicks++;
			if (this.drill == Drill.POT) {
				this.tickPot(player);
			}
			if (this.drillTicks >= DURATION) {
				this.finish(player);
			}
		}
		float progress = this.drillTicks / (float) DURATION;
		String subtitle = this.done ? "Fertig" : this.inCountdown() ? this.drill.goal : "Noch " + seconds(DURATION - this.drillTicks);
		this.hud(player, this.drill.title, subtitle, this.lines(), progress, this.drill.explosive() ? VIOLET : CYAN);
	}

	private List<String> lines() {
		List<String> lines = new ArrayList<>();
		switch (this.drill) {
			case COMBO, STRAFE -> {
				lines.add(row("Treffer", this.hits.hits));
				lines.add(row("Krits", this.hits.crits));
				lines.add(row("Sprint-Treffer", this.hits.sprintHits));
				lines.add(row("Combo", this.hits.combo + "  (beste " + this.hits.bestCombo + ")"));
				lines.add(row("Ladung zuletzt", Math.round(this.hits.lastCharge * 100) + " %"));
			}
			case SHIELD, STUNSLAM -> {
				lines.add(row("Schild gebrochen", this.disables));
				lines.add(row(this.drill == Drill.SHIELD ? "Nachgesetzt" : "Stun-Slams", this.drill == Drill.SHIELD ? this.followUps : this.stunSlams));
				lines.add(row("Ø Reaktion", this.followUps == 0 ? "–" : Math.round(this.followUpTicksTotal * 50.0F / this.followUps) + " ms"));
			}
			case CRYSTAL, ANCHOR, CART -> {
				lines.add(row(this.drill == Drill.CRYSTAL ? "Kristalle" : this.drill == Drill.CART ? "Loren" : "Explosionen", this.placed));
				lines.add(row("Schaden", String.format(Locale.ROOT, "%.1f \u2764", this.blastDamage / 2.0F)));
				lines.add(row("Totems gepoppt", this.pops));
				lines.add(row("Kills", this.kills));
			}
			case POT -> {
				lines.add(row("Tränke", this.potsThrown));
				lines.add(row("Ø Leben", this.healthSamples == 0 ? "–" : Math.round(this.healthSum / this.healthSamples * 100) + " %"));
				lines.add(row("Geheilt", String.format(Locale.ROOT, "%.1f \u2764", this.healed / 2.0F)));
			}
		}
		return lines;
	}

	// ------------------------------------------------------------------------------------------------------------
	// Pot drill
	// ------------------------------------------------------------------------------------------------------------

	private void tickPot(ServerPlayer player) {
		float health = player.getHealth();
		if (this.lastHealth >= 0.0F && health > this.lastHealth + 0.5F) {
			this.healed += health - this.lastHealth;
		}
		this.lastHealth = health;
		this.healthSum += health / player.getMaxHealth();
		this.healthSamples++;
		this.lowestHealth = Math.min(this.lowestHealth, health);
		if (--this.nextPain <= 0) {
			float t = this.difficulty.t();
			float damage = Mth.lerp(t, 2.0F, 5.0F) + player.getRandom().nextFloat() * Mth.lerp(t, 1.0F, 3.0F);
			player.hurtServer(player.level(), player.damageSources().magic(), damage);
			this.lastHealth = player.getHealth();
			this.nextPain = Math.round(Mth.lerp(t, 70.0F, 30.0F)) + player.getRandom().nextInt(20);
		}
	}

	@Override
	public void onPlayerEntitySpawned(ServerPlayer player, Entity entity) {
		if (this.inCountdown() || this.done || this.arena == null || !this.arena.contains(entity.position())) {
			return;
		}
		if (this.drill == Drill.POT && entity instanceof AbstractThrownPotion potion && this.isPlayer(potion.getOwner())) {
			this.potsThrown++;
		} else if (this.drill == Drill.CRYSTAL && entity instanceof EndCrystal) {
			this.placed++;
		} else if (this.drill == Drill.CART && entity instanceof MinecartTNT) {
			this.placed++;
		}
	}

	// ------------------------------------------------------------------------------------------------------------
	// Hits on the dummy
	// ------------------------------------------------------------------------------------------------------------

	@Override
	public void beforePlayerAttack(ServerPlayer player, Entity target) {
		if (this.isOwnBot(target) && !this.done) {
			this.hits.beforeAttack(player, target, this.ticks);
		}
	}

	@Override
	public void onBotHurt(PvpBot bot, DamageSource source, float healthLost) {
		ServerPlayer player = this.server.getPlayerList().getPlayer(this.playerId);
		if (player == null || this.inCountdown() || this.done) {
			return;
		}
		boolean kill = healthLost > 0.0F && bot.getHealth() >= bot.getMaxHealth();
		if (source.is(DamageTypeTags.IS_EXPLOSION)) {
			this.blastDamage += healthLost;
			if (this.drill == Drill.ANCHOR && source.is(DamageTypes.BAD_RESPAWN_POINT)) {
				this.placed++;
			}
			if (kill) {
				this.kills++;
				flash(player, "Kill!", "Der Dummy wäre tot", GOLD);
			}
			return;
		}
		if (!this.isPlayer(source.getEntity()) || source.getDirectEntity() != source.getEntity()) {
			return;
		}
		HitTracker.Quality quality = this.hits.landed(healthLost, this.ticks);
		int sinceDisable = this.ticks - this.lastDisableTick;
		if (this.drill == Drill.STUNSLAM && source.is(DamageTypes.MACE_SMASH)) {
			this.smashes++;
			if (sinceDisable <= 10) {
				this.stunSlams++;
				this.followUpTicksTotal += sinceDisable;
				this.followUps++;
				this.lastDisableTick = -1000;
				flash(player, "Stun-Slam!", sinceDisable * 50 + " ms nach dem Schildbruch", GOLD);
				return;
			}
		}
		if (this.drill == Drill.SHIELD && sinceDisable <= 20 && healthLost > 0.0F) {
			this.followUps++;
			this.followUpTicksTotal += sinceDisable;
			this.lastDisableTick = -1000;
			flash(player, sinceDisable <= 6 ? "Blitzschnell!" : "Nachgesetzt", sinceDisable * 50 + " ms", sinceDisable <= 6 ? GOLD : GREEN);
			return;
		}
		if (kill) {
			this.kills++;
		}
		if (this.drill == Drill.COMBO || this.drill == Drill.STRAFE) {
			switch (quality) {
				case CRIT -> flash(player, "Krit!", "", GOLD);
				case EARLY -> flash(player, "Zu früh", Math.round(this.hits.lastCharge * 100) + " % geladen", RED);
				case SPRINT -> flash(player, "Sprint-Treffer", "", CYAN);
				case CLEAN -> {
				}
			}
		}
	}

	@Override
	public void onBotShieldDisabled(PvpBot bot, LivingEntity attacker) {
		if (!this.isPlayer(attacker) || this.done || this.inCountdown()) {
			return;
		}
		this.disables++;
		this.lastDisableTick = this.ticks;
		if (attacker instanceof ServerPlayer player) {
			flash(player, "Schild aus!", this.drill == Drill.STUNSLAM ? "Jetzt slammen" : "Jetzt nachsetzen", VIOLET);
		}
	}

	@Override
	public void onBotTotemPop(PvpBot bot) {
		this.pops++;
		ServerPlayer player = this.server.getPlayerList().getPlayer(this.playerId);
		if (player != null && !this.done) {
			flash(player, "Pop!", "Totem Nummer " + this.pops, GOLD);
		}
	}

	@Override
	public void afterPlayerDamage(ServerPlayer player, DamageSource source, float dealt, float taken, boolean blocked) {
		if (taken > 0.0F && source.getEntity() instanceof PvpBot) {
			this.hits.comboBroken();
		}
	}

	@Override
	protected void onPlayerDefeated(ServerPlayer player, DamageSource source) {
		this.selfKills++;
		flash(player, this.drill.explosive() ? "Zu nah dran" : "Du wärst tot", this.drill.explosive()
				? "Geh hinter Deckung oder halte mehr Abstand" : "Heil dich früher", RED);
	}

	// ------------------------------------------------------------------------------------------------------------
	// Result
	// ------------------------------------------------------------------------------------------------------------

	private void finish(ServerPlayer player) {
		this.done = true;
		double secondsPlayed = Math.max(1.0, this.drillTicks / 20.0);
		List<Stat> stats = new ArrayList<>();
		String headline;
		String tip;
		boolean success;
		switch (this.drill) {
			case COMBO, STRAFE -> {
				double dps = this.hits.damage / 2.0 / secondsPlayed;
				stats.add(Stat.high("dps", "Herzen pro Sekunde", dps, "dec"));
				stats.add(Stat.high("best_combo", "Längste Combo", this.hits.bestCombo, "int"));
				stats.add(Stat.high("crits", "Krits", this.hits.crits, "int"));
				stats.add(Stat.info("sprint", "Sprint-Treffer", this.hits.ratio(this.hits.sprintHits), "pct"));
				stats.add(Stat.info("early", "Zu früh geschlagen", this.hits.ratio(this.hits.earlyHits), "pct"));
				stats.add(Stat.info("hits", "Treffer", this.hits.hits, "int"));
				headline = String.format(Locale.ROOT, "%.2f Herzen pro Sekunde", dps);
				success = this.hits.hits > 0 && this.hits.ratio(this.hits.earlyHits) < 0.2F;
				tip = this.hits.ratio(this.hits.earlyHits) > 0.2F
						? "Mehr als jeder fünfte Schlag kam zu früh. Klick erst, wenn die Ladeanzeige voll ist."
						: this.hits.crits < this.hits.hits / 4
								? "Für mehr Schaden: spring und schlag erst, wenn du wieder fällst. Das ist ein Krit (+50 %)."
								: "Saubere Schläge. Als Nächstes: W-Tap zwischen den Treffern, damit jeder Schlag Rückstoß hat.";
			}
			case SHIELD -> {
				double avg = this.followUps == 0 ? 0.0 : this.followUpTicksTotal * 50.0 / this.followUps;
				stats.add(Stat.high("disables", "Schilde gebrochen", this.disables, "int"));
				stats.add(Stat.high("follow", "Nachgesetzt", this.followUps, "int"));
				if (this.followUps > 0) {
					stats.add(Stat.low("reaction", "Ø Reaktion", avg, "ms"));
				}
				headline = this.disables + " Schilde gebrochen";
				success = this.followUps >= 5;
				tip = this.followUps < this.disables / 2
						? "Nach dem Axt-Schlag ist der Schild 5 Sekunden aus. Wechsle sofort auf das Schwert und setz nach."
						: "Stark. Versuch, Axt und Schwert auf benachbarte Hotbar-Slots zu legen, dann geht der Wechsel noch schneller.";
			}
			case STUNSLAM -> {
				stats.add(Stat.high("stunslams", "Stun-Slams", this.stunSlams, "int"));
				stats.add(Stat.info("disables", "Schilde gebrochen", this.disables, "int"));
				stats.add(Stat.info("smashes", "Smash-Treffer", this.smashes, "int"));
				headline = this.stunSlams + " Stun-Slams";
				success = this.stunSlams >= 3;
				tip = this.stunSlams == 0
						? "Spring hoch (oder Windkugel), schlag im Fallen mit der Axt auf den Schild und wechsle im selben Moment auf den Streitkolben."
						: "Gut. Ein echter Stun-Slam trifft im selben Tick: Axt-Slot, Klick, Streitkolben-Slot, Klick, ohne Pause.";
			}
			case CRYSTAL, ANCHOR, CART -> {
				double perSecond = this.placed / secondsPlayed;
				stats.add(Stat.high("damage", "Explosionsschaden", this.blastDamage / 2.0, "hearts"));
				stats.add(Stat.high("pops", "Totems gepoppt", this.pops, "int"));
				stats.add(Stat.high("rate", this.drill == Drill.CRYSTAL ? "Kristalle pro Sekunde" : "Pro Sekunde", perSecond, "dec"));
				stats.add(Stat.info("kills", "Kills", this.kills, "int"));
				stats.add(Stat.info("self", "Selbst besiegt", this.selfKills, "int"));
				headline = this.pops + " Totems gepoppt";
				success = this.pops >= 2 || this.kills >= 1;
				tip = this.selfKills > 0
						? "Du hast dich selbst erwischt. Stell dich so, dass der Dummy zwischen dir und der Explosion steht, oder geh tiefer."
						: this.drill == Drill.CRYSTAL
								? "Für mehr Tempo: Obsidian und Kristall auf benachbarte Slots, und den Kristall direkt nach dem Setzen schlagen."
								: "Übe die Reihenfolge, bis du nicht mehr hinschauen musst: Tempo kommt von festen Hotbar-Plätzen.";
			}
			default -> {
				double average = this.healthSamples == 0 ? 0.0 : this.healthSum / this.healthSamples;
				double efficiency = this.potsThrown == 0 ? 0.0 : Math.min(1.0, this.healed / (this.potsThrown * 8.0));
				stats.add(Stat.high("avg_health", "Ø Leben", average, "pct"));
				stats.add(Stat.high("efficiency", "Trank-Ausbeute", efficiency, "pct"));
				stats.add(Stat.info("pots", "Tränke geworfen", this.potsThrown, "int"));
				stats.add(Stat.info("lowest", "Tiefster Stand", (this.lowestHealth == Float.MAX_VALUE ? 0.0F : this.lowestHealth) / 2.0, "hearts"));
				stats.add(Stat.info("deaths", "Tode", this.selfKills, "int"));
				headline = Math.round(average * 100) + " % Leben im Schnitt";
				success = average >= 0.6 && this.selfKills == 0;
				tip = efficiency < 0.7
						? "Viele Tränke treffen nicht voll. Schau beim Werfen steil nach unten (fast 90°) und lauf nicht weg."
						: "Gute Ausbeute. Heil früher (ab 6 Herzen), dann kommst du nie in den roten Bereich.";
			}
		}
		this.result(player, this.key(), success, headline, tip, stats);
		flash(player, "Drill beendet", headline, GOLD);
		for (PvpBot bot : this.bots) {
			bot.freeze(200);
		}
		this.finishLater(60);
	}

	@Override
	public boolean allowPlayerDamage(ServerPlayer player, DamageSource source, float amount) {
		return super.allowPlayerDamage(player, source, amount) && !this.done;
	}
}
