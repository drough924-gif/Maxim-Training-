package maxim.training.client.train;

import com.mojang.blaze3d.platform.InputConstants;
import maxim.training.MaximTraining;
import maxim.training.client.ui.Gfx;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/** Holds the running client side session (at most one). */
public final class Sessions {
	private static @Nullable Session active;

	private Sessions() {
	}

	public static @Nullable Session active() {
		return active;
	}

	public static boolean running() {
		return active != null;
	}

	public static void start(Session session) {
		stop(true);
		active = session;
		try {
			session.start();
		} catch (Exception e) {
			MaximTraining.LOGGER.error("Training {} konnte nicht starten", session.title(), e);
			active = null;
		}
	}

	public static void stop(boolean aborted) {
		Session session = active;
		active = null;
		if (session != null) {
			try {
				session.stop(aborted);
			} catch (Exception e) {
				MaximTraining.LOGGER.error("Fehler beim Beenden von {}", session.title(), e);
			}
		}
	}

	public static void tick() {
		Session session = active;
		if (session == null) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) {
			stop(true);
			return;
		}
		try {
			session.tick();
		} catch (Exception e) {
			MaximTraining.LOGGER.error("Fehler im Training {}", session.title(), e);
			stop(true);
			return;
		}
		if (session.isDone() && active == session) {
			active = null;
			session.stop(false);
		}
	}

	public static void onKeyClick(InputConstants.Key key, long nanos) {
		Session session = active;
		if (session != null && Minecraft.getInstance().gui.screen() == null) {
			session.onKeyClick(key, nanos);
		}
	}

	public static boolean blocksAttack() {
		Session session = active;
		return session != null && session.blocksAttack();
	}

	public static boolean hidesCrosshair() {
		Session session = active;
		return session != null && session.hidesCrosshair();
	}

	public static void renderHud(Gfx g, float partialTick) {
		Session session = active;
		if (session != null) {
			session.renderHud(g, partialTick);
		}
	}
}
