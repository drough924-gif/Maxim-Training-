package maxim.training.client.mods;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/**
 * A client mod like in Lunar Client: it can be switched on and off and has its own settings. Everything here runs
 * on the player's PC only; other players see nothing of it.
 */
public abstract class ClientMod {
	public enum Category {
		HUD("HUD", "layers", Theme.VIOLET),
		PVP("PvP", "swords", Theme.DANGER),
		GRAPHICS("Grafik", "sun", Theme.CYAN),
		COMFORT("Komfort", "sliders", Theme.SKY);

		public final String label;
		public final String icon;
		public final int color;

		Category(String label, String icon, int color) {
			this.label = label;
			this.icon = icon;
			this.color = color;
		}
	}

	public final String id;
	public final String name;
	public final String icon;
	public final Category category;
	public final String description;
	final boolean defaultOn;
	private boolean enabled;
	private final List<Setting<?>> settings = new ArrayList<>();

	protected ClientMod(String id, String name, String icon, Category category, boolean defaultOn, String description) {
		this.id = id;
		this.name = name;
		this.icon = icon;
		this.category = category;
		this.defaultOn = defaultOn;
		this.enabled = defaultOn;
		this.description = description;
	}

	public boolean enabled() {
		return this.enabled;
	}

	public void setEnabled(boolean on) {
		if (on == this.enabled) {
			return;
		}
		this.enabled = on;
		if (on) {
			this.onEnable();
		} else {
			this.onDisable();
		}
		ClientMods.markDirty();
	}

	/** Restores the state from the save file without calling the hooks. */
	void loadEnabled(boolean on) {
		this.enabled = on;
	}

	public List<Setting<?>> settings() {
		return Collections.unmodifiableList(this.settings);
	}

	/** One key of a mod as its page shows it: a label, the key and what it does. */
	public record KeySlot(String label, KeyMapping key, String hint) {
	}

	/** The key this mod listens to, shown as a key cap on its card and page; null for mods without a key. */
	public @Nullable KeyMapping key() {
		return null;
	}

	/** What the key does, for the mod page, for example "Halten zum Zoomen". */
	public @Nullable String hint() {
		return null;
	}

	/** Every key of the mod, one row each on its page; mods with several keys override this. */
	public List<KeySlot> keySlots() {
		KeyMapping key = this.key();
		if (key == null) {
			return List.of();
		}
		String hint = this.hint();
		return List.of(new KeySlot("Taste", key, hint != null ? hint : ""));
	}

	/** Whether the mod page shows a live preview of this mod; HUD mods always have one. */
	public boolean hasPreview() {
		return false;
	}

	/** Draws the preview inside {@code stage}, in pixel space; only called when {@link #hasPreview()} is true. */
	public void drawPreview(Gfx g, Rect stage) {
	}

	protected void onEnable() {
	}

	protected void onDisable() {
	}

	/** Every client tick, only while the mod is on. */
	public void tick(Minecraft mc) {
	}

	/** Back to the defaults (settings only; positions are reset in {@link HudMod}). */
	public void resetSettings() {
		for (Setting<?> setting : this.settings) {
			setting.reset();
		}
		ClientMods.markDirty();
	}

	protected Setting.Bool bool(String id, String label, String description, boolean fallback) {
		return this.add(new Setting.Bool(id, label, description, fallback));
	}

	protected Setting.Slider slider(String id, String label, String description, float fallback, float min, float max, float step, String unit) {
		return this.add(new Setting.Slider(id, label, description, fallback, min, max, step, unit));
	}

	protected Setting.Choice choice(String id, String label, String description, int fallback, String... options) {
		return this.add(new Setting.Choice(id, label, description, fallback, options));
	}

	protected Setting.Color color(String id, String label, String description, int fallback) {
		return this.add(new Setting.Color(id, label, description, fallback));
	}

	protected Setting.Text text(String id, String label, String description, String fallback, int maxLength, String placeholder) {
		return this.add(new Setting.Text(id, label, description, fallback, maxLength, placeholder));
	}

	private <S extends Setting<?>> S add(S setting) {
		this.settings.add(setting);
		return setting;
	}
}
