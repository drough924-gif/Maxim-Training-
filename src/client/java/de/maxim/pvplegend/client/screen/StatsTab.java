package de.maxim.pvplegend.client.screen;

import de.maxim.pvplegend.client.ui.UiContext;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Placeholder, replaced right after the first compile. */
public final class StatsTab extends Tab {
	StatsTab(HubScreen hub) {
		super(hub);
	}

	@Override
	public String title() {
		return "Statistik";
	}

	@Override
	public Item icon() {
		return Items.EXPERIENCE_BOTTLE;
	}

	@Override
	public int render(UiContext ui, int x, int y, int w) {
		return Blocks.pageTitle(ui, x, y, w, "Statistik", null);
	}
}
