package de.maxim.pvplegend.client.screen;

import de.maxim.pvplegend.client.data.Config;
import de.maxim.pvplegend.client.ui.UiContext;
import de.maxim.pvplegend.common.Difficulty;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;

/** One page of the hub. Pages draw themselves top to bottom and report how tall they got, the hub scrolls them. */
public abstract class Tab {
	protected final Minecraft minecraft = Minecraft.getInstance();
	protected final HubScreen hub;

	protected Tab(HubScreen hub) {
		this.hub = hub;
	}

	/** Name in the sidebar. */
	public abstract String title();

	/** Item icon in the sidebar. */
	public abstract Item icon();

	/**
	 * Draws the page.
	 *
	 * @param x left edge of the content
	 * @param y top of the content (already moved by the scroll offset)
	 * @param w content width
	 * @return the content height
	 */
	public abstract int render(UiContext ui, int x, int y, int w);

	/** Called when the page becomes visible. */
	public void onShow() {
	}

	/** Leaves a sub-page; false when the page is already at its top level. */
	public boolean back() {
		return false;
	}

	/** Identifies the scroll position: sub-pages return their own key so each one starts at the top. */
	public String scrollKey() {
		return this.getClass().getSimpleName();
	}

	// ------------------------------------------------------------------------------------------------------------
	// Remembered choices
	// ------------------------------------------------------------------------------------------------------------

	protected static int choice(String key, int fallback) {
		return Config.get().choice(key, fallback);
	}

	protected static void choose(String key, int value) {
		Config.get().choose(key, value);
	}

	protected static Difficulty difficulty(String key) {
		return Difficulty.byIndex(choice(key, Difficulty.MEDIUM.ordinal()));
	}

	protected static void chooseDifficulty(String key, Difficulty difficulty) {
		choose(key, difficulty.ordinal());
	}

	/** Closes the hub and runs {@code action} (used by every "start" button). */
	protected void startAndClose(Runnable action) {
		this.hub.closeAndRun(action);
	}
}
