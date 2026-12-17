package maxim.training.server.drill;

import java.util.ArrayList;
import java.util.List;
import maxim.training.core.Difficulty;
import maxim.training.entity.ModEntities;
import maxim.training.entity.TrainingBot;
import maxim.training.server.Arena;
import maxim.training.server.Drill;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Bow range: strafing target bots at a distance that grows with the difficulty.
 */
public class BowDrill extends Drill {
	/** Distance to the targets per level, in blocks. */
	public static final int[] DISTANCE = {12, 16, 20, 26, 32, 40};

	private static final int TIME = 60 * 20;
	private @Nullable BlockPos playerPad;
	private @Nullable BlockPos targetPad;
	private final List<TrainingBot> targets = new ArrayList<>();
	private int shots;
	private int hits;
	private double longest;
	private int lastArrows = -1;
	private int timeLeft = TIME;
	private int distance;

	public BowDrill(ServerPlayer player, Difficulty difficulty, int count, String variant) {
		super(player, difficulty, Math.clamp(count, 1, 3), variant);
	}

	@Override
	public String id() {
		return "bow";
	}

	@Override
	public String title() {
		return "Bogen-Training";
	}

	@Override
	public int accentColor() {
		return 0xFFFACC15;
	}

	@Override
	protected void setup() {
		this.distance = this.difficulty.pick(DISTANCE);
		int y = Arena.skyY(this.level, this.player.getY());
		BlockPos base = BlockPos.containing(this.player.getX(), y, this.player.getZ());
		this.playerPad = base;
		this.targetPad = base.offset(0, 0, -this.distance);
		BlockState pad = Blocks.SMOOTH_STONE.defaultBlockState();
		BlockState edge = Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.YELLOW).defaultBlockState();
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				boolean border = Math.abs(dx) == 2 || Math.abs(dz) == 2;
				this.blocks.set(base.offset(dx, 0, dz), border ? edge : pad);
				if (border && dz != -2) {
					for (int h = 1; h <= 2; h++) {
						this.blocks.set(base.offset(dx, h, dz), Blocks.BARRIER.defaultBlockState());
					}
				}
			}
		}
		int w = 6;
		for (int dx = -w; dx <= w; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				boolean border = Math.abs(dx) == w || Math.abs(dz) == 2;
				this.blocks.set(this.targetPad.offset(dx, 0, dz), border ? Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState() : Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.WHITE).defaultBlockState());
				if (border) {
					for (int h = 1; h <= 3; h++) {
						this.blocks.set(this.targetPad.offset(dx, h, dz), Blocks.BARRIER.defaultBlockState());
					}
				}
			}
		}
		// backstop wall behind the targets, painted like a shooting range
		for (int dx = -w; dx <= w; dx++) {
			for (int h = 1; h <= 5; h++) {
				boolean ring = (Math.abs(dx) + Math.abs(h - 3)) % 3 == 0;
				this.blocks.set(this.targetPad.offset(dx, h, -3), ring ? Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState() : Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.WHITE).defaultBlockState());
			}
		}
		this.player.getInventory().setItem(0, new ItemStack(Items.BOW));
		this.player.getInventory().setItem(1, new ItemStack(Items.ARROW, 64));
		this.player.getInventory().setItem(2, new ItemStack(Items.ARROW, 32));
		this.teleport(net.minecraft.world.phys.Vec3.atBottomCenterOf(base).add(0, 1, 0), 180.0F, 0.0F);

		for (int i = 0; i < this.count; i++) {
			TrainingBot bot = ModEntities.TRAINING_BOT.create(this.level, EntitySpawnReason.EVENT);
			if (bot == null) {
				continue;
			}
			Vec3 pos = net.minecraft.world.phys.Vec3.atBottomCenterOf(this.targetPad).add(-3 + i * 3, 1, 0);
			bot.snapTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
			bot.configure(this.difficulty == Difficulty.BEGINNER ? TrainingBot.Behavior.STATIC_DUMMY : TrainingBot.Behavior.MOVING_TARGET, this.difficulty);
			bot.setAnchor(pos);
			bot.setTarget(this.player);
			bot.setListener(this);
			bot.setSkin(this.level.getRandom().nextInt(18));
			bot.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
			bot.setCustomName(Component.literal("Zielscheibe").withColor(0xFFFACC15));
			bot.setCustomNameVisible(true);
			this.spawn(bot);
			this.targets.add(bot);
		}
		this.title("\u00a7eBogen", "\u00a77" + this.distance + " Blöcke \u00b7 60 Sekunden", 5, 40, 10);
	}

	@Override
	protected @Nullable AABB cleanupArea() {
		if (this.playerPad == null) {
			return null;
		}
		return new AABB(this.playerPad).inflate(12, 10, 12).expandTowards(0, 0, -this.distance - 10);
	}

	private int arrowCount() {
		int n = 0;
		var inv = this.player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			if (inv.getItem(i).is(Items.ARROW)) {
				n += inv.getItem(i).getCount();
			}
		}
		return n;
	}

	@Override
	protected void onTick() {
		int arrows = this.arrowCount();
		if (this.lastArrows >= 0 && arrows < this.lastArrows) {
			this.shots += this.lastArrows - arrows;
		}
		this.lastArrows = arrows;
		if (this.playerPad != null && this.player.getY() < this.playerPad.getY() - 4) {
			this.teleport(net.minecraft.world.phys.Vec3.atBottomCenterOf(this.playerPad).add(0, 1, 0), 180.0F, 0.0F);
		}
		if (this.ticks % 10 == 0 && this.playerPad != null) {
			// arrows that missed must not pile up anywhere in the world
			AABB around = new AABB(this.playerPad).inflate(64, 200, 64);
			for (AbstractArrow arrow : this.level.getEntitiesOfClass(AbstractArrow.class, around, a -> a.getOwner() == this.player)) {
				arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
				if (arrow.getY() < this.playerPad.getY() - 8 || arrow.getDeltaMovement().lengthSqr() < 1.0E-4) {
					arrow.discard();
				}
			}
		}
		if (--this.timeLeft <= 0 || (arrows == 0 && this.ticks > 40)) {
			this.complete();
		}
	}

	@Override
	public void onBotHurt(TrainingBot bot, DamageSource source, float amount) {
		bot.setHealth(bot.getMaxHealth());
		if (source.getEntity() == this.player && source.getDirectEntity() instanceof AbstractArrow) {
			this.hits++;
			this.longest = Math.max(this.longest, Math.sqrt(this.player.distanceToSqr(bot)));
			this.sound(SoundEvents.ARROW_HIT_PLAYER, 0.6F, 1.0F);
		}
	}

	private void complete() {
		if (this.isFinishing()) {
			return;
		}
		float accuracy = this.shots == 0 ? 0 : this.hits / (float) this.shots;
		int score = Math.round(Math.min(100, accuracy * 80 + Math.min(20, this.hits)));
		List<String> lines = new ArrayList<>();
		lines.add(line("Treffer", this.hits));
		lines.add(line("Schüsse", this.shots));
		lines.add(line("Genauigkeit", Math.round(accuracy * 100) + "%"));
		lines.add(line("Distanz", this.distance + " Blöcke"));
		lines.add(line("Weitester Treffer", fmt("%.1f Blöcke", this.longest)));
		this.finish(true, score, lines);
	}

	@Override
	public boolean allowPlayerDamage(DamageSource source, float amount) {
		return false;
	}

	@Override
	protected List<String> hudLines() {
		float accuracy = this.shots == 0 ? 0 : this.hits / (float) this.shots;
		return List.of(line("Treffer", this.hits + " / " + this.shots), line("Genauigkeit", Math.round(accuracy * 100) + "%"),
			line("Zeit", seconds(Math.max(0, this.timeLeft))));
	}

	@Override
	protected float hudProgress() {
		return 1.0F - this.timeLeft / (float) TIME;
	}
}
