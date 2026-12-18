package maxim.training.client.screen.tabs;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.platform.FramerateLimitTracker;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import maxim.training.client.data.FpsMeter;
import maxim.training.client.data.FpsProfiles;
import maxim.training.client.data.FpsProfiles.Change;
import maxim.training.client.data.FpsProfiles.Profile;
import maxim.training.client.data.PerfMods;
import maxim.training.client.data.PerfMods.Mod;
import maxim.training.client.data.SystemCheck;
import maxim.training.client.screen.HubScreen;
import maxim.training.client.screen.Tab;
import maxim.training.client.screen.Widgets;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import org.jspecify.annotations.Nullable;

/** FPS and ping: live FPS, one-click profiles with exact undo, a system check, the network page, the best mods and PC tips. */
public class FpsTab extends Tab {
	private static final String[] SECTIONS = {"Boost", "System-Check", "Netzwerk", "FPS-Mods", "PC-Tipps"};

	record Tip(String icon, int color, String title, String text) {
	}

	private static final List<Tip> TIPS = List.of(
		new Tip("monitor", Theme.VIOLET, "Die richtige Grafikkarte",
			"Laptop mit NVIDIA oder AMD? Windows: Einstellungen > System > Anzeige > Grafik > Java (javaw.exe) > Hohe Leistung. Sonst läuft Minecraft "
				+ "auf der schwachen Onboard-Grafik."),
		new Tip("power", Theme.WARN, "Netzteil und Energiemodus",
			"Laptop immer am Netzteil zocken. Windows: Einstellungen > System > Netzbetrieb > Energiemodus > Beste Leistung."),
		new Tip("refresh", Theme.SKY, "Grafiktreiber aktuell halten",
			"Neue Treiber bringen oft FPS. Hol dir die NVIDIA App, AMD Software: Adrenalin oder den Intel-Treiberassistenten und aktualisiere."),
		new Tip("x", Theme.DANGER, "Hintergrund aufräumen",
			"Browser mit vielen Tabs, Downloads, Updates und Aufnahme-Programme fressen Leistung. Vor dem Zocken schließen."),
		new Tip("monitor", Theme.CYAN, "Volle Hz am Monitor",
			"144-Hz-Monitor? Prüfe unter Anzeige > Erweiterte Anzeige, dass wirklich 144 Hz eingestellt sind. Nimm ein DisplayPort-Kabel."),
		new Tip("gauge", Theme.SUCCESS, "Vollbild und Spielmodus",
			"F11 schaltet auf Vollbild, das spart oft etwas Input-Lag. Dazu in Windows: Einstellungen > Spielen > Spielmodus an."),
		new Tip("mouse", Theme.VIOLET, "Maus richtig einstellen",
			"Polling-Rate in der Maus-Software auf 1000 Hz. Nimm eine feste DPI wie 800 und stell den Rest mit dem Sens-Finder ein."),
		new Tip("layers", Theme.SKY, "Nicht zu viel RAM",
			"4 bis 6 GB reichen für PvP. Mehr macht Minecraft nicht schneller, sondern kann Ruckler bringen. Launcher: JVM-Argument -Xmx4G."),
		new Tip("flame", Theme.WARN, "Laptop kühl halten",
			"Heiße Laptops bremsen sich selbst. Auf den Tisch statt aufs Bett, Lüftungsschlitze frei lassen, ab und zu den Staub raus."),
		new Tip("sparkles", Theme.CYAN, "Shader nur zum Anschauen",
			"Shader kosten sehr viele FPS. Für PvP ohne Shader spielen, lieber ein schlichtes 16x-Texturpaket."));

	private static int section;
	private static Profile selected = Profile.PVP;

	public FpsTab() {
		super("fps", "FPS & Ping", "gauge");
	}

	@Override
	public String subtitle() {
		return "Mehr FPS, weniger Ruckler, besserer Ping";
	}

	@Override
	public void onShow() {
		SystemCheck.start();
	}

	@Override
	public String scrollKey() {
		return "fps:" + section;
	}

	@Override
	public float render(Ui ui, Gfx g, Rect area) {
		SystemCheck.start();
		float y = area.y();
		float segW = Math.min(area.w(), g.dpf(620));
		int picked = ui.segmented("fps:section", new Rect(area.x(), y, segW, g.dpf(34)), SECTIONS, section);
		if (picked != section) {
			section = picked;
			this.hub.pageChanged();
		}
		int problems = SystemCheck.problems();
		if (problems > 0) {
			// a red count on the System-Check segment
			float segment = segW / SECTIONS.length;
			float bx = area.x() + segment * 1.5F + g.width(SECTIONS[1], Fonts.SMALL_B) / 2.0F + g.dpf(13);
			g.circle(bx, y + g.dpf(17), g.dpf(16), Theme.DANGER);
			g.textCenter(String.valueOf(problems), Fonts.TINY, bx, y + g.dpf(17), 0xFFFFFFFF);
		}
		y += g.dpf(34) + g.dpf(18);
		Rect content = new Rect(area.x(), y, area.w(), area.h());
		float h = switch (section) {
			case 1 -> this.system(ui, g, content);
			case 2 -> NetworkPage.render(ui, g, content);
			case 3 -> this.mods(ui, g, content);
			case 4 -> tipCards(g, content, TIPS);
			default -> this.boost(ui, g, content);
		};
		return y + h - area.y();
	}

	// ------------------------------------------------------------------ boost

	private float boost(Ui ui, Gfx g, Rect area) {
		float gap = g.dpf(14);
		float y = area.y();
		float sideW = Math.min(g.dpf(300), area.w() * 0.38F);
		Rect live = new Rect(area.x(), y, area.w() - sideW - gap, g.dpf(158));
		Rect status = new Rect(live.right() + gap, y, sideW, live.h());
		this.live(g, live);
		this.status(ui, g, status);
		y += live.h() + gap;

		Rect[] cards = new Rect(area.x(), y, area.w(), g.dpf(146)).columns(3, gap);
		Profile[] profiles = Profile.values();
		Profile active = FpsProfiles.active();
		for (int i = 0; i < profiles.length; i++) {
			this.profileCard(ui, g, cards[i], profiles[i], profiles[i] == active);
		}
		y += g.dpf(146) + gap;
		y += this.details(ui, g, new Rect(area.x(), y, area.w(), 0.0F), selected, selected == active);
		return y - area.y();
	}

	private void live(Gfx g, Rect r) {
		Widgets.panel(g, r);
		float x = r.x() + g.dpf(22);
		int fps = FpsMeter.current();
		g.text("LIVE-FPS", Fonts.TINY, x, r.y() + g.dpf(26), Theme.TEXT_3);
		String num = String.valueOf(fps);
		int color = fps >= 120 ? Theme.SUCCESS : fps >= 60 ? Theme.WARN : Theme.DANGER;
		g.text(num, Fonts.STAT_BIG, x, r.y() + g.dpf(62), Theme.TEXT);
		g.text("FPS", Fonts.BODY_B, x + g.width(num, Fonts.STAT_BIG) + g.dpf(8), r.y() + g.dpf(66), color);
		float avg = FpsMeter.average(60);
		int low = FpsMeter.min(60);
		g.text(avg < 0 ? "Messe ..." : String.format(Locale.GERMAN, "Ø %.0f  ·  Tiefstwert %d", avg, low), Fonts.SMALL_B, x, r.y() + g.dpf(96),
			Theme.TEXT_2);
		String note = this.throttleNote();
		if (note != null) {
			g.paragraph(note, Fonts.SMALL, x, r.bottom() - g.dpf(46), r.w() * 0.42F - g.dpf(30), g.dpf(15), Theme.WARN);
		} else {
			g.text("Letzte 60 Sekunden", Fonts.SMALL, x, r.bottom() - g.dpf(24), Theme.TEXT_4);
		}

		// history as thin bars
		Rect chart = new Rect(r.x() + r.w() * 0.42F, r.y() + g.dpf(22), r.w() * 0.58F - g.dpf(22), r.h() - g.dpf(44));
		List<Integer> values = FpsMeter.values();
		int max = 60;
		for (int v : values) {
			max = Math.max(max, v);
		}
		float bw = chart.w() / 60.0F;
		g.rect(chart.x(), chart.bottom(), chart.w(), Math.max(1, g.dpf(1)), Theme.BORDER_SOFT);
		int offset = 60 - values.size();
		for (int i = 0; i < values.size(); i++) {
			int v = values.get(i);
			float bh = Math.max(g.dpf(2), chart.h() * v / (float) max);
			int c = v >= 120 ? Theme.SUCCESS : v >= 60 ? Theme.WARN : Theme.DANGER;
			float bx = chart.x() + (offset + i) * bw;
			g.round(bx + bw * 0.18F, chart.bottom() - bh, Math.max(1.0F, bw * 0.64F), bh, Math.min(g.dpf(2), bw * 0.3F), Theme.withAlpha(c, 200));
		}
		g.textRight(max + "", Fonts.TINY, chart.right(), chart.y() - g.dpf(2), Theme.TEXT_4);
	}

	private @Nullable String throttleNote() {
		Minecraft mc = Minecraft.getInstance();
		FramerateLimitTracker.FramerateThrottleReason reason = mc.getFramerateLimitTracker().getThrottleReason();
		return switch (reason) {
			case OUT_OF_LEVEL_MENU -> "Im Hauptmenü sind es höchstens 60 FPS. Echte Werte in einer Welt.";
			case SHORT_AFK, LONG_AFK -> "Gedrosselt, weil du eine Weile nichts gedrückt hast.";
			case WINDOW_ICONIFIED -> "Minecraft ist minimiert.";
			case NONE -> null;
		};
	}

	private void status(Ui ui, Gfx g, Rect r) {
		Widgets.panel(g, r);
		float x = r.x() + g.dpf(20);
		Profile active = FpsProfiles.active();
		g.text("AKTIVES PROFIL", Fonts.TINY, x, r.y() + g.dpf(26), Theme.TEXT_3);
		if (active != null) {
			g.iconC(active.icon, x + g.dpf(9), r.y() + g.dpf(54), g.dp(18), active.color);
			g.text(active.label, Fonts.H3, x + g.dpf(26), r.y() + g.dpf(54), Theme.TEXT);
		} else {
			g.text(FpsProfiles.canUndo() ? "Eigene Einstellungen" : "Noch keins", Fonts.H3, x, r.y() + g.dpf(54), Theme.TEXT_2);
		}
		FpsMeter.Comparison cmp = FpsMeter.comparison();
		float y = r.y() + g.dpf(84);
		if (cmp != null && !cmp.done()) {
			g.text("Messe den Unterschied ...", Fonts.SMALL_B, x, y, Theme.TEXT_2);
			ui.progress(new Rect(x, y + g.dpf(14), r.w() - g.dpf(40), g.dpf(5)), cmp.progress(), Theme.VIOLET, Theme.CYAN);
		} else if (cmp != null) {
			int gain = cmp.gainPercent();
			String line = String.format(Locale.GERMAN, "Vorher Ø %.0f  →  jetzt Ø %.0f", cmp.before(), cmp.after());
			g.text(g.ellipsize(line, Fonts.SMALL_B, r.w() - g.dpf(40)), Fonts.SMALL_B, x, y, Theme.TEXT_2);
			int c = gain > 2 ? Theme.SUCCESS : gain < -2 ? Theme.DANGER : Theme.TEXT_3;
			g.text((gain > 0 ? "+" : "") + gain + " % FPS", Fonts.BODY_B, x, y + g.dpf(20), c);
		} else {
			g.text(g.ellipsize("Wähle unten ein Profil. Danach misst", Fonts.SMALL, r.w() - g.dpf(40)), Fonts.SMALL, x, y, Theme.TEXT_3);
			g.text(g.ellipsize("die Mod, wie viel es gebracht hat.", Fonts.SMALL, r.w() - g.dpf(40)), Fonts.SMALL, x, y + g.dpf(16), Theme.TEXT_3);
		}
		if (FpsProfiles.canUndo()) {
			Rect undo = new Rect(x, r.bottom() - g.dpf(16) - g.dpf(30), r.w() - g.dpf(40), g.dpf(30));
			if (ui.button("fps:undo", undo, "Alles rückgängig", "undo", Ui.Kind.SECONDARY)) {
				this.hub.showDialog(new HubScreen.Dialog("Alles rückgängig machen?",
					"Stellt alle Grafik-Einstellungen wieder so ein, wie sie vor dem ersten Profil waren.", "undo", Theme.WARN, "Zurücksetzen",
					Ui.Kind.PRIMARY, () -> {
						FpsMeter.startCompare("Rückgängig");
						FpsProfiles.undo();
						this.hub.toast("Alles wieder wie vorher", "undo", Theme.SKY);
					}));
			}
		}
	}

	private void profileCard(Ui ui, Gfx g, Rect r, Profile profile, boolean active) {
		boolean[] click = new boolean[1];
		float hover = ui.card("fps:profile:" + profile.name(), r, click);
		if (click[0]) {
			selected = profile;
		}
		float s = ui.anim("fps:profile:" + profile.name(), 1, selected == profile ? 1.0F : 0.0F, 14.0F);
		g.round(r, g.dpf(16), Theme.mix(Theme.mix(Theme.CARD, Theme.CARD_HOVER, hover), Theme.mix(Theme.CARD, profile.color, 0.10F), s));
		g.border(r, g.dpf(16), Theme.mix(Theme.BORDER_SOFT, Theme.withAlpha(profile.color, 170), s));
		float x = r.x() + g.dpf(18);
		Rect tile = new Rect(x, r.y() + g.dpf(18), g.dpf(38), g.dpf(38));
		g.round(tile, g.dpf(11), Theme.withAlpha(profile.color, 40));
		g.iconC(profile.icon, tile.cx(), tile.cy(), g.dp(20), profile.color);
		g.text(profile.label, Fonts.H3, tile.right() + g.dpf(12), tile.cy() - g.dpf(1), Theme.TEXT);
		if (profile == Profile.PVP) {
			ui.chip(tile.right() + g.dpf(12) + g.width(profile.label, Fonts.H3) + g.dpf(10), tile.cy(), "Empfohlen", profile.color, false);
		}
		List<String> lines = TechniquesTab.clamp(g, profile.description, Fonts.SMALL, r.w() - g.dpf(36), 2);
		float ly = tile.bottom() + g.dpf(18);
		for (String line : lines) {
			g.text(line, Fonts.SMALL, x, ly, Theme.TEXT_2);
			ly += g.dpf(16);
		}
		String foot;
		int footColor;
		if (active) {
			foot = "Aktiv";
			footColor = Theme.SUCCESS;
			g.iconC("check", x + g.dpf(7), r.bottom() - g.dpf(20), g.dp(14), footColor);
			g.text(foot, Fonts.SMALL_B, x + g.dpf(20), r.bottom() - g.dpf(20), footColor);
		} else {
			int pending = FpsProfiles.pending(profile);
			foot = pending == 0 ? "Passt schon alles" : pending + (pending == 1 ? " Änderung" : " Änderungen");
			footColor = pending == 0 ? Theme.SUCCESS : Theme.TEXT_3;
			g.text(foot, Fonts.SMALL_B, x, r.bottom() - g.dpf(20), footColor);
		}
	}

	private float details(Ui ui, Gfx g, Rect top, Profile profile, boolean active) {
		Options options = Minecraft.getInstance().options;
		List<Change<?>> pending = new ArrayList<>();
		List<Change<?>> done = new ArrayList<>();
		for (Change<?> change : FpsProfiles.changes(profile)) {
			(change.active(options) ? done : pending).add(change);
		}
		List<Change<?>> all = new ArrayList<>(pending);
		all.addAll(done);
		float rowH = g.dpf(30);
		int cols = top.w() > g.dpf(760) ? 2 : 1;
		int rows = (all.size() + cols - 1) / cols;
		float head = g.dpf(64);
		float h = head + rows * rowH + g.dpf(18);
		Rect r = new Rect(top.x(), top.y(), top.w(), h);
		Widgets.panel(g, r);
		float x = r.x() + g.dpf(22);
		g.iconC(profile.icon, x + g.dpf(9), r.y() + g.dpf(30), g.dp(18), profile.color);
		g.text("Was „" + profile.label + "“ ändert", Fonts.H3, x + g.dpf(28), r.y() + g.dpf(30), Theme.TEXT);
		String label = pending.isEmpty() ? (active ? "Ist aktiv" : "Passt schon") : profile.label + "-Profil anwenden";
		float bw = g.width(label, Fonts.BODY_B) + g.dpf(62);
		Rect button = new Rect(r.right() - g.dpf(18) - bw, r.y() + g.dpf(14), bw, g.dpf(34));
		if (ui.button("fps:apply", button, label, pending.isEmpty() ? "check" : "zap", Ui.Kind.PRIMARY, !pending.isEmpty())) {
			FpsMeter.startCompare(profile.label);
			int changed = FpsProfiles.apply(profile);
			this.hub.toast(profile.label + "-Profil aktiv: " + changed + (changed == 1 ? " Einstellung" : " Einstellungen") + " geändert", "check",
				Theme.SUCCESS);
		}
		float colW = (r.w() - g.dpf(44) - (cols - 1) * g.dpf(24)) / cols;
		for (int i = 0; i < all.size(); i++) {
			Change<?> change = all.get(i);
			boolean ok = i >= pending.size();
			int col = i / rows;
			int row = i % rows;
			float cx = x + col * (colW + g.dpf(24));
			float cy = r.y() + head + row * rowH + rowH / 2.0F;
			if (row > 0) {
				g.rect(cx, cy - rowH / 2.0F, colW, Math.max(1, g.dpf(1)), Theme.withAlpha(Theme.BORDER_SOFT, 120));
			}
			g.text(g.ellipsize(change.name(), Fonts.SMALL_B, colW * 0.42F), Fonts.SMALL_B, cx, cy, ok ? Theme.TEXT_3 : Theme.TEXT);
			String target = change.target();
			float tw = g.width(target, Fonts.SMALL_B);
			if (ok) {
				g.iconC("check", cx + colW - tw - g.dpf(16), cy, g.dp(12), Theme.SUCCESS);
				g.textRight(target, Fonts.SMALL_B, cx + colW, cy, Theme.TEXT_3);
			} else {
				g.textRight(target, Fonts.SMALL_B, cx + colW, cy, Theme.mix(profile.color, 0xFFFFFFFF, 0.35F));
				float ax = cx + colW - tw - g.dpf(16);
				g.iconC("chev_right", ax, cy, g.dp(12), Theme.TEXT_4);
				String now = g.ellipsize(change.current(options), Fonts.SMALL, colW * 0.3F);
				g.textRight(now, Fonts.SMALL, ax - g.dpf(10), cy, Theme.TEXT_3);
			}
		}
		return h;
	}

	// ------------------------------------------------------------------ system check

	private float system(Ui ui, Gfx g, Rect area) {
		float y = area.y();
		List<SystemCheck.Row> rows = SystemCheck.rows();
		int problems = SystemCheck.problems();
		Rect head = new Rect(area.x(), y, area.w(), g.dpf(84));
		int color = problems == 0 ? Theme.SUCCESS : Theme.WARN;
		g.round(head, g.dpf(16), Theme.CARD);
		ui.pushClip(head.inset(g.dpf(1)));
		g.glow(head.x() + g.dpf(60), head.cy(), g.dpf(200), g.dpf(110), Theme.withAlpha(color, 30));
		ui.popClip();
		g.border(head, g.dpf(16), Theme.withAlpha(color, 70));
		Rect tile = new Rect(head.x() + g.dpf(20), head.cy() - g.dpf(22), g.dpf(44), g.dpf(44));
		g.round(tile, g.dpf(13), Theme.withAlpha(color, 40));
		g.iconC(problems == 0 ? "check" : "scan", tile.cx(), tile.cy(), g.dp(22), color);
		String title = !SystemCheck.ready() ? "Dein PC wird geprüft ..."
			: problems == 0 ? "Alles top eingestellt!" : problems == 1 ? "1 Sache kannst du verbessern" : problems + " Sachen kannst du verbessern";
		g.text(title, Fonts.H2, tile.right() + g.dpf(16), head.cy() - g.dpf(9), Theme.TEXT);
		g.text("Grafik, Speicher, Monitor, Strom, Verbindung und Mods", Fonts.SMALL, tile.right() + g.dpf(16), head.cy() + g.dpf(13), Theme.TEXT_3);
		y += head.h() + g.dpf(14);

		for (SystemCheck.Row row : rows) {
			float textW = area.w() - g.dpf(22 + 40 + 16) - g.dpf(row.action() == SystemCheck.Action.NONE ? 130 : 250);
			float hintH = g.paragraphHeight(row.hint(), Fonts.SMALL, textW, g.dpf(16));
			Rect r = new Rect(area.x(), y, area.w(), Math.max(g.dpf(68), g.dpf(62) + hintH));
			boolean hovered = ui.interact("fps:sys:" + row.label(), r);
			float hov = ui.hoverAnim("fps:sys:" + row.label(), hovered);
			g.round(r, g.dpf(14), Theme.mix(Theme.CARD, Theme.CARD_HOVER, hov * 0.6F));
			g.border(r, g.dpf(14), row.level() == SystemCheck.Level.BAD ? Theme.withAlpha(Theme.DANGER, 110) : Theme.BORDER_SOFT);
			Rect box = new Rect(r.x() + g.dpf(18), r.y() + g.dpf(14), g.dpf(40), g.dpf(40));
			g.round(box, g.dpf(11), Theme.withAlpha(row.level().color, 34));
			g.iconC(row.icon(), box.cx(), box.cy(), g.dp(20), row.level().color);
			float tx = box.right() + g.dpf(16);
			g.text(row.label().toUpperCase(Locale.ROOT), Fonts.TINY, tx, r.y() + g.dpf(20), Theme.TEXT_3);
			g.text(g.ellipsize(row.value(), Fonts.BODY_B, textW), Fonts.BODY_B, tx, r.y() + g.dpf(37), Theme.TEXT);
			g.paragraph(row.hint(), Fonts.SMALL, tx, r.y() + g.dpf(48), textW, g.dpf(16), Theme.TEXT_3);
			String chip = switch (row.level()) {
				case GOOD -> "Top";
				case INFO -> "Info";
				case WARN -> "Tipp";
				case BAD -> "Problem";
			};
			float cw = g.width(chip, Fonts.SMALL_B) + g.dpf(22);
			float chipX = r.right() - g.dpf(18) - cw;
			ui.chip(chipX, r.y() + g.dpf(28), chip, row.level().color, row.level() == SystemCheck.Level.BAD);
			if (row.action() != SystemCheck.Action.NONE) {
				String label = row.action() == SystemCheck.Action.MODS ? "Zu den FPS-Mods" : "Beheben";
				float bw = g.width(label, Fonts.SMALL_B) + g.dpf(44);
				Rect fix = new Rect(chipX - g.dpf(12) - bw, r.y() + g.dpf(14), bw, g.dpf(28));
				if (ui.button("fps:sys:fix:" + row.label(), fix, label, row.action() == SystemCheck.Action.MODS ? "chev_right" : "zap", Ui.Kind.SECONDARY)) {
					if (row.action() == SystemCheck.Action.MODS) {
						section = 3;
						this.hub.pageChanged();
					} else {
						FpsMeter.startCompare("VSync aus");
						FpsProfiles.fixLimits();
						this.hub.toast("VSync aus, FPS unbegrenzt", "check", Theme.SUCCESS);
					}
				}
			}
			y += r.h() + g.dpf(10);
		}
		return y - area.y();
	}

	// ------------------------------------------------------------------ mods

	private float mods(Ui ui, Gfx g, Rect area) {
		float y = area.y();
		Rect head = new Rect(area.x(), y, area.w(), g.dpf(96));
		Widgets.panel(g, head);
		float x = head.x() + g.dpf(22);
		g.icon("rocket", x, head.y() + g.dpf(30) - g.dpf(9), g.dp(18), Theme.VIOLET);
		g.text("Beste Mods für deinen PC", Fonts.H3, x + g.dpf(28), head.y() + g.dpf(30), Theme.TEXT);
		int installed = PerfMods.installedCount();
		g.text(installed + " von " + PerfMods.ALL.size() + " installiert  ·  alle geprüft für Minecraft 26.4", Fonts.SMALL, x, head.y() + g.dpf(58),
			Theme.TEXT_3);
		ui.progress(new Rect(x, head.y() + g.dpf(74), Math.min(g.dpf(260), head.w() * 0.35F), g.dpf(5)), installed / (float) PerfMods.ALL.size(),
			Theme.VIOLET, Theme.CYAN);
		// actions on the right
		List<Mod> missing = PerfMods.missingEssentials();
		float bx = head.right() - g.dpf(18);
		Rect folder = new Rect(bx - g.dpf(36), head.y() + g.dpf(18), g.dpf(36), g.dpf(36));
		if (ui.iconButton("fps:mods:folder", folder, "layers", Theme.TEXT_2, "mods-Ordner öffnen")) {
			Blaze3D.openPath(PerfMods.modsDir());
		}
		if (!missing.isEmpty()) {
			String label = "FPS-Paket installieren";
			float bw = g.width(label, Fonts.BODY_B) + g.dpf(62);
			Rect pack = new Rect(folder.x() - g.dpf(10) - bw, head.y() + g.dpf(18), bw, g.dpf(36));
			if (ui.button("fps:mods:pack", pack, label, "zap", Ui.Kind.PRIMARY, !PerfMods.busy())) {
				StringBuilder names = new StringBuilder();
				for (int i = 0; i < missing.size(); i++) {
					names.append(i == 0 ? "" : i == missing.size() - 1 ? " und " : ", ").append(missing.get(i).name());
				}
				this.hub.showDialog(new HubScreen.Dialog("FPS-Paket installieren?",
					"Lädt " + names + " von Modrinth in deinen mods-Ordner. Aktiv nach dem nächsten Start von Minecraft.", "zap", Theme.VIOLET,
					"Installieren", Ui.Kind.PRIMARY, () -> PerfMods.install(missing)));
			}
		}
		y += head.h() + g.dpf(12);

		int waiting = PerfMods.waiting();
		if (waiting > 0) {
			Widgets.notice(g, new Rect(area.x(), y, area.w(), g.dpf(40)), "refresh", Theme.SKY,
				waiting == 1 ? "1 Mod ist heruntergeladen. Nach einem Neustart von Minecraft ist sie aktiv."
					: waiting + " Mods sind heruntergeladen. Nach einem Neustart von Minecraft sind sie aktiv.");
			y += g.dpf(40) + g.dpf(12);
		}

		for (Mod mod : PerfMods.ALL) {
			y += this.modRow(ui, g, new Rect(area.x(), y, area.w(), g.dpf(76)), mod) + g.dpf(10);
		}
		return y - area.y();
	}

	private float modRow(Ui ui, Gfx g, Rect r, Mod mod) {
		PerfMods.State state = PerfMods.state(mod);
		boolean hovered = ui.interact("fps:mod:" + mod.id(), r);
		float hov = ui.hoverAnim("fps:mod:" + mod.id(), hovered);
		g.round(r, g.dpf(14), Theme.mix(Theme.CARD, Theme.CARD_HOVER, hov * 0.6F));
		g.border(r, g.dpf(14), state == PerfMods.State.INSTALLED ? Theme.withAlpha(Theme.SUCCESS, 70) : Theme.BORDER_SOFT);
		Rect box = new Rect(r.x() + g.dpf(18), r.cy() - g.dpf(20), g.dpf(40), g.dpf(40));
		int color = switch (mod.impact()) {
			case HIGH -> Theme.VIOLET;
			case MEDIUM -> Theme.CYAN;
			case LOW -> Theme.SKY;
			case COMFORT -> Theme.TEXT_3;
		};
		g.round(box, g.dpf(11), Theme.withAlpha(color, 34));
		g.iconC(mod.icon(), box.cx(), box.cy(), g.dp(20), color);
		float tx = box.right() + g.dpf(16);
		float right = r.right() - g.dpf(18) - g.dpf(36) - g.dpf(10) - g.dpf(150);
		g.text(mod.name(), Fonts.BODY_B, tx, r.y() + g.dpf(24), Theme.TEXT);
		float cx = tx + g.width(mod.name(), Fonts.BODY_B) + g.dpf(12);
		// impact bars
		if (mod.impact().bars > 0) {
			for (int i = 0; i < 3; i++) {
				float bh = g.dpf(5 + i * 3);
				g.round(cx + i * g.dpf(6), r.y() + g.dpf(29) - bh, g.dpf(4), bh, g.dpf(1.5F), i < mod.impact().bars ? color : Theme.withAlpha(Theme.TEXT_4, 90));
			}
			cx += g.dpf(24);
		}
		g.text(mod.impact().bars > 0 ? "FPS: " + mod.impact().label : mod.impact().label, Fonts.TINY, cx, r.y() + g.dpf(24), Theme.TEXT_3);
		String what = mod.what();
		if (mod.requires() != null && state != PerfMods.State.INSTALLED) {
			Mod needed = PerfMods.byId(mod.requires());
			if (needed != null && PerfMods.state(needed) != PerfMods.State.INSTALLED) {
				what = "Braucht " + needed.name() + " (wird mitinstalliert). " + what;
			}
		}
		List<String> lines = TechniquesTab.clamp(g, what, Fonts.SMALL, right - tx, 2);
		float ly = r.y() + g.dpf(44);
		for (String line : lines) {
			g.text(line, Fonts.SMALL, tx, ly, Theme.TEXT_2);
			ly += g.dpf(15);
		}

		Rect link = new Rect(r.right() - g.dpf(18) - g.dpf(36), r.cy() - g.dpf(18), g.dpf(36), g.dpf(36));
		if (ui.iconButton("fps:mod:link:" + mod.id(), link, "external", Theme.TEXT_2, "Auf Modrinth ansehen")) {
			ConfirmLinkScreen.confirmLinkNow(this.hub, URI.create(mod.url()));
		}
		Rect action = new Rect(link.x() - g.dpf(10) - g.dpf(150), r.cy() - g.dpf(18), g.dpf(150), g.dpf(36));
		switch (state) {
			case INSTALLED -> this.stateChip(g, action, "check", "Installiert", Theme.SUCCESS);
			case DOWNLOADED -> this.stateChip(g, action, "refresh", "Nach Neustart", Theme.SKY);
			case INSTALLING -> {
				double t = (System.currentTimeMillis() % 1400L) / 1400.0 * Math.PI * 2.0;
				float sweep = 0.15F + 0.7F * (float) (0.5 - 0.5 * Math.cos(t));
				g.round(action, g.dpf(10), Theme.INPUT);
				g.arc(action.x() + g.dpf(22), action.cy(), g.dpf(7), g.dpf(2.2F), sweep, Theme.withAlpha(Theme.VIOLET, 50), Theme.VIOLET);
				g.text("Lädt ...", Fonts.SMALL_B, action.x() + g.dpf(38), action.cy(), Theme.TEXT_2);
			}
			case FAILED, MISSING -> {
				boolean failed = state == PerfMods.State.FAILED;
				if (ui.button("fps:mod:install:" + mod.id(), action, failed ? "Nochmal" : "Installieren", failed ? "refresh" : "plus",
					Ui.Kind.SECONDARY, !PerfMods.busy())) {
					this.hub.showDialog(new HubScreen.Dialog(mod.name() + " installieren?",
						"Lädt " + mod.name() + " von Modrinth in deinen mods-Ordner. Aktiv nach dem nächsten Start von Minecraft.", "plus", Theme.VIOLET,
						"Installieren", Ui.Kind.PRIMARY, () -> PerfMods.install(List.of(mod))));
				}
				String error = PerfMods.error(mod);
				if (failed && error != null && hovered) {
					ui.tooltip("Fehler: " + error);
				}
			}
		}
		return r.h();
	}

	private void stateChip(Gfx g, Rect r, String icon, String label, int color) {
		g.round(r, g.dpf(10), Theme.withAlpha(color, 26));
		g.border(r, g.dpf(10), Theme.withAlpha(color, 80));
		float w = g.dpf(20) + g.width(label, Fonts.SMALL_B);
		float x = r.cx() - w / 2.0F;
		g.iconC(icon, x + g.dpf(7), r.cy(), g.dp(14), color);
		g.text(label, Fonts.SMALL_B, x + g.dpf(20), r.cy(), Theme.mix(color, 0xFFFFFFFF, 0.4F));
	}

	// ------------------------------------------------------------------ tips

	/** Tip cards in two columns (one on narrow screens); returns their height. */
	static float tipCards(Gfx g, Rect area, List<Tip> tips) {
		int cols = area.w() > g.dpf(700) ? 2 : 1;
		float gap = g.dpf(12);
		float cw = (area.w() - gap * (cols - 1)) / cols;
		float y = area.y();
		for (int i = 0; i < tips.size(); i += cols) {
			float rowH = 0.0F;
			for (int c = 0; c < cols && i + c < tips.size(); c++) {
				Tip tip = tips.get(i + c);
				rowH = Math.max(rowH, g.dpf(62) + g.paragraphHeight(tip.text, Fonts.SMALL, cw - g.dpf(86), g.dpf(16)));
			}
			for (int c = 0; c < cols && i + c < tips.size(); c++) {
				Tip tip = tips.get(i + c);
				Rect r = new Rect(area.x() + c * (cw + gap), y, cw, rowH);
				Widgets.panel(g, r);
				Rect box = new Rect(r.x() + g.dpf(18), r.y() + g.dpf(18), g.dpf(38), g.dpf(38));
				g.round(box, g.dpf(11), Theme.withAlpha(tip.color, 34));
				g.iconC(tip.icon, box.cx(), box.cy(), g.dp(19), tip.color);
				float tx = box.right() + g.dpf(14);
				g.text(tip.title, Fonts.BODY_B, tx, r.y() + g.dpf(28), Theme.TEXT);
				g.paragraph(tip.text, Fonts.SMALL, tx, r.y() + g.dpf(42), r.right() - g.dpf(18) - tx, g.dpf(16), Theme.TEXT_2);
			}
			y += rowH + gap;
		}
		return y - area.y();
	}
}
