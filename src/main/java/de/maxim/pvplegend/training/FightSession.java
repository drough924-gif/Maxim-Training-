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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;

/** 1v1 up to 1v5 against PvP bots in a sky arena, with the kit of the chosen mode. */
final class FightSession extends TrainingSession {
	private final PvpMode mode;
	private final Difficulty difficulty;
	private final int opponents;
	private final HitTracker hits = new HitTracker();
	private int fightTicks;
	private int kills;
	private float damageTaken;
	private int totemsPopped;
	private boolean over;

	FightSession(ServerPlayer player, TrainingRequest request) {
		super(player, request);
		this.mode = PvpMode.byName(request.mode());
		this.difficulty = Difficulty.byIndex(request.difficulty());
		this.opponents = Math.clamp(request.count(), 1, 5);
	}

	@Override
	public String kind() {
		return "fight";
	}

	private String key() {
		return "fight:" + this.mode.name().toLowerCase(Locale.ROOT) + ":" + this.opponents + ":" + this.difficulty.ordinal();
	}

	private String title() {
		return this.mode.label + "  1v" + this.opponents + "  " + this.difficulty.label;
	}

	@Override
	protected boolean begin(ServerPlayer player) {
		if (!this.mode.botFights) {
			toast(player, "Hier gibt es Drills", this.mode.label + " trainierst du mit den Drills im Sektor, nicht gegen Bots.", GOLD);
			return false;
		}
		this.takeSnapshot(player);
		Arena arena = this.buildArena(player, 11 + this.opponents);
		if (arena == null) {
			return false;
		}
		prepare(player, GameType.SURVIVAL);
		Kits.give(player, this.mode);
		this.teleport(player, arena.playerSpawn(), arena.playerYaw(), 0.0F);
		for (int i = 0; i < this.opponents; i++) {
			PvpBot bot = this.spawnBot(player, BotRole.FIGHTER, this.difficulty, BotPattern.STILL, i, this.opponents, arena.botSpawn(i, this.opponents),
					arena.botYaw(), arena.center(), arena.roamRadius());
			bot.equipFor(this.mode);
		}
		this.startCountdown(player, 3);
		return true;
	}

	@Override
	protected void tickSession(ServerPlayer player) {
		if (!this.inCountdown() && !this.over) {
			this.fightTicks++;
		}
		List<String> lines = new ArrayList<>();
		for (PvpBot bot : this.bots) {
			float health = bot.isAlive() ? bot.getHealth() + bot.getAbsorptionAmount() : 0.0F;
			lines.add(row(bot.getBotName(), bot.isAlive() ? hearts(health) : "besiegt"));
		}
		lines.add(row("Zeit", seconds(this.fightTicks)));
		lines.add(row("Combo", this.hits.combo + "  (beste " + this.hits.bestCombo + ")"));
		String subtitle = this.over ? "Kampf vorbei" : this.inCountdown() ? "Mach dich bereit" : "Kämpf!";
		float progress = this.opponents == 0 ? -1.0F : this.kills / (float) this.opponents;
		this.hud(player, this.title(), subtitle, lines, progress, this.difficulty.color);
	}

	private static String hearts(float health) {
		return String.format(Locale.ROOT, "%.1f \u2764", health / 2.0F);
	}

	@Override
	public boolean allowPlayerDamage(ServerPlayer player, DamageSource source, float amount) {
		return super.allowPlayerDamage(player, source, amount) && !this.over;
	}

	@Override
	public void afterPlayerDamage(ServerPlayer player, DamageSource source, float dealt, float taken, boolean blocked) {
		if (taken > 0.0F) {
			this.damageTaken += taken;
			this.hits.comboBroken();
		}
	}

	@Override
	public void beforePlayerAttack(ServerPlayer player, Entity target) {
		if (this.isOwnBot(target)) {
			this.hits.beforeAttack(player, target, this.ticks);
		}
	}

	@Override
	public void onBotHurt(PvpBot bot, DamageSource source, float healthLost) {
		if (!this.isPlayer(source.getEntity())) {
			return;
		}
		if (source.getDirectEntity() == source.getEntity()) {
			HitTracker.Quality quality = this.hits.landed(healthLost, this.ticks);
			ServerPlayer player = this.server.getPlayerList().getPlayer(this.playerId);
			if (player != null) {
				if (quality == HitTracker.Quality.CRIT) {
					flash(player, "Krit!", "", GOLD);
				} else if (this.hits.combo == 5 || this.hits.combo == 10 || this.hits.combo == 15) {
					flash(player, "Combo " + this.hits.combo, "", CYAN);
				}
			}
		} else {
			this.hits.damage += healthLost;
		}
	}

	@Override
	public void onBotTotemPop(PvpBot bot) {
		ServerPlayer player = this.server.getPlayerList().getPlayer(this.playerId);
		if (player != null) {
			flash(player, "Totem gepoppt", bot.getBotName() + " lebt noch", GOLD);
		}
	}

	@Override
	public void onBotDeath(PvpBot bot, DamageSource source) {
		this.kills++;
		ServerPlayer player = this.server.getPlayerList().getPlayer(this.playerId);
		if (player == null || this.over) {
			return;
		}
		if (this.kills >= this.opponents) {
			this.finish(player, true);
		} else {
			flash(player, bot.getBotName() + " besiegt", "Noch " + (this.opponents - this.kills), GREEN);
		}
	}

	@Override
	protected void onPlayerDefeated(ServerPlayer player, DamageSource source) {
		if (!this.over) {
			this.finish(player, false);
		}
	}

	private void finish(ServerPlayer player, boolean won) {
		this.over = true;
		for (PvpBot bot : this.bots) {
			bot.freeze(200);
		}
		heal(player);
		flash(player, won ? "Sieg!" : "Besiegt", won ? "Stark gekämpft" : this.kills + " von " + this.opponents + " Bots besiegt", won ? GOLD : RED);

		List<Stat> stats = new ArrayList<>();
		if (won) {
			stats.add(Stat.low("time", "Zeit", this.fightTicks / 20.0, "sec"));
			stats.add(Stat.high("health_left", "Leben übrig", player.getHealth() / 2.0, "hearts"));
		} else {
			stats.add(Stat.info("time", "Zeit", this.fightTicks / 20.0, "sec"));
			stats.add(Stat.info("kills", "Bots besiegt", this.kills, "int"));
		}
		stats.add(Stat.info("dealt", "Schaden ausgeteilt", this.hits.damage / 2.0, "hearts"));
		stats.add(Stat.info("taken", "Schaden kassiert", this.damageTaken / 2.0, "hearts"));
		stats.add(Stat.info("hits", "Treffer", this.hits.hits, "int"));
		stats.add(Stat.high("best_combo", "Längste Combo", this.hits.bestCombo, "int"));
		stats.add(Stat.info("crits", "Krits", this.hits.crits, "int"));
		stats.add(Stat.info("sprint", "Sprint-Treffer", this.hits.ratio(this.hits.sprintHits), "pct"));
		stats.add(Stat.info("early", "Zu früh geschlagen", this.hits.ratio(this.hits.earlyHits), "pct"));

		String headline = won ? (this.opponents == 1 ? "Bot besiegt" : "Alle " + this.opponents + " Bots besiegt") : "Verloren";
		this.result(player, this.key(), won, headline, this.coachTip(won), stats);
		this.finishLater(won ? 70 : 50);
	}

	/** One concrete tip from what happened in the fight. */
	private String coachTip(boolean won) {
		if (this.hits.hits >= 6 && this.hits.ratio(this.hits.earlyHits) > 0.25F) {
			return "Viele Schläge kamen zu früh. Warte, bis die Schlag-Anzeige voll ist: volle Treffer machen fast doppelt so viel Schaden.";
		}
		if (this.hits.hits >= 6 && this.hits.ratio(this.hits.sprintHits) < 0.3F && this.hits.crits < this.hits.hits / 3) {
			return "Wenig Sprint-Treffer. Lass nach jedem Treffer kurz W los (W-Tap), damit der nächste Schlag wieder Rückstoß macht.";
		}
		if (this.damageTaken > this.hits.damage * 1.5F && !won) {
			return "Du hast deutlich mehr kassiert als ausgeteilt. Strafe seitlich, statt gerade auf den Bot zuzulaufen.";
		}
		if (this.hits.bestCombo < 3) {
			return "Arbeite an Combos: nach einem Sprint-Treffer sofort wieder nach vorne, damit der Gegner nicht zurückschlagen kann.";
		}
		return won ? "Sauber gespielt. Probier die nächste Schwierigkeit oder einen Gegner mehr." : "Knapp. Nimm dir einen Tipp aus dem Wissen-Tab und versuch es gleich nochmal.";
	}
}
