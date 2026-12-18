package maxim.training.client.mods.list;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import maxim.training.client.mods.HudMod;
import maxim.training.client.mods.HudStyle;
import maxim.training.client.mods.Setting;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import org.jspecify.annotations.Nullable;

/**
 * Item tracker: a short note for every item that comes into or leaves your inventory, like "+3 Enderperle" when you
 * pick some up or "-1 Goldener Apfel" when you eat one. Quick changes of the same item add up in one line.
 */
public final class ItemTrackerMod extends HudMod {
	private static final int MAX_ROWS = 6;
	private static final long FADE_MS = 400L;

	private static final class Change {
		final String key;
		ItemStack icon;
		String name;
		int delta;
		long time;

		Change(String key, ItemStack icon, String name, int delta, long time) {
			this.key = key;
			this.icon = icon;
			this.name = name;
			this.delta = delta;
			this.time = time;
		}
	}

	private record Sample(Item item, String name, int delta) {
	}

	private static final List<Sample> SAMPLE = List.of(new Sample(Items.ENDER_PEARL, "Enderperle", 3), new Sample(Items.GOLDEN_APPLE,
		"Goldener Apfel", -1), new Sample(Items.ARROW, "Pfeil", 16));

	private final Setting.Slider duration;
	private final Setting.Bool gains;
	private final Setting.Bool losses;
	private final Setting.Bool background;
	private final List<Change> changes = new ArrayList<>();
	private @Nullable Map<String, Integer> counts;
	private final Map<String, ItemStack> examples = new HashMap<>();
	private @Nullable LocalPlayer player;

	public ItemTrackerMod() {
		super("item_tracker", "Item-Tracker", "history", false, Anchor.BOTTOM_RIGHT, 0, 96,
			"Zeigt kurz an, welche Items du bekommst oder verlierst, zum Beispiel „+3 Enderperle“ beim Aufheben oder "
				+ "„-1 Goldener Apfel“ beim Essen. So merkst du sofort, was im Kampf passiert ist.");
		this.duration = this.slider("duration", "Anzeigen für", "Wie lange eine Meldung stehen bleibt", 4.0F, 2.0F, 10.0F, 1.0F, " s");
		this.gains = this.bool("gains", "Neue Items", "Zeigt, was dazukommt (grün)", true);
		this.losses = this.bool("losses", "Weg ist weg", "Zeigt, was du verbrauchst oder verlierst (rot)", true);
		this.background = this.bool("bg", "Hintergrund", "Dunkle Box hinter den Meldungen", true);
	}

	@Override
	protected void onDisable() {
		this.changes.clear();
		this.counts = null;
	}

	@Override
	public void tick(Minecraft mc) {
		long now = System.currentTimeMillis();
		long keep = Math.round(this.duration.value() * 1000.0F);
		this.changes.removeIf(change -> now - change.time > keep);
		LocalPlayer player = mc.player;
		if (player != this.player || player == null || player.isDeadOrDying() || player.isSpectator()) {
			// a new world, a respawn or death: start counting afresh instead of reporting the whole inventory
			this.player = player;
			this.counts = null;
			return;
		}
		if (mc.gui.screen() instanceof CreativeModeInventoryScreen) {
			// the creative menu moves stacks around without a carried slot we can see; count again once it closes
			return;
		}
		Map<String, Integer> now2 = new HashMap<>();
		Inventory inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			this.count(now2, inventory.getItem(i));
		}
		this.count(now2, player.containerMenu.getCarried());
		Map<String, Integer> before = this.counts;
		this.counts = now2;
		if (before == null) {
			return;
		}
		Set<String> keys = new HashSet<>(before.keySet());
		keys.addAll(now2.keySet());
		for (String key : keys) {
			int delta = now2.getOrDefault(key, 0) - before.getOrDefault(key, 0);
			if (delta != 0) {
				this.report(key, delta, now);
			}
		}
	}

	private void count(Map<String, Integer> into, ItemStack stack) {
		if (stack.isEmpty()) {
			return;
		}
		String key = key(stack);
		into.merge(key, stack.getCount(), Integer::sum);
		this.examples.putIfAbsent(key, stack.copyWithCount(1));
	}

	/** Items count as the same when they are the same item, and for potions and arrows also the same potion. */
	private static String key(ItemStack stack) {
		String key = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
		PotionContents potion = stack.get(DataComponents.POTION_CONTENTS);
		if (potion != null && potion.potion().isPresent()) {
			key += "#" + potion.potion().get().getRegisteredName();
		}
		return key;
	}

	private void report(String key, int delta, long now) {
		for (Change change : this.changes) {
			if (change.key.equals(key)) {
				change.delta += delta;
				change.time = now;
				if (change.delta == 0) {
					this.changes.remove(change);
				} else {
					// the newest change goes to the top
					this.changes.remove(change);
					this.changes.addFirst(change);
				}
				return;
			}
		}
		ItemStack icon = this.examples.getOrDefault(key, ItemStack.EMPTY);
		this.changes.addFirst(new Change(key, icon, icon.isEmpty() ? key : icon.getHoverName().getString(), delta, now));
		while (this.changes.size() > MAX_ROWS) {
			this.changes.removeLast();
		}
	}

	// ------------------------------------------------------------------ drawing

	private List<Change> rows() {
		List<Change> out = new ArrayList<>();
		for (Change change : this.changes) {
			if (change.delta > 0 ? this.gains.on() : this.losses.on()) {
				out.add(change);
			}
		}
		return out;
	}

	@Override
	public boolean visible(boolean preview) {
		return preview || !this.rows().isEmpty();
	}

	private static String amount(int delta) {
		return (delta > 0 ? "+" : "-") + Math.abs(delta);
	}

	@Override
	public Size measure(Gfx g, boolean preview) {
		List<Change> rows = this.rows();
		float pad = HudStyle.pad(g);
		float icon = g.dpf(16);
		float amountW = g.width("+64", Fonts.SMALL_B);
		float w = 0.0F;
		int n;
		if (rows.isEmpty() && preview) {
			for (Sample sample : SAMPLE) {
				amountW = Math.max(amountW, g.width(amount(sample.delta()), Fonts.SMALL_B));
				w = Math.max(w, g.width(sample.name(), Fonts.SMALL_B));
			}
			n = SAMPLE.size();
		} else {
			for (Change change : rows) {
				amountW = Math.max(amountW, g.width(amount(change.delta), Fonts.SMALL_B));
				w = Math.max(w, g.width(change.name, Fonts.SMALL_B));
			}
			n = rows.size();
		}
		return new Size(pad * 2 + amountW + g.dpf(6) + icon + g.dpf(6) + w, pad * 2 + n * g.dpf(20) - g.dpf(4));
	}

	@Override
	public void draw(Gfx g, float x, float y, Size size, boolean preview) {
		List<Change> rows = this.rows();
		if (this.background.on()) {
			HudStyle.box(g, new Rect(x, y, size.w(), size.h()));
		}
		float pad = HudStyle.pad(g);
		float icon = g.dpf(16);
		float amountW = g.width("+64", Fonts.SMALL_B);
		for (Change change : rows) {
			amountW = Math.max(amountW, g.width(amount(change.delta), Fonts.SMALL_B));
		}
		float cy = y + pad + g.dpf(8);
		if (rows.isEmpty() && preview) {
			for (Sample sample : SAMPLE) {
				amountW = Math.max(amountW, g.width(amount(sample.delta()), Fonts.SMALL_B));
			}
			for (Sample sample : SAMPLE) {
				this.row(g, x + pad, cy, amountW, icon, sample.delta(), sample.name(), 255);
				g.item(sample.item(), x + pad + amountW + g.dpf(6), cy - icon / 2.0F, icon, Theme.TEXT_2);
				cy += g.dpf(20);
			}
			return;
		}
		long now = System.currentTimeMillis();
		long keep = Math.round(this.duration.value() * 1000.0F);
		for (Change change : rows) {
			long left = keep - (now - change.time);
			int alpha = left >= FADE_MS ? 255 : Math.max(0, Math.round(255.0F * left / FADE_MS));
			this.row(g, x + pad, cy, amountW, icon, change.delta, change.name, alpha);
			if (alpha > 120) {
				g.item(change.icon, x + pad + amountW + g.dpf(6), cy - icon / 2.0F, icon);
			}
			cy += g.dpf(20);
		}
	}

	private void row(Gfx g, float x, float cy, float amountW, float icon, int delta, String name, int alpha) {
		int color = delta > 0 ? Theme.SUCCESS : Theme.DANGER;
		g.textRight(amount(delta), Fonts.SMALL_B, x + amountW, cy, Theme.withAlpha(color, alpha));
		g.text(name, Fonts.SMALL_B, x + amountW + g.dpf(6) + icon + g.dpf(6), cy, Theme.withAlpha(Theme.TEXT, alpha));
	}
}
