package maxim.training.client.screen.tabs;

import maxim.training.client.screen.Tab;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;

public class HotbarTab extends Tab {
	public HotbarTab() {
		super("hotbar", "Hotbar", "keyboard");
	}

	@Override
	public String subtitle() {
		return "Slots blitzschnell und blind treffen";
	}

	@Override
	public float render(Ui ui, Gfx g, Rect area) {
		g.text("Kommt gleich ...", Fonts.BODY, area.x(), area.y() + g.dpf(10), Theme.TEXT_2);
		return g.dpf(40);
	}
}
