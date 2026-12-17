package maxim.training.server.drill;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import maxim.training.core.Difficulty;
import maxim.training.core.Sector;
import maxim.training.entity.ModEntities;
import maxim.training.entity.TrainingBot;
import maxim.training.server.Arena;
import maxim.training.server.Drill;
import maxim.training.server.Kits;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Focus drills of the sectors against a target bot:
 * combo (W-tap trainer), strafe (the dummy dodges), crystal, cart, mace, pot and uhc (rod + bow).
 */
public class SectorDrill extends Drill {
	private final String mode;
	private @Nullable Arena arena;
	private @Nullable TrainingBot dummy;
	private int timeLeft;
	private int duration;
	// shared stats
	private int hits;
	private float damage;
	private float bestHit;
	// combo
	private int sprintHits;
	private int combo;
	private int bestCombo;
	private int lastHitTick = -100;
	private final List<Integer> gaps = new ArrayList<>();
	// crystal / cart
	private final Set<UUID> seenCrystals = new HashSet<>();
	private int placed;
	// mace
	private int smashes;
	// pot
	private int potsLeftStart;
	private int ticksHealthy;
	private int lowestHealth = 20;
	// uhc
	private int rodHits;
	private int bowHits;

	public SectorDrill(ServerPlayer player, Difficulty difficulty, int count, String variant) {
		super(player, difficulty, count, variant);
		this.mode = variant;
	}

	@Override
	public String id() {
		return "sector";
	}

	@Override
	public String title() {
		return switch (this.mode) {
			case "crystal" -> "Crystal-Speed";
			case "cart" -> "Cart-Combo";
			case "mace" -> "Mace-Smash";
			case "pot" -> "Pot-Management";
			case "uhc" -> "Rod & Bogen";
			case "strafe" -> "Strafe-Drill";
			default -> "W-Tap Combo";
		};
	}

	@Override
	public int accentColor() {
		return this.sector().color;
	}

	private Sector sector() {
		return switch (this.mode) {
			case "crystal" -> Sector.CRYSTAL;
			case "cart" -> Sector.CART;
			case "mace" -> Sector.MACE;
			case "pot" -> Sector.POT;
			case "uhc" -> Sector.UHC;
			default -> Sector.SWORD;
		};
	}

	@Override
	protected void setup() {
		this.duration = switch (this.mode) {
			case "pot" -> 45 * 20;
			case "combo", "strafe" -> 30 * 20;
			default -> 40 * 20;
		};
		this.timeLeft = this.duration;
		BlockPos center = BlockPos.containing(this.player.getX(), Arena.skyY(this.level, this.player.getY()), this.player.getZ());
		this.arena = Arena.build(this.blocks, center, 11, FightDrill.accentBlock(this.sector()));
		this.blocks.track(this.arena.bounds());
		Kits.givePlayer(this.player, this.sector());
		if (this.swordOnly()) {
			// pure sword: nothing else in the way
			this.player.getInventory().clearContent();
			this.player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
		}
		this.teleport(this.arena.playerSpawn(), 180.0F, 0.0F);

		TrainingBot bot = ModEntities.TRAINING_BOT.create(this.level, EntitySpawnReason.EVENT);
		if (bot != null) {
			Vec3 pos = net.minecraft.world.phys.Vec3.atBottomCenterOf(center).add(0, 1, 0);
			bot.snapTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
			boolean moving = this.mode.equals("uhc") || this.mode.equals("strafe")
				|| (this.mode.equals("combo") && this.difficulty.ordinal() >= Difficulty.HARD.ordinal());
			bot.configure(moving ? TrainingBot.Behavior.MOVING_TARGET : TrainingBot.Behavior.STATIC_DUMMY, this.difficulty);
			bot.setAnchor(pos);
			bot.setTarget(this.player);
			bot.setListener(this);
			bot.setSkin(this.level.getRandom().nextInt(18));
			bot.setCustomName(Component.literal("Trainings-Dummy").withColor(this.sector().color));
			bot.setCustomNameVisible(true);
			if (!this.swordOnly()) {
				Kits.equipBot(bot, this.level, this.sector(), Difficulty.BEGINNER);
				bot.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
			}
			this.spawn(bot);
			this.dummy = bot;
		}
		if (this.mode.equals("pot")) {
			this.potsLeftStart = this.countPots();
		}
		String hint = switch (this.mode) {
			case "crystal" -> "Obsidian \u2192 Kristall \u2192 schlagen. So schnell wie möglich!";
			case "cart" -> "Schiene \u2192 TNT-Lore \u2192 mit Flame-Bogen zünden";
			case "mace" -> "Windkugel unter dich \u2192 Smash von oben";
			case "pot" -> "Du verlierst Leben: Heiltränke direkt unter dich werfen";
			case "uhc" -> "Angel zum Unterbrechen, Bogen auf Distanz";
			case "strafe" -> "Der Dummy weicht aus: bleib dran und triff trotzdem";
			default -> "Nach jedem Treffer W kurz loslassen \u2192 Sprint-Treffer";
		};
		this.title("\u00a7f" + this.title(), "\u00a77" + hint, 5, 60, 10);
	}

	/** Combo and strafe drills: only a sword, W-tap feedback on every hit. */
	private boolean swordOnly() {
		return this.mode.equals("combo") || this.mode.equals("strafe");
	}

	@Override
	protected @Nullable AABB cleanupArea() {
		return this.arena != null ? this.arena.bounds().inflate(8.0) : null;
	}

	private int countPots() {
		int n = 0;
		var inv = this.player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			if (inv.getItem(i).is(Items.SPLASH_POTION)) {
				n += inv.getItem(i).getCount();
			}
		}
		return n;
	}

	@Override
	protected void onTick() {
		if (this.arena != null && this.arena.fellOff(this.player.position())) {
			this.teleport(this.arena.playerSpawn(), 180.0F, 0.0F);
		}
		if (this.mode.equals("crystal") && this.arena != null && this.ticks % 2 == 0) {
			for (EndCrystal crystal : this.level.getEntitiesOfClass(EndCrystal.class, this.arena.bounds())) {
				if (this.seenCrystals.add(crystal.getUUID())) {
					this.placed++;
				}
			}
		}
		if (this.mode.equals("pot")) {
			if (this.ticks % 25 == 0) {
				this.player.hurtServer(this.level, this.level.damageSources().magic(), 2.0F + this.difficulty.ordinal() * 0.4F);
			}
			this.lowestHealth = Math.min(this.lowestHealth, Math.round(this.player.getHealth()));
			if (this.player.getHealth() >= 10.0F) {
				this.ticksHealthy++;
			}
		}
		if (--this.timeLeft <= 0) {
			this.complete();
		}
	}

	@Override
	public boolean allowPlayerDamage(DamageSource source, float amount) {
		if (this.isFinishing()) {
			return false;
		}
		// only the pot drill drains health; explosions of your own crystals/carts don't count
		return this.mode.equals("pot") && source.is(net.minecraft.world.damagesource.DamageTypes.MAGIC);
	}

	@Override
	public void onPlayerWouldDie(DamageSource source) {
		this.healPlayerFully();
		if (this.mode.equals("pot")) {
			this.lowestHealth = 0;
		}
	}

	@Override
	public void onBotHurt(TrainingBot bot, DamageSource source, float amount) {
		bot.setHealth(bot.getMaxHealth());
		if (source.getEntity() != this.player) {
			return;
		}
		this.hits++;
		this.damage += amount;
		this.bestHit = Math.max(this.bestHit, amount);
		switch (this.mode) {
			case "combo", "strafe" -> {
				if (source.getDirectEntity() != this.player) {
					return;
				}
				boolean sprint = this.player.isSprinting();
				if (sprint) {
					this.sprintHits++;
				}
				int gap = this.ticks - this.lastHitTick;
				this.lastHitTick = this.ticks;
				if (gap <= 30) {
					this.combo++;
					this.gaps.add(gap);
				} else {
					this.combo = 1;
				}
				this.bestCombo = Math.max(this.bestCombo, this.combo);
				this.player.sendOverlayMessage(Component.literal(sprint ? "\u00a7a\u2714 Sprint-Treffer \u00a77Combo " + this.combo
					: "\u00a7c\u2716 Kein Sprint \u00a77\u2192 W kurz loslassen"));
			}
			case "mace" -> {
				if (this.player.fallDistance > 1.5 || amount > 12.0F) {
					this.smashes++;
					this.sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 0.6F, 1.0F);
				}
			}
			case "uhc" -> {
				if (source.getDirectEntity() instanceof FishingHook) {
					this.rodHits++;
				} else if (source.getDirectEntity() instanceof AbstractArrow) {
					this.bowHits++;
				}
			}
			default -> {
			}
		}
	}

	private void complete() {
		if (this.isFinishing()) {
			return;
		}
		float secs = this.duration / 20.0F;
		List<String> lines = new ArrayList<>();
		int score;
		switch (this.mode) {
			case "crystal" -> {
				float dps = this.damage / secs;
				score = Math.round(Math.clamp(dps * 9.0F, 0, 100));
				lines.add(line("Kristalle gesetzt", this.placed));
				lines.add(line("Kristalle/s", fmt("%.2f", this.placed / secs)));
				lines.add(line("Explosions-Treffer", this.hits));
				lines.add(line("Schaden/s", fmt("%.1f", dps)));
				lines.add(line("Stärkster Treffer", fmt("%.1f", this.bestHit)));
			}
			case "cart" -> {
				score = Math.round(Math.clamp(this.damage / secs * 10.0F, 0, 100));
				lines.add(line("Treffer", this.hits));
				lines.add(line("Schaden gesamt", fmt("%.0f", this.damage)));
				lines.add(line("Stärkster Treffer", fmt("%.1f", this.bestHit)));
			}
			case "mace" -> {
				score = Math.round(Math.clamp(this.smashes * 8 + this.bestHit * 1.5F, 0, 100));
				lines.add(line("Smashes", this.smashes));
				lines.add(line("Treffer", this.hits));
				lines.add(line("Stärkster Smash", fmt("%.1f", this.bestHit)));
			}
			case "pot" -> {
				int used = this.potsLeftStart - this.countPots();
				float healthy = this.ticksHealthy / (float) this.duration;
				score = Math.round(Math.clamp(healthy * 90 + (this.lowestHealth > 0 ? 10 : 0) - Math.max(0, used - 10) * 2, 0, 100));
				lines.add(line("Zeit über 50% Leben", Math.round(healthy * 100) + "%"));
				lines.add(line("Tränke benutzt", used));
				lines.add(line("Niedrigstes Leben", fmt("%.1f \u2764", this.lowestHealth / 2.0F)));
			}
			case "uhc" -> {
				score = Math.round(Math.clamp(this.rodHits * 6 + this.bowHits * 8, 0, 100));
				lines.add(line("Angel-Treffer", this.rodHits));
				lines.add(line("Bogen-Treffer", this.bowHits));
				lines.add(line("Treffer gesamt", this.hits));
			}
			default -> {
				float sprintRate = this.hits == 0 ? 0 : this.sprintHits / (float) this.hits;
				double avgGap = this.gaps.stream().mapToInt(Integer::intValue).average().orElse(0);
				score = Math.round(Math.clamp(sprintRate * 70 + Math.min(30, this.bestCombo * 3), 0, 100));
				lines.add(line("Sprint-Treffer", Math.round(sprintRate * 100) + "%"));
				lines.add(line("Beste Combo", this.bestCombo));
				lines.add(line("Treffer", this.hits));
				lines.add(line("Ø Abstand", avgGap == 0 ? "-" : Math.round(avgGap * 50) + "ms"));
			}
		}
		this.finish(true, score, lines);
	}

	@Override
	protected List<String> hudLines() {
		List<String> lines = new ArrayList<>();
		switch (this.mode) {
			case "crystal" -> {
				lines.add(line("Kristalle", String.valueOf(this.placed)));
				lines.add(line("Schaden", fmt("%.0f", this.damage)));
			}
			case "mace" -> {
				lines.add(line("Smashes", String.valueOf(this.smashes)));
				lines.add(line("Bester", fmt("%.1f", this.bestHit)));
			}
			case "pot" -> {
				lines.add(line("Leben", fmt("%.1f \u2764", this.player.getHealth() / 2.0F)));
				lines.add(line("Tränke", String.valueOf(this.countPots())));
			}
			case "uhc" -> {
				lines.add(line("Angel", String.valueOf(this.rodHits)));
				lines.add(line("Bogen", String.valueOf(this.bowHits)));
			}
			case "cart" -> {
				lines.add(line("Treffer", String.valueOf(this.hits)));
				lines.add(line("Schaden", fmt("%.0f", this.damage)));
			}
			default -> {
				lines.add(line("Combo", this.combo + " (max " + this.bestCombo + ")"));
				lines.add(line("Sprint-Treffer", this.hits == 0 ? "-" : Math.round(100.0F * this.sprintHits / this.hits) + "%"));
			}
		}
		lines.add(line("Zeit", seconds(Math.max(0, this.timeLeft))));
		return lines;
	}

	@Override
	protected float hudProgress() {
		return 1.0F - this.timeLeft / (float) this.duration;
	}

	@SuppressWarnings("unused")
	private static ItemStack healPot() {
		return PotionContents.createItemStack(Items.SPLASH_POTION, Potions.STRONG_HEALING);
	}

	@SuppressWarnings("unused")
	private static boolean isExplosion(DamageSource source) {
		return source.is(DamageTypeTags.IS_EXPLOSION);
	}
}
