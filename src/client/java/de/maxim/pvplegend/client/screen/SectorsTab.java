package de.maxim.pvplegend.client.screen;

import de.maxim.pvplegend.client.TrainingClient;
import de.maxim.pvplegend.client.content.Guides;
import de.maxim.pvplegend.client.content.Sectors;
import de.maxim.pvplegend.client.content.Videos;
import de.maxim.pvplegend.client.data.Stats;
import de.maxim.pvplegend.client.ui.Theme;
import de.maxim.pvplegend.client.ui.Ui;
import de.maxim.pvplegend.client.ui.UiContext;
import de.maxim.pvplegend.client.ui.UiFont;
import de.maxim.pvplegend.common.Difficulty;
import de.maxim.pvplegend.common.PvpMode;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** The game modes of the PvP tier lists, each with bot fights, drills, kit, tips, guides and videos. */
public final class SectorsTab extends Tab {
	private static final String[] OPPONENTS = {"1v1", "1v2", "1v3", "1v4", "1v5"};

	private @Nullable PvpMode open;

	SectorsTab(HubScreen hub) {
		super(hub);
	}

	@Override
	public String title() {
		return "Sektoren";
	}

	@Override
	public Item icon() {
		return Items.DIAMOND_SWORD;
	}

	@Override
	public String scrollKey() {
		return this.open == null ? "sectors" : "sector:" + this.open.name();
	}

	@Override
	public boolean back() {
		if (this.open != null) {
			this.open = null;
			this.hub.scrollTop();
			return true;
		}
		return false;
	}

	/** Opens a sector directly (e.g. from the start page). */
	public void open(PvpMode mode) {
		this.open = mode;
		this.hub.scrollTop();
	}

	@Override
	public int render(UiContext ui, int x, int y, int w) {
		return this.open == null ? this.grid(ui, x, y, w) : this.detail(ui, x, y, w, this.open);
	}

	// ------------------------------------------------------------------------------------------------------------
	// Overview
	// ------------------------------------------------------------------------------------------------------------

	private int grid(UiContext ui, int x, int y, int w) {
		GuiGraphicsExtractor g = ui.g();
		int top = y;
		y += Blocks.pageTitle(ui, x, y, w, "Sektoren", "Jeder Spielmodus aus den PvP-Tierlisten, mit eigenem Bot-Kampf, Drills, Tipps und Videos.");
		int cols = w >= 430 ? 3 : 2;
		int gap = 8;
		int cardW = (w - gap * (cols - 1)) / cols;
		int cardH = 66;
		PvpMode[] modes = PvpMode.values();
		for (int i = 0; i < modes.length; i++) {
			PvpMode mode = modes[i];
			int cx = x + (i % cols) * (cardW + gap);
			int cy = y + (i / cols) * (cardH + gap);
			if (!ui.visible(cx, cy, cardW, cardH)) {
				continue;
			}
			int accent = Theme.opaque(mode.color);
			float hover = ui.clickCard("sector#" + mode.name(), cx, cy, cardW, cardH, 8, accent, () -> this.open(mode));
			Ui.item(g, mode.icon(), cx + 10, cy + 10 - Math.round(hover), 16.0F);
			Ui.text(g, UiFont.TITLE, mode.label, cx + 33, cy + 13, Theme.TEXT);
			int score = Stats.get().tierScore(mode);
			if (score > 0) {
				String tier = Stats.tierName(score);
				int pw = UiFont.STRONG.width(tier) + 10;
				Ui.round(g, cx + cardW - pw - 8, cy + 10, pw, 13, 6, Theme.alpha(Theme.GOLD, 0.16F));
				Ui.text(g, UiFont.STRONG, tier, cx + cardW - pw - 3, cy + 13, Theme.GOLD);
			}
			List<FormattedCharSequence> lines = Ui.wrap(UiFont.BODY, mode.tagline, cardW - 20);
			for (int line = 0; line < Math.min(2, lines.size()); line++) {
				g.text(Ui.font(), lines.get(line), cx + 10, cy + 34 + line * 11, Theme.MUTED, false);
			}
		}
		y += ((modes.length + cols - 1) / cols) * (cardH + gap);
		y += 6;
		y += Ui.paragraph(g, UiFont.BODY, "Tiers (LT5 bis HT1) verdienst du mit Siegen gegen Bots: je schwerer und je mehr Gegner, desto höher. "
				+ "Crystal und Cart zählen über die Drills.", x, y, Math.min(w, Blocks.TEXT_WIDTH + 40), Blocks.LINE, Theme.FAINT);
		return y - top;
	}

	// ------------------------------------------------------------------------------------------------------------
	// Detail
	// ------------------------------------------------------------------------------------------------------------

	private int detail(UiContext ui, int x, int y, int w, PvpMode mode) {
		GuiGraphicsExtractor g = ui.g();
		Sectors.Info info = Sectors.of(mode);
		int accent = Theme.opaque(mode.color);
		int top = y;
		y += Blocks.back(ui, "sector#back", x, y, "Alle Sektoren", this::back);

		Ui.round(g, x, y, 36, 36, 8, Theme.alpha(accent, 0.14F));
		Ui.item(g, mode.icon(), x + 6, y + 6, 24.0F);
		Ui.text(g, UiFont.TITLE, mode.label, x + 48, y + 4, Theme.TEXT);
		int score = Stats.get().tierScore(mode);
		String tier = score > 0 ? "Dein Tier: " + Stats.tierName(score) : "Noch kein Tier";
		Ui.text(g, UiFont.BODY, tier, x + 48, y + 21, score > 0 ? Theme.GOLD : Theme.FAINT);
		y += 48;
		y += Ui.paragraph(g, UiFont.BODY, info.about(), x, y, Math.min(w, Blocks.TEXT_WIDTH + 40), Blocks.LINE, Theme.MUTED) + 16;

		String prefix = "sector." + mode.name().toLowerCase(Locale.ROOT);
		Difficulty difficulty = difficulty(prefix + ".difficulty");

		// bot fight
		if (mode.botFights) {
			y += Blocks.section(ui, x, y, w, "Bot-Kampf", "Bots mit dem " + mode.label + "-Kit greifen dich an. Gewinnst du, steigt dein Tier.");
			Blocks.Form form = new Blocks.Form(ui, x, y, w);
			int opponents = Math.clamp(choice(prefix + ".opponents", 1), 1, 5);
			int fy = form.row("Gegner");
			ui.segmented(prefix + "#opp", form.cx(), fy, Math.min(form.cw(), 260), 18, OPPONENTS, opponents - 1, null,
					index -> choose(prefix + ".opponents", index + 1));
			form.advance(18);
			fy = form.row("Stufe");
			form.advance(Blocks.difficulty(ui, prefix + "#diff", form.cx(), fy, form.cw(), difficulty, d -> chooseDifficulty(prefix + ".difficulty", d)));
			String key = "fight:" + mode.name().toLowerCase(Locale.ROOT) + ":" + opponents + ":" + difficulty.ordinal();
			Stats.Best best = Stats.get().best("fight", key, "time");
			String bestText = best == null ? null : "Bestzeit " + Stats.format(best.value, best.format);
			Blocks.serverStart(ui, prefix + "#fight", form.cx(), form.y(), "Kampf starten", bestText,
					() -> this.startAndClose(() -> {
						choose("fight.mode", mode.ordinal());
						TrainingClient.fight(mode, opponents, difficulty);
					}));
			y = form.y() + 20 + 24;
		} else {
			y += Blocks.section(ui, x, y, w, "Stufe", null);
			y += Blocks.difficulty(ui, prefix + "#diff", x, y, w, difficulty, d -> chooseDifficulty(prefix + ".difficulty", d)) + 8;
			y += Blocks.note(ui, x, y, w, "info", "Bots spielen kein " + mode.label + ". Trainier diesen Sektor mit den Drills unten.", Theme.CYAN) + 6;
		}

		// drills
		y += Blocks.section(ui, x, y, w, "Drills", "Ein Dummy steht vor dir, du trainierst eine Technik und bekommst am Ende deine Werte.");
		for (Sectors.Drill drill : info.drills()) {
			y += drillRow(ui, prefix + "#drill#" + drill.name(), x, y, w, drill, () -> this.startAndClose(
					() -> TrainingClient.drill(drill.name(), drill.usesKit() ? mode.name() : "", difficulty)));
		}
		y += 18;

		// kit
		y += Blocks.section(ui, x, y, w, "Kit", "Rüstet dich mit dem " + mode.label
				+ "-Kit aus. Dein eigenes Inventar ist sicher und kommt zurück, sobald du das Kit mit „Beenden“ ablegst.");
		boolean server = TrainingClient.available();
		ui.button(prefix + "#kit", x, y, 130, 20, "Kit ausrüsten", UiContext.Kind.SECONDARY, "check", server,
				() -> this.startAndClose(() -> TrainingClient.kit(mode)));
		y += 20 + 24;

		// tips
		y += Blocks.section(ui, x, y, w, "Tipps", null);
		y += Blocks.bullets(ui, x, y, w, info.tips(), accent) + 18;

		// guides
		y += Blocks.section(ui, x, y, w, "Passende Guides", null);
		int gx = x;
		for (String id : info.guides()) {
			Guides.Guide guide = Guides.byId(id);
			if (guide == null) {
				continue;
			}
			int gw = UiFont.STRONG.width(guide.title()) + 32;
			if (gx + gw > x + w) {
				gx = x;
				y += 24;
			}
			String chipId = prefix + "#guide#" + id;
			ui.clickable(chipId, gx, y, gw, 18, () -> {
				this.hub.select(HubScreen.KNOWLEDGE);
				this.hub.tab(HubScreen.KNOWLEDGE, KnowledgeTab.class).open(guide);
			});
			float hover = ui.hoverAnim(chipId);
			Ui.round(g, gx, y, gw, 18, 9, Theme.mix(Theme.RAISED, Theme.HOVER, hover));
			Ui.item(g, guide.icon(), gx + 4, y + 1, 16.0F);
			Ui.text(g, UiFont.STRONG, guide.title(), gx + 23, y + (18 - UiFont.STRONG.height() + 1) / 2, Theme.mix(Theme.MUTED, Theme.TEXT, hover));
			gx += gw + 6;
		}
		y += 18 + 22;

		// videos
		List<Videos.Video> videos = Videos.of(Videos.Topic.of(mode));
		if (!videos.isEmpty()) {
			y += Blocks.section(ui, x, y, w, "Videos", null);
			for (Videos.Video video : videos) {
				y += VideoRow.draw(ui, this.hub, prefix + "#video#" + video.id(), x, y, w, video);
			}
		}
		return y - top;
	}

	/** A drill with icon, name, description and a start button. Returns the row height. */
	static int drillRow(UiContext ui, String id, int x, int y, int w, Sectors.Drill drill, Runnable start) {
		GuiGraphicsExtractor g = ui.g();
		int h = 36;
		Ui.round(g, x, y, 28, 28, 6, Theme.RAISED);
		Ui.item(g, drill.icon, x + 6, y + 6, 16.0F);
		boolean server = TrainingClient.available();
		int buttonW = 76;
		ui.button(id, x + w - buttonW, y + 4, buttonW, 20, "Starten", UiContext.Kind.SECONDARY, "play", server, start);
		int textX = x + 38;
		int textW = w - buttonW - 10 - 38;
		Ui.text(g, UiFont.STRONG, drill.label, textX, y + 4, Theme.TEXT);
		Ui.text(g, UiFont.BODY, Ui.ellipsize(UiFont.BODY, drill.description, textW), textX, y + 16, Theme.MUTED);
		return h;
	}
}
