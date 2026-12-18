package de.maxim.pvplegend.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import de.maxim.pvplegend.client.ClientState;
import de.maxim.pvplegend.client.data.Stats;
import de.maxim.pvplegend.client.trainer.Sounds;
import de.maxim.pvplegend.client.ui.Anim;
import de.maxim.pvplegend.client.ui.Theme;
import de.maxim.pvplegend.client.ui.Ui;
import de.maxim.pvplegend.client.ui.UiContext;
import de.maxim.pvplegend.client.ui.UiFont;
import de.maxim.pvplegend.net.SessionResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

/** Shown after every training: the headline, a coaching tip, all numbers with personal records, and what's next. */
public final class ResultScreen extends Screen {
	private static final int ROW = 19;

	private final SessionResult result;
	private final Set<String> records;
	private final UiContext ui = new UiContext();
	private final @Nullable Runnable repeat;
	private final @Nullable String undoLabel;
	private @Nullable Runnable undo;
	private final long opened = System.currentTimeMillis();
	private boolean announced;

	private record Action(String id, String label, UiContext.Kind kind, @Nullable String icon, Runnable run) {
	}

	public ResultScreen(SessionResult result, Set<String> records) {
		super(Component.literal(result.headline()));
		this.result = result;
		this.records = records;
		this.repeat = ClientState.repeat();
		this.undoLabel = ClientState.undoLabel();
		this.undo = ClientState.takeUndo();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		this.extractBlurredBackground(g);
		g.fillGradient(0, 0, this.width, this.height, 0x90100C18, 0xC8100C18);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		if (!this.announced) {
			this.announced = true;
			if (!this.records.isEmpty()) {
				Sounds.play(Holder.direct(SoundEvents.PLAYER_LEVELUP), 1.0F, 0.45F);
			} else if (this.result.success()) {
				Sounds.play(Holder.direct(SoundEvents.EXPERIENCE_ORB_PICKUP), 0.8F, 0.4F);
			} else {
				Sounds.play(SoundEvents.NOTE_BLOCK_BASS, 0.7F, 0.4F);
			}
		}
		UiContext ui = this.ui;
		ui.begin(g);
		int w = Math.min(340, this.width - 24);
		int pad = 16;
		int inner = w - pad * 2;
		int headlineH = Ui.paragraphHeight(UiFont.TITLE, this.result.headline(), inner, 14);
		int detailH = this.result.detail().isEmpty() ? 0 : Ui.paragraphHeight(UiFont.BODY, this.result.detail(), inner, 11) + 10;
		List<Action> actions = this.actions();
		int buttonRows = actions.size() > 2 && inner < 300 ? 2 : 1;
		int buttonsH = buttonRows * 20 + (buttonRows - 1) * 6;
		int statsH = this.result.stats().size() * ROW;
		int fixed = pad + 24 + 10 + headlineH + 8 + detailH + 6 + 14 + buttonsH + pad;
		int maxH = this.height - 24;
		int statsView = Math.min(statsH, Math.max(ROW * 2, maxH - fixed));
		int h = fixed + statsView;
		int x = (this.width - w) / 2;
		int y = (this.height - h) / 2;

		float pop = Anim.easeOutCubic(Anim.progress(this.opened, System.currentTimeMillis(), 220L));
		g.pose().pushMatrix();
		g.pose().translate(this.width / 2.0F, this.height / 2.0F);
		g.pose().scale(0.96F + 0.04F * pop, 0.96F + 0.04F * pop);
		g.pose().translate(-this.width / 2.0F, -this.height / 2.0F);

		Ui.shadow(g, x, y, w, h, 20, 0.55F);
		Ui.round(g, x, y, w, h, 10, Theme.BG);
		Ui.outline(g, x, y, w, h, 10, Theme.alpha(Theme.LINE, 0.8F));
		ui.hover("card", x, y, w, h);

		int cy = y + pad;
		int accent = this.result.success() ? Theme.GREEN : Theme.RED;
		Ui.circle(g, x + pad + 11, cy + 11, 11, Theme.alpha(accent, 0.18F));
		Ui.icon(g, this.result.success() ? "check" : "close", x + pad + 5, cy + 5, 12, accent);
		Ui.text(g, UiFont.STRONG, Labels.category(this.result.category()), x + pad + 30, cy + 3, Labels.color(this.result.category()));
		Ui.text(g, UiFont.BODY, this.result.success() ? "Geschafft" : "Nicht geschafft", x + pad + 30, cy + 14, Theme.MUTED);
		cy += 24 + 10;
		Ui.paragraph(g, UiFont.TITLE, this.result.headline(), x + pad, cy, inner, 14, Theme.TEXT);
		cy += headlineH + 8;
		if (detailH > 0) {
			Ui.paragraph(g, UiFont.BODY, this.result.detail(), x + pad, cy, inner, 11, Theme.MUTED);
			cy += detailH;
		}
		cy += 6;

		if (statsH > 0) {
			int offset = ui.beginScroll("stats", x + pad - 4, cy, inner + 8, statsView);
			int ry = cy - offset;
			for (SessionResult.Stat stat : this.result.stats()) {
				this.statRow(ui, x + pad, ry, inner, stat);
				ry += ROW;
			}
			ui.endScroll("stats", x + pad - 4, cy, inner + 8, statsView, statsH);
			cy += statsView;
		}
		cy += 14;

		int perRow = buttonRows == 1 ? actions.size() : (actions.size() + 1) / 2;
		for (int i = 0; i < actions.size(); i++) {
			int row = i / perRow;
			int col = i % perRow;
			int inRow = Math.min(perRow, actions.size() - row * perRow);
			int bw = (inner - (inRow - 1) * 6) / inRow;
			Action action = actions.get(i);
			ui.button(action.id, x + pad + col * (bw + 6), cy + row * 26, bw, 20, action.label, action.kind, action.icon, true, action.run);
		}
		g.pose().popMatrix();
		ui.end();
	}

	private void statRow(UiContext ui, int x, int y, int w, SessionResult.Stat stat) {
		GuiGraphicsExtractor g = ui.g();
		boolean record = this.records.contains(stat.id());
		String value = Stats.format(stat.value(), stat.format());
		int ty = y + (ROW - UiFont.STRONG.height()) / 2;
		int valueW = UiFont.STRONG.width(value);
		Ui.textRight(g, UiFont.STRONG, value, x + w, ty, record ? Theme.GOLD : Theme.TEXT);
		int left = x + w - valueW - 8;
		if (record) {
			String badge = "Neuer Rekord";
			int bw = UiFont.STRONG.width(badge) + 10;
			Ui.round(g, left - bw, y + 3, bw, 13, 6, Theme.alpha(Theme.GOLD, 0.16F));
			float sweep = (System.currentTimeMillis() - this.opened - 300L) / 1100.0F;
			Ui.shimmerText(g, UiFont.STRONG, badge, left - bw + 5, y + 6, Theme.GOLD, sweep);
			left -= bw + 6;
		} else if (stat.record()) {
			Stats.Best best = Stats.get().best(this.result.category(), this.result.key(), stat.id());
			if (best != null) {
				String text = "Best " + Stats.format(best.value, best.format);
				Ui.textRight(g, UiFont.BODY, text, left, ty, Theme.FAINT);
				left -= UiFont.BODY.width(text) + 6;
			}
		}
		Ui.text(g, UiFont.BODY, Ui.ellipsize(UiFont.BODY, stat.label(), left - x - 4), x, ty, Theme.MUTED);
		g.fill(x, y + ROW - 1, x + w, y + ROW, Theme.alpha(Theme.LINE, 0.4F));
	}

	private List<Action> actions() {
		List<Action> actions = new ArrayList<>();
		if (this.repeat != null) {
			Runnable again = this.repeat;
			actions.add(new Action("again", "Nochmal", UiContext.Kind.PRIMARY, "play", () -> {
				this.onClose();
				again.run();
			}));
		}
		if (this.undo != null && this.undoLabel != null) {
			actions.add(new Action("undo", this.undoLabel, UiContext.Kind.SECONDARY, "back", () -> {
				Runnable action = this.undo;
				this.undo = null;
				if (action != null) {
					action.run();
				}
			}));
		}
		actions.add(new Action("menu", "Menü", UiContext.Kind.SECONDARY, null, this::openMenu));
		actions.add(new Action("close", "Schließen", UiContext.Kind.GHOST, null, this::onClose));
		return actions;
	}

	private void openMenu() {
		this.minecraft.gui.setScreen(new HubScreen(StartTab.tabFor(this.result.category())));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return this.ui.mouseClicked(event.x(), event.y(), event.isLeftMouse());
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
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if ((key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER || key == InputConstants.KEY_SPACE) && this.repeat != null) {
			UiContext.click();
			Runnable again = this.repeat;
			this.onClose();
			again.run();
			return true;
		}
		if (key == InputConstants.KEY_M) {
			this.openMenu();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
