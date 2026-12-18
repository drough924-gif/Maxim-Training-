package de.maxim.pvplegend.client;

import de.maxim.pvplegend.client.data.Stats;
import de.maxim.pvplegend.client.screen.ResultScreen;
import de.maxim.pvplegend.client.trainer.Trainers;
import de.maxim.pvplegend.net.Notice;
import de.maxim.pvplegend.net.SessionHud;
import de.maxim.pvplegend.net.SessionResult;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** What the client knows about the running training: live panel, toasts, flashes and the result to show next. */
public final class ClientState {
	private static final int MAX_TOASTS = 3;
	private static final long RESULT_MAX_WAIT = 4500L;

	private static SessionHud hud = SessionHud.INACTIVE;
	private static long hudChanged;
	private static final Deque<Shown> TOASTS = new ArrayDeque<>();
	private static @Nullable Shown flash;
	private static @Nullable SessionResult pending;
	private static Set<String> pendingRecords = Set.of();
	private static long pendingSince;
	private static @Nullable Runnable repeat;
	private static @Nullable String undoLabel;
	private static @Nullable Runnable undo;

	/** A notice and when it appeared. */
	public record Shown(Notice notice, long start) {
	}

	private ClientState() {
	}

	// ------------------------------------------------------------------------------------------------------------
	// Incoming
	// ------------------------------------------------------------------------------------------------------------

	static void onHud(SessionHud update) {
		if (update.active() != hud.active() || !update.kind().equals(hud.kind())) {
			hudChanged = Util.getMillis();
		}
		hud = update;
	}

	static void onNotice(Notice notice) {
		show(notice);
	}

	/** Stores the result right away (records count even if the screen is skipped) and shows it soon. */
	public static void onResult(SessionResult result) {
		pendingRecords = Stats.get().record(result);
		pending = result;
		pendingSince = Util.getMillis();
	}

	public static void show(Notice notice) {
		long now = Util.getMillis();
		if (notice.style() == Notice.Style.FLASH) {
			flash = new Shown(notice, now);
			return;
		}
		TOASTS.removeIf(shown -> shown.notice.title().equals(notice.title()) && shown.notice.text().equals(notice.text()));
		TOASTS.addLast(new Shown(notice, now));
		while (TOASTS.size() > MAX_TOASTS) {
			TOASTS.removeFirst();
		}
	}

	public static void toast(String title, String text, int color) {
		show(Notice.toast(title, text, color));
	}

	public static void flash(String title, String text, int color) {
		show(Notice.flash(title, text, color));
	}

	// ------------------------------------------------------------------------------------------------------------
	// State
	// ------------------------------------------------------------------------------------------------------------

	public static SessionHud hud() {
		return hud;
	}

	/** Whether a server-side training runs right now. */
	public static boolean serverTraining() {
		return hud.active();
	}

	public static long hudChanged() {
		return hudChanged;
	}

	public static Deque<Shown> toasts() {
		return TOASTS;
	}

	public static @Nullable Shown flash() {
		return flash;
	}

	/** What "Nochmal" on the result screen does. */
	public static void setRepeat(@Nullable Runnable action) {
		repeat = action;
	}

	public static @Nullable Runnable repeat() {
		return repeat;
	}

	/** An extra "undo" button for the next result screen (e.g. the sensitivity finder's "Alte Sensitivity"). */
	public static void setUndo(String label, Runnable action) {
		undoLabel = label;
		undo = action;
	}

	public static @Nullable String undoLabel() {
		return undoLabel;
	}

	/** Returns the undo action once and forgets it. */
	public static @Nullable Runnable takeUndo() {
		Runnable action = undo;
		undo = null;
		undoLabel = null;
		return action;
	}

	static void tick(Minecraft minecraft) {
		long now = Util.getMillis();
		TOASTS.removeIf(shown -> now - shown.start > 5200L);
		if (flash != null && now - flash.start > 1600L) {
			flash = null;
		}
		if (pending != null && minecraft.player != null) {
			boolean sessionOver = !hud.active() && !Trainers.running();
			if ((sessionOver || now - pendingSince > RESULT_MAX_WAIT) && minecraft.gui.screen() == null) {
				SessionResult result = pending;
				pending = null;
				minecraft.gui.setScreen(new ResultScreen(result, pendingRecords));
			}
		}
	}

	static void reset() {
		hud = SessionHud.INACTIVE;
		TOASTS.clear();
		flash = null;
		pending = null;
		repeat = null;
		undo = null;
		undoLabel = null;
	}
}
