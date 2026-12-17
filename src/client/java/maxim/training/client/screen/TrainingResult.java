package maxim.training.client.screen;

import java.util.List;
import maxim.training.client.config.Stats;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Ui;
import org.jspecify.annotations.Nullable;

/**
 * Everything the result screen shows after a training.
 *
 * @param again restarts the same training, or null
 * @param extra optional extra section (e.g. the sensitivity recommendation)
 */
public record TrainingResult(String title, String subtitle, int difficulty, boolean success, int score, List<Stat> stats,
							 Stats.Outcome outcome, @Nullable Runnable again, @Nullable Extra extra) {

	public record Stat(String label, String value) {
	}

	/** Custom section below the stats. */
	public interface Extra {
		float height(Gfx g, float width);

		void render(Ui ui, Gfx g, Rect area);
	}
}
