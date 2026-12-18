package maxim.training.client.mods.list;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import maxim.training.MaximTraining;
import maxim.training.client.mods.HudMod;
import maxim.training.client.mods.HudStyle;
import maxim.training.client.mods.Setting;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import org.jspecify.annotations.Nullable;

/** Pack display: the resource pack you play with, with its picture, so viewers of a video know it too. */
public final class PackDisplayMod extends HudMod {
	private static final class Entry {
		final String id;
		final String name;
		final Pack pack;
		boolean iconTried;
		@Nullable Identifier icon;
		@Nullable TextureResources texture;

		Entry(Pack pack, String name) {
			this.id = pack.getId();
			this.name = name;
			this.pack = pack;
		}
	}

	private final Setting.Bool all;
	private final Setting.Bool icons;
	private final Setting.Bool background;
	private final List<Entry> entries = new ArrayList<>();
	private int refresh;
	private int nextIcon;

	public PackDisplayMod() {
		super("pack_display", "Pack-Anzeige", "layers", false, Anchor.TOP_RIGHT, 0, 318,
			"Zeigt das Ressourcenpaket, mit dem du spielst, mit seinem Bild. Praktisch für Videos, damit jeder sieht, welches Pack du nutzt.");
		this.all = this.bool("all", "Alle Pakete", "Zeigt alle aktiven Pakete statt nur das oberste", false);
		this.icons = this.bool("icons", "Bilder", "Zeigt das Bild jedes Pakets", true);
		this.background = this.bool("bg", "Hintergrund", "Dunkle Box hinter der Anzeige", true);
	}

	@Override
	protected void onDisable() {
		this.clear();
	}

	@Override
	public void tick(Minecraft mc) {
		if (--this.refresh > 0) {
			return;
		}
		this.refresh = 20;
		List<Pack> packs = new ArrayList<>();
		for (Pack pack : mc.getResourcePackRepository().getSelectedPacks()) {
			if (shown(pack)) {
				packs.add(pack);
			}
		}
		// the repository lists the bottom pack first; the top one wins, so it goes first here
		packs = packs.reversed();
		boolean same = packs.size() == this.entries.size();
		for (int i = 0; same && i < packs.size(); i++) {
			same = packs.get(i).getId().equals(this.entries.get(i).id);
		}
		if (same) {
			return;
		}
		this.clear();
		for (Pack pack : packs) {
			String name = ChatFormatting.stripFormatting(pack.getTitle().getString());
			if (name.toLowerCase(Locale.ROOT).endsWith(".zip")) {
				name = name.substring(0, name.length() - 4);
			}
			this.entries.add(new Entry(pack, name));
		}
	}

	/** Packs you picked yourself, a server's or a world's pack; not Minecraft's own or the ones mods bring along. */
	private static boolean shown(Pack pack) {
		PackSource source = pack.getPackSource();
		if (source == PackSource.DEFAULT || source == PackSource.SERVER || source == PackSource.WORLD) {
			return true;
		}
		return source == PackSource.BUILT_IN && !pack.isRequired();
	}

	private void clear() {
		Minecraft mc = Minecraft.getInstance();
		for (Entry entry : this.entries) {
			if (entry.texture != null && entry.icon != null) {
				mc.getTextureManager().release(entry.icon);
				entry.texture.close();
			}
		}
		this.entries.clear();
		this.refresh = 0;
	}

	/** Loads the pack's pack.png once, the way Minecraft's pack screen does; on any problem the pack has no picture. */
	private void loadIcon(Entry entry) {
		entry.iconTried = true;
		try (PackMetadataResources resources = entry.pack.openMetadata()) {
			IoSupplier<InputStream> png = resources.getRootResource("pack.png");
			if (png == null) {
				return;
			}
			Identifier location = MaximTraining.id("pack_icon/" + this.nextIcon++);
			try (InputStream stream = png.get(); NativeImage image = NativeImage.read(stream)) {
				TextureResources texture = TextureResources.from2dImage(location::toString, image);
				Minecraft.getInstance().getTextureManager().registerProvider(location, new ExternalTextureProvider(texture));
				entry.texture = texture;
				entry.icon = location;
			}
		} catch (Exception e) {
			MaximTraining.LOGGER.warn("Could not load the picture of pack {}", entry.id, e);
		}
	}

	// ------------------------------------------------------------------ drawing

	private List<Entry> rows() {
		return this.all.on() || this.entries.size() <= 1 ? this.entries : this.entries.subList(0, 1);
	}

	@Override
	public boolean visible(boolean preview) {
		return preview || !this.entries.isEmpty();
	}

	private float iconSize(Gfx g) {
		return this.icons.on() ? g.dpf(20) : 0.0F;
	}

	@Override
	public Size measure(Gfx g, boolean preview) {
		List<Entry> rows = this.rows();
		float pad = HudStyle.pad(g);
		float icon = this.iconSize(g);
		float gap = icon > 0.0F ? g.dpf(8) : 0.0F;
		float w = 0.0F;
		int n = rows.size();
		if (rows.isEmpty()) {
			w = g.width("Maxim PvP 16x", Fonts.SMALL_B);
			n = 1;
		}
		for (Entry entry : rows) {
			w = Math.max(w, g.width(entry.name, Fonts.SMALL_B));
		}
		float row = Math.max(icon, g.dpf(14));
		return new Size(pad * 2 + icon + gap + w, pad * 2 + n * row + (n - 1) * g.dpf(5));
	}

	@Override
	public void draw(Gfx g, float x, float y, Size size, boolean preview) {
		List<Entry> rows = this.rows();
		if (this.background.on()) {
			HudStyle.box(g, new Rect(x, y, size.w(), size.h()));
		}
		float pad = HudStyle.pad(g);
		float icon = this.iconSize(g);
		float gap = icon > 0.0F ? g.dpf(8) : 0.0F;
		float row = Math.max(icon, g.dpf(14));
		float top = y + pad;
		if (rows.isEmpty()) {
			if (icon > 0.0F) {
				g.round(x + pad, top, icon, icon, g.dpf(4), Theme.withAlpha(Theme.VIOLET, 60));
				g.iconC("layers", x + pad + icon / 2.0F, top + icon / 2.0F, g.dp(13), Theme.VIOLET);
			}
			g.text("Maxim PvP 16x", Fonts.SMALL_B, x + pad + icon + gap, top + row / 2.0F, Theme.TEXT);
			return;
		}
		for (Entry entry : rows) {
			if (icon > 0.0F) {
				if (!entry.iconTried) {
					this.loadIcon(entry);
				}
				if (entry.icon != null) {
					g.image(entry.icon, x + pad, top, icon, icon, 64, 64, 0xFFFFFFFF);
				} else {
					g.round(x + pad, top, icon, icon, g.dpf(4), Theme.withAlpha(Theme.TEXT_3, 60));
					g.iconC("layers", x + pad + icon / 2.0F, top + icon / 2.0F, g.dp(13), Theme.TEXT_2);
				}
			}
			g.text(entry.name, Fonts.SMALL_B, x + pad + icon + gap, top + row / 2.0F, Theme.TEXT);
			top += row + g.dpf(5);
		}
	}
}
