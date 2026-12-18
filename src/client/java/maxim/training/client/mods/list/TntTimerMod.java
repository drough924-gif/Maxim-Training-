package maxim.training.client.mods.list;

import java.util.Locale;
import maxim.training.client.mods.ClientMod;
import maxim.training.client.mods.Setting;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Shows how long lit TNT and TNT minecarts still need before they blow up, as a name tag right above them. The tag is
 * filled in by {@code TntRendererMixin} while the game prepares the TNT for drawing.
 */
public final class TntTimerMod extends ClientMod {
	/** Tags further away than this are left out, like vanilla name tags. */
	private static final double MAX_DISTANCE_SQ = 48.0 * 48.0;
	private static TntTimerMod instance;

	private final Setting.Choice format;
	private final Setting.Bool colors;
	private final Setting.Bool minecarts;

	public TntTimerMod() {
		super("tnt_timer", "TNT-Countdown", "bomb", Category.PVP, true,
			"Zeigt über gezündetem TNT, wie viele Sekunden bis zur Explosion bleiben. Mit TNT-Loren für Cart-PvP.");
		this.format = this.choice("format", "Anzeige", "Sekunden mit einer oder zwei Nachkommastellen oder Ticks", 0, "2,5 s", "2,50", "Ticks");
		this.colors = this.bool("colors", "Ampelfarben", "Grün, dann gelb, kurz vor dem Knall rot", true);
		this.minecarts = this.bool("carts", "TNT-Loren", "Auch über angezündeten TNT-Loren", true);
		instance = this;
	}

	/**
	 * The tag for a TNT with {@code fuseTicks} left, or null when nothing should be shown.
	 *
	 * @param minecart whether it is a TNT minecart
	 * @param distanceSq squared distance to the camera
	 */
	public static @Nullable Component label(float fuseTicks, boolean minecart, double distanceSq) {
		TntTimerMod mod = instance;
		if (mod == null || !mod.enabled() || fuseTicks < 0.0F || distanceSq > MAX_DISTANCE_SQ || minecart && !mod.minecarts.on()) {
			return null;
		}
		float seconds = fuseTicks / 20.0F;
		String text = switch (mod.format.index()) {
			case 1 -> String.format(Locale.GERMANY, "%.2f", seconds);
			case 2 -> Math.round(fuseTicks) + " Ticks";
			default -> String.format(Locale.GERMANY, "%.1f s", seconds);
		};
		return Component.literal(text).withColor(mod.colors.on() ? color(seconds) : 0xFFFFFF);
	}

	/** Green with time to spare, yellow when it gets close, red right before it blows. */
	private static int color(float seconds) {
		if (seconds > 2.5F) {
			return 0x4ADE80;
		}
		if (seconds > 1.0F) {
			return 0xFACC15;
		}
		return 0xF87171;
	}
}
