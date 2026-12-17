package maxim.training.server.drill;

import java.util.ArrayList;
import java.util.List;
import maxim.training.core.Difficulty;
import maxim.training.core.Sector;
import maxim.training.entity.ModEntities;
import maxim.training.entity.TrainingBot;
import maxim.training.server.Arena;
import maxim.training.server.Drill;
import maxim.training.server.Kits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * 1v1 / 1v2 / 1v3 ... against fighter bots with the kit of a sector, in a sky arena.
 */
public class FightDrill extends Drill {
	protected final Sector sector;
	protected @Nullable Arena arena;
	protected final List<TrainingBot> bots = new ArrayList<>();
	private int countdown = 70;
	private boolean fighting;
	private int fightTicks;
	private int alive;
	private int hitsLanded;
	private int hitsTaken;
	private int crits;
	private int sprintHits;
	private int combo;
	private int maxCombo;
	private float damageDealt;
	private float damageTaken;
	private int totemPops;

	public FightDrill(ServerPlayer player, Difficulty difficulty, int count, String variant) {
		super(player, difficulty, count, variant);
		this.sector = Sector.byId(variant);
	}

	@Override
	public String id() {
		return "fight";
	}

	@Override
	public String title() {
		return this.sector.label + " 1v" + this.count;
	}

	@Override
	public int accentColor() {
		return this.sector.color;
	}

	static BlockState accentBlock(Sector sector) {
		return switch (sector) {
			case SWORD, DIA_SMP -> Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.LIGHT_BLUE).defaultBlockState();
			case AXE, UHC -> Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.ORANGE).defaultBlockState();
			case MACE -> Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.WHITE).defaultBlockState();
			case CRYSTAL -> Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.MAGENTA).defaultBlockState();
			case CART, POT -> Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState();
			case NETH_POT -> Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.PURPLE).defaultBlockState();
			case SMP -> Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.LIME).defaultBlockState();
		};
	}

	@Override
	protected void setup() {
		int radius = this.count >= 3 ? 16 : 13;
		BlockPos center = BlockPos.containing(this.player.getX(), Arena.skyY(this.level, this.player.getY()), this.player.getZ());
		this.arena = Arena.build(this.blocks, center, radius, accentBlock(this.sector));
		this.blocks.track(this.arena.bounds());
		Kits.givePlayer(this.player, this.sector);
		this.teleport(this.arena.playerSpawn(), 180.0F, 0.0F);
		for (int i = 0; i < this.count; i++) {
			TrainingBot bot = ModEntities.TRAINING_BOT.create(this.level, EntitySpawnReason.EVENT);
			if (bot == null) {
				continue;
			}
			var pos = this.arena.botSpawn(i, this.count);
			bot.snapTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
			bot.setYHeadRot(0.0F);
			bot.configure(TrainingBot.Behavior.FIGHTER, this.difficulty);
			bot.setListener(this);
			bot.setSkin(this.level.getRandom().nextInt(18));
			bot.setAccentColor(this.sector.color);
			bot.setCustomName(Component.literal(BotNames.pick(this.level.getRandom(), i)).withColor(this.difficulty.color));
			bot.setCustomNameVisible(true);
			Kits.equipBot(bot, this.level, this.sector, this.difficulty);
			this.spawn(bot);
			this.bots.add(bot);
		}
		this.alive = this.bots.size();
	}

	@Override
	protected @Nullable AABB cleanupArea() {
		return this.arena != null ? this.arena.bounds().inflate(8.0) : null;
	}

	@Override
	protected void onTick() {
		if (this.arena == null) {
			return;
		}
		if (!this.fighting) {
			this.countdownTick();
			return;
		}
		this.fightTicks++;
		if (this.arena.fellOff(this.player.position())) {
			this.teleport(this.arena.playerSpawn(), 180.0F, 0.0F);
		}
		for (TrainingBot bot : this.bots) {
			if (bot.isAlive() && this.arena.fellOff(bot.position())) {
				var pos = this.arena.botSpawn(0, 1);
				bot.snapTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
				bot.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
			}
		}
	}

	private void countdownTick() {
		this.countdown--;
		if (this.countdown == 60 || this.countdown == 40 || this.countdown == 20) {
			int n = this.countdown / 20;
			this.title("\u00a7f" + n, "\u00a77" + this.title() + " \u00b7 " + this.difficulty.label, 0, 18, 2);
			this.sound(SoundEvents.NOTE_BLOCK_PLING, 0.8F, 1.0F);
		}
		if (this.countdown <= 0) {
			this.fighting = true;
			this.title("\u00a7d\u00a7lFIGHT!", "\u00a77Viel Glück, Maxim", 0, 20, 10);
			this.sound(SoundEvents.NOTE_BLOCK_PLING, 1.0F, 2.0F);
			for (TrainingBot bot : this.bots) {
				bot.setTarget(this.player);
			}
		}
	}

	@Override
	public boolean allowPlayerDamage(DamageSource source, float amount) {
		return super.allowPlayerDamage(source, amount) && this.fighting;
	}

	@Override
	public void onBotHurt(TrainingBot bot, DamageSource source, float amount) {
		if (source.getEntity() != this.player) {
			return;
		}
		this.damageDealt += amount;
		if (source.getDirectEntity() == this.player) {
			this.hitsLanded++;
			this.combo++;
			this.maxCombo = Math.max(this.maxCombo, this.combo);
			if (this.player.fallDistance > 0.0 && !this.player.onGround() && !this.player.isSprinting()) {
				this.crits++;
			}
			if (this.player.isSprinting()) {
				this.sprintHits++;
			}
		}
	}

	@Override
	public void onBotHitTarget(TrainingBot bot, LivingEntity target, float damage) {
		if (target == this.player) {
			this.hitsTaken++;
			this.damageTaken += damage;
			this.combo = 0;
		}
	}

	@Override
	public void onBotDeath(TrainingBot bot, DamageSource source) {
		this.alive--;
		this.level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, bot.getX(), bot.getY() + 1.0, bot.getZ(), 40, 0.4, 0.8, 0.4, 0.4);
		this.sound(SoundEvents.PLAYER_LEVELUP, 0.6F, 1.4F);
		if (this.alive <= 0 && !this.isFinishing()) {
			this.win();
		}
	}

	@Override
	public void onPlayerWouldDie(DamageSource source) {
		if (this.isFinishing()) {
			return;
		}
		for (TrainingBot bot : this.bots) {
			bot.setTarget(null);
		}
		this.sound(SoundEvents.PLAYER_DEATH, 1.0F, 1.0F);
		this.finish(false, this.lossScore(), this.stats(false));
	}

	private void win() {
		for (TrainingBot bot : this.bots) {
			bot.setTarget(null);
		}
		this.sound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.7F, 1.0F);
		float hp = this.player.getHealth() / this.player.getMaxHealth();
		int score = Math.round(50 + 30 * hp + Math.min(20, this.maxCombo * 2.5F));
		this.finish(true, score, this.stats(true));
	}

	private int lossScore() {
		float botHealth = 0;
		for (TrainingBot bot : this.bots) {
			botHealth += bot.getMaxHealth();
		}
		return Math.round(45 * Math.min(1.0F, this.damageDealt / Math.max(1.0F, botHealth)));
	}

	private List<String> stats(boolean win) {
		List<String> lines = new ArrayList<>();
		lines.add(line("Ergebnis", win ? "Sieg" : "Niederlage"));
		lines.add(line("Zeit", seconds(this.fightTicks)));
		lines.add(line("Treffer gelandet", this.hitsLanded));
		lines.add(line("Treffer kassiert", this.hitsTaken));
		lines.add(line("Max. Combo", this.maxCombo));
		lines.add(line("Crits", this.crits));
		lines.add(line("Sprint-Treffer", this.hitsLanded == 0 ? "0%" : Math.round(100.0F * this.sprintHits / this.hitsLanded) + "%"));
		lines.add(line("Schaden ausgeteilt", fmt("%.1f \u2764", this.damageDealt / 2.0F)));
		lines.add(line("Schaden erhalten", fmt("%.1f \u2764", this.damageTaken / 2.0F)));
		if (this.totemPops > 0) {
			lines.add(line("Totems", this.totemPops));
		}
		return lines;
	}

	@Override
	protected List<String> hudLines() {
		List<String> lines = new ArrayList<>();
		if (!this.fighting) {
			lines.add(line("Start in", Math.max(0, (this.countdown + 19) / 20) + "s"));
			return lines;
		}
		lines.add(line("Bots übrig", this.alive + "/" + this.bots.size()));
		lines.add(line("Zeit", seconds(this.fightTicks)));
		lines.add(line("Combo", this.combo + " (max " + this.maxCombo + ")"));
		lines.add(line("Treffer", this.hitsLanded + " : " + this.hitsTaken));
		return lines;
	}

	@Override
	protected float hudProgress() {
		if (this.bots.isEmpty()) {
			return -1.0F;
		}
		float total = 0;
		float left = 0;
		for (TrainingBot bot : this.bots) {
			total += bot.getMaxHealth();
			left += bot.isAlive() ? bot.getHealth() : 0;
		}
		return 1.0F - left / Math.max(1.0F, total);
	}

	public void onTotemPop() {
		this.totemPops++;
	}
}
