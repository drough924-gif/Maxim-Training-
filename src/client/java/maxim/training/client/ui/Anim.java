package maxim.training.client.ui;

/** Easing and smoothing helpers. */
public final class Anim {
	private Anim() {
	}

	/** Frame rate independent exponential approach towards {@code target}. */
	public static float approach(float current, float target, float speed, float dt) {
		float k = 1.0F - (float) Math.exp(-speed * dt);
		float v = current + (target - current) * k;
		return Math.abs(target - v) < 0.0005F ? target : v;
	}

	public static float easeOutCubic(float t) {
		t = clamp01(t);
		float f = 1.0F - t;
		return 1.0F - f * f * f;
	}

	public static float easeInOutCubic(float t) {
		t = clamp01(t);
		return t < 0.5F ? 4.0F * t * t * t : 1.0F - (float) Math.pow(-2.0F * t + 2.0F, 3.0) / 2.0F;
	}

	public static float easeOutBack(float t) {
		t = clamp01(t);
		float c1 = 1.70158F;
		float c3 = c1 + 1.0F;
		float f = t - 1.0F;
		return 1.0F + c3 * f * f * f + c1 * f * f;
	}

	public static float easeOutQuint(float t) {
		t = clamp01(t);
		float f = 1.0F - t;
		return 1.0F - f * f * f * f * f;
	}

	public static float clamp01(float t) {
		return t < 0.0F ? 0.0F : Math.min(t, 1.0F);
	}

	/** Progress of {@code now} inside [start, start + duration]. */
	public static float progress(long now, long start, long duration) {
		return duration <= 0 ? 1.0F : clamp01((now - start) / (float) duration);
	}

	public static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}
}
