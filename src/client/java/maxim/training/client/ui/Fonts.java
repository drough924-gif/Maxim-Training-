package maxim.training.client.ui;

import maxim.training.client.ui.TextRenderer.Weight;

/** Text styles of the interface (sizes in design units). */
public final class Fonts {
	public static final Style DISPLAY = new Style(Weight.EXTRABOLD, 38.0F, -0.01F);
	public static final Style H1 = new Style(Weight.EXTRABOLD, 26.0F, -0.005F);
	public static final Style H2 = new Style(Weight.BOLD, 19.0F, 0.0F);
	public static final Style H3 = new Style(Weight.BOLD, 15.5F, 0.0F);
	public static final Style BODY = new Style(Weight.SEMIBOLD, 13.0F, 0.0F);
	public static final Style BODY_B = new Style(Weight.BOLD, 13.0F, 0.0F);
	public static final Style SMALL = new Style(Weight.SEMIBOLD, 11.5F, 0.0F);
	public static final Style SMALL_B = new Style(Weight.BOLD, 11.5F, 0.0F);
	public static final Style CAPTION = new Style(Weight.BOLD, 10.0F, 0.08F);
	public static final Style TINY = new Style(Weight.BOLD, 9.0F, 0.04F);
	public static final Style STAT = new Style(Weight.EXTRABOLD, 22.0F, 0.0F);
	public static final Style STAT_BIG = new Style(Weight.EXTRABOLD, 30.0F, 0.0F);

	private Fonts() {
	}

	/**
	 * @param size     size in design units
	 * @param tracking extra letter spacing as a fraction of the size
	 */
	public record Style(Weight weight, float size, float tracking) {
		public Style withSize(float newSize) {
			return new Style(this.weight, newSize, this.tracking);
		}

		public Style withWeight(Weight newWeight) {
			return new Style(newWeight, this.size, this.tracking);
		}
	}
}
