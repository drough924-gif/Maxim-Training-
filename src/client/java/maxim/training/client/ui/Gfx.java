package maxim.training.client.ui;

import maxim.training.MaximTraining;
import maxim.training.client.ui.TextRenderer.Weight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Drawing in physical screen pixels.
 * <p>
 * {@link #begin} pushes a 1/guiScale pose, so every coordinate below is a real pixel on screen.
 * All masks (corners, circles, shadows, icons) are pre-rendered with anti-aliasing at every size
 * they are used, and drawn 1:1. That is what makes the interface look sharp at any GUI scale.
 */
public final class Gfx {
	private static final Identifier CORNERS = MaximTraining.id("textures/gui/ui/corners.png");
	private static final int CORNERS_W = 1176;
	/** Rows: 0-3 filled corners, 4-7 and 8-11 outlines (1 and 2 px), 12-15 inverted corners (masks). */
	private static final int CORNERS_H = 768;
	private static final int MAX_R = 48;
	private static final Identifier CIRCLES = MaximTraining.id("textures/gui/ui/circles.png");
	private static final int CIRCLES_W = 2080;
	private static final int CIRCLES_H = 256;
	private static final int MAX_D = 64;
	private static final Identifier RAMP = MaximTraining.id("textures/gui/ui/ramp_h.png");
	private static final Identifier GLOW = MaximTraining.id("textures/gui/ui/glow.png");
	private static final Identifier[] SHADOWS = {
		MaximTraining.id("textures/gui/ui/shadow_s.png"),
		MaximTraining.id("textures/gui/ui/shadow_m.png"),
		MaximTraining.id("textures/gui/ui/shadow_l.png")
	};
	private static final int[] SHADOW_B = {8, 16, 32};
	private static boolean itemsReady;
	private static long itemsChecked;

	public final GuiGraphicsExtractor g;
	/** Framebuffer size in pixels. */
	public final int width;
	public final int height;
	public final int guiScale;
	/** Interface scale: design units to pixels. */
	public float u = 1.0F;
	private final TextRenderer text = TextRenderer.get();

	private Gfx(GuiGraphicsExtractor g, int width, int height, int guiScale) {
		this.g = g;
		this.width = width;
		this.height = height;
		this.guiScale = guiScale;
	}

	/** Starts pixel space drawing; pair with {@link #end()}. */
	public static Gfx begin(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		int scale = Math.max(1, mc.getWindow().getGuiScale());
		Gfx gfx = new Gfx(g, mc.getWindow().getWidth(), mc.getWindow().getHeight(), scale);
		g.pose().pushMatrix();
		g.pose().scale(1.0F / scale, 1.0F / scale);
		return gfx;
	}

	public void end() {
		this.g.pose().popMatrix();
	}

	/** Design units to whole pixels. */
	public int dp(float v) {
		return Math.round(v * this.u);
	}

	/** Design units to pixels, not rounded. */
	public float dpf(float v) {
		return v * this.u;
	}

	private static int r(float v) {
		return Math.round(v);
	}

	// ------------------------------------------------------------------ rectangles

	public void rect(float x, float y, float w, float h, int color) {
		if ((color >>> 24) == 0 || w <= 0.0F || h <= 0.0F) {
			return;
		}
		int x0 = r(x);
		int y0 = r(y);
		int x1 = r(x + w);
		int y1 = r(y + h);
		if (x1 > x0 && y1 > y0) {
			this.g.fill(x0, y0, x1, y1, color);
		}
	}

	public void rect(Rect rect, int color) {
		this.rect(rect.x(), rect.y(), rect.w(), rect.h(), color);
	}

	/** Vertical gradient. */
	public void gradientV(float x, float y, float w, float h, int top, int bottom) {
		int x0 = r(x);
		int y0 = r(y);
		int x1 = r(x + w);
		int y1 = r(y + h);
		if (x1 > x0 && y1 > y0) {
			this.g.fillGradient(x0, y0, x1, y1, top, bottom);
		}
	}

	/** Horizontal gradient (smoothstep ramp); exact for opaque colours. */
	public void gradientH(float x, float y, float w, float h, int left, int right) {
		this.rect(x, y, w, h, left);
		this.ramp(x, y, w, h, right, false);
	}

	/** Draws {@code color} fading in from left to right (or right to left when flipped). */
	public void ramp(float x, float y, float w, float h, int color, boolean flip) {
		int x0 = r(x);
		int y0 = r(y);
		int iw = r(x + w) - x0;
		int ih = r(y + h) - y0;
		if (iw <= 0 || ih <= 0 || (color >>> 24) == 0) {
			return;
		}
		if (flip) {
			this.g.blit(GuiPipeline.TEXTURED, RAMP, x0, y0, 256.0F, 1.0F, iw, ih, -256, 2, 256, 4, color);
		} else {
			this.g.blit(GuiPipeline.TEXTURED, RAMP, x0, y0, 0.0F, 1.0F, iw, ih, 256, 2, 256, 4, color);
		}
	}

	// ------------------------------------------------------------------ rounded shapes

	public void round(float x, float y, float w, float h, float radius, int color) {
		this.round(x, y, w, h, radius, radius, radius, radius, color);
	}

	public void round(Rect rect, float radius, int color) {
		this.round(rect.x(), rect.y(), rect.w(), rect.h(), radius, radius, radius, radius, color);
	}

	/** Rounded rectangle with a radius per corner (top left, top right, bottom left, bottom right). */
	public void round(float x, float y, float w, float h, float tl, float tr, float bl, float br, int color) {
		if ((color >>> 24) == 0) {
			return;
		}
		int x0 = r(x);
		int y0 = r(y);
		int x1 = r(x + w);
		int y1 = r(y + h);
		int iw = x1 - x0;
		int ih = y1 - y0;
		if (iw <= 0 || ih <= 0) {
			return;
		}
		int max = Math.min(Math.min(iw, ih), MAX_R);
		int rtl = Math.clamp(r(tl), 0, max);
		int rtr = Math.clamp(r(tr), 0, max);
		int rbl = Math.clamp(r(bl), 0, max);
		int rbr = Math.clamp(r(br), 0, max);
		// neighbouring corners must not overlap
		if (rtl + rtr > iw) {
			rtl = Math.min(rtl, iw / 2);
			rtr = Math.min(rtr, iw - rtl);
		}
		if (rbl + rbr > iw) {
			rbl = Math.min(rbl, iw / 2);
			rbr = Math.min(rbr, iw - rbl);
		}
		if (rtl + rbl > ih) {
			rtl = Math.min(rtl, ih / 2);
			rbl = Math.min(rbl, ih - rtl);
		}
		if (rtr + rbr > ih) {
			rtr = Math.min(rtr, ih / 2);
			rbr = Math.min(rbr, ih - rtr);
		}
		this.corner(x0, y0, rtl, 0, color);
		this.corner(x1 - rtr, y0, rtr, 1, color);
		this.corner(x0, y1 - rbl, rbl, 2, color);
		this.corner(x1 - rbr, y1 - rbr, rbr, 3, color);
		int top = Math.max(rtl, rtr);
		int bottom = Math.max(rbl, rbr);
		// top band
		this.fill(x0 + rtl, y0, x1 - rtr, y0 + top, color);
		if (rtl < top) {
			this.fill(x0, y0 + rtl, x0 + rtl, y0 + top, color);
		}
		if (rtr < top) {
			this.fill(x1 - rtr, y0 + rtr, x1, y0 + top, color);
		}
		// middle
		this.fill(x0, y0 + top, x1, y1 - bottom, color);
		// bottom band
		this.fill(x0 + rbl, y1 - bottom, x1 - rbr, y1, color);
		if (rbl < bottom) {
			this.fill(x0, y1 - bottom, x0 + rbl, y1 - rbl, color);
		}
		if (rbr < bottom) {
			this.fill(x1 - rbr, y1 - bottom, x1, y1 - rbr, color);
		}
	}

	/** Rounded outline, {@code thickness} 1 or 2 pixels. */
	public void border(float x, float y, float w, float h, float radius, int thickness, int color) {
		if ((color >>> 24) == 0) {
			return;
		}
		int x0 = r(x);
		int y0 = r(y);
		int x1 = r(x + w);
		int y1 = r(y + h);
		int iw = x1 - x0;
		int ih = y1 - y0;
		if (iw <= 0 || ih <= 0) {
			return;
		}
		int t = Math.clamp(thickness, 1, 2);
		int rad = Math.clamp(r(radius), 0, Math.min(Math.min(iw, ih) / 2, MAX_R));
		if (rad < t) {
			rad = 0;
		}
		int row = t == 1 ? 4 : 8;
		if (rad > 0) {
			this.corner(x0, y0, rad, row, color);
			this.corner(x1 - rad, y0, rad, row + 1, color);
			this.corner(x0, y1 - rad, rad, row + 2, color);
			this.corner(x1 - rad, y1 - rad, rad, row + 3, color);
		}
		this.fill(x0 + rad, y0, x1 - rad, y0 + t, color);
		this.fill(x0 + rad, y1 - t, x1 - rad, y1, color);
		this.fill(x0, y0 + Math.max(rad, t), x0 + t, y1 - Math.max(rad, t), color);
		this.fill(x1 - t, y0 + Math.max(rad, t), x1, y1 - Math.max(rad, t), color);
	}

	public void border(Rect rect, float radius, int color) {
		this.border(rect.x(), rect.y(), rect.w(), rect.h(), radius, 1, color);
	}

	/**
	 * Paints the four corners outside a rounded rectangle in {@code color}: drawn over a picture
	 * on a background of that colour it rounds the picture's corners.
	 */
	public void cornerMask(float x, float y, float w, float h, float radius, int color) {
		if ((color >>> 24) == 0) {
			return;
		}
		int x0 = r(x);
		int y0 = r(y);
		int x1 = r(x + w);
		int y1 = r(y + h);
		int rad = Math.clamp(r(radius), 0, Math.min(Math.min(x1 - x0, y1 - y0) / 2, MAX_R));
		this.corner(x0, y0, rad, 12, color);
		this.corner(x1 - rad, y0, rad, 13, color);
		this.corner(x0, y1 - rad, rad, 14, color);
		this.corner(x1 - rad, y1 - rad, rad, 15, color);
	}

	/** Draws a whole texture of {@code texW} x {@code texH} pixels scaled into the rectangle. */
	public void image(Identifier texture, float x, float y, float w, float h, int texW, int texH, int color) {
		int x0 = r(x);
		int y0 = r(y);
		int iw = r(x + w) - x0;
		int ih = r(y + h) - y0;
		if (iw > 0 && ih > 0 && (color >>> 24) != 0) {
			this.g.blit(GuiPipeline.TEXTURED, texture, x0, y0, 0.0F, 0.0F, iw, ih, texW, texH, texW, texH, color);
		}
	}

	private void corner(int x, int y, int radius, int row, int color) {
		if (radius <= 0) {
			return;
		}
		int u = radius * (radius - 1) / 2;
		this.g.blit(GuiPipeline.TEXTURED, CORNERS, x, y, u, row * MAX_R, radius, radius, CORNERS_W, CORNERS_H, color);
	}

	private void fill(int x0, int y0, int x1, int y1, int color) {
		if (x1 > x0 && y1 > y0) {
			this.g.fill(x0, y0, x1, y1, color);
		}
	}

	// ------------------------------------------------------------------ circles

	/** Filled circle with diameter {@code d} centred at (cx, cy). */
	public void circle(float cx, float cy, float d, int color) {
		int id = Math.max(1, r(d));
		int x = r(cx - id / 2.0F);
		int y = r(cy - id / 2.0F);
		if (id > MAX_D) {
			this.round(x, y, id, id, id / 2.0F, color);
			return;
		}
		this.g.blit(GuiPipeline.TEXTURED, CIRCLES, x, y, id * (id - 1) / 2.0F, 0.0F, id, id, CIRCLES_W, CIRCLES_H, color);
	}

	/** Circle outline, {@code thickness} 1 to 3 pixels. */
	public void ring(float cx, float cy, float d, int thickness, int color) {
		int id = Math.max(1, r(d));
		int x = r(cx - id / 2.0F);
		int y = r(cy - id / 2.0F);
		if (id > MAX_D) {
			this.border(x, y, id, id, id / 2.0F, Math.min(thickness, 2), color);
			return;
		}
		int row = Math.clamp(thickness, 1, 3);
		this.g.blit(GuiPipeline.TEXTURED, CIRCLES, x, y, id * (id - 1) / 2.0F, row * MAX_D, id, id, CIRCLES_W, CIRCLES_H, color);
	}

	/** Progress arc made of dots is overkill; a ring with a filled sector is drawn as segments. */
	public void arc(float cx, float cy, float radius, float thickness, float progress, int track, int color) {
		int segments = Math.max(24, Math.round(radius * 1.6F));
		float dot = Math.max(1.5F, thickness);
		for (int i = 0; i < segments; i++) {
			float t = (i + 0.5F) / segments;
			float angle = (float) (t * Math.PI * 2.0 - Math.PI / 2.0);
			float px = cx + (float) Math.cos(angle) * radius;
			float py = cy + (float) Math.sin(angle) * radius;
			this.circle(px, py, dot, t <= progress ? color : track);
		}
	}

	// ------------------------------------------------------------------ effects

	/**
	 * Soft drop shadow behind a box. {@code size} 0 small, 1 medium, 2 large.
	 */
	public void shadow(float x, float y, float w, float h, int size, int color) {
		if ((color >>> 24) == 0) {
			return;
		}
		int s = Math.clamp(size, 0, 2);
		int b = SHADOW_B[s];
		Identifier tex = SHADOWS[s];
		int tex4 = b * 4;
		int x0 = r(x) - b;
		int y0 = r(y) - b;
		int x1 = r(x + w) + b;
		int y1 = r(y + h) + b;
		int cw = Math.min(b * 2, (x1 - x0) / 2);
		int ch = Math.min(b * 2, (y1 - y0) / 2);
		// corners
		this.g.blit(GuiPipeline.TEXTURED, tex, x0, y0, 0.0F, 0.0F, cw, ch, tex4, tex4, color);
		this.g.blit(GuiPipeline.TEXTURED, tex, x1 - cw, y0, tex4 - cw, 0.0F, cw, ch, tex4, tex4, color);
		this.g.blit(GuiPipeline.TEXTURED, tex, x0, y1 - ch, 0.0F, tex4 - ch, cw, ch, tex4, tex4, color);
		this.g.blit(GuiPipeline.TEXTURED, tex, x1 - cw, y1 - ch, tex4 - cw, tex4 - ch, cw, ch, tex4, tex4, color);
		int mw = x1 - x0 - cw * 2;
		int mh = y1 - y0 - ch * 2;
		if (mw > 0) {
			this.g.blit(GuiPipeline.TEXTURED, tex, x0 + cw, y0, b * 2, 0.0F, mw, ch, 1, ch, tex4, tex4, color);
			this.g.blit(GuiPipeline.TEXTURED, tex, x0 + cw, y1 - ch, b * 2, tex4 - ch, mw, ch, 1, ch, tex4, tex4, color);
		}
		if (mh > 0) {
			this.g.blit(GuiPipeline.TEXTURED, tex, x0, y0 + ch, 0.0F, b * 2, cw, mh, cw, 1, tex4, tex4, color);
			this.g.blit(GuiPipeline.TEXTURED, tex, x1 - cw, y0 + ch, tex4 - cw, b * 2, cw, mh, cw, 1, tex4, tex4, color);
		}
		if (mw > 0 && mh > 0) {
			this.g.blit(GuiPipeline.TEXTURED, tex, x0 + cw, y0 + ch, b * 2, b * 2, mw, mh, 1, 1, tex4, tex4, color);
		}
	}

	public void shadow(Rect rect, int size, int color) {
		this.shadow(rect.x(), rect.y(), rect.w(), rect.h(), size, color);
	}

	/** Radial glow centred at (cx, cy). */
	public void glow(float cx, float cy, float radiusX, float radiusY, int color) {
		int x0 = r(cx - radiusX);
		int y0 = r(cy - radiusY);
		int w = r(radiusX * 2.0F);
		int h = r(radiusY * 2.0F);
		if (w > 0 && h > 0 && (color >>> 24) != 0) {
			this.g.blit(GuiPipeline.TEXTURED, GLOW, x0, y0, 0.0F, 0.0F, w, h, 128, 128, 128, 128, color);
		}
	}

	// ------------------------------------------------------------------ icons

	/** Draws an icon centred in a {@code size} pixel square at (x, y). */
	public void icon(String key, float x, float y, int size, int color) {
		if ((color >>> 24) == 0) {
			return;
		}
		int idx = Icons.sizeIndex(Icons.SIZES, size);
		int s = Icons.SIZES[idx];
		int ix = r(x + (size - s) / 2.0F);
		int iy = r(y + (size - s) / 2.0F);
		this.g.blit(GuiPipeline.TEXTURED, Icons.texture(key), ix, iy, Icons.OFFSETS[idx], 0.0F, s, s, Icons.STRIP_WIDTH, Icons.STRIP_HEIGHT, color);
	}

	/** Icon centred on (cx, cy). */
	public void iconC(String key, float cx, float cy, int size, int color) {
		this.icon(key, cx - size / 2.0F, cy - size / 2.0F, size, color);
	}

	/** The Maxim Training logo, centred in a {@code size} square. */
	public void logo(float x, float y, int size, int color) {
		int idx = Icons.sizeIndex(Icons.LOGO_SIZES, size);
		int s = Icons.LOGO_SIZES[idx];
		int ix = r(x + (size - s) / 2.0F);
		int iy = r(y + (size - s) / 2.0F);
		this.g.blit(GuiPipeline.TEXTURED, Icons.LOGO, ix, iy, Icons.LOGO_OFFSETS[idx], 0.0F, s, s, Icons.LOGO_WIDTH, Icons.LOGO_HEIGHT, color);
	}

	/**
	 * Whether item stacks can be made. Item components are only bound once a world's data was loaded, so on the title
	 * screen (hub opened from Mod Menu) {@code new ItemStack} would crash. Once bound they stay bound.
	 */
	public static boolean itemsReady() {
		if (!itemsReady) {
			long now = System.nanoTime();
			if (itemsChecked == 0L || now - itemsChecked >= 500_000_000L) {
				itemsChecked = now;
				try {
					Items.STONE.components();
					itemsReady = true;
				} catch (NullPointerException e) {
					// not bound yet
				}
			}
		}
		return itemsReady;
	}

	/** Draws an item, or its stand-in icon (tinted with {@code color}) while items cannot be drawn yet. */
	public void item(Item item, float x, float y, float size, int color) {
		if (itemsReady()) {
			this.item(new ItemStack(item), x, y, size);
		} else {
			this.iconC(ItemGlyphs.of(item), x + size / 2.0F, y + size / 2.0F, Math.round(size * 0.8F), color);
		}
	}

	/** Draws an item at a pixel position; items are 16 GUI px, so the size follows the GUI scale. */
	public void item(ItemStack stack, float x, float y, float size) {
		if (stack.isEmpty()) {
			return;
		}
		float scale = size / 16.0F;
		this.g.pose().pushMatrix();
		this.g.pose().translate(r(x), r(y));
		this.g.pose().scale(scale, scale);
		this.g.item(stack, 0, 0);
		this.g.pose().popMatrix();
	}

	// ------------------------------------------------------------------ text

	public int px(Fonts.Style style) {
		return Math.max(6, Math.round(style.size() * this.u));
	}

	public TextRenderer.Metrics metrics(Fonts.Style style) {
		return this.text.metrics(style.weight(), this.px(style));
	}

	public float width(String s, Fonts.Style style) {
		int px = this.px(style);
		float w = this.text.width(s, style.weight(), px);
		if (style.tracking() != 0.0F && s.length() > 1) {
			w += style.tracking() * px * (s.length() - 1);
		}
		return w;
	}

	/** Text with its baseline at {@code baseline}. Returns the end x. */
	public float textBaseline(String s, Fonts.Style style, float x, float baseline, int color) {
		int px = this.px(style);
		Weight w = style.weight();
		if (style.tracking() == 0.0F) {
			return this.text.draw(this.g, s, x, baseline, w, px, color);
		}
		float pen = x;
		float extra = style.tracking() * px;
		for (int i = 0; i < s.length(); i++) {
			pen = this.text.draw(this.g, s.substring(i, i + 1), pen, baseline, w, px, color) + extra;
		}
		return pen - extra;
	}

	/** Left aligned text, vertically centred on {@code cy} by its cap height. */
	public float text(String s, Fonts.Style style, float x, float cy, int color) {
		float cap = this.metrics(style).capHeight();
		return this.textBaseline(s, style, x, cy + cap / 2.0F, color);
	}

	/** Text centred on (cx, cy). */
	public void textCenter(String s, Fonts.Style style, float cx, float cy, int color) {
		this.text(s, style, cx - this.width(s, style) / 2.0F, cy, color);
	}

	/** Right aligned text ending at {@code right}, centred on {@code cy}. */
	public void textRight(String s, Fonts.Style style, float right, float cy, int color) {
		this.text(s, style, right - this.width(s, style), cy, color);
	}

	/** Text whose cap height starts at {@code top}. */
	public float textTop(String s, Fonts.Style style, float x, float top, int color) {
		return this.textBaseline(s, style, x, top + this.metrics(style).capHeight(), color);
	}

	/** Cuts the string with an ellipsis so it fits in {@code maxWidth}. */
	public String ellipsize(String s, Fonts.Style style, float maxWidth) {
		if (this.width(s, style) <= maxWidth) {
			return s;
		}
		String dots = "\u2026";
		int lo = 0;
		int hi = s.length();
		while (lo < hi) {
			int mid = (lo + hi + 1) / 2;
			if (this.width(s.substring(0, mid).stripTrailing() + dots, style) <= maxWidth) {
				lo = mid;
			} else {
				hi = mid - 1;
			}
		}
		return s.substring(0, lo).stripTrailing() + dots;
	}

	/** Word wrapped paragraph; returns the height used. */
	public float paragraph(String s, Fonts.Style style, float x, float top, float maxWidth, float lineHeight, int color) {
		java.util.List<String> lines = this.wrap(s, style, maxWidth);
		float cap = this.metrics(style).capHeight();
		float y = top;
		for (String line : lines) {
			this.textBaseline(line, style, x, y + (lineHeight + cap) / 2.0F, color);
			y += lineHeight;
		}
		return lines.size() * lineHeight;
	}

	public float paragraphHeight(String s, Fonts.Style style, float maxWidth, float lineHeight) {
		return this.wrap(s, style, maxWidth).size() * lineHeight;
	}

	public java.util.List<String> wrap(String s, Fonts.Style style, float maxWidth) {
		java.util.List<String> lines = new java.util.ArrayList<>();
		for (String para : s.split("\n", -1)) {
			String[] words = para.split(" ");
			StringBuilder line = new StringBuilder();
			for (String word : words) {
				String candidate = line.isEmpty() ? word : line + " " + word;
				if (this.width(candidate, style) <= maxWidth || line.isEmpty()) {
					line.setLength(0);
					line.append(candidate);
				} else {
					lines.add(line.toString());
					line.setLength(0);
					line.append(word);
				}
			}
			lines.add(line.toString());
		}
		return lines;
	}

	// ------------------------------------------------------------------ clipping

	/** Clips to a pixel rectangle (aligned outward to GUI pixels by Minecraft). */
	public void clip(float x, float y, float w, float h) {
		int s = this.guiScale;
		int x0 = (int) Math.floor(x / s) * s;
		int y0 = (int) Math.floor(y / s) * s;
		int x1 = (int) Math.ceil((x + w) / s) * s;
		int y1 = (int) Math.ceil((y + h) / s) * s;
		this.g.enableScissor(x0, y0, x1, y1);
	}

	public void unclip() {
		this.g.disableScissor();
	}
}
