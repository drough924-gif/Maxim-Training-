package maxim.training.client.mods.list;

import java.util.Arrays;
import maxim.training.client.mods.ClientMod;
import maxim.training.client.mods.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Light overlay: marks every block around you where monsters can spawn. Red means always (no light at all), yellow
 * means only at night (daylight reaches it, but no torch). The marks use the game's own debug lines.
 */
public final class LightOverlayMod extends ClientMod {
	private static final int RED = 0xE6FF4040;
	private static final int YELLOW = 0xE6FFC83D;
	private static final int MAX_MARKS = 3000;
	private static LightOverlayMod instance;

	private final Setting.Slider range;
	private final Setting.Choice look;
	private final Setting.Bool night;
	/** Four ints per mark: x, y and z of the block monsters would stand on, and 1 for red or 0 for yellow. */
	private int[] marks = new int[64];
	private int count;
	private BlockPos center = BlockPos.ZERO;
	private int wait;

	public LightOverlayMod() {
		super("light_overlay", "Licht-Overlay", "bulb", Category.COMFORT, false,
			"Markiert alle Blöcke um dich herum, auf denen Monster spawnen können: Rot heißt immer, Gelb nur nachts. "
				+ "So siehst du sofort, wo noch eine Fackel fehlt.");
		this.range = this.slider("range", "Reichweite", "Wie weit um dich herum markiert wird", 16.0F, 8.0F, 32.0F, 4.0F, " Blöcke");
		this.look = this.choice("look", "Darstellung", "Wie die Stellen markiert werden", 0, "Kreuz", "Fläche");
		this.night = this.bool("night", "Nachts-Stellen", "Zeigt auch gelb, wo Monster nur nachts spawnen", true);
		instance = this;
	}

	@Override
	protected void onDisable() {
		this.count = 0;
	}

	@Override
	public void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		ClientLevel level = mc.level;
		if (player == null || level == null) {
			this.count = 0;
			return;
		}
		BlockPos here = player.blockPosition();
		if (--this.wait > 0 && here.equals(this.center)) {
			return;
		}
		this.wait = 10;
		this.center = here;
		this.scan(level, here);
	}

	private void scan(ClientLevel level, BlockPos here) {
		int r = Math.round(this.range.value());
		int up = r / 2;
		int down = r / 2 + 2;
		int limit = level.dimensionType().monsterSpawnBlockLightLimit();
		boolean night = this.night.on();
		BlockPos.MutableBlockPos ground = new BlockPos.MutableBlockPos();
		BlockPos.MutableBlockPos feet = new BlockPos.MutableBlockPos();
		BlockPos.MutableBlockPos head = new BlockPos.MutableBlockPos();
		this.count = 0;
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				if (dx * dx + dz * dz > r * r) {
					continue;
				}
				int x = here.getX() + dx;
				int z = here.getZ() + dz;
				int top = here.getY() + up;
				// walk down the column, keeping the two blocks above so each block is read once
				BlockState headState = level.getBlockState(head.set(x, top + 2, z));
				BlockState feetState = level.getBlockState(feet.set(x, top + 1, z));
				for (int y = top; y >= here.getY() - down; y--) {
					BlockState groundState = level.getBlockState(ground.set(x, y, z));
					head.set(x, y + 2, z);
					feet.set(x, y + 1, z);
					if (groundState.isValidSpawn(level, ground, EntityTypes.ZOMBIE)
						&& NaturalSpawner.isValidEmptySpawnBlock(level, feet, feetState, feetState.getFluidState(), EntityTypes.ZOMBIE)
						&& NaturalSpawner.isValidEmptySpawnBlock(level, head, headState, headState.getFluidState(), EntityTypes.ZOMBIE)
						&& level.getBrightness(LightLayer.BLOCK, feet) <= limit) {
						boolean always = level.getBrightness(LightLayer.SKY, feet) == 0;
						if (always || night) {
							this.add(x, y, z, always);
						}
					}
					headState = feetState;
					feetState = groundState;
				}
			}
		}
	}

	private void add(int x, int y, int z, boolean always) {
		if (this.count >= MAX_MARKS) {
			return;
		}
		int i = this.count * 4;
		if (i + 4 > this.marks.length) {
			this.marks = Arrays.copyOf(this.marks, this.marks.length * 2);
		}
		this.marks[i] = x;
		this.marks[i + 1] = y;
		this.marks[i + 2] = z;
		this.marks[i + 3] = always ? 1 : 0;
		this.count++;
	}

	/** Called while the game collects its debug gizmos for this frame. */
	public static void emit(Frustum frustum) {
		LightOverlayMod mod = instance;
		if (mod == null || !mod.enabled() || mod.count == 0) {
			return;
		}
		boolean cross = mod.look.index() == 0;
		for (int m = 0; m < mod.count; m++) {
			int i = m * 4;
			double x = mod.marks[i];
			double y = mod.marks[i + 1] + 1.02;
			double z = mod.marks[i + 2];
			if (!frustum.isVisible(new AABB(x, y - 0.1, z, x + 1.0, y + 0.1, z + 1.0))) {
				continue;
			}
			int color = mod.marks[i + 3] == 1 ? RED : YELLOW;
			if (cross) {
				Gizmos.line(new Vec3(x + 0.15, y, z + 0.15), new Vec3(x + 0.85, y, z + 0.85), color, 2.0F);
				Gizmos.line(new Vec3(x + 0.85, y, z + 0.15), new Vec3(x + 0.15, y, z + 0.85), color, 2.0F);
			} else {
				Gizmos.rect(new Vec3(x + 0.05, y, z + 0.05), new Vec3(x + 0.95, y, z + 0.05), new Vec3(x + 0.95, y, z + 0.95),
					new Vec3(x + 0.05, y, z + 0.95), GizmoStyle.fill(color & 0x00FFFFFF | 0x60000000));
			}
		}
	}
}
