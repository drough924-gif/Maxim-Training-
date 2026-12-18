package maxim.training.client.mods;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.Locale;
import maxim.training.client.ui.Theme;

/** One option of a client mod, shown in its settings and saved with it. */
public abstract sealed class Setting<T> permits Setting.Bool, Setting.Slider, Setting.Choice, Setting.Color, Setting.Text {
	public final String id;
	public final String label;
	public final String description;
	protected final T fallback;
	protected T value;

	protected Setting(String id, String label, String description, T fallback) {
		this.id = id;
		this.label = label;
		this.description = description;
		this.fallback = fallback;
		this.value = fallback;
	}

	public T get() {
		return this.value;
	}

	public void set(T value) {
		if (!this.value.equals(value)) {
			this.value = value;
			ClientMods.markDirty();
		}
	}

	public void reset() {
		this.value = this.fallback;
	}

	abstract JsonElement save();

	abstract void load(JsonElement json);

	/** On or off. */
	public static final class Bool extends Setting<Boolean> {
		public Bool(String id, String label, String description, boolean fallback) {
			super(id, label, description, fallback);
		}

		public boolean on() {
			return this.value;
		}

		@Override
		JsonElement save() {
			return new JsonPrimitive(this.value);
		}

		@Override
		void load(JsonElement json) {
			this.value = json.getAsBoolean();
		}
	}

	/** A number between {@code min} and {@code max}, shown with {@code unit}. */
	public static final class Slider extends Setting<Float> {
		public final float min;
		public final float max;
		public final float step;
		public final String unit;

		public Slider(String id, String label, String description, float fallback, float min, float max, float step, String unit) {
			super(id, label, description, fallback);
			this.min = min;
			this.max = max;
			this.step = step;
			this.unit = unit;
		}

		public float value() {
			return this.value;
		}

		/** The value as shown: whole numbers without decimals, a decimal comma otherwise. */
		public String text() {
			float v = this.value;
			String number = this.step >= 1.0F ? String.valueOf(Math.round(v)) : String.format(Locale.GERMANY, "%.1f", v);
			return number + this.unit;
		}

		@Override
		JsonElement save() {
			return new JsonPrimitive(this.value);
		}

		@Override
		void load(JsonElement json) {
			this.value = Math.clamp(json.getAsFloat(), this.min, this.max);
		}
	}

	/** One of a few named options. */
	public static final class Choice extends Setting<Integer> {
		public final String[] options;

		public Choice(String id, String label, String description, int fallback, String... options) {
			super(id, label, description, fallback);
			this.options = options;
		}

		public int index() {
			return this.value;
		}

		@Override
		JsonElement save() {
			return new JsonPrimitive(this.value);
		}

		@Override
		void load(JsonElement json) {
			this.value = Math.clamp(json.getAsInt(), 0, this.options.length - 1);
		}
	}

	/** A short line of text, for example a nickname or a chat message. */
	public static final class Text extends Setting<String> {
		public final int maxLength;
		public final String placeholder;

		public Text(String id, String label, String description, String fallback, int maxLength, String placeholder) {
			super(id, label, description, fallback);
			this.maxLength = maxLength;
			this.placeholder = placeholder;
		}

		public String text() {
			return this.value;
		}

		@Override
		JsonElement save() {
			return new JsonPrimitive(this.value);
		}

		@Override
		void load(JsonElement json) {
			String text = json.getAsString();
			this.value = text.length() > this.maxLength ? text.substring(0, this.maxLength) : text;
		}
	}

	/** A colour from the palette; index {@link #RAINBOW} cycles through all colours. */
	public static final class Color extends Setting<Integer> {
		public static final int[] PALETTE = {0xFFF1F5F9, Theme.VIOLET, Theme.SKY, Theme.CYAN, Theme.SUCCESS, Theme.GOLD, Theme.WARN, Theme.DANGER,
			Theme.PINK, 0xFF94A3B8};
		public static final String[] NAMES = {"Weiß", "Violett", "Blau", "Cyan", "Grün", "Gold", "Orange", "Rot", "Pink", "Grau", "Regenbogen"};
		public static final int RAINBOW = PALETTE.length;

		public Color(String id, String label, String description, int fallback) {
			super(id, label, description, fallback);
		}

		/** The colour to draw now (the rainbow moves with time and {@code offset}). */
		public int color(float offset) {
			if (this.value >= RAINBOW) {
				return rainbow(offset);
			}
			return PALETTE[Math.clamp(this.value, 0, PALETTE.length - 1)];
		}

		public int color() {
			return this.color(0.0F);
		}

		public static int rainbow(float offset) {
			float hue = (System.currentTimeMillis() % 4000L) / 4000.0F + offset;
			return hsv(hue - (float) Math.floor(hue), 0.55F, 1.0F);
		}

		/** Hue, saturation and value (all 0..1) to an opaque colour; no AWT, which clashes with the game window on macOS. */
		static int hsv(float h, float s, float v) {
			float c = v * s;
			float x = c * (1.0F - Math.abs((h * 6.0F) % 2.0F - 1.0F));
			float m = v - c;
			float r;
			float g;
			float b;
			switch ((int) (h * 6.0F) % 6) {
				case 0 -> { r = c; g = x; b = 0; }
				case 1 -> { r = x; g = c; b = 0; }
				case 2 -> { r = 0; g = c; b = x; }
				case 3 -> { r = 0; g = x; b = c; }
				case 4 -> { r = x; g = 0; b = c; }
				default -> { r = c; g = 0; b = x; }
			}
			return 0xFF000000 | Math.round((r + m) * 255) << 16 | Math.round((g + m) * 255) << 8 | Math.round((b + m) * 255);
		}

		@Override
		JsonElement save() {
			return new JsonPrimitive(this.value);
		}

		@Override
		void load(JsonElement json) {
			this.value = Math.clamp(json.getAsInt(), 0, RAINBOW);
		}
	}
}
