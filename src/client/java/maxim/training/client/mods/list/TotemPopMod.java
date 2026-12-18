package maxim.training.client.mods.list;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import maxim.training.client.mods.HudMod;
import maxim.training.client.mods.HudStyle;
import maxim.training.client.mods.Setting;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Counts how many totems each player has used ("popped"). Every client sees a totem pop as particles and a sound, so
 * this only collects what the game already shows: it reads the totem event the server sends to everyone nearby.
 */
public final class TotemPopMod extends HudMod {
	private static final int MAX_ROWS = 5;
	private static final List<Pop> SAMPLE = List.of(new Pop("Gegner", 3, 0L, false), new Pop("Steve", 1, 0L, false));
	private static TotemPopMod instance;

	private record Pop(String name, int count, long last, boolean self) {
	}

	private final Map<UUID, Pop> pops = new LinkedHashMap<>();
	private final Setting.Bool self;
	private final Setting.Slider keep;
	private final Setting.Bool background;
	private @Nullable ClientLevel level;

	public TotemPopMod() {
		super("totem_pops", "Totem-Pops", "totem", Category.PVP, true, Anchor.CENTER, -140, 60,
			"Zählt, wie viele Totems jeder Spieler in deiner Nähe verbraucht hat. So weißt du, wann dein Gegner keine mehr hat.");
		this.self = this.bool("self", "Deine eigenen", "Zählt auch deine eigenen Totems mit", true);
		this.keep = this.slider("keep", "Anzeigen für", "Wie lange ein Spieler nach seinem letzten Pop in der Liste bleibt", 60.0F, 10.0F, 300.0F, 10.0F, " s");
		this.background = this.bool("bg", "Hintergrund", "Dunkle Box hinter der Liste", true);
		instance = this;
	}

	/** A totem of {@code entity} was used up (entity event 35). */
	public static void onPop(Entity entity) {
		TotemPopMod mod = instance;
		if (mod == null || !(entity instanceof Player player)) {
			return;
		}
		boolean isSelf = player == Minecraft.getInstance().player;
		Pop old = mod.pops.get(player.getUUID());
		int count = old == null ? 1 : old.count() + 1;
		mod.pops.put(player.getUUID(), new Pop(player.getName().getString(), count, System.currentTimeMillis(), isSelf));
	}

	/** {@code entity} died, so its count starts again. */
	public static void onDeath(Entity entity) {
		if (instance != null) {
			instance.pops.remove(entity.getUUID());
		}
	}

	/** Totems {@code entity} has used since it was last seen dying, for other HUD parts. */
	public static int pops(Entity entity) {
		TotemPopMod mod = instance;
		if (mod == null || !mod.enabled()) {
			return 0;
		}
		Pop pop = mod.pops.get(entity.getUUID());
		return pop == null ? 0 : pop.count();
	}

	@Override
	public void tick(Minecraft mc) {
		if (mc.level != this.level) {
			this.level = mc.level;
			this.pops.clear();
		}
		long cutoff = System.currentTimeMillis() - Math.round(this.keep.value() * 1000.0F);
		this.pops.values().removeIf(pop -> pop.last() < cutoff);
	}

	private List<Pop> rows(boolean preview) {
		List<Pop> out = new ArrayList<>();
		for (Pop pop : this.pops.values()) {
			if (!pop.self() || this.self.on()) {
				out.add(pop);
			}
		}
		if (out.isEmpty() && preview) {
			return SAMPLE;
		}
		out.sort(Comparator.comparingLong(Pop::last).reversed());
		return out.size() > MAX_ROWS ? out.subList(0, MAX_ROWS) : out;
	}

	@Override
	public boolean visible(boolean preview) {
		return !this.rows(preview).isEmpty();
	}

	@Override
	public Size measure(Gfx g, boolean preview) {
		List<Pop> rows = this.rows(preview);
		float pad = HudStyle.pad(g);
		float icon = g.dpf(16);
		float w = g.width("TOTEM-POPS", Fonts.CAPTION);
		for (Pop pop : rows) {
			w = Math.max(w, icon + g.dpf(6) + g.width(pop.name(), Fonts.SMALL_B) + g.dpf(12) + g.width(pop.count() + "×", Fonts.SMALL_B));
		}
		return new Size(pad * 2 + w, pad * 2 + g.dpf(14) + rows.size() * g.dpf(20) - g.dpf(2));
	}

	@Override
	public void draw(Gfx g, float x, float y, Size size, boolean preview) {
		List<Pop> rows = this.rows(preview);
		if (this.background.on()) {
			HudStyle.box(g, new Rect(x, y, size.w(), size.h()));
		}
		float pad = HudStyle.pad(g);
		float icon = g.dpf(16);
		float left = x + pad;
		float right = x + size.w() - pad;
		g.text("TOTEM-POPS", Fonts.CAPTION, left, y + pad + g.dpf(5), HudStyle.LABEL);
		float cy = y + pad + g.dpf(14) + g.dpf(9);
		long now = System.currentTimeMillis();
		for (Pop pop : rows) {
			g.item(Items.TOTEM_OF_UNDYING, left, cy - icon / 2.0F, icon, Theme.GOLD);
			int nameColor = pop.self() ? Theme.SKY : 0xFFF1F5F9;
			g.text(pop.name(), Fonts.SMALL_B, left + icon + g.dpf(6), cy, nameColor);
			// a fresh pop flashes gold for a moment
			boolean fresh = !preview && now - pop.last() < 1500L;
			int countColor = fresh ? Theme.GOLD : pop.count() >= 3 ? Theme.DANGER : Theme.WARN;
			g.textRight(pop.count() + "×", Fonts.SMALL_B, right, cy, countColor);
			cy += g.dpf(20);
		}
	}
}
