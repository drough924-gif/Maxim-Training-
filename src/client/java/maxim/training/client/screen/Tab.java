package maxim.training.client.screen;

import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Ui;
import org.jspecify.annotations.Nullable;

/** One page of the hub. */
public abstract class Tab {
	public final String id;
	public final String label;
	public final String icon;
	protected HubScreen hub;

	protected Tab(String id, String label, String icon) {
		this.id = id;
		this.label = label;
		this.icon = icon;
	}

	void attach(HubScreen hub) {
		this.hub = hub;
	}

	public String title() {
		return this.label;
	}

	public String subtitle() {
		return "";
	}

	/** Called when the tab becomes visible. */
	public void onShow() {
	}

	/**
	 * Draws the content. {@code area} starts at the scrolled top; returns the content height.
	 */
	public abstract float render(Ui ui, Gfx g, Rect area);

	/** A back action for sub pages (shows an arrow in the header), or null. */
	public @Nullable Runnable back() {
		return null;
	}

	/** Key of the scroll state; sub pages return their own to keep positions separate. */
	public String scrollKey() {
		return this.id;
	}
}
