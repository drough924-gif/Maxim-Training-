package maxim.training.client.screen.tabs;

import maxim.training.client.screen.Tab;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;

public class AimTab extends Tab {
	public AimTab() {
		super("aim", "Aim-Lab", "crosshair");
	}

	@Override
	public String subtitle() {
		return "Zielen, Tracking und deine perfekte Sensitivity";
	}

	@Override
	public float render(Ui ui, Gfx g, Rect area) {
		g.text("Kommt gleich ...", Fonts.BODY, area.x(), area.y() + g.dpf(10), Theme.TEXT_2);
		return g.dpf(40);
	}

	private static String requested;

	/** Pre-selects a mode the next time the tab opens. */
	public static void requestMode(String mode) {
		requested = mode;
	}
}
