package maxim.training.client.mods;

import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;

/**
 * A client mod that draws something on the screen. Like in Lunar Client, an element sticks to an anchor (a corner,
 * an edge or the middle of the screen) with a distance in HUD units, so it keeps its place and its size next to the
 * vanilla HUD at every window size and GUI scale.
 */
public abstract class HudMod extends ClientMod {
	/** Size of the element in pixels, at the current scale. */
	public record Size(float w, float h) {
	}

	/** Where an element sticks to; 0 is the left or top edge, 0.5 the middle, 1 the right or bottom edge. */
	public enum Anchor {
		TOP_LEFT(0.0F, 0.0F),
		TOP(0.5F, 0.0F),
		TOP_RIGHT(1.0F, 0.0F),
		LEFT(0.0F, 0.5F),
		CENTER(0.5F, 0.5F),
		RIGHT(1.0F, 0.5F),
		BOTTOM_LEFT(0.0F, 1.0F),
		BOTTOM(0.5F, 1.0F),
		BOTTOM_RIGHT(1.0F, 1.0F);

		public final float x;
		public final float y;

		Anchor(float x, float y) {
			this.x = x;
			this.y = y;
		}
	}

	private final Anchor defaultAnchor;
	private final float defaultOffsetX;
	private final float defaultOffsetY;
	private float anchorX;
	private float anchorY;
	/** Distance from the anchor in HUD units: inwards from an edge, or of the element's centre from the middle. */
	private float offsetX;
	private float offsetY;
	private float scale = 1.0F;

	protected HudMod(String id, String name, String icon, Category category, boolean defaultOn, Anchor anchor, float offsetX, float offsetY,
		String description) {
		super(id, name, icon, category, defaultOn, description);
		this.defaultAnchor = anchor;
		this.defaultOffsetX = offsetX;
		this.defaultOffsetY = offsetY;
		this.anchorX = anchor.x;
		this.anchorY = anchor.y;
		this.offsetX = offsetX;
		this.offsetY = offsetY;
	}

	protected HudMod(String id, String name, String icon, boolean defaultOn, Anchor anchor, float offsetX, float offsetY, String description) {
		this(id, name, icon, Category.HUD, defaultOn, anchor, offsetX, offsetY, description);
	}

	public float anchorX() {
		return this.anchorX;
	}

	public float anchorY() {
		return this.anchorY;
	}

	public float offsetX() {
		return this.offsetX;
	}

	public float offsetY() {
		return this.offsetY;
	}

	public float scale() {
		return this.scale;
	}

	public void setScale(float scale) {
		this.scale = Math.clamp(scale, 0.5F, 2.5F);
		ClientMods.markDirty();
	}

	public void resetPosition() {
		this.anchorX = this.defaultAnchor.x;
		this.anchorY = this.defaultAnchor.y;
		this.offsetX = this.defaultOffsetX;
		this.offsetY = this.defaultOffsetY;
		this.scale = 1.0F;
		ClientMods.markDirty();
	}

	void load(float anchorX, float anchorY, float offsetX, float offsetY, float scale) {
		this.anchorX = snapAnchor(anchorX);
		this.anchorY = snapAnchor(anchorY);
		this.offsetX = Math.clamp(offsetX, -4000.0F, 4000.0F);
		this.offsetY = Math.clamp(offsetY, -4000.0F, 4000.0F);
		this.scale = Math.clamp(scale, 0.5F, 2.5F);
	}

	private static float snapAnchor(float a) {
		return a < 0.25F ? 0.0F : a > 0.75F ? 1.0F : 0.5F;
	}

	/**
	 * Where the element of {@code size} goes on a {@code screenW} x {@code screenH} pixel screen; {@code unit} is the
	 * size of one HUD unit in pixels. Always kept on screen.
	 */
	public Rect place(float screenW, float screenH, Size size, float unit, float margin) {
		float x = axis(this.anchorX, this.offsetX, size.w(), screenW, unit, margin);
		float y = axis(this.anchorY, this.offsetY, size.h(), screenH, unit, margin);
		x = Math.clamp(x, 0.0F, Math.max(0.0F, screenW - size.w()));
		y = Math.clamp(y, 0.0F, Math.max(0.0F, screenH - size.h()));
		return new Rect(Math.round(x), Math.round(y), size.w(), size.h());
	}

	private static float axis(float anchor, float offset, float size, float screen, float unit, float margin) {
		if (anchor <= 0.0F) {
			return margin + offset * unit;
		}
		if (anchor >= 1.0F) {
			return screen - margin - size - offset * unit;
		}
		return (screen - size) / 2.0F + offset * unit;
	}

	/**
	 * Puts the element with its top left corner at the pixel position {@code x, y}. The anchor follows the third of
	 * the screen the element's centre is in, so it stays near its edge when the window changes size.
	 */
	public void moveTo(float x, float y, Size size, float screenW, float screenH, float unit, float margin) {
		this.anchorX = third(x + size.w() / 2.0F, screenW);
		this.anchorY = third(y + size.h() / 2.0F, screenH);
		this.offsetX = offset(this.anchorX, x, size.w(), screenW, unit, margin);
		this.offsetY = offset(this.anchorY, y, size.h(), screenH, unit, margin);
		ClientMods.markDirty();
	}

	private static float third(float centre, float screen) {
		return centre < screen / 3.0F ? 0.0F : centre > screen * 2.0F / 3.0F ? 1.0F : 0.5F;
	}

	private static float offset(float anchor, float pos, float size, float screen, float unit, float margin) {
		float px;
		if (anchor <= 0.0F) {
			px = pos - margin;
		} else if (anchor >= 1.0F) {
			px = screen - margin - size - pos;
		} else {
			px = pos - (screen - size) / 2.0F;
		}
		return px / unit;
	}

	/** Whether there is something to show right now; the HUD editor ({@code preview}) shows every element. */
	public boolean visible(boolean preview) {
		return true;
	}

	/** Measures the element at the scale already set on {@code g}. */
	public abstract Size measure(Gfx g, boolean preview);

	/** Draws the element with its top left corner at {@code x, y}. */
	public abstract void draw(Gfx g, float x, float y, Size size, boolean preview);
}
