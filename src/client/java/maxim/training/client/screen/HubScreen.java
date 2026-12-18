package maxim.training.client.screen;

import java.util.ArrayList;
import java.util.List;
import maxim.training.client.MaximTrainingClient;
import maxim.training.client.config.ModConfig;
import maxim.training.client.config.Rank;
import maxim.training.client.config.Stats;
import maxim.training.client.screen.tabs.AimTab;
import maxim.training.client.screen.tabs.DrillsTab;
import maxim.training.client.screen.tabs.FpsTab;
import maxim.training.client.screen.tabs.ModsTab;
import maxim.training.client.screen.tabs.HotbarTab;
import maxim.training.client.screen.tabs.SectorsTab;
import maxim.training.client.screen.tabs.SettingsTab;
import maxim.training.client.screen.tabs.StartTab;
import maxim.training.client.screen.tabs.StatsTab;
import maxim.training.client.screen.tabs.TechniquesTab;
import maxim.training.client.screen.tabs.VideosTab;
import maxim.training.client.ui.Anim;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** The main menu of Maxim Training ("Hallo Maxim"). */
public class HubScreen extends UiScreen {
	private static final float DESIGN_W = 1120.0F;
	private static final float DESIGN_H = 680.0F;
	private static String lastTab = "start";
	/** The greeting intro plays once per game start. */
	private static boolean introPlayed;

	private final List<Tab> tabs = new ArrayList<>();
	private Tab current;
	private long tabSince;
	private long introAt = -1;
	private @Nullable Dialog dialog;
	private long dialogAt;
	private final List<Toast> toasts = new ArrayList<>();
	private boolean closing;
	/** Screen to go back to (the mod list when opened from Mod Menu), null when opened in game. */
	private @Nullable Screen parent;

	public HubScreen() {
		this(lastTab);
	}

	/** Opened from another screen, for example Mod Menu's mod list: closing goes back there. */
	public static HubScreen from(@Nullable Screen parent) {
		HubScreen screen = new HubScreen();
		screen.parent = parent;
		return screen;
	}

	public HubScreen(String tab) {
		super(Component.literal("Maxim Training"));
		this.add(new StartTab());
		this.add(new AimTab());
		this.add(new HotbarTab());
		this.add(new SectorsTab());
		this.add(new DrillsTab());
		this.add(new TechniquesTab());
		this.add(new VideosTab());
		this.add(new ModsTab());
		this.add(new FpsTab());
		this.add(new StatsTab());
		this.add(new SettingsTab());
		this.current = this.tabs.getFirst();
		for (Tab t : this.tabs) {
			if (t.id.equals(tab)) {
				this.current = t;
			}
		}
	}

	private void add(Tab tab) {
		tab.attach(this);
		this.tabs.add(tab);
	}

	@Override
	protected void firstInit() {
		this.tabSince = this.openedAt;
		this.current.onShow();
		if (!introPlayed && ModConfig.get().animations) {
			introPlayed = true;
			this.introAt = this.openedAt;
		}
	}

	// ------------------------------------------------------------------ navigation

	public void open(String tabId) {
		for (Tab t : this.tabs) {
			if (t.id.equals(tabId)) {
				this.select(t);
				return;
			}
		}
	}

	private void select(Tab tab) {
		if (tab == this.current) {
			return;
		}
		this.current = tab;
		this.tabSince = System.currentTimeMillis();
		lastTab = tab.id;
		this.ui.clearFocus();
		tab.onShow();
	}

	/** Restarts the content fade (used by tabs when they switch to a sub page). */
	public void pageChanged() {
		this.tabSince = System.currentTimeMillis();
		this.ui.clearFocus();
	}

	public Ui ui() {
		return this.ui;
	}

	public void showDialog(Dialog dialog) {
		this.dialog = dialog;
		this.dialogAt = System.currentTimeMillis();
	}

	public void toast(String text, String icon, int color) {
		this.toasts.add(new Toast(text, icon, color, System.currentTimeMillis()));
		if (this.toasts.size() > 3) {
			this.toasts.removeFirst();
		}
	}

	/** Closes the menu (used before starting a training). */
	public void closeMenu() {
		this.closing = true;
		this.onClose();
	}

	@Override
	public void onClose() {
		ModConfig.get().save();
		if (this.parent != null && !this.closing) {
			this.minecraft.gui.setScreen(this.parent);
		} else {
			// starting a training always goes straight back into the game
			super.onClose();
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ------------------------------------------------------------------ input

	private boolean introRunning() {
		return this.introAt >= 0 && System.currentTimeMillis() - this.introAt < INTRO_MS;
	}

	private void skipIntro() {
		this.introAt = System.currentTimeMillis() - INTRO_MS + 260;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (this.introRunning()) {
			this.skipIntro();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (this.introRunning()) {
			this.skipIntro();
			return true;
		}
		if (this.ui.keyPressed(event)) {
			return true;
		}
		if (event.isEscape() && this.dialog != null) {
			this.dialog = null;
			return true;
		}
		if (event.isEscape() && this.current.back() != null) {
			this.current.back().run();
			return true;
		}
		if (MaximTrainingClient.openMenu.matches(event)) {
			this.onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	// ------------------------------------------------------------------ rendering

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		if (ModConfig.get().blur && this.minecraft.level != null) {
			graphics.blurBeforeThisStratum();
		}
		float t = Anim.easeOutCubic(Anim.progress(System.currentTimeMillis(), this.openedAt, 260));
		int alpha = Math.round((this.minecraft.level == null ? 235 : 150) * t);
		graphics.fill(0, 0, this.width, this.height, Theme.withAlpha(0x05060A, alpha));
	}

	@Override
	protected float uiScale(Gfx g) {
		ModConfig cfg = ModConfig.get();
		float sizeFactor = cfg.uiSize == 0 ? 0.88F : cfg.uiSize == 2 ? 1.12F : 1.0F;
		float fit = Math.min(g.width * 0.95F / DESIGN_W, g.height * 0.93F / DESIGN_H);
		return Math.clamp(fit * sizeFactor, 0.6F, 4.0F);
	}

	@Override
	protected void draw(Gfx g) {
		long now = this.ui.now;
		float open = ModConfig.get().animations ? Anim.easeOutCubic(Anim.progress(now, this.openedAt, 420)) : 1.0F;
		float pw = Math.min(g.dpf(DESIGN_W), g.width - g.dpf(16));
		float ph = Math.min(g.dpf(DESIGN_H), g.height - g.dpf(16));
		Rect panel = new Rect((g.width - pw) / 2.0F, (g.height - ph) / 2.0F + g.dpf(18) * (1.0F - open), pw, ph);
		float radius = g.dpf(18);

		g.shadow(panel, 2, Theme.withAlpha(0x000000, Math.round(170 * open)));
		g.round(panel, radius, Theme.PANEL);
		// soft colour accents behind the content
		Rect content = new Rect(panel.x() + g.dpf(SIDEBAR_W), panel.y(), panel.w() - g.dpf(SIDEBAR_W), panel.h());
		this.ui.pushClip(panel.inset(g.dpf(2)));
		g.glow(content.right() - g.dpf(140), content.y() + g.dpf(20), g.dpf(380), g.dpf(260), Theme.withAlpha(Theme.VIOLET, 26));
		g.glow(content.x() + g.dpf(120), content.bottom() + g.dpf(30), g.dpf(420), g.dpf(220), Theme.withAlpha(Theme.CYAN, 14));
		this.ui.popClip();

		this.drawSidebar(g, panel, radius);
		this.drawContent(g, content);
		g.border(panel, radius, Theme.BORDER);

		if (this.dialog != null) {
			this.drawDialog(g);
		}
		this.drawToasts(g);
		if (this.introAt >= 0) {
			this.drawIntro(g, now);
		}
	}

	private static final float SIDEBAR_W = 232.0F;

	private void drawSidebar(Gfx g, Rect panel, float radius) {
		Rect side = new Rect(panel.x(), panel.y(), g.dpf(SIDEBAR_W), panel.h());
		g.round(side.x(), side.y(), side.w(), side.h(), radius, 0, radius, 0, Theme.SIDEBAR);
		g.rect(side.right() - 1, side.y(), 1, side.h(), Theme.BORDER_SOFT);

		// brand
		float bx = side.x() + g.dpf(20);
		float by = side.y() + g.dpf(22);
		int logo = g.dp(38);
		g.glow(bx + logo / 2.0F, by + logo / 2.0F, logo * 1.3F, logo * 1.3F, Theme.withAlpha(Theme.VIOLET, 60));
		g.logo(bx, by, logo, 0xFFFFFFFF);
		g.text("Maxim", Fonts.H3, bx + logo + g.dpf(11), by + g.dpf(12), Theme.TEXT);
		g.text("TRAINING", Fonts.CAPTION, bx + logo + g.dpf(11), by + g.dpf(28), Theme.TEXT_3);

		// navigation
		float y = by + logo + g.dpf(26);
		String[][] sections = {
			{"TRAINING", "start", "aim", "hotbar", "sectors", "drills", "stats"},
			{"WISSEN", "techniques", "videos"},
			{"CLIENT", "mods", "fps", "settings"}
		};
		int items = 0;
		for (String[] section : sections) {
			items += section.length - 1;
		}
		// the items share the room above the profile card; at most 36 dp each
		float room = side.bottom() - g.dpf(84) - g.dpf(12) - y - sections.length * g.dpf(30);
		float itemH = Math.clamp(room / items - g.dpf(2), g.dpf(28), g.dpf(36));
		for (String[] section : sections) {
			g.text(section[0], Fonts.TINY, side.x() + g.dpf(24), y + g.dpf(8), Theme.TEXT_4);
			y += g.dpf(20);
			for (int i = 1; i < section.length; i++) {
				Tab tab = this.byId(section[i]);
				if (tab == null) {
					continue;
				}
				Rect item = new Rect(side.x() + g.dpf(12), y, side.w() - g.dpf(24), itemH);
				this.navItem(g, tab, item);
				y += itemH + g.dpf(2);
			}
			y += g.dpf(10);
		}

		// profile card
		Rect card = new Rect(side.x() + g.dpf(12), side.bottom() - g.dpf(84), side.w() - g.dpf(24), g.dpf(72));
		this.profileCard(g, card);
	}

	private void navItem(Gfx g, Tab tab, Rect r) {
		boolean active = tab == this.current;
		boolean hovered = this.ui.interact("nav:" + tab.id, r);
		if (this.ui.clicked("nav:" + tab.id, r)) {
			Ui.click();
			this.select(tab);
		}
		float h = this.ui.hoverAnim("nav:" + tab.id, hovered);
		float a = this.ui.anim("nav:" + tab.id, 1, active ? 1.0F : 0.0F, 14.0F);
		float radius = g.dpf(10);
		if (a > 0.01F) {
			g.round(r, radius, Theme.withAlpha(Theme.CARD_ACTIVE, Math.round(255 * a)));
			g.border(r, radius, Theme.withAlpha(Theme.VIOLET, Math.round(60 * a)));
			float barH = r.h() * 0.5F * a;
			g.round(r.x(), r.cy() - barH / 2.0F, g.dpf(3), barH, g.dpf(1.5F), Theme.VIOLET);
		}
		if (h > 0.01F && !active) {
			g.round(r, radius, Theme.withAlpha(0xFFFFFF, Math.round(12 * h)));
		}
		int iconColor = Theme.mix(Theme.mix(Theme.TEXT_3, Theme.TEXT_2, h), 0xFFA78BFA, a);
		int textColor = Theme.mix(Theme.mix(Theme.TEXT_2, Theme.TEXT, h), Theme.TEXT, a);
		int icon = g.dp(17);
		g.icon(tab.icon, r.x() + g.dpf(14), r.cy() - icon / 2.0F, icon, iconColor);
		g.text(tab.label, Fonts.BODY, r.x() + g.dpf(14) + icon + g.dpf(12), r.cy(), textColor);
	}

	private void profileCard(Gfx g, Rect r) {
		Stats stats = Stats.get();
		Rank rank = stats.rank();
		boolean[] click = new boolean[1];
		float h = this.ui.card("profile", r, click);
		if (click[0]) {
			this.open("stats");
		}
		g.round(r, g.dpf(12), Theme.mix(Theme.CARD, Theme.CARD_HOVER, h));
		g.border(r, g.dpf(12), Theme.BORDER_SOFT);
		float av = g.dpf(38);
		float ax = r.x() + g.dpf(12);
		float ay = r.y() + g.dpf(12);
		g.glow(ax + av / 2.0F, ay + av / 2.0F, av, av, Theme.withAlpha(Theme.VIOLET, 50));
		g.circle(ax + av / 2.0F, ay + av / 2.0F, av, Theme.VIOLET);
		g.ring(ax + av / 2.0F, ay + av / 2.0F, av, 1, 0x30FFFFFF);
		String name = ModConfig.get().name;
		g.textCenter(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(), Fonts.H3, ax + av / 2.0F, ay + av / 2.0F, 0xFFFFFFFF);
		float tx = ax + av + g.dpf(10);
		float maxW = r.right() - tx - g.dpf(12);
		g.text(g.ellipsize(name, Fonts.BODY_B, maxW), Fonts.BODY_B, tx, ay + g.dpf(10), Theme.TEXT);
		int ic = g.dp(12);
		g.icon(rank.icon, tx, ay + g.dpf(26) - ic / 2.0F, ic, rank.color);
		g.text(rank.label, Fonts.SMALL_B, tx + ic + g.dpf(5), ay + g.dpf(26), rank.color);
		Rect bar = new Rect(r.x() + g.dpf(12), r.bottom() - g.dpf(14), r.w() - g.dpf(24), g.dpf(4));
		this.ui.progress(bar, rank.progress(stats.xp), Theme.withAlpha(rank.color, 200), rank.color);
	}

	private void drawContent(Gfx g, Rect content) {
		float pad = g.dpf(32);
		// header
		Rect header = new Rect(content.x() + pad, content.y() + g.dpf(24), content.w() - pad * 2, g.dpf(58));
		Runnable back = this.current.back();
		float tx = header.x();
		if (back != null) {
			Rect b = new Rect(tx, header.y() + g.dpf(4), g.dpf(32), g.dpf(32));
			if (this.ui.iconButton("hdr:back", b, "chev_left", Theme.TEXT_2, "Zurück")) {
				back.run();
			}
			tx += g.dpf(42);
		}
		g.textTop(this.current.title(), Fonts.H1, tx, header.y() + g.dpf(6), Theme.TEXT);
		String sub = this.current.subtitle();
		if (!sub.isEmpty()) {
			g.text(g.ellipsize(sub, Fonts.BODY, header.w() - (tx - header.x()) - g.dpf(220)), Fonts.BODY, tx, header.y() + g.dpf(48), Theme.TEXT_2);
		}
		// right side: status and close
		Rect close = new Rect(header.right() - g.dpf(34), header.y() + g.dpf(2), g.dpf(34), g.dpf(34));
		if (this.ui.iconButton("hdr:close", close, "x", Theme.TEXT_2, "Schließen (Esc)")) {
			this.onClose();
		}
		boolean server = MaximTrainingClient.serverDrills();
		String status = server ? "Arena bereit" : "Client-Modus";
		int statusColor = server ? Theme.SUCCESS : Theme.WARN;
		float sw = g.width(status, Fonts.SMALL_B) + g.dpf(30);
		Rect st = new Rect(close.x() - sw - g.dpf(12), close.cy() - g.dpf(14), sw, g.dpf(28));
		boolean stHover = this.ui.interact("hdr:status", st);
		g.round(st, g.dpf(14), Theme.withAlpha(statusColor, 26));
		g.border(st, g.dpf(14), Theme.withAlpha(statusColor, 70));
		g.circle(st.x() + g.dpf(13), st.cy(), g.dpf(7), statusColor);
		g.text(status, Fonts.SMALL_B, st.x() + g.dpf(22), st.cy(), Theme.mix(statusColor, 0xFFFFFFFF, 0.4F));
		if (stHover) {
			this.ui.tooltip(server
				? "Diese Welt kann Arenen bauen: Bot-Kämpfe, Parkour, MLG, Bogen und Schild-Drills laufen hier."
				: "Aim-Lab, Hotbar-Trainer, Tracking-Bots, FPS-Boost und Guides gehen überall. Für Arena-Drills im Einzelspieler spielen (oder als OP auf einem Server mit dieser Mod).");
		}

		// separator
		float sepY = header.bottom() + g.dpf(14);
		g.rect(content.x() + pad, sepY, content.w() - pad * 2, 1, Theme.BORDER_SOFT);

		// scrolling body
		Rect view = new Rect(content.x(), sepY + 1, content.w() - g.dpf(4), content.bottom() - sepY - 1 - g.dpf(4));
		String key = "tab:" + this.current.scrollKey();
		float offset = this.ui.beginScroll(key, view);
		float slide = ModConfig.get().animations ? (1.0F - Anim.easeOutCubic(Anim.progress(this.ui.now, this.tabSince, 300))) : 0.0F;
		Rect area = new Rect(content.x() + pad, view.y() + g.dpf(22) - offset + g.dpf(14) * slide, content.w() - pad * 2, 0);
		float height = this.current.render(this.ui, g, area);
		// content fade: the panel colour fades out over freshly shown content
		if (slide > 0.0F) {
			g.rect(view.x(), view.y(), view.w(), view.h(), Theme.withAlpha(Theme.PANEL, Math.round(255 * slide)));
		}
		this.ui.endScroll(key, view, height + g.dpf(48));
		// fade at the top edge of the scroll area
		g.gradientV(view.x(), view.y(), view.w(), g.dpf(10), Theme.withAlpha(Theme.PANEL, offset > 1 ? 220 : 0), Theme.withAlpha(Theme.PANEL, 0));
	}

	private @Nullable Tab byId(String id) {
		for (Tab t : this.tabs) {
			if (t.id.equals(id)) {
				return t;
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ dialog

	/** A modal confirmation. */
	public record Dialog(String title, String text, String icon, int color, String confirm, Ui.Kind confirmKind, @Nullable Runnable onConfirm) {
	}

	private void drawDialog(Gfx g) {
		Dialog d = this.dialog;
		if (d == null) {
			return;
		}
		this.ui.blockBelow("dialog:block");
		float t = Anim.easeOutCubic(Anim.progress(this.ui.now, this.dialogAt, 220));
		g.rect(0, 0, g.width, g.height, Theme.withAlpha(0x000000, Math.round(130 * t)));
		float w = g.dpf(420);
		float textH = g.paragraphHeight(d.text(), Fonts.BODY, w - g.dpf(56), g.dpf(20));
		float h = g.dpf(150) + textH;
		Rect r = Rect.centered(g.width / 2.0F, g.height / 2.0F + g.dpf(10) * (1 - t), w, h);
		g.shadow(r, 2, 0xB0000000);
		g.round(r, g.dpf(16), Theme.PANEL_2);
		g.border(r, g.dpf(16), Theme.BORDER);
		float ic = g.dpf(40);
		g.round(r.x() + g.dpf(28), r.y() + g.dpf(26), ic, ic, g.dpf(11), Theme.withAlpha(d.color(), 40));
		g.iconC(d.icon(), r.x() + g.dpf(28) + ic / 2.0F, r.y() + g.dpf(26) + ic / 2.0F, g.dp(20), d.color());
		g.text(d.title(), Fonts.H2, r.x() + g.dpf(28) + ic + g.dpf(14), r.y() + g.dpf(26) + ic / 2.0F, Theme.TEXT);
		g.paragraph(d.text(), Fonts.BODY, r.x() + g.dpf(28), r.y() + g.dpf(80), w - g.dpf(56), g.dpf(20), Theme.TEXT_2);
		Rect buttons = new Rect(r.x() + g.dpf(28), r.bottom() - g.dpf(62), w - g.dpf(56), g.dpf(38));
		Rect[] cols = buttons.columns(2, g.dpf(10));
		if (this.ui.button("dialog:cancel", cols[0], "Abbrechen", null, Ui.Kind.SECONDARY)) {
			this.dialog = null;
		}
		if (this.ui.button("dialog:ok", cols[1], d.confirm(), null, d.confirmKind())) {
			this.dialog = null;
			if (d.onConfirm() != null) {
				d.onConfirm().run();
			}
		}
	}

	// ------------------------------------------------------------------ toasts

	private record Toast(String text, String icon, int color, long time) {
	}

	private void drawToasts(Gfx g) {
		long now = this.ui.now;
		this.toasts.removeIf(t -> now - t.time > 3200);
		float y = g.height - g.dpf(24);
		for (int i = this.toasts.size() - 1; i >= 0; i--) {
			Toast t = this.toasts.get(i);
			float in = Anim.easeOutBack(Anim.progress(now, t.time, 320));
			float out = Anim.progress(now, t.time + 2800, 400);
			float w = g.width(t.text, Fonts.BODY_B) + g.dpf(62);
			float h = g.dpf(46);
			float x = g.width - w - g.dpf(24) + (1.0F - in) * g.dpf(40) + out * (w + g.dpf(40));
			y -= h;
			Rect r = new Rect(x, y, w, h);
			g.shadow(r, 1, 0x90000000);
			g.round(r, g.dpf(12), Theme.PANEL_2);
			g.border(r, g.dpf(12), Theme.withAlpha(t.color, 90));
			g.iconC(t.icon, r.x() + g.dpf(24), r.cy(), g.dp(18), t.color);
			g.text(t.text, Fonts.BODY_B, r.x() + g.dpf(44), r.cy(), Theme.TEXT);
			y -= g.dpf(10);
		}
	}

	// ------------------------------------------------------------------ intro

	private static final long INTRO_MS = 1850;

	private void drawIntro(Gfx g, long now) {
		long t = now - this.introAt;
		if (t >= INTRO_MS) {
			this.introAt = -1;
			return;
		}
		this.ui.blockBelow("intro:block");
		float fadeOut = Anim.progress(now, this.introAt + INTRO_MS - 420, 420);
		int bgAlpha = Math.round(255 * (1.0F - Anim.easeInOutCubic(fadeOut)));
		g.rect(0, 0, g.width, g.height, Theme.withAlpha(Theme.BG, bgAlpha));
		float cx = g.width / 2.0F;
		float cy = g.height / 2.0F;
		float textAlpha = 1.0F - fadeOut;
		// logo pop
		float lp = Anim.easeOutBack(Anim.progress(now, this.introAt, 520));
		int logo = g.dp(84);
		float ly = cy - g.dpf(70) - (1.0F - lp) * g.dpf(16);
		g.glow(cx, ly, g.dpf(170) * lp, g.dpf(170) * lp, Theme.withAlpha(Theme.VIOLET, Math.round(90 * textAlpha)));
		g.logo(cx - logo / 2.0F, ly - logo / 2.0F, logo, Theme.withAlpha(0xFFFFFF, Math.round(255 * Math.min(1.0F, lp) * textAlpha)));
		// "Hallo <Name>" letter by letter
		String hello = "Hallo " + ModConfig.get().name;
		Fonts.Style style = Fonts.DISPLAY.withSize(46);
		float total = g.width(hello, style);
		float x = cx - total / 2.0F;
		float baseY = cy + g.dpf(26);
		for (int i = 0; i < hello.length(); i++) {
			String ch = hello.substring(i, i + 1);
			float lt = Anim.easeOutCubic(Anim.progress(now, this.introAt + 260 + i * 45L, 380));
			int color = i >= 6 ? Theme.brand((i - 6) / (float) Math.max(1, hello.length() - 7)) : Theme.TEXT;
			if (i >= 6) {
				color = Theme.mix(color, 0xFFFFFFFF, 0.25F);
			}
			g.text(ch, style, x, baseY + (1.0F - lt) * g.dpf(14), Theme.fade(color, lt * textAlpha));
			x += g.width(ch, style);
		}
		float st = Anim.easeOutCubic(Anim.progress(now, this.introAt + 760, 420));
		g.textCenter("Bereit, eine PvP-Legende zu werden?", Fonts.H3, cx, cy + g.dpf(74), Theme.fade(Theme.TEXT_2, st * textAlpha));
	}
}
