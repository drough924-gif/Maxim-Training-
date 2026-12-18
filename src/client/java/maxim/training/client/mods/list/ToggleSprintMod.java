package maxim.training.client.mods.list;

import maxim.training.client.mods.Setting;
import maxim.training.client.mods.TextHud;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/**
 * Sprint (and, if wanted, sneak) without holding the key: one press switches it on, the next one off. "Immer" keeps
 * sprinting whenever you walk forward. A small text shows the state, like in Lunar Client.
 */
public final class ToggleSprintMod extends TextHud {
	private final Setting.Choice mode;
	private final Setting.Bool sneak;
	private final Setting.Bool status;

	private boolean sprintOn;
	private boolean sneakOn;
	private boolean forcedSprint;
	private boolean forcedSneak;

	public ToggleSprintMod() {
		super("toggle_sprint", "Auto-Sprint", "wind", Category.COMFORT, true, Anchor.TOP_LEFT, 0, 130,
			"Einmal die Sprinttaste drücken und du sprintest, bis du sie wieder drückst. Perfekt für W-Taps: nach dem Loslassen von W sprintest du sofort weiter.");
		this.mode = this.choice("mode", "Modus", "Umschalten: Taste drücken zum An- und Ausschalten. Immer: du sprintest immer, wenn du läufst.", 0,
			"Umschalten", "Immer");
		this.sneak = this.bool("sneak", "Schleichen umschalten", "Auch Schleichen mit einem Druck an- und ausschalten", false);
		this.status = this.bool("status", "Status anzeigen", "Zeigt, ob Sprinten oder Schleichen gerade an ist", true);
	}

	@Override
	public @Nullable String hint() {
		return this.mode.index() == 1 ? "Sprintet immer" : "Sprinttaste schaltet um";
	}

	@Override
	public void tick(Minecraft mc) {
		boolean vanillaSprintToggle = mc.options.toggleSprint().get();
		boolean vanillaSneakToggle = mc.options.toggleCrouch().get();
		while (mc.options.keySprint.consumeClick()) {
			if (this.mode.index() == 0 && !vanillaSprintToggle) {
				this.sprintOn = !this.sprintOn;
			}
		}
		while (mc.options.keyShift.consumeClick()) {
			if (this.sneak.on() && !vanillaSneakToggle) {
				this.sneakOn = !this.sneakOn;
			}
		}
		if (!this.sneak.on()) {
			this.sneakOn = false;
		}
		if (mc.player == null || mc.gui.screen() != null) {
			return;
		}
		boolean sprint = !vanillaSprintToggle && (this.mode.index() == 1 || this.sprintOn);
		this.forcedSprint = force(mc.options.keySprint, sprint, this.forcedSprint);
		this.forcedSneak = force(mc.options.keyShift, this.sneakOn && !vanillaSneakToggle, this.forcedSneak);
	}

	/** Holds the key down while {@code want}; lets it go once when that ends. */
	private static boolean force(KeyMapping key, boolean want, boolean forced) {
		if (want) {
			key.setDown(true);
			return true;
		}
		if (forced) {
			key.setDown(false);
		}
		return false;
	}

	@Override
	protected void onEnable() {
		// presses made while the mod was off must not switch anything now
		Minecraft mc = Minecraft.getInstance();
		while (mc.options.keySprint.consumeClick()) {
			// drop
		}
		while (mc.options.keyShift.consumeClick()) {
			// drop
		}
	}

	@Override
	protected void onDisable() {
		Minecraft mc = Minecraft.getInstance();
		if (this.forcedSprint) {
			mc.options.keySprint.setDown(false);
		}
		if (this.forcedSneak) {
			mc.options.keyShift.setDown(false);
		}
		this.forcedSprint = false;
		this.forcedSneak = false;
		this.sprintOn = false;
		this.sneakOn = false;
	}

	@Override
	public boolean visible(boolean preview) {
		return preview || this.status.on() && this.state() != null;
	}

	private @Nullable String state() {
		if (this.sneakOn) {
			return "umgeschaltet";
		}
		if (this.mode.index() == 1) {
			return "immer";
		}
		return this.sprintOn ? "umgeschaltet" : null;
	}

	@Override
	protected String label() {
		return this.sneakOn ? "Schleichen" : "Sprinten";
	}

	@Override
	protected String value(boolean preview) {
		String state = this.state();
		return state != null ? state : "umgeschaltet";
	}
}
