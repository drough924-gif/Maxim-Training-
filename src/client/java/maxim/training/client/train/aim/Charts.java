package maxim.training.client.train.aim;

import java.util.List;
import java.util.Locale;
import java.util.function.IntUnaryOperator;
import maxim.training.client.screen.TrainingResult;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;

/** Small charts for the result screen of the aim lab modes. */
final class Charts {
	private Charts() {
	}

	private static void frame(Gfx g, Rect area, String label, String right) {
		g.round(area, g.dpf(12), Theme.CARD);
		g.border(area, g.dpf(12), Theme.BORDER_SOFT);
		g.text(label, Fonts.TINY, area.x() + g.dpf(14), area.y() + g.dpf(18), Theme.TEXT_3);
		if (!right.isEmpty()) {
			g.textRight(right, Fonts.TINY, area.right() - g.dpf(14), area.y() + g.dpf(18), Theme.TEXT_4);
		}
	}

	/**
	 * One bar per value (time per target, clicks per second ...). {@code unit} is appended to the
	 * maximum in the corner, the bars never scale below {@code floor}.
	 */
	record Bars(String label, String unit, List<Integer> values, int floor, IntUnaryOperator color) implements TrainingResult.Extra {
		@Override
		public float height(Gfx g, float width) {
			return g.dpf(110);
		}

		@Override
		public void render(Ui ui, Gfx g, Rect area) {
			int max = this.floor;
			for (int v : this.values) {
				max = Math.max(max, v);
			}
			frame(g, area, this.label, String.format(Locale.ROOT, "max %d %s", max, this.unit));
			float x0 = area.x() + g.dpf(14);
			float w = area.w() - g.dpf(28);
			float bottom = area.bottom() - g.dpf(12);
			float h = area.h() - g.dpf(44);
			int n = Math.max(1, this.values.size());
			float step = w / n;
			float bw = Math.max(1.0F, Math.min(g.dpf(26), step - Math.max(1.0F, g.dpf(2))));
			for (int i = 0; i < this.values.size(); i++) {
				int v = this.values.get(i);
				float bh = Math.max(g.dpf(3), h * v / max);
				g.round(x0 + i * step + (step - bw) / 2.0F, bottom - bh, bw, bh, Math.min(bw / 2.0F, g.dpf(2)), this.color.applyAsInt(v));
			}
		}
	}

	/**
	 * Signed values around a center line, with a green band for "good enough" (the height error
	 * of the crosshair: above the line means it was too high).
	 */
	record Signed(String label, List<Float> values, float band, String above, String below) implements TrainingResult.Extra {
		@Override
		public float height(Gfx g, float width) {
			return g.dpf(130);
		}

		@Override
		public void render(Ui ui, Gfx g, Rect area) {
			float max = Math.max(6.0F, this.band * 2.0F);
			for (float v : this.values) {
				max = Math.max(max, Math.abs(v));
			}
			frame(g, area, this.label, String.format(Locale.GERMANY, "\u00b1%.0f\u00b0", max));
			// the "too high / too low" labels get their own column so no bar covers them
			float labels = area.x() + g.dpf(14);
			float gutter = Math.max(g.width(this.above, Fonts.TINY), g.width(this.below, Fonts.TINY)) + g.dpf(12);
			float x0 = labels + gutter;
			float w = area.right() - g.dpf(14) - x0;
			float top = area.y() + g.dpf(34);
			float h = area.bottom() - g.dpf(12) - top;
			float mid = top + h / 2.0F;
			float half = h / 2.0F;
			float bandH = half * this.band / max;
			g.rect(x0, mid - bandH, w, bandH * 2.0F, Theme.withAlpha(Theme.SUCCESS, 0x1C));
			g.rect(x0, mid, w, Math.max(1.0F, g.dpf(1)), 0x30FFFFFF);
			g.text(this.above, Fonts.TINY, labels, top + g.dpf(5), Theme.TEXT_4);
			g.text(this.below, Fonts.TINY, labels, area.bottom() - g.dpf(17), Theme.TEXT_4);
			int n = Math.max(1, this.values.size());
			float step = w / n;
			float bw = Math.max(1.0F, Math.min(g.dpf(22), step - Math.max(1.0F, g.dpf(2))));
			for (int i = 0; i < this.values.size(); i++) {
				float v = this.values.get(i);
				float bh = Math.max(g.dpf(2), half * Math.abs(v) / max);
				int color = Math.abs(v) <= this.band ? Theme.SUCCESS : Math.abs(v) <= this.band * 3.0F ? Theme.WARN : Theme.DANGER;
				float x = x0 + i * step + (step - bw) / 2.0F;
				// negative = crosshair above the target, drawn upwards
				g.round(x, v < 0 ? mid - bh : mid, bw, bh, Math.min(bw / 2.0F, g.dpf(2)), color);
			}
		}
	}
}
