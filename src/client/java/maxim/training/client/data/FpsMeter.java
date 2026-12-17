package maxim.training.client.data;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * FPS history of the last minute (Minecraft counts frames once per second) and a before/after check for profiles.
 * Ticked every client tick, so the history also covers the time before the page was opened.
 */
public final class FpsMeter {
	private static final int SIZE = 60;
	private static final long SETTLE_MS = 3000L;
	private static final int MEASURE_S = 5;
	private static final int[] SAMPLES = new int[SIZE];
	private static int count;
	private static int head;
	private static long lastSample;

	private static long compareAt;
	private static float before = -1.0F;
	private static float after = -1.0F;
	private static String compareLabel = "";

	/** A finished or running before/after measurement. */
	public record Comparison(String label, float before, float after, float progress) {
		public boolean done() {
			return this.after >= 0.0F;
		}

		public int gainPercent() {
			return this.before <= 0.0F ? 0 : Math.round((this.after - this.before) / this.before * 100.0F);
		}
	}

	private FpsMeter() {
	}

	public static void tick() {
		long now = Util.getMillis();
		if (now - lastSample < 1000L) {
			return;
		}
		lastSample = now;
		SAMPLES[head] = Minecraft.getInstance().getFps();
		head = (head + 1) % SIZE;
		count = Math.min(SIZE, count + 1);
		if (compareAt > 0L && after < 0.0F && now - compareAt >= SETTLE_MS + MEASURE_S * 1000L) {
			after = average(MEASURE_S);
		}
	}

	/** Samples from old to new. */
	public static List<Integer> values() {
		List<Integer> values = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			values.add(SAMPLES[Math.floorMod(head - count + i, SIZE)]);
		}
		return values;
	}

	public static int current() {
		return Minecraft.getInstance().getFps();
	}

	/** Average over the last seconds, or -1 without samples. */
	public static float average(int seconds) {
		int n = Math.min(seconds, count);
		if (n == 0) {
			return -1.0F;
		}
		long sum = 0L;
		for (int i = 1; i <= n; i++) {
			sum += SAMPLES[Math.floorMod(head - i, SIZE)];
		}
		return sum / (float) n;
	}

	/** Lowest sample of the last seconds, or -1 without samples. */
	public static int min(int seconds) {
		int n = Math.min(seconds, count);
		int min = Integer.MAX_VALUE;
		for (int i = 1; i <= n; i++) {
			min = Math.min(min, SAMPLES[Math.floorMod(head - i, SIZE)]);
		}
		return n == 0 ? -1 : min;
	}

	/** Remembers the FPS before a change and measures again once the game had a moment to settle. */
	public static void startCompare(String label) {
		before = average(MEASURE_S);
		after = -1.0F;
		compareAt = Util.getMillis();
		compareLabel = label;
	}

	public static @Nullable Comparison comparison() {
		if (compareAt == 0L || before <= 0.0F) {
			return null;
		}
		float total = SETTLE_MS + MEASURE_S * 1000L;
		float progress = Math.min(1.0F, (Util.getMillis() - compareAt) / total);
		return new Comparison(compareLabel, before, after, after >= 0.0F ? 1.0F : progress);
	}
}
