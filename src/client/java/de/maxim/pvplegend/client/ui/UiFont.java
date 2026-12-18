package de.maxim.pvplegend.client.ui;

import de.maxim.pvplegend.PvpLegend;
import de.maxim.pvplegend.client.data.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;

/**
 * The type scale. With smooth fonts on (default) text uses Inter; otherwise the Minecraft font, scaled in whole
 * steps so it stays pixel-sharp.
 *
 * <p>{@link #capHeight} is the height of capital letters: text drawn at {@code y} fills {@code y .. y + capHeight}.
 */
public enum UiFont {
	BODY("body", 7, 1, false),
	STRONG("strong", 7, 1, true),
	BOLD("bold", 7, 1, true),
	TITLE("title", 10, 1, true),
	NUMBER("number", 15, 2, true),
	DISPLAY("display", 22, 3, true);

	private final FontDescription description;
	public final int capHeight;
	private final int vanillaScale;
	private final boolean vanillaBold;

	UiFont(String file, int capHeight, int vanillaScale, boolean vanillaBold) {
		this.description = new FontDescription.Resource(PvpLegend.id(file));
		this.capHeight = capHeight;
		this.vanillaScale = vanillaScale;
		this.vanillaBold = vanillaBold;
	}

	public static boolean smooth() {
		return Config.get().smoothFont;
	}

	/** Scale applied when drawing (1 with smooth fonts). */
	public int scale() {
		return smooth() ? 1 : this.vanillaScale;
	}

	/** Height the text really takes up, for layout. */
	public int height() {
		return smooth() ? this.capHeight : 7 * this.vanillaScale;
	}

	public MutableComponent of(String text) {
		MutableComponent component = Component.literal(text);
		if (smooth()) {
			return component.withStyle(style -> style.withFont(this.description));
		}
		return this.vanillaBold ? component.withStyle(style -> style.withBold(true)) : component;
	}

	public int width(String text) {
		return Minecraft.getInstance().font.width(this.of(text)) * this.scale();
	}
}
