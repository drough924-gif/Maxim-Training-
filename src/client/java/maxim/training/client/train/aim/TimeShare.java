package maxim.training.client.train.aim;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import maxim.training.client.screen.TrainingResult;
import maxim.training.client.ui.Theme;

/** Time with the crosshair on target, in total and in equal parts of the session for the chart. */
final class TimeShare {
	private final long partMs;
	private final List<long[]> parts = new ArrayList<>();
	private long on;
	private long total;
	private long run;
	private long bestRun;

	TimeShare(long partMs) {
		this.partMs = Math.max(1000L, partMs);
	}

	/** Adds one frame of {@code dtNanos} at {@code liveMs} into the session. */
	void add(long liveMs, long dtNanos, boolean onTarget) {
		this.total += dtNanos;
		if (onTarget) {
			this.on += dtNanos;
			this.run += dtNanos;
			this.bestRun = Math.max(this.bestRun, this.run);
		} else {
			this.run = 0;
		}
		int index = (int) Math.min(10_000L, liveMs / this.partMs);
		while (this.parts.size() <= index) {
			this.parts.add(new long[2]);
		}
		long[] part = this.parts.get(index);
		part[1] += dtNanos;
		if (onTarget) {
			part[0] += dtNanos;
		}
	}

	boolean isEmpty() {
		return this.total == 0;
	}

	long totalNanos() {
		return this.total;
	}

	int percent() {
		return this.total == 0 ? 0 : Math.round(100.0F * this.on / this.total);
	}

	static String seconds(long nanos) {
		return String.format(Locale.GERMANY, "%.1f s", nanos / 1e9);
	}

	String onTime() {
		return seconds(this.on);
	}

	String currentRun() {
		return seconds(this.run);
	}

	String bestRun() {
		return seconds(this.bestRun);
	}

	static int color(int percent) {
		return percent >= 70 ? Theme.SUCCESS : percent >= 50 ? 0xFF86EFAC : percent >= 30 ? Theme.WARN : 0xFFFB923C;
	}

	TrainingResult.Extra chart(String label) {
		List<Integer> values = new ArrayList<>();
		for (long[] part : this.parts) {
			if (part[1] > 0) {
				values.add(Math.round(100.0F * part[0] / part[1]));
			}
		}
		return new Charts.Bars(label, "%", values, 100, TimeShare::color);
	}
}
