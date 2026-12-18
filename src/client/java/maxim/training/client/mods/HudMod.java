package maxim.training.client.mods;

import maxim.training.client.ui.Gfx;

/**
 * A client mod that draws something on the screen. Its place is stored as a share of the free space, so 0 sticks to
 * the left or top edge, 1 to the right or bottom edge, and the element stays on screen at every window size.
 */
public abstract class HudMod extends ClientMod {
	/** Size of the element in pixels, at the current scale. */
	public record Size(float w, float h) {
	}

	private final float defaultX;
	private final float defaultY;
	private float x;
	private float y;
	private float scale = 1.0F;

	protected HudMod(String id, String name, String icon, Category category, boolean defaultOn, float x, float y, String description) {
		super(id, name, icon, category, defaultOn, description);
		this.defaultX = x;
		this.defaultY = y;
		this.x = x;
		this.y = y;
	}

	protected HudMod(String id, String name, String icon, boolean defaultOn, float x, float y, String description) {
		this(id, name, icon, Category.HUD, defaultOn, x, y, description);
	}

	public float x() {
		return this.x;
	}

	public float y() {
		return this.y;
	}

	public float scale() {
		return this.scale;
	}

	public void place(float x, float y) {
		this.x = Math.clamp(x, 0.0F, 1.0F);
		this.y = Math.clamp(y, 0.0F, 1.0F);
		ClientMods.markDirty();
	}

	public void setScale(float scale) {
		this.scale = Math.clamp(scale, 0.5F, 2.5F);
		ClientMods.markDirty();
	}

	public void resetPosition() {
		this.x = this.defaultX;
		this.y = this.defaultY;
		this.scale = 1.0F;
		ClientMods.markDirty();
	}

	void load(float x, float y, float scale) {
		this.x = Math.clamp(x, 0.0F, 1.0F);
		this.y = Math.clamp(y, 0.0F, 1.0F);
		this.scale = Math.clamp(scale, 0.5F, 2.5F);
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
