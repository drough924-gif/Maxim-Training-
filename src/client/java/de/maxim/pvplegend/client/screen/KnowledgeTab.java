package de.maxim.pvplegend.client.screen;

import de.maxim.pvplegend.client.content.Guides;
import de.maxim.pvplegend.client.ui.UiContext;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Placeholder, replaced right after the first compile. */
public final class KnowledgeTab extends Tab {
	KnowledgeTab(HubScreen hub) {
		super(hub);
	}

	@Override
	public String title() {
		return "Wissen";
	}

	@Override
	public Item icon() {
		return Items.ENCHANTED_BOOK;
	}

	/** Opens a guide directly (filled in with the real page). */
	public void open(Guides.Guide guide) {
	}

	@Override
	public int render(UiContext ui, int x, int y, int w) {
		return Blocks.pageTitle(ui, x, y, w, "Wissen", null);
	}
}
