package maxim.training.client.screen.tabs;

import maxim.training.client.screen.Tab;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;

public class TechniquesTab extends Tab {
	public TechniquesTab() {
		super("techniques", "Techniken", "cap");
	}

	@Override
	public String subtitle() {
		return "Vom Anfänger bis zum Profi: jede Technik erklärt";
	}

	@Override
	public float render(Ui ui, Gfx g, Rect area) {
		g.text("Kommt gleich ...", Fonts.BODY, area.x(), area.y() + g.dpf(10), Theme.TEXT_2);
		return g.dpf(40);
	}

	private static String requested;

	/** Opens a technique the next time the tab is shown. */
	public static void requestTechnique(String id) {
		requested = id;
	}
}
