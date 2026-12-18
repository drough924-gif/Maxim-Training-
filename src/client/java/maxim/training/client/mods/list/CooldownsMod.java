package maxim.training.client.mods.list;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Items on cooldown (ender pearls, wind charges, a shield knocked out by an axe ...) with a ring that runs down and
 * the seconds left.
 */
public final class CooldownsMod extends HudMod {
	private record Entry(ItemStack stack, float percent, float seconds) {
	}

	/** When a cooldown was first seen and how full it was then; gives the time left without access to its length. */
	private record Track(long since, float percent) {
	}

	private final Map<Identifier, Track> tracks = new HashMap<>();
	private final Setting.Color accent;
	private final Setting.Bool seconds;
	private final Setting.Bool background;

	public CooldownsMod() {
		super("cooldowns", "Cooldowns", "hourglass", ClientMod.Category.PVP, true, Anchor.CENTER, 0, 34,
			"Zeigt, wann du Perle, Windladung oder Schild wieder benutzen kannst.");
		this.accent = this.color("color", "Farbe", "Farbe des Rings", 2);
		this.seconds = this.bool("seconds", "Sekunden", "Zeigt die Restzeit in Sekunden unter dem Item", true);
		this.background = this.bool("bg", "Hintergrund", "Dunkle Box hinter der Anzeige", true);
	}

	private List<Entry> entries(boolean preview) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		List<Entry> out = new ArrayList<>();
		if (player != null) {
			ItemCooldowns cooldowns = player.getCooldowns();
			float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
			Set<Identifier> done = new HashSet<>();
			Inventory inventory = player.getInventory();
			long now = System.currentTimeMillis();
			for (int slot = 0; slot <= Inventory.INVENTORY_SIZE; slot++) {
				ItemStack stack = inventory.getItem(slot == Inventory.INVENTORY_SIZE ? Inventory.SLOT_OFFHAND : slot);
				if (stack.isEmpty() || !cooldowns.isOnCooldown(stack)) {
					continue;
				}
				Identifier group = cooldowns.getCooldownGroup(stack);
				if (!done.add(group)) {
					continue;
				}
				float percent = cooldowns.getCooldownPercent(stack, partial);
				Track track = this.tracks.computeIfAbsent(group, g -> new Track(now, percent));
				if (percent > track.percent() + 0.05F) {
					// used again: a fresh cooldown
					track = new Track(now, percent);
					this.tracks.put(group, track);
				}
				float used = track.percent() - percent;
				float left = used > 0.02F ? (now - track.since()) / used * percent / 1000.0F : -1.0F;
				out.add(new Entry(stack, percent, left));
			}
			this.tracks.keySet().retainAll(done);
		}
		if (out.isEmpty() && preview && Gfx.itemsReady()) {
			out.add(new Entry(new ItemStack(Items.ENDER_PEARL), 0.6F, 0.6F));
			out.add(new Entry(new ItemStack(Items.SHIELD), 0.35F, 1.8F));
		}
		return out;
	}

	@Override
	public boolean visible(boolean preview) {
		return !this.entries(preview).isEmpty();
	}

	@Override
	public Size measure(Gfx g, boolean preview) {
		int n = this.entries(preview).size();
		float pad = HudStyle.pad(g) * 0.75F;
		float cell = g.dpf(30);
		float h = pad * 2 + cell + (this.seconds.on() ? g.dpf(13) : 0);
		return new Size(pad * 2 + n * cell + (n - 1) * g.dpf(6), h);
	}

	@Override
	public void draw(Gfx g, float x, float y, Size size, boolean preview) {
		List<Entry> entries = this.entries(preview);
		if (this.background.on()) {
			HudStyle.box(g, new Rect(x, y, size.w(), size.h()));
		}
		float pad = HudStyle.pad(g) * 0.75F;
		float cell = g.dpf(30);
		float icon = g.dpf(16);
		float cx = x + pad + cell / 2.0F;
		float cy = y + pad + cell / 2.0F;
		for (int i = 0; i < entries.size(); i++) {
			Entry entry = entries.get(i);
			int color = this.accent.color(i * 0.15F);
			g.arc(cx, cy, cell / 2.0F - g.dpf(2), g.dpf(2.2F), entry.percent(), Theme.withAlpha(0xFFFFFFFF, 30), color);
			g.item(entry.stack(), cx - icon / 2.0F, cy - icon / 2.0F, icon);
			if (this.seconds.on()) {
				String text = entry.seconds() < 0 ? "…" : String.format(Locale.GERMANY, "%.1f s", entry.seconds());
				g.textCenter(text, Fonts.TINY, cx, cy + cell / 2.0F + g.dpf(7), 0xFFF1F5F9);
			}
			cx += cell + g.dpf(6);
		}
	}
}
