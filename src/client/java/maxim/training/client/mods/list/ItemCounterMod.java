package maxim.training.client.mods.list;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import maxim.training.client.mods.ClientMod;
import maxim.training.client.mods.HudMod;
import maxim.training.client.mods.HudStyle;
import maxim.training.client.mods.Setting;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

/** Counts the PvP items in the inventory: totems, pearls, apples, potions and more, so you know what is left. */
public final class ItemCounterMod extends HudMod {
	private record Group(Setting.Bool shown, Item icon, int sample, Predicate<ItemStack> matches) {
	}

	private record Entry(Item icon, int count) {
	}

	private final List<Group> groups = new ArrayList<>();
	private final Setting.Bool hideEmpty;
	private final Setting.Choice layout;
	private final Setting.Bool background;

	public ItemCounterMod() {
		super("item_counter", "Item-Zähler", "layers", ClientMod.Category.PVP, true, Anchor.BOTTOM_RIGHT, 70, 0,
			"Zählt Totems, Perlen, Äpfel, Heiltränke und mehr in deinem Inventar. So weißt du immer, was noch übrig ist.");
		this.group("totems", "Totems", Items.TOTEM_OF_UNDYING, 3, true, s -> s.is(Items.TOTEM_OF_UNDYING));
		this.group("pearls", "Enderperlen", Items.ENDER_PEARL, 16, true, s -> s.is(Items.ENDER_PEARL));
		this.group("gapples", "Goldäpfel", Items.GOLDEN_APPLE, 12, true, s -> s.is(Items.GOLDEN_APPLE));
		this.group("gods", "Verzauberte Goldäpfel", Items.ENCHANTED_GOLDEN_APPLE, 1, true, s -> s.is(Items.ENCHANTED_GOLDEN_APPLE));
		this.group("heal", "Heiltränke", Items.SPLASH_POTION, 0, true, ItemCounterMod::isHealing);
		this.group("arrows", "Pfeile", Items.ARROW, 0, true, s -> s.is(Items.ARROW) || s.is(Items.SPECTRAL_ARROW) || s.is(Items.TIPPED_ARROW));
		this.group("crystals", "Endkristalle", Items.END_CRYSTAL, 0, true, s -> s.is(Items.END_CRYSTAL));
		this.group("obsidian", "Obsidian", Items.OBSIDIAN, 0, true, s -> s.is(Items.OBSIDIAN));
		this.group("anchors", "Seelenanker", Items.RESPAWN_ANCHOR, 0, true, s -> s.is(Items.RESPAWN_ANCHOR));
		this.group("glowstone", "Glowstone", Items.GLOWSTONE, 0, true, s -> s.is(Items.GLOWSTONE));
		this.group("xp", "XP-Flaschen", Items.EXPERIENCE_BOTTLE, 0, true, s -> s.is(Items.EXPERIENCE_BOTTLE));
		this.group("wind", "Windladungen", Items.WIND_CHARGE, 0, true, s -> s.is(Items.WIND_CHARGE));
		this.group("webs", "Spinnweben", Items.COBWEB, 0, true, s -> s.is(Items.COBWEB));
		this.hideEmpty = this.bool("hide_empty", "Leere ausblenden", "Zeigt nur Items, die du gerade dabei hast", true);
		this.layout = this.choice("layout", "Anordnung", "Untereinander oder nebeneinander", 0, "Senkrecht", "Waagerecht");
		this.background = this.bool("bg", "Hintergrund", "Dunkle Box hinter der Anzeige", true);
	}

	private void group(String id, String label, Item icon, int sample, boolean on, Predicate<ItemStack> matches) {
		this.groups.add(new Group(this.bool(id, label, "Zählt " + label, on), icon, sample, matches));
	}

	private static boolean isHealing(ItemStack stack) {
		if (!stack.is(Items.SPLASH_POTION) && !stack.is(Items.POTION) && !stack.is(Items.LINGERING_POTION)) {
			return false;
		}
		PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
		return contents != null && (contents.is(Potions.HEALING) || contents.is(Potions.STRONG_HEALING));
	}

	private List<Entry> entries(boolean preview) {
		LocalPlayer player = Minecraft.getInstance().player;
		int[] counts = new int[this.groups.size()];
		if (player != null) {
			Inventory inventory = player.getInventory();
			for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
				this.count(inventory.getItem(slot), counts);
			}
			this.count(inventory.getItem(Inventory.SLOT_OFFHAND), counts);
		}
		boolean any = false;
		for (int count : counts) {
			any |= count > 0;
		}
		List<Entry> out = new ArrayList<>();
		for (int i = 0; i < this.groups.size(); i++) {
			Group group = this.groups.get(i);
			if (!group.shown().on()) {
				continue;
			}
			int count = !any && preview ? group.sample() : counts[i];
			if (count > 0 || !this.hideEmpty.on()) {
				out.add(new Entry(group.icon(), count));
			}
		}
		return out;
	}

	private void count(ItemStack stack, int[] counts) {
		if (stack.isEmpty()) {
			return;
		}
		for (int i = 0; i < this.groups.size(); i++) {
			if (this.groups.get(i).matches().test(stack)) {
				counts[i] += stack.getCount();
				return;
			}
		}
	}

	@Override
	public boolean visible(boolean preview) {
		return !this.entries(preview).isEmpty();
	}

	@Override
	public Size measure(Gfx g, boolean preview) {
		List<Entry> entries = this.entries(preview);
		float pad = HudStyle.pad(g) * 0.75F;
		float icon = g.dpf(18);
		if (this.layout.index() == 1) {
			float w = pad * 2;
			for (Entry entry : entries) {
				w += icon + g.dpf(4) + g.width(String.valueOf(entry.count()), Fonts.SMALL_B) + g.dpf(10);
			}
			return new Size(w - g.dpf(10), pad * 2 + icon);
		}
		float textW = 0;
		for (Entry entry : entries) {
			textW = Math.max(textW, g.width(String.valueOf(entry.count()), Fonts.SMALL_B));
		}
		return new Size(pad * 2 + icon + g.dpf(6) + textW, pad * 2 + entries.size() * g.dpf(22) - g.dpf(4));
	}

	@Override
	public void draw(Gfx g, float x, float y, Size size, boolean preview) {
		List<Entry> entries = this.entries(preview);
		if (this.background.on()) {
			HudStyle.box(g, new Rect(x, y, size.w(), size.h()));
		}
		float pad = HudStyle.pad(g) * 0.75F;
		float icon = g.dpf(18);
		float cx = x + pad;
		float cy = y + pad;
		for (Entry entry : entries) {
			String count = String.valueOf(entry.count());
			int color = entry.count() == 0 ? Theme.DANGER : 0xFFF1F5F9;
			g.item(entry.icon(), cx, cy, icon, HudStyle.LABEL);
			float tx = g.text(count, Fonts.SMALL_B, cx + icon + g.dpf(this.layout.index() == 1 ? 4 : 6), cy + icon / 2.0F, color);
			if (this.layout.index() == 1) {
				cx = tx + g.dpf(10);
			} else {
				cy += g.dpf(22);
			}
		}
	}
}
