package maxim.training.client.screen.tabs;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import maxim.training.client.mods.ClientMod;
import maxim.training.client.mods.ClientMods;
import maxim.training.client.mods.HudEditorScreen;
import maxim.training.client.mods.HudMod;
import maxim.training.client.mods.Setting;
import maxim.training.client.screen.Tab;
import maxim.training.client.screen.Widgets;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import org.jspecify.annotations.Nullable;

/** The client mods like in Lunar Client: switch them on and off, change their settings and open the HUD editor. */
public class ModsTab extends Tab {
	private static final float CARD_H = 112.0F;
	private static final float ROW = 56.0F;

	private static @Nullable String pendingFocus;

	private @Nullable ClientMod open;
	private String query = "";
	private int category;

	public ModsTab() {
		super("mods", "Mods", "grid");
	}

	/** Opens the settings of a mod the next time the tab is drawn. */
	public static void focus(String id) {
		pendingFocus = id;
	}

	@Override
	public String title() {
		return this.open != null ? this.open.name : "Mods";
	}

	@Override
	public String subtitle() {
		if (this.open != null) {
			return this.open.category.label + "  \u00b7  " + (this.open.enabled() ? "An" : "Aus");
		}
		return "Anzeigen und PvP-Helfer wie bei Lunar Client, nur auf deinem PC";
	}

	@Override
	public @Nullable Runnable back() {
		return this.open == null ? null : () -> {
			this.open = null;
			this.hub.pageChanged();
		};
	}

	@Override
	public String scrollKey() {
		return this.open != null ? "mods:" + this.open.id : "mods";
	}

	@Override
	public float render(Ui ui, Gfx g, Rect area) {
		if (pendingFocus != null) {
			ClientMod mod = ClientMods.byId(pendingFocus);
			pendingFocus = null;
			if (mod != null) {
				this.open = mod;
				this.hub.pageChanged();
			}
		}
		return this.open != null ? this.page(ui, g, area, this.open) : this.list(ui, g, area);
	}

	private static void openEditor() {
		Ui.click();
		Minecraft.getInstance().gui.setScreen(new HudEditorScreen());
	}

	// ------------------------------------------------------------------ list

	private float list(Ui ui, Gfx g, Rect area) {
		List<ClientMod.Category> categories = new ArrayList<>();
		for (ClientMod.Category c : ClientMod.Category.values()) {
			if (ClientMods.all().stream().anyMatch(m -> m.category == c)) {
				categories.add(c);
			}
		}
		String[] labels = new String[categories.size() + 1];
		labels[0] = "Alle";
		for (int i = 0; i < categories.size(); i++) {
			labels[i + 1] = categories.get(i).label;
		}
		this.category = Math.clamp(this.category, 0, labels.length - 1);

		float barH = g.dpf(38);
		float gap = g.dpf(12);
		String editLabel = "HUD bearbeiten";
		float editW = g.width(editLabel, Fonts.BODY_B) + g.dpf(58);
		Rect edit = new Rect(area.right() - editW, area.y(), editW, barH);
		float segW = Math.min(g.dpf(78) * labels.length, area.w() * 0.45F);
		Rect seg = new Rect(edit.x() - gap - segW, area.y(), segW, barH);
		Rect search = new Rect(area.x(), area.y(), Math.max(g.dpf(140), seg.x() - gap - area.x()), barH);
		this.query = ui.textField("mods:search", search, this.query, "Mod suchen \u2026", 32);
		int picked = ui.segmented("mods:cat", seg, labels, this.category);
		if (picked != this.category) {
			this.category = picked;
		}
		if (ui.button("mods:edit", edit, editLabel, "move", Ui.Kind.PRIMARY)) {
			openEditor();
		}

		List<ClientMod> shown = new ArrayList<>();
		String q = this.query.strip().toLowerCase(Locale.ROOT);
		for (ClientMod mod : ClientMods.all()) {
			if (this.category > 0 && mod.category != categories.get(this.category - 1)) {
				continue;
			}
			if (!q.isEmpty() && !mod.name.toLowerCase(Locale.ROOT).contains(q) && !mod.description.toLowerCase(Locale.ROOT).contains(q)) {
				continue;
			}
			shown.add(mod);
		}

		float y = area.y() + barH + g.dpf(18);
		int on = ClientMods.enabledCount();
		float tx = g.text(on + " von " + ClientMods.all().size() + " an", Fonts.BODY_B, area.x(), y, Theme.TEXT);
		g.text("Klick auf eine Mod für ihre Einstellungen. Alles läuft nur bei dir, andere sehen nichts davon.", Fonts.SMALL, tx + g.dpf(12), y,
			Theme.TEXT_3);
		y += g.dpf(20);

		if (shown.isEmpty()) {
			g.textCenter("Keine Mod gefunden", Fonts.H3, area.cx(), y + g.dpf(60), Theme.TEXT_2);
			g.textCenter("Versuch es mit einem anderen Wort.", Fonts.SMALL, area.cx(), y + g.dpf(84), Theme.TEXT_3);
			return y + g.dpf(120) - area.y();
		}
		int cols = area.w() >= g.dpf(760) ? 3 : 2;
		float cardGap = g.dpf(12);
		float cw = (area.w() - cardGap * (cols - 1)) / cols;
		float ch = g.dpf(CARD_H);
		for (int i = 0; i < shown.size(); i++) {
			Rect c = new Rect(area.x() + (i % cols) * (cw + cardGap), y + (i / cols) * (ch + cardGap), cw, ch);
			this.card(ui, g, c, shown.get(i));
		}
		int rows = (shown.size() + cols - 1) / cols;
		return y + rows * (ch + cardGap) - area.y();
	}

	private void card(Ui ui, Gfx g, Rect c, ClientMod mod) {
		String cid = "mods:card:" + mod.id;
		boolean[] click = new boolean[1];
		float hov = ui.card(cid, c, click);
		boolean on = mod.enabled();
		float act = ui.anim(cid, 1, on ? 1.0F : 0.0F, 12.0F);
		int color = mod.category.color;
		float radius = g.dpf(14);
		g.round(c, radius, Theme.mix(Theme.CARD, Theme.CARD_HOVER, hov));
		g.border(c, radius, Theme.mix(Theme.mix(Theme.BORDER_SOFT, Theme.BORDER_STRONG, hov), Theme.withAlpha(color, 110), act * 0.8F));

		Rect tile = new Rect(c.x() + g.dpf(16), c.y() + g.dpf(16), g.dpf(38), g.dpf(38));
		g.round(tile, g.dpf(11), Theme.withAlpha(color, Math.round(20 + 30 * act)));
		g.iconC(mod.icon, tile.cx(), tile.cy(), g.dp(20), Theme.mix(Theme.TEXT_3, color, act));

		Rect toggle = new Rect(c.right() - g.dpf(16) - g.dpf(42), tile.cy() - g.dpf(13), g.dpf(42), g.dpf(26));
		float nameX = tile.right() + g.dpf(12);
		float nameW = toggle.x() - g.dpf(8) - nameX;
		g.text(g.ellipsize(mod.name, Fonts.BODY_B, nameW), Fonts.BODY_B, nameX, tile.y() + g.dpf(11), Theme.TEXT);
		float subY = tile.y() + g.dpf(29);
		float subEnd = g.text(mod.category.label, Fonts.SMALL, nameX, subY, Theme.TEXT_3);
		for (ClientMod.KeySlot slot : mod.keySlots()) {
			if (!slot.key().isUnbound()) {
				String name = Widgets.keyName(slot.key());
				float capX = subEnd + g.dpf(8);
				if (capX + Widgets.keyCapWidth(g, name) <= nameX + nameW) {
					Widgets.keyCapSmall(g, capX, subY, name);
				}
				break;
			}
		}

		boolean next = ui.toggle(cid + ":on", toggle, on);
		if (next != on) {
			mod.setEnabled(next);
		}

		float dy = tile.bottom() + g.dpf(12);
		List<String> lines = TechniquesTab.clamp(g, mod.description, Fonts.SMALL, c.w() - g.dpf(32), 2);
		for (String line : lines) {
			g.text(line, Fonts.SMALL, c.x() + g.dpf(16), dy + g.dpf(7), Theme.TEXT_2);
			dy += g.dpf(17);
		}
		if (hov > 0.02F) {
			int a = Math.round(255 * hov);
			int chev = g.dp(13);
			g.icon("chev_right", c.right() - g.dpf(14) - chev, c.bottom() - g.dpf(13) - chev / 2.0F, chev, Theme.withAlpha(Theme.TEXT_2, a));
		}
		if (click[0]) {
			this.open = mod;
			this.hub.pageChanged();
		}
	}

	// ------------------------------------------------------------------ settings page

	private float page(Ui ui, Gfx g, Rect area, ClientMod mod) {
		float gap = g.dpf(16);
		boolean two = area.w() >= g.dpf(720);
		float leftW = two ? Math.min(g.dpf(340), area.w() * 0.42F) : area.w();
		Rect leftArea = new Rect(area.x(), area.y(), leftW, 0);
		float leftH = this.info(ui, g, leftArea, mod);
		float rx = two ? area.x() + leftW + gap : area.x();
		float ry = two ? area.y() : area.y() + leftH + gap;
		float rightH = this.settings(ui, g, new Rect(rx, ry, two ? area.w() - leftW - gap : area.w(), 0), mod);
		return two ? Math.max(leftH, rightH) : leftH + gap + rightH;
	}

	/** One of the mod's keys as a key cap; a click on it opens Minecraft's key settings to change it. */
	private void keyRow(Ui ui, Gfx g, Rect row, ClientMod mod, ClientMod.KeySlot slot, int index) {
		KeyMapping key = slot.key();
		String name = key.isUnbound() ? "KEINE" : Widgets.keyName(key);
		float capW = Widgets.keyCapWidth(g, name);
		Rect ctl = Widgets.settingRow(g, row, slot.label(), slot.hint(), capW);
		Rect cap = new Rect(ctl.x(), ctl.cy() - g.dpf(11), capW, g.dpf(22));
		String id = "mods:page:key:" + mod.id + ":" + index;
		boolean[] click = new boolean[1];
		float hov = ui.card(id, cap, click);
		Widgets.keyCap(g, cap.x(), cap.cy(), name);
		if (hov > 0.01F) {
			g.border(cap, g.dpf(6), Theme.withAlpha(Theme.VIOLET, Math.round(220 * hov)));
		}
		if (ui.isHot(id)) {
			ui.tooltip("Klick zum Ändern (Minecraft-Tastenbelegung)");
		}
		if (click[0]) {
			Minecraft mc = Minecraft.getInstance();
			mc.gui.setScreen(new KeyBindsScreen(mc.gui.screen(), mc.options));
		}
	}

	/** Left card: what the mod does, the switch, and for HUD mods a live preview with size and position. */
	private float info(Ui ui, Gfx g, Rect col, ClientMod mod) {
		int color = mod.category.color;
		float pad = g.dpf(22);
		float inner = col.w() - pad * 2;
		float descH = g.paragraphHeight(mod.description, Fonts.BODY, inner, g.dpf(20));
		boolean hud = mod instanceof HudMod;
		boolean livePreview = !hud && mod.hasPreview();
		List<ClientMod.KeySlot> keys = mod.keySlots();
		float extra = hud ? g.dpf(160) + g.dpf(ROW) + g.dpf(50) : livePreview ? g.dpf(160) : 0;
		extra += keys.size() * g.dpf(ROW);
		float h = pad + g.dpf(50) + g.dpf(14) + descH + g.dpf(14) + g.dpf(ROW) + extra + pad - g.dpf(10);
		Rect r = new Rect(col.x(), col.y(), col.w(), h);
		Widgets.panel(g, r);

		float x = r.x() + pad;
		float y = r.y() + pad;
		Rect tile = new Rect(x, y, g.dpf(50), g.dpf(50));
		g.glow(tile.cx(), tile.cy(), tile.w() * 1.2F, tile.h() * 1.2F, Theme.withAlpha(color, mod.enabled() ? 60 : 20));
		g.round(tile, g.dpf(14), Theme.withAlpha(color, mod.enabled() ? 52 : 26));
		g.iconC(mod.icon, tile.cx(), tile.cy(), g.dp(26), mod.enabled() ? color : Theme.TEXT_3);
		g.text(g.ellipsize(mod.name, Fonts.H2, inner - tile.w() - g.dpf(14)), Fonts.H2, tile.right() + g.dpf(14), tile.y() + g.dpf(17), Theme.TEXT);
		ui.chip(tile.right() + g.dpf(14), tile.y() + g.dpf(38), mod.category.label, color, false);
		y = tile.bottom() + g.dpf(14);
		y += g.paragraph(mod.description, Fonts.BODY, x, y, inner, g.dpf(20), Theme.TEXT_2) + g.dpf(14);

		Rect row = new Rect(x, y, inner, g.dpf(ROW) - g.dpf(10));
		boolean on = mod.enabled();
		boolean next = ui.toggle("mods:page:on:" + mod.id, Widgets.settingRow(g, row, "Aktiv", on ? "Die Mod läuft" : "Die Mod ist aus", g.dpf(44)), on);
		if (next != on) {
			mod.setEnabled(next);
		}
		y += g.dpf(ROW);

		for (int i = 0; i < keys.size(); i++) {
			this.keyRow(ui, g, new Rect(x, y, inner, g.dpf(ROW) - g.dpf(10)), mod, keys.get(i), i);
			y += g.dpf(ROW);
		}

		if (mod instanceof HudMod hudMod) {
			Rect box = new Rect(x, y, inner, g.dpf(150));
			this.preview(ui, g, box, hudMod);
			y = box.bottom() + g.dpf(10);
			Rect sizeRow = new Rect(x, y, inner, g.dpf(ROW) - g.dpf(10));
			Rect ctl = Widgets.settingRow(g, sizeRow, "Größe", "", Math.min(g.dpf(210), inner * 0.62F));
			float textW = g.dpf(48);
			float scale = ui.slider("mods:page:scale:" + mod.id, new Rect(ctl.x(), ctl.y(), ctl.w() - textW, ctl.h()), hudMod.scale(), 0.5F, 2.5F, 0.05F, color);
			if (Math.abs(scale - hudMod.scale()) > 0.001F) {
				hudMod.setScale(scale);
			}
			g.textRight(Math.round(hudMod.scale() * 100) + " %", Fonts.BODY_B, ctl.right(), ctl.cy(), Theme.TEXT);
			y += g.dpf(ROW);
			float bw = (inner - g.dpf(10)) / 2.0F;
			if (ui.button("mods:page:move:" + mod.id, new Rect(x, y, bw, g.dpf(38)), "Verschieben", "move", Ui.Kind.SECONDARY)) {
				openEditor();
			}
			if (ui.button("mods:page:pos:" + mod.id, new Rect(x + bw + g.dpf(10), y, bw, g.dpf(38)), "Platz zurück", "reset", Ui.Kind.GHOST)) {
				hudMod.resetPosition();
				this.hub.toast(mod.name + ": Platz und Größe zurückgesetzt", "reset", Theme.SKY);
			}
		} else if (livePreview) {
			Rect box = new Rect(x, y, inner, g.dpf(150));
			Rect stage = this.stage(g, box);
			ui.pushClip(box);
			try {
				mod.drawPreview(g, stage);
			} catch (RuntimeException e) {
				g.textCenter("Vorschau nicht möglich", Fonts.SMALL, box.cx(), box.cy(), Theme.TEXT_3);
			} finally {
				ui.popClip();
			}
		}
		return h;
	}

	/** Draws the dark sky behind a preview and returns the free area inside it. */
	private Rect stage(Gfx g, Rect box) {
		float radius = g.dpf(12);
		g.gradientV(box.x(), box.y(), box.w(), box.h(), 0xFF22324F, 0xFF0F1626);
		g.cornerMask(box.x(), box.y(), box.w(), box.h(), radius, Theme.CARD);
		g.border(box, radius, Theme.BORDER_SOFT);
		Widgets.label(g, box.x() + g.dpf(12), box.y() + g.dpf(14), "Vorschau");
		float top = g.dpf(26);
		float room = g.dpf(14);
		return new Rect(box.x() + room, box.y() + top, box.w() - room * 2, box.h() - top - room);
	}

	/** The element drawn live with sample values, on a dark sky like in game. */
	private void preview(Ui ui, Gfx g, Rect box, HudMod mod) {
		Rect stage = this.stage(g, box);
		float saved = g.u;
		try {
			g.u = saved * mod.scale();
			HudMod.Size size = mod.measure(g, true);
			float fit = Math.min(1.0F, Math.min(stage.w() / Math.max(1.0F, size.w()), stage.h() / Math.max(1.0F, size.h())));
			if (fit < 1.0F) {
				g.u *= fit;
				size = mod.measure(g, true);
			}
			ui.pushClip(box);
			try {
				mod.draw(g, Math.round(stage.cx() - size.w() / 2.0F), Math.round(stage.cy() - size.h() / 2.0F), size, true);
			} finally {
				ui.popClip();
			}
		} catch (RuntimeException e) {
			g.u = saved;
			g.textCenter("Vorschau nicht möglich", Fonts.SMALL, box.cx(), box.cy(), Theme.TEXT_3);
		} finally {
			g.u = saved;
		}
	}

	/** Right card: every option of the mod. */
	private float settings(Ui ui, Gfx g, Rect col, ClientMod mod) {
		List<Setting<?>> settings = mod.settings();
		float pad = g.dpf(22);
		float rows = Math.max(1, settings.size());
		float h = g.dpf(50) + rows * g.dpf(ROW) + g.dpf(38) + pad;
		Rect r = new Rect(col.x(), col.y(), col.w(), h);
		Widgets.panel(g, r);
		Widgets.title(g, r, "sliders", Theme.SKY, "Einstellungen");
		float inner = r.w() - pad * 2;
		float y = r.y() + g.dpf(50);
		if (settings.isEmpty()) {
			g.text("Diese Mod hat keine Einstellungen.", Fonts.BODY, r.x() + pad, y + g.dpf(ROW) / 2.0F, Theme.TEXT_3);
		}
		for (Setting<?> setting : settings) {
			Rect row = new Rect(r.x() + pad, y, inner, g.dpf(ROW) - g.dpf(10));
			this.setting(ui, g, row, mod, setting);
			y += g.dpf(ROW);
		}
		String reset = "Standard wiederherstellen";
		float bw = g.width(reset, Fonts.BODY_B) + g.dpf(56);
		if (!settings.isEmpty() && ui.button("mods:page:reset:" + mod.id, new Rect(r.right() - pad - bw, y, bw, g.dpf(38)), reset,
			"reset", Ui.Kind.GHOST)) {
			mod.resetSettings();
			this.hub.toast(mod.name + ": Standard wiederhergestellt", "reset", Theme.SKY);
		}
		return h;
	}

	private void setting(Ui ui, Gfx g, Rect row, ClientMod mod, Setting<?> setting) {
		String id = "mods:set:" + mod.id + ":" + setting.id;
		int accent = mod.category.color;
		switch (setting) {
			case Setting.Bool b -> {
				Rect ctl = Widgets.settingRow(g, row, b.label, b.description, g.dpf(44));
				b.set(ui.toggle(id, ctl, b.on()));
			}
			case Setting.Slider s -> {
				float textW = g.dpf(52);
				Rect ctl = Widgets.settingRow(g, row, s.label, s.description, Math.min(g.dpf(230), row.w() * 0.5F));
				float v = ui.slider(id, new Rect(ctl.x(), ctl.y(), ctl.w() - textW, ctl.h()), s.value(), s.min, s.max, s.step, accent);
				s.set(v);
				g.textRight(s.text(), Fonts.BODY_B, ctl.right(), ctl.cy(), Theme.TEXT);
			}
			case Setting.Choice c -> {
				float w = 0;
				for (String option : c.options) {
					w = Math.max(w, g.width(option, Fonts.SMALL_B) + g.dpf(26));
				}
				float total = Math.min(w * c.options.length + g.dpf(6), row.w() * 0.6F);
				Rect ctl = Widgets.settingRow(g, row, c.label, c.description, total);
				c.set(ui.segmented(id, ctl.inset(0, g.dpf(5)), c.options, c.index()));
			}
			case Setting.Text t -> {
				Rect ctl = Widgets.settingRow(g, row, t.label, t.description, Math.min(g.dpf(240), row.w() * 0.55F));
				t.set(ui.textField(id, ctl.inset(0, g.dpf(4)), t.text(), t.placeholder, t.maxLength));
			}
			case Setting.Color col -> {
				int n = Setting.Color.RAINBOW + 1;
				float cell = g.dpf(24);
				Rect ctl = Widgets.settingRow(g, row, col.label, col.description, cell * n);
				for (int i = 0; i < n; i++) {
					Rect sw = new Rect(ctl.x() + i * cell, ctl.cy() - cell / 2.0F, cell, cell);
					String sid = id + "#" + i;
					boolean hovered = ui.interact(sid, sw);
					if (ui.clicked(sid, sw)) {
						Ui.click();
						col.set(i);
					}
					if (hovered) {
						ui.tooltip(Setting.Color.NAMES[i]);
					}
					float hv = ui.hoverAnim(sid, hovered);
					boolean sel = col.get() == i;
					int c = i == Setting.Color.RAINBOW ? Setting.Color.rainbow(0.0F) : Setting.Color.PALETTE[i];
					float d = g.dpf(15 + 2 * hv);
					if (sel) {
						g.ring(sw.cx(), sw.cy(), g.dpf(22), Math.max(1, g.dp(2)), Theme.TEXT);
					}
					g.circle(sw.cx(), sw.cy(), d, c);
					if (i == Setting.Color.RAINBOW) {
						g.circle(sw.cx(), sw.cy(), d * 0.4F, Setting.Color.rainbow(0.5F));
					}
				}
			}
		}
	}
}
