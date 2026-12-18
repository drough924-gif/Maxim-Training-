package maxim.training.client.mods.list;

import maxim.training.client.mods.ClientMod;
import maxim.training.client.mods.Setting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/**
 * Zoom while a key is held (C by default), like OptiFine and Lunar. The field of view is divided by the zoom factor, the
 * mouse turns slower by the same factor so aiming feels the same, and the wheel changes the zoom while you hold the key.
 */
public final class ZoomMod extends ClientMod {
	private static ZoomMod instance;
	private static @Nullable KeyMapping key;

	private final Setting.Slider strength;
	private final Setting.Bool smooth;
	private final Setting.Bool wheel;
	private final Setting.Bool slowMouse;
	private final Setting.Bool cinematic;

	/** Extra zoom from the mouse wheel during this press (1 = none). */
	private float wheelFactor = 1.0F;
	/** The zoom shown right now; it eases toward the target when "smooth" is on. */
	private float current = 1.0F;
	private long lastNanos;
	private boolean held;
	private boolean savedSmoothCamera;

	public ZoomMod() {
		super("zoom", "Zoom", "zoom", Category.COMFORT, true,
			"Taste gedrückt halten und heranzoomen, wie bei OptiFine. Mit dem Mausrad zoomst du dabei weiter rein oder raus.");
		this.strength = this.slider("strength", "Stärke", "Wie stark gezoomt wird", 4.0F, 2.0F, 10.0F, 0.5F, "×");
		this.smooth = this.bool("smooth", "Weich zoomen", "Gleitet sanft rein und raus statt zu springen", true);
		this.wheel = this.bool("wheel", "Mausrad", "Mit dem Mausrad die Stärke ändern, solange du zoomst", true);
		this.slowMouse = this.bool("slow_mouse", "Maus langsamer", "Die Maus dreht beim Zoomen passend langsamer", true);
		this.cinematic = this.bool("cinematic", "Kino-Kamera", "Weiche, verzögerte Bewegung beim Zoomen", false);
		instance = this;
	}

	/** Hands the mod its key, which the client entry point registers. */
	public static void bind(KeyMapping mapping) {
		key = mapping;
	}

	@Override
	public @Nullable KeyMapping key() {
		return key;
	}

	@Override
	public String hint() {
		return "Halten zum Zoomen, Mausrad zoomt weiter";
	}

	private boolean zooming() {
		Minecraft mc = Minecraft.getInstance();
		return this.enabled() && key != null && key.isDown() && mc.gui.screen() == null && mc.player != null;
	}

	@Override
	public void tick(Minecraft mc) {
		boolean now = this.zooming();
		if (now != this.held) {
			this.held = now;
			if (now) {
				this.wheelFactor = 1.0F;
				if (this.cinematic.on()) {
					this.savedSmoothCamera = mc.options.smoothCamera;
					mc.options.smoothCamera = true;
				}
			} else if (this.cinematic.on()) {
				mc.options.smoothCamera = this.savedSmoothCamera;
			}
		}
	}

	@Override
	protected void onDisable() {
		if (this.held && this.cinematic.on()) {
			Minecraft.getInstance().options.smoothCamera = this.savedSmoothCamera;
		}
		this.held = false;
		this.current = 1.0F;
	}

	/** The zoom factor for this frame (1 = no zoom); moves the smooth animation on. */
	public static float factor() {
		ZoomMod mod = instance;
		if (mod == null) {
			return 1.0F;
		}
		float target = mod.zooming() ? mod.strength.value() * mod.wheelFactor : 1.0F;
		long now = System.nanoTime();
		float dt = mod.lastNanos == 0L ? 0.0F : Math.min(0.1F, (now - mod.lastNanos) / 1.0E9F);
		mod.lastNanos = now;
		if (!mod.smooth.on()) {
			mod.current = target;
		} else {
			// eases out quickly, about a tenth of a second to get there
			mod.current += (target - mod.current) * (1.0F - (float) Math.exp(-dt * 18.0F));
			if (Math.abs(target - mod.current) < 0.002F) {
				mod.current = target;
			}
		}
		return mod.current;
	}

	/** Mouse movement factor while zooming. */
	public static double mouseFactor() {
		ZoomMod mod = instance;
		if (mod == null || !mod.slowMouse.on() || mod.current <= 1.001F) {
			return 1.0;
		}
		return 1.0 / mod.current;
	}

	/** Uses a wheel step to zoom further in or out; true when it was used and the hotbar should not scroll. */
	public static boolean scroll(double amount) {
		ZoomMod mod = instance;
		if (mod == null || !mod.wheel.on() || !mod.zooming() || amount == 0.0) {
			return false;
		}
		float step = amount > 0.0 ? 1.25F : 0.8F;
		float total = Math.clamp(mod.strength.value() * mod.wheelFactor * step, 1.5F, 50.0F);
		mod.wheelFactor = total / mod.strength.value();
		return true;
	}
}
