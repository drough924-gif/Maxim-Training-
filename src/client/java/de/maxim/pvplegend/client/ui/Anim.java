package de.maxim.pvplegend.client.ui;

/** Easing curves and frame-rate independent smoothing. */
public final class Anim {
	private Anim() {
	}

	public static float clamp01(float t) {
		return Math.clamp(t, 0.0F, 1.0F);
	}

	public static float easeOutCubic(float t) {
		float u = 1.0F - clamp01(t);
		return 1.0F - u * u * u;
	}

	public static float easeInOutCubic(float t) {
		t = clamp01(t);
		return t < 0.5F ? 4.0F * t * t * t : 1.0F - (float) Math.pow(-2.0 * t + 2.0, 3.0) / 2.0F;
	}

	public static float easeOutQuint(float t) {
		float u = 1.0F - clamp01(t);
		return 1.0F - u * u * u * u * u;
	}

	/**
	 * Moves {@code current} towards {@code target} with exponential smoothing. {@code speed} is the rate per second:
	 * 20 covers 95 % of the distance in 0.15 s, 10 in 0.3 s.
	 */
	public static float approach(float current, float target, float speed, float dtSeconds) {
		float k = 1.0F - (float) Math.exp(-speed * dtSeconds);
		return current + (target - current) * k;
	}

	/** 0..1 progress of an animation that started at {@code startMillis} and lasts {@code durationMillis}. */
	public static float progress(long startMillis, long nowMillis, long durationMillis) {
		return clamp01((nowMillis - startMillis) / (float) durationMillis);
	}
}
