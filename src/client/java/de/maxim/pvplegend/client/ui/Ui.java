package de.maxim.pvplegend.client.ui;

import de.maxim.pvplegend.PvpLegend;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Drawing primitives: rounded panels, soft shadows, glows, icons and text in the PvP Legend type scale. */
public final class Ui {
	public static final Identifier ROUND = PvpLegend.id("textures/gui/round.png");
	public static final Identifier ROUND_OUTLINE = PvpLegend.id("textures/gui/round_outline.png");
	public static final Identifier SHADOW = PvpLegend.id("textures/gui/shadow.png");
	public static final Identifier GLOW = PvpLegend.id("textures/gui/glow.png");
	public static final Identifier CIRCLE = PvpLegend.id("textures/gui/circle.png");
	public static final Identifier RING = PvpLegend.id("textures/gui/ring.png");

	private Ui() {
	}

	public static Identifier icon(String name) {
		return PvpLegend.id("textures/gui/icon_" + name + ".png");
	}

	// ------------------------------------------------------------------------------------------------------------
	// Shapes
	// ------------------------------------------------------------------------------------------------------------

	/** Filled rounded rectangle; {@code radius} in GUI pixels. */
	public static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius, int color) {
		nineSlice(g, ROUND, x, y, w, h, radius, 16, 64, color);
	}

	/** Thin rounded outline (hairline at normal GUI scales). */
	public static void outline(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius, int color) {
		nineSlice(g, ROUND_OUTLINE, x, y, w, h, radius, 16, 64, color);
	}

	/** Soft drop shadow around a box. */
	public static void shadow(GuiGraphicsExtractor g, int x, int y, int w, int h, int spread, float strength) {
		int color = Theme.alpha(0xFF000000, strength);
		nineSlice(g, SHADOW, x - spread, y - spread + spread / 3, w + spread * 2, h + spread * 2, spread * 2, 24, 64, color);
	}

	/** Radial glow centered on (cx, cy). */
	public static void glow(GuiGraphicsExtractor g, int cx, int cy, int radius, int color) {
		g.blit(GuiPipeline.TEXTURED, GLOW, cx - radius, cy - radius, 0.0F, 0.0F, radius * 2, radius * 2, 128, 128, 128, 128, color);
	}

	public static void circle(GuiGraphicsExtractor g, int cx, int cy, int radius, int color) {
		g.blit(GuiPipeline.TEXTURED, CIRCLE, cx - radius, cy - radius, 0.0F, 0.0F, radius * 2, radius * 2, 64, 64, 64, 64, color);
	}

	public static void ring(GuiGraphicsExtractor g, int cx, int cy, int radius, int color) {
		g.blit(GuiPipeline.TEXTURED, RING, cx - radius, cy - radius, 0.0F, 0.0F, radius * 2, radius * 2, 64, 64, 64, 64, color);
	}

	/** A 32×32 white glyph icon drawn at {@code size} in {@code color}. */
	public static void icon(GuiGraphicsExtractor g, String name, int x, int y, int size, int color) {
		g.blit(GuiPipeline.TEXTURED, icon(name), x, y, 0.0F, 0.0F, size, size, 32, 32, 32, 32, color);
	}

	private static final Map<Item, ItemStack> STACKS = new IdentityHashMap<>();
	private static boolean itemsReady;
	private static long nextItemCheck;

	/**
	 * Whether item stacks can exist yet. Since 26.1 item components are bound when the first world or server is
	 * joined, so on the title screen (Mod Menu) no {@link ItemStack} can be created.
	 */
	public static boolean itemsReady() {
		if (!itemsReady) {
			long now = Util.getMillis();
			if (now >= nextItemCheck) {
				nextItemCheck = now + 500L;
				try {
					Items.STONE.builtInRegistryHolder().components();
					itemsReady = true;
				} catch (NullPointerException e) {
					itemsReady = false;
				}
			}
		}
		return itemsReady;
	}

	/** A cached stack for showing {@code item}, or an empty stack while items are not ready. */
	public static ItemStack stack(Item item) {
		return itemsReady() ? STACKS.computeIfAbsent(item, ItemStack::new) : ItemStack.EMPTY;
	}

	/** An item icon at any size (16 = normal); a small dot stands in while items are not ready. */
	public static void item(GuiGraphicsExtractor g, Item item, int x, int y, float size) {
		ItemStack stack = stack(item);
		if (stack.isEmpty()) {
			int half = Math.round(size / 2.0F);
			circle(g, x + half, y + half, Math.max(2, Math.round(size / 6.0F)), Theme.alpha(Theme.MUTED, 0.6F));
			return;
		}
		item(g, stack, x, y, size);
	}

	/** An item icon at any size (16 = normal). */
	public static void item(GuiGraphicsExtractor g, ItemStack stack, int x, int y, float size) {
		if (size == 16.0F) {
			g.item(stack, x, y);
			return;
		}
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(size / 16.0F, size / 16.0F);
		g.item(stack, 0, 0);
		g.pose().popMatrix();
	}

	/** Horizontal progress bar with rounded ends. */
	public static void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, float progress, int track, int fill) {
		round(g, x, y, w, h, h / 2, track);
		int filled = Math.round(w * Anim.clamp01(progress));
		if (filled > 0) {
			round(g, x, y, Math.max(h, filled), h, h / 2, fill);
		}
	}

	private static void nineSlice(GuiGraphicsExtractor g, Identifier texture, int x, int y, int w, int h, int radius, int corner, int size,
			int color) {
		if (w <= 0 || h <= 0 || ((color >>> 24) & 0xFF) == 0) {
			return;
		}
		int r = Math.max(1, Math.min(radius, Math.min(w, h) / 2));
		int mid = size - corner * 2;
		int innerW = w - r * 2;
		int innerH = h - r * 2;
		int far = size - corner;
		// corners
		part(g, texture, x, y, r, r, 0, 0, corner, corner, size, color);
		part(g, texture, x + w - r, y, r, r, far, 0, corner, corner, size, color);
		part(g, texture, x, y + h - r, r, r, 0, far, corner, corner, size, color);
		part(g, texture, x + w - r, y + h - r, r, r, far, far, corner, corner, size, color);
		// edges
		if (innerW > 0) {
			part(g, texture, x + r, y, innerW, r, corner, 0, mid, corner, size, color);
			part(g, texture, x + r, y + h - r, innerW, r, corner, far, mid, corner, size, color);
		}
		if (innerH > 0) {
			part(g, texture, x, y + r, r, innerH, 0, corner, corner, mid, size, color);
			part(g, texture, x + w - r, y + r, r, innerH, far, corner, corner, mid, size, color);
		}
		if (innerW > 0 && innerH > 0) {
			part(g, texture, x + r, y + r, innerW, innerH, corner, corner, mid, mid, size, color);
		}
	}

	private static void part(GuiGraphicsExtractor g, Identifier texture, int x, int y, int w, int h, int u, int v, int srcW, int srcH, int size,
			int color) {
		g.blit(GuiPipeline.TEXTURED, texture, x, y, u, v, w, h, srcW, srcH, size, size, color);
	}

	// ------------------------------------------------------------------------------------------------------------
	// Text
	// ------------------------------------------------------------------------------------------------------------

	public static Font font() {
		return Minecraft.getInstance().font;
	}

	/** Draws text; returns its width. */
	public static int text(GuiGraphicsExtractor g, UiFont style, String text, int x, int y, int color) {
		int scale = style.scale();
		if (scale == 1) {
			g.text(font(), style.of(text), x, y, color, false);
		} else {
			g.pose().pushMatrix();
			g.pose().translate(x, y);
			g.pose().scale(scale, scale);
			g.text(font(), style.of(text), 0, 0, color, false);
			g.pose().popMatrix();
		}
		return style.width(text);
	}

	public static void textCentered(GuiGraphicsExtractor g, UiFont style, String text, int cx, int y, int color) {
		text(g, style, text, cx - style.width(text) / 2, y, color);
	}

	public static void textRight(GuiGraphicsExtractor g, UiFont style, String text, int right, int y, int color) {
		text(g, style, text, right - style.width(text), y, color);
	}

	/** Text with a soft shadow, for HUD elements drawn over the world. */
	public static void textShadow(GuiGraphicsExtractor g, UiFont style, String text, int x, int y, int color) {
		int scale = style.scale();
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
		g.text(font(), style.of(text), 0, 0, color, true);
		g.pose().popMatrix();
	}

	/**
	 * Text with an enchantment-glint band sweeping across it once: violet at the edges, white in the middle.
	 *
	 * @param progress 0..1 position of the band; outside that range only the plain text is drawn
	 */
	public static void shimmerText(GuiGraphicsExtractor g, UiFont style, String text, int x, int y, int base, float progress) {
		text(g, style, text, x, y, base);
		if (progress <= 0.0F || progress >= 1.0F) {
			return;
		}
		int width = style.width(text);
		int h = style.height();
		int band = Math.max(14, h + 6);
		int center = x - band + Math.round((width + band * 2) * Anim.easeInOutCubic(progress));
		int slices = 10;
		int sliceW = Math.max(1, band * 2 / slices);
		for (int i = 0; i < slices; i++) {
			int sx = center - band + i * sliceW;
			if (sx + sliceW < x || sx > x + width) {
				continue;
			}
			float k = 1.0F - Math.abs((i + 0.5F) / slices * 2.0F - 1.0F);
			int color = k < 0.5F ? Theme.mix(base, Theme.VIOLET, k * 2.0F) : Theme.mix(Theme.VIOLET, 0xFFFFFFFF, (k - 0.5F) * 2.0F);
			g.enableScissor(sx, y - h, sx + sliceW, y + h * 2);
			text(g, style, text, x, y, color);
			g.disableScissor();
		}
	}

	/** Shortens text with "…" so it fits {@code maxWidth}. */
	public static String ellipsize(UiFont style, String text, int maxWidth) {
		if (style.width(text) <= maxWidth) {
			return text;
		}
		String cut = text;
		while (!cut.isEmpty() && style.width(cut + "…") > maxWidth) {
			cut = cut.substring(0, cut.length() - 1);
		}
		return cut.stripTrailing() + "…";
	}

	/** Splits text into lines of at most {@code width}. */
	public static List<FormattedCharSequence> wrap(UiFont style, String text, int width) {
		List<FormattedCharSequence> lines = new ArrayList<>();
		int scale = style.scale();
		for (String paragraph : text.split("\n", -1)) {
			if (paragraph.isEmpty()) {
				lines.add(FormattedCharSequence.EMPTY);
			} else {
				lines.addAll(font().split(style.of(paragraph), Math.max(10, width / scale)));
			}
		}
		return lines;
	}

	/** Draws wrapped text and returns the height used. */
	public static int paragraph(GuiGraphicsExtractor g, UiFont style, String text, int x, int y, int width, int lineHeight, int color) {
		List<FormattedCharSequence> lines = wrap(style, text, width);
		int scale = style.scale();
		for (int i = 0; i < lines.size(); i++) {
			if (scale == 1) {
				g.text(font(), lines.get(i), x, y + i * lineHeight, color, false);
			} else {
				g.pose().pushMatrix();
				g.pose().translate(x, y + i * lineHeight);
				g.pose().scale(scale, scale);
				g.text(font(), lines.get(i), 0, 0, color, false);
				g.pose().popMatrix();
			}
		}
		return lines.size() * lineHeight;
	}

	public static int paragraphHeight(UiFont style, String text, int width, int lineHeight) {
		return wrap(style, text, width).size() * lineHeight;
	}
}
