package maxim.training.client.mods.list;

import maxim.training.client.mods.ClientMod;
import maxim.training.client.mods.Setting;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Freelook: while the key is held (left Alt by default) the camera swings around you in third person and the mouse
 * turns only the camera. You keep walking and looking where you were going. Some servers do not allow this.
 */
public final class FreelookMod extends ClientMod {
	private static FreelookMod instance;
	private static @Nullable KeyMapping key;

	private final Setting.Bool toggle;
	private final Setting.Bool invertY;

	private boolean active;
	private boolean toggled;
	private CameraType previous = CameraType.FIRST_PERSON;
	private float yaw;
	private float pitch;

	public FreelookMod() {
		super("freelook", "Freelook", "freelook", Category.COMFORT, false,
			"Taste halten und dich frei umschauen, während du weiter geradeaus läufst. Auf manchen Servern ist das nicht erlaubt.");
		this.toggle = this.bool("toggle", "Umschalten", "Einmal drücken zum Starten, nochmal zum Beenden, statt halten", false);
		this.invertY = this.bool("invert_y", "Hoch und runter tauschen", "Kehrt die Mausbewegung nach oben und unten um", false);
		instance = this;
	}

	public static void bind(KeyMapping mapping) {
		key = mapping;
	}

	@Override
	public @Nullable KeyMapping key() {
		return key;
	}

	@Override
	public String hint() {
		return this.toggle.on() ? "Drücken zum Starten, nochmal zum Beenden" : "Halten zum Umschauen";
	}

	/** Whether the camera is free right now. */
	public static boolean active() {
		return instance != null && instance.active;
	}

	public static float yaw() {
		return instance.yaw;
	}

	public static float pitch() {
		return instance.pitch;
	}

	@Override
	public void tick(Minecraft mc) {
		boolean want;
		if (this.toggle.on()) {
			while (key != null && key.consumeClick()) {
				this.toggled = !this.toggled;
			}
			want = this.toggled;
		} else {
			this.toggled = false;
			want = key != null && key.isDown();
		}
		LocalPlayer player = mc.player;
		if (want && !this.active && player != null && mc.gui.screen() == null) {
			this.previous = mc.options.getCameraType();
			this.yaw = player.getYRot();
			this.pitch = player.getXRot();
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			this.active = true;
		} else if ((!want || player == null) && this.active) {
			this.stop(mc);
		}
	}

	private void stop(Minecraft mc) {
		this.active = false;
		this.toggled = false;
		mc.options.setCameraType(this.previous);
	}

	@Override
	protected void onEnable() {
		// presses made while the mod was off do not count
		while (key != null && key.consumeClick()) {
			continue;
		}
	}

	@Override
	protected void onDisable() {
		if (this.active) {
			this.stop(Minecraft.getInstance());
		}
	}

	/** Mouse movement while free: turns the camera, not the player (same maths as turning the player). */
	public static void turn(double xo, double yo) {
		FreelookMod mod = instance;
		double dy = mod.invertY.on() ? -yo : yo;
		mod.pitch = Math.clamp(mod.pitch + (float) dy * 0.15F, -90.0F, 90.0F);
		mod.yaw += (float) xo * 0.15F;
	}
}
