package maxim.training.client.mods;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;

/** Clicks per second of both mouse buttons, counted from the real presses (not from game ticks). */
public final class Cps {
	private static final ArrayDeque<Long> LEFT = new ArrayDeque<>();
	private static final ArrayDeque<Long> RIGHT = new ArrayDeque<>();

	private Cps() {
	}

	/** A press of a bound key or button, straight from the input callback. */
	public static void onKeyClick(InputConstants.Key key) {
		Minecraft mc = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		if (mc.options.keyAttack.matches(key)) {
			synchronized (LEFT) {
				LEFT.addLast(now);
			}
		} else if (mc.options.keyUse.matches(key)) {
			synchronized (RIGHT) {
				RIGHT.addLast(now);
			}
		}
	}

	public static int left() {
		return count(LEFT);
	}

	public static int right() {
		return count(RIGHT);
	}

	private static int count(ArrayDeque<Long> clicks) {
		long since = System.currentTimeMillis() - 1000L;
		synchronized (clicks) {
			while (!clicks.isEmpty() && clicks.peekFirst() < since) {
				clicks.pollFirst();
			}
			return clicks.size();
		}
	}
}
