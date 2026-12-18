package de.maxim.pvplegend.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import de.maxim.pvplegend.PvpLegend;
import de.maxim.pvplegend.client.ClientState;
import de.maxim.pvplegend.client.Keys;
import de.maxim.pvplegend.client.TrainingClient;
import de.maxim.pvplegend.client.data.Config;
import de.maxim.pvplegend.client.data.Stats;
import de.maxim.pvplegend.client.trainer.ClientTrainer;
import de.maxim.pvplegend.client.trainer.Trainers;
import de.maxim.pvplegend.client.ui.Theme;
import de.maxim.pvplegend.client.ui.Ui;
import de.maxim.pvplegend.client.ui.UiContext;
import de.maxim.pvplegend.client.ui.UiFont;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * The PvP Legend hub: one window with a sidebar of pages. Everything is drawn with {@link UiContext}, so the
 * screen itself only lays out the frame and forwards input.
 */
public final class HubScreen extends Screen {
	public static final int START = 0;
	public static final int SECTORS = 1;
	public static final int AIM = 2;
	public static final int HOTBAR = 3;
	public static final int BOTS = 4;
	public static final int SKILLS = 5;
	public static final int KNOWLEDGE = 6;
	public static final int VIDEOS = 7;
	public static final int FPS = 8;
	public static final int STATS = 9;
	public static final int SETTINGS = 10;

	private static final Identifier LOGO = PvpLegend.id("icon.png");
	private static final int MAX_W = 760;
	private static final int MAX_H = 440;

	private final UiContext ui = new UiContext();
	private final List<Tab> tabs = new ArrayList<>();
	private int current;
	private final long openedAt = System.currentTimeMillis();
	private int contentX;
	private int contentY;
	private int contentW;
	private int contentH;

	public HubScreen() {
		this(START);
	}

	public HubScreen(int tab) {
		super(Component.literal("PvP Legend"));
		this.tabs.add(new StartTab(this));
		this.tabs.add(new SectorsTab(this));
		this.tabs.add(new AimTab(this));
		this.tabs.add(new HotbarTab(this));
		this.tabs.add(new BotsTab(this));
		this.tabs.add(new SkillsTab(this));
		this.tabs.add(new KnowledgeTab(this));
		this.tabs.add(new VideosTab(this));
		this.tabs.add(new FpsTab(this));
		this.tabs.add(new StatsTab(this));
		this.tabs.add(new SettingsTab(this));
		this.current = Math.clamp(tab, 0, this.tabs.size() - 1);
		this.tabs.get(this.current).onShow();
	}

	public long openedAt() {
		return this.openedAt;
	}

	public UiContext ui() {
		return this.ui;
	}

	@SuppressWarnings("unchecked")
	public <T extends Tab> T tab(int index, Class<T> type) {
		return (T) this.tabs.get(index);
	}

	/** Switches to another page. */
	public void select(int index) {
		if (index == this.current || index < 0 || index >= this.tabs.size()) {
			return;
		}
		this.current = index;
		this.ui.unfocus();
		this.ui.resetAnim("page#");
		Tab tab = this.tabs.get(index);
		tab.onShow();
		this.ui.resetScroll(tab.scrollKey());
		Config.get().tab = index;
	}

	/** Closes the hub, then runs the action (starting a training). */
	public void closeAndRun(Runnable action) {
		this.onClose();
		action.run();
	}

	/** Scroll position back to the top, e.g. after opening a sub-page. */
	public void scrollTop() {
		this.ui.resetScroll(this.tabs.get(this.current).scrollKey());
		this.ui.resetAnim("page#");
	}

	public int contentWidth() {
		return this.contentW;
	}

	public int contentHeight() {
		return this.contentH;
	}

	// ------------------------------------------------------------------------------------------------------------
	// Rendering
	// ------------------------------------------------------------------------------------------------------------

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		this.extractBlurredBackground(g);
		g.fillGradient(0, 0, this.width, this.height, 0xA0100C18, 0xD8100C18);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		UiContext ui = this.ui;
		ui.begin(g);
		int margin = this.width < 520 || this.height < 300 ? 6 : 14;
		int w = Math.min(this.width - margin * 2, MAX_W);
		int h = Math.min(this.height - margin * 2, MAX_H);
		int x = (this.width - w) / 2;
		int y = (this.height - h) / 2;
		boolean compact = w < 540;
		int sideW = compact ? 36 : 128;

		Ui.shadow(g, x, y, w, h, 22, 0.55F);
		Ui.round(g, x, y, w, h, 10, Theme.BG);
		Ui.outline(g, x, y, w, h, 10, Theme.alpha(Theme.LINE, 0.8F));
		// blocks clicks from falling through to anything behind the window
		ui.hover("window", x, y, w, h);

		this.sidebar(ui, x, y, sideW, h, compact);
		g.fill(x + sideW, y + 10, x + sideW + 1, y + h - 10, Theme.alpha(Theme.LINE, 0.7F));

		int cx = x + sideW + 1;
		int cw = w - sideW - 1;
		int top = y;
		String running = runningTitle();
		if (running != null) {
			top += this.runningBar(ui, cx + 12, y + 10, cw - 24 - 22, running) + 10;
		}
		ui.iconButton("close", x + w - 24, y + 8, 16, "close", "Schließen (Esc)", Theme.MUTED, this::onClose);

		int pad = cw < 380 ? 12 : 18;
		this.contentX = cx;
		this.contentY = top;
		this.contentW = cw;
		this.contentH = y + h - top;
		Tab tab = this.tabs.get(this.current);
		String key = tab.scrollKey();
		int offset = ui.beginScroll(key, cx, top + 1, cw - 2, y + h - top - 2);
		float enter = ui.animFrom("page#" + key, 0.0F, 1.0F, 16.0F);
		int slide = Math.round((1.0F - enter) * 6.0F);
		int contentTop = top + (running == null ? pad + 4 : 4);
		int height = tab.render(ui, cx + pad, contentTop - offset + slide, cw - pad * 2 - (running == null ? 18 : 0));
		ui.endScroll(key, cx, top + 1, cw - 2, y + h - top - 2, height + (contentTop - top) + pad);
		ui.end();
	}

	private void sidebar(UiContext ui, int x, int y, int w, int h, boolean compact) {
		GuiGraphicsExtractor g = ui.g();
		int top = y + 10;
		// header: logo + name
		if (compact) {
			g.blit(GuiPipeline.TEXTURED, LOGO, x + (w - 18) / 2, top, 0.0F, 0.0F, 18, 18, 256, 256, 256, 256, 0xFFFFFFFF);
		} else {
			g.blit(GuiPipeline.TEXTURED, LOGO, x + 12, top, 0.0F, 0.0F, 18, 18, 256, 256, 256, 256, 0xFFFFFFFF);
			Ui.text(g, UiFont.STRONG, "PvP Legend", x + 36, top + 6, Theme.TEXT);
		}
		int footerH = compact ? 26 : 34;
		int listTop = top + 28;
		int listBottom = y + h - footerH - 6;
		int itemH = Math.clamp((listBottom - listTop) / this.tabs.size(), 14, 22);
		for (int i = 0; i < this.tabs.size(); i++) {
			Tab tab = this.tabs.get(i);
			int iy = listTop + i * itemH;
			String id = "side#" + i;
			final int index = i;
			boolean hot = ui.clickable(id, x + 6, iy, w - 12, itemH - 1, () -> this.select(index));
			float hover = ui.hoverAnim(id);
			float selected = ui.anim(id + "#sel", i == this.current ? 1.0F : 0.0F, 18.0F);
			if (selected > 0.01F || hover > 0.01F) {
				int fill = Theme.mix(Theme.alpha(Theme.HOVER, hover * 0.6F), Theme.RAISED, selected);
				Ui.round(g, x + 6, iy, w - 12, itemH - 1, 5, fill);
			}
			if (selected > 0.01F) {
				int barH = Math.round((itemH - 9) * selected);
				Ui.round(g, x + 6, iy + (itemH - 1 - barH) / 2, 2, barH, 1, Theme.VIOLET);
			}
			int iconY = iy + (itemH - 1 - 16) / 2;
			if (compact) {
				Ui.item(g, tab.icon(), x + (w - 16) / 2, iconY, 16.0F);
				if (hot) {
					ui.tooltip(tab.title() + (i < 10 ? "  (" + (i == 9 ? 0 : i + 1) + ")" : ""));
				}
			} else {
				Ui.item(g, tab.icon(), x + 13, iconY, 16.0F);
				int color = Theme.mix(Theme.mix(Theme.MUTED, Theme.TEXT, hover), Theme.TEXT, selected);
				int ty = iy + (itemH - 1 - UiFont.STRONG.height()) / 2;
				Ui.text(g, UiFont.STRONG, tab.title(), x + 35, ty, color);
				if (hover > 0.05F && i < 10) {
					Ui.textRight(g, UiFont.BODY, String.valueOf(i == 9 ? 0 : i + 1), x + w - 14, ty, Theme.alpha(Theme.FAINT, hover));
				}
			}
		}
		// footer: who is training and the best tier, opens the statistics
		int fy = y + h - footerH - 4;
		String name = Config.get().name;
		String tier = Stats.tierName(Stats.get().bestTierScore());
		boolean hot = ui.clickable("profile", x + 6, fy, w - 12, footerH, () -> this.select(STATS));
		float hover = ui.hoverAnim("profile");
		Ui.round(g, x + 6, fy, w - 12, footerH, 6, Theme.alpha(Theme.HOVER, hover * 0.6F));
		if (compact) {
			Ui.icon(g, "crown", x + (w - 12) / 2, fy + (footerH - 12) / 2, 12, Theme.GOLD);
			if (hot) {
				ui.tooltip(name + ": bester Tier " + tier);
			}
		} else {
			Ui.icon(g, "crown", x + 13, fy + (footerH - 12) / 2, 12, Theme.GOLD);
			Ui.text(g, UiFont.STRONG, Ui.ellipsize(UiFont.STRONG, name, w - 60), x + 32, fy + 7, Theme.TEXT);
			Ui.text(g, UiFont.BODY, "Bester Tier " + tier, x + 32, fy + 19, Theme.MUTED);
		}
	}

	/** Slim bar shown while a training runs. Returns its height. */
	private int runningBar(UiContext ui, int x, int y, int w, String title) {
		GuiGraphicsExtractor g = ui.g();
		int h = 22;
		Ui.round(g, x, y, w, h, 6, Theme.alpha(Theme.RED, 0.12F));
		float pulse = (float) (0.5 + 0.5 * Math.sin((System.currentTimeMillis() - this.openedAt) / 260.0));
		Ui.circle(g, x + 11, y + h / 2, 3, Theme.alpha(Theme.RED, 0.55F + 0.45F * pulse));
		int buttonW = 70;
		String label = Ui.ellipsize(UiFont.STRONG, "Läuft: " + title, w - buttonW - 34);
		Ui.text(g, UiFont.STRONG, label, x + 21, y + (h - UiFont.STRONG.height() + 1) / 2, Theme.TEXT);
		ui.button("running#stop", x + w - buttonW - 3, y + 3, buttonW, h - 6, "Beenden", UiContext.Kind.DANGER, "stop", true, () -> {
			if (Trainers.running()) {
				Trainers.cancel();
			} else {
				TrainingClient.stop();
			}
		});
		return h;
	}

	/** Title of the running training, or null. */
	private static @Nullable String runningTitle() {
		ClientTrainer trainer = Trainers.active();
		if (trainer != null) {
			return trainer.title();
		}
		if (ClientState.serverTraining()) {
			String title = ClientState.hud().title();
			return title.isEmpty() ? "Training" : title;
		}
		return null;
	}

	// ------------------------------------------------------------------------------------------------------------
	// Input
	// ------------------------------------------------------------------------------------------------------------

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (this.ui.mouseClicked(event.x(), event.y(), event.isLeftMouse())) {
			return true;
		}
		if (event.isRightMouse() || event.isMouse4()) {
			return this.tabs.get(this.current).back();
		}
		return false;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		return this.ui.mouseReleased();
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		return this.ui.mouseDragged(event.x(), event.y());
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		return this.ui.mouseScrolled(x, y, scrollY);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		return this.ui.charTyped(event.codepoint());
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (this.ui.typing()) {
			return this.ui.textKey(key);
		}
		if (key == InputConstants.KEY_ESCAPE || key == InputConstants.KEY_BACKSPACE) {
			if (this.tabs.get(this.current).back()) {
				return true;
			}
			if (key == InputConstants.KEY_ESCAPE) {
				this.onClose();
				return true;
			}
			return false;
		}
		if (key >= InputConstants.KEY_1 && key <= InputConstants.KEY_0 && !event.hasControlDown()) {
			this.select(key == InputConstants.KEY_0 ? 9 : key - InputConstants.KEY_1);
			return true;
		}
		if (key == InputConstants.KEY_TAB) {
			int n = this.tabs.size();
			this.select(Math.floorMod(this.current + (event.hasShiftDown() ? -1 : 1), n));
			return true;
		}
		if (key == InputConstants.KEY_DOWN || key == InputConstants.KEY_UP) {
			this.ui.mouseScrolled(this.contentX + 4, this.contentY + 4, key == InputConstants.KEY_DOWN ? -1.0 : 1.0);
			return true;
		}
		if (Keys.OPEN_HUB.matches(event)) {
			this.onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		Config.get().save();
		super.onClose();
	}

	@Override
	public boolean isPauseScreen() {
		return true;
	}
}
