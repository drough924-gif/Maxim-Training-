package maxim.training.server.drill;

import java.util.ArrayList;
import java.util.List;
import maxim.training.core.Difficulty;
import maxim.training.server.Arena;
import maxim.training.server.Drill;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * MLG training: jump off a tower and save yourself with water, cobwebs, slime, a boat,
 * powder snow or twisting vines. Height and pressure grow with the difficulty.
 */
public class MlgDrill extends Drill {
	/** Fall height per level, in blocks. */
	public static final int[] HEIGHT = {12, 18, 24, 32, 45, 60};

	private enum State { READY, FALLING, LANDED }

	private static final Item[] MIX = {Items.WATER_BUCKET, Items.COBWEB, Items.SLIME_BLOCK, Items.OAK_BOAT, Items.POWDER_SNOW_BUCKET, Items.TWISTING_VINES};

	private @Nullable BlockPos ground;
	private @Nullable BlockPos top;
	private int height;
	private State state = State.READY;
	private int stateTicks;
	private int attempt;
	private int successes;
	private int waterPickups;
	private boolean tookFallDamage;
	private Item currentItem = Items.WATER_BUCKET;
	private int itemSlot;
	private final List<String> history = new ArrayList<>();
	private double startY;

	public MlgDrill(ServerPlayer player, Difficulty difficulty, int count, String variant) {
		super(player, difficulty, Math.max(count, 3), variant);
	}

	@Override
	public String id() {
		return "mlg";
	}

	@Override
	public String title() {
		return "MLG-Training";
	}

	@Override
	public int accentColor() {
		return 0xFF38BDF8;
	}

	private Item pickItem() {
		return switch (this.variant) {
			case "cobweb" -> Items.COBWEB;
			case "slime" -> Items.SLIME_BLOCK;
			case "boat" -> Items.OAK_BOAT;
			case "powder_snow" -> Items.POWDER_SNOW_BUCKET;
			case "vines" -> Items.TWISTING_VINES;
			case "mix" -> MIX[this.level.getRandom().nextInt(MIX.length)];
			default -> Items.WATER_BUCKET;
		};
	}

	@Override
	protected void setup() {
		this.height = this.difficulty.pick(HEIGHT);
		int baseY = Math.min(this.level.getMaxY() - this.height - 10, Arena.skyY(this.level, this.player.getY()) - 30);
		this.ground = BlockPos.containing(this.player.getX(), baseY, this.player.getZ());
		this.top = this.ground.offset(0, this.height, 6);
		// landing field
		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				boolean border = Math.abs(dx) == 5 || Math.abs(dz) == 5;
				this.blocks.set(this.ground.offset(dx, 0, dz), border ? Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.CYAN).defaultBlockState()
					: ((dx + dz) % 2 == 0 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.MOSS_BLOCK.defaultBlockState()));
			}
		}
		this.blocks.set(this.ground, Blocks.TARGET.defaultBlockState());
		// jump platform with a railing
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = 0; dz <= 2; dz++) {
				this.blocks.set(this.top.offset(dx, 0, dz), Blocks.QUARTZ_BLOCK.defaultBlockState());
			}
			this.blocks.set(this.top.offset(dx, 1, 3), Blocks.BARRIER.defaultBlockState());
		}
		this.blocks.set(this.top.offset(-2, 1, 0), Blocks.BARRIER.defaultBlockState());
		this.blocks.set(this.top.offset(2, 1, 0), Blocks.BARRIER.defaultBlockState());
		this.blocks.set(this.top.offset(-2, 1, 1), Blocks.BARRIER.defaultBlockState());
		this.blocks.set(this.top.offset(2, 1, 1), Blocks.BARRIER.defaultBlockState());
		this.blocks.set(this.top.offset(-2, 1, 2), Blocks.BARRIER.defaultBlockState());
		this.blocks.set(this.top.offset(2, 1, 2), Blocks.BARRIER.defaultBlockState());
		this.blocks.track(this.landingBox());
		this.nextAttempt();
	}

	private AABB landingBox() {
		BlockPos g = this.ground;
		return new AABB(g.getX() - 5, g.getY(), g.getZ() - 5, g.getX() + 5, g.getY() + 4, g.getZ() + 5);
	}

	@Override
	protected @Nullable AABB cleanupArea() {
		return this.ground == null ? null : new AABB(this.ground).inflate(12, this.height + 12, 12);
	}

	private void nextAttempt() {
		this.attempt++;
		this.blocks.reset(this.landingBox());
		for (Entity e : this.level.getEntitiesOfClass(Entity.class, this.landingBox().inflate(2), e -> e instanceof Boat
			|| e instanceof net.minecraft.world.entity.item.ItemEntity)) {
			e.discard();
		}
		this.player.stopRiding();
		this.player.getInventory().clearContent();
		this.currentItem = this.pickItem();
		// harder levels hide the item in a random hotbar slot
		this.itemSlot = this.difficulty.ordinal() >= Difficulty.HARD.ordinal() ? this.level.getRandom().nextInt(9) : 0;
		this.player.getInventory().setItem(this.itemSlot, new ItemStack(this.currentItem));
		if (this.difficulty.ordinal() >= Difficulty.MEDIUM.ordinal() && this.itemSlot != 0) {
			this.player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
		}
		this.player.getInventory().setSelectedSlot(0);
		this.player.inventoryMenu.broadcastChanges();
		this.healPlayerFully();
		this.teleport(net.minecraft.world.phys.Vec3.atBottomCenterOf(this.top).add(0, 1, 1), 180.0F, 35.0F);
		this.state = State.READY;
		this.stateTicks = 0;
		this.tookFallDamage = false;
		String name = new ItemStack(this.currentItem).getHoverName().getString();
		this.title("\u00a7b" + this.attempt + "/" + this.count, "\u00a77Springen! MLG mit \u00a7f" + name + (this.itemSlot != 0 ? " \u00a77(Slot " + (this.itemSlot + 1) + ")" : ""), 0, 30, 5);
	}

	@Override
	protected void onTick() {
		if (this.ground == null || this.top == null) {
			return;
		}
		this.stateTicks++;
		Vec3 pos = this.player.position();
		switch (this.state) {
			case READY -> {
				if (pos.y < this.top.getY() - 1.5) {
					this.state = State.FALLING;
					this.stateTicks = 0;
					this.startY = pos.y;
				}
			}
			case FALLING -> {
				boolean landed = (this.player.onGround() || this.player.isInWater() || this.player.isPassenger()
					|| this.player.isInPowderSnow || this.player.onClimbable())
					&& Math.abs(this.player.getDeltaMovement().y) < 0.2 && pos.y < this.top.getY() - 3;
				if (landed || pos.y < this.ground.getY() - 3 || this.stateTicks > 200) {
					this.state = State.LANDED;
					this.stateTicks = 0;
					boolean ok = !this.tookFallDamage && pos.y >= this.ground.getY() - 1;
					if (ok) {
						this.successes++;
						this.history.add("\u2713");
						this.title("\u00a7a\u00a7lMLG!", "\u00a77" + this.height + " Blöcke gerettet", 0, 20, 5);
						this.sound(SoundEvents.PLAYER_LEVELUP, 0.6F, 1.6F);
					} else {
						this.history.add("\u2717");
						this.title("\u00a7c\u00a7lVerfehlt", "\u00a77Schau nach unten und klick kurz vor dem Boden", 0, 25, 5);
						this.sound(SoundEvents.NOTE_BLOCK_BASS, 0.8F, 0.6F);
					}
				}
			}
			case LANDED -> {
				// bonus: pick the water back up (pro habit)
				if (this.currentItem == Items.WATER_BUCKET && this.stateTicks < 40) {
					var inv = this.player.getInventory();
					for (int i = 0; i < 9; i++) {
						if (inv.getItem(i).is(Items.WATER_BUCKET) && this.stateTicks > 2 && !this.history.isEmpty()
							&& this.history.get(this.history.size() - 1).equals("\u2713") && this.pickedUpFlag == this.attempt - 1) {
							this.pickedUpFlag = this.attempt;
							this.waterPickups++;
							this.player.sendOverlayMessage(net.minecraft.network.chat.Component.literal("\u00a7b+ Wasser wieder eingesammelt"));
						}
					}
				}
				if (this.stateTicks >= 35) {
					if (this.attempt >= this.count) {
						this.complete();
					} else {
						this.nextAttempt();
					}
				}
			}
		}
	}

	private int pickedUpFlag;

	@Override
	public boolean allowPlayerDamage(DamageSource source, float amount) {
		if (source.is(DamageTypeTags.IS_FALL)) {
			this.tookFallDamage = true;
			return false;
		}
		return false;
	}

	@Override
	public void onPlayerWouldDie(DamageSource source) {
		this.healPlayerFully();
	}

	private void complete() {
		if (this.isFinishing()) {
			return;
		}
		int score = Math.round(100.0F * this.successes / this.count);
		List<String> lines = new ArrayList<>();
		lines.add(line("Gerettet", this.successes + "/" + this.count));
		lines.add(line("Quote", score + "%"));
		lines.add(line("Höhe", this.height + " Blöcke"));
		lines.add(line("Verlauf", String.join(" ", this.history)));
		if (this.waterPickups > 0) {
			lines.add(line("Wasser eingesammelt", this.waterPickups + "x"));
		}
		this.blocks.reset(this.landingBox());
		this.finish(this.successes * 2 >= this.count, score, lines);
	}

	@Override
	protected List<String> hudLines() {
		return List.of(line("Versuch", this.attempt + "/" + this.count), line("Gerettet", String.valueOf(this.successes)),
			line("Höhe", this.height + " Blöcke"), line("Item", new ItemStack(this.currentItem).getHoverName().getString()));
	}

	@Override
	protected float hudProgress() {
		return (this.attempt - 1) / (float) this.count;
	}
}
