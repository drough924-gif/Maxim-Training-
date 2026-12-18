package de.maxim.pvplegend.client.screen;

import de.maxim.pvplegend.client.TrainingClient;
import de.maxim.pvplegend.client.data.Config;
import de.maxim.pvplegend.client.data.Stats;
import de.maxim.pvplegend.client.trainer.AimEngine;
import de.maxim.pvplegend.client.trainer.AimTrainer;
import de.maxim.pvplegend.client.trainer.HotbarTrainer;
import de.maxim.pvplegend.client.trainer.Trainers;
import de.maxim.pvplegend.client.ui.Theme;
import de.maxim.pvplegend.client.ui.Ui;
import de.maxim.pvplegend.client.ui.UiContext;
import de.maxim.pvplegend.client.ui.UiFont;
import de.maxim.pvplegend.common.Difficulty;
import de.maxim.pvplegend.common.PvpMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** The first page: the greeting, today's training plan and the latest results. */
public final class StartTab extends Tab {
	private static final long SWEEP = 1300L;

	private long sweepStart;

	private record Step(String title, String detail, boolean done, boolean enabled, Runnable action) {
	}

	StartTab(HubScreen hub) {
		super(hub);
	}

	@Override
	public String title() {
		return "Start";
	}

	@Override
	public Item icon() {
		return Items.NETHER_STAR;
	}

	@Override
	public void onShow() {
		this.sweepStart = System.currentTimeMillis() + 250L;
	}

	@Override
	public int render(UiContext ui, int x, int y, int w) {
		GuiGraphicsExtractor g = ui.g();
		Stats stats = Stats.get();
		int top = y;

		// the greeting: the one loud moment of the hub
		String greeting = "Hallo " + Config.get().name + "!";
		int greetingW = UiFont.DISPLAY.width(greeting);
		int greetingH = UiFont.DISPLAY.height();
		long now = System.currentTimeMillis();
		if (ui.hover("greeting", x, y - 4, greetingW, greetingH + 8) && now - this.sweepStart > SWEEP + 400L) {
			this.sweepStart = now;
		}
		Ui.glow(g, x + greetingW / 2, y + greetingH / 2, Math.max(60, greetingW / 2 + 30), Theme.alpha(Theme.VIOLET, 0.09F));
		float sweep = (now - this.sweepStart) / (float) SWEEP;
		Ui.shimmerText(g, UiFont.DISPLAY, greeting, x, y, Theme.TEXT, sweep);
		y += greetingH + 12;

		y += Ui.paragraph(g, UiFont.BODY, this.subtitle(stats), x, y, Math.min(w, Blocks.TEXT_WIDTH + 40), Blocks.LINE, Theme.MUTED) + 10;

		int chipX = x;
		int streak = stats.currentStreak();
		chipX += chip(ui, chipX, y, "flame", streak == 1 ? "1 Tag Serie" : streak + " Tage Serie", stats.trainedToday() ? Theme.GOLD : Theme.MUTED) + 6;
		int tier = stats.bestTierScore();
		chipX += chip(ui, chipX, y, "crown", tier == 0 ? "Noch kein Tier" : "Tier " + Stats.tierName(tier), Theme.GOLD) + 6;
		int plays = stats.totalPlays();
		chip(ui, chipX, y, "star", plays == 1 ? "1 Training" : plays + " Trainings", Theme.VIOLET);
		y += 16 + 26;

		// today's plan
		List<Step> steps = this.plan(stats);
		y += Blocks.section(ui, x, y, w, "Dein Plan für heute",
				"Fünf kurze Schritte, zusammen etwa 15 Minuten. Was du erledigst, wird automatisch abgehakt.");
		Step next = null;
		for (int i = 0; i < steps.size(); i++) {
			Step step = steps.get(i);
			y += this.planRow(ui, "plan#" + i, x, y, w, i + 1, step);
			if (next == null && !step.done && step.enabled) {
				next = step;
			}
		}
		y += 10;
		if (next != null) {
			Step first = next;
			ui.button("plan#next", x, y, 150, 20, "Nächsten Schritt starten", UiContext.Kind.PRIMARY, "play", true, first.action);
			y += 20;
		} else {
			y += Blocks.note(ui, x, y, w, "check", "Plan geschafft! Morgen wartet ein neuer. Bis dahin: Sektoren oder Skills ausprobieren.", Theme.GREEN) - 10;
		}
		y += 22;

		// latest results
		y += Blocks.section(ui, x, y, w, "Zuletzt trainiert", null);
		List<Stats.Run> recent = stats.recent(5);
		if (recent.isEmpty()) {
			y += Ui.paragraph(g, UiFont.BODY, "Noch keine Ergebnisse. Nach deinem ersten Training stehen hier deine Werte und Rekorde.", x, y,
					Math.min(w, Blocks.TEXT_WIDTH), Blocks.LINE, Theme.FAINT);
		} else {
			for (int i = 0; i < recent.size(); i++) {
				y += this.resultRow(ui, "recent#" + i, x, y, w, recent.get(i));
			}
		}
		return y - top;
	}

	private String subtitle(Stats stats) {
		int plays = stats.totalPlays();
		if (plays == 0) {
			return "Willkommen bei PvP Legend. Fang mit dem Plan unten an: Aufwärmen, Hotbar, Technik, Kampf und ein bisschen Wissen.";
		}
		int today = 0;
		for (Stats.Run run : stats.recent(60)) {
			if (Labels.today(run.time)) {
				today++;
			}
		}
		if (today > 0) {
			return today == 1 ? "Heute schon ein Training geschafft. Weiter so, jeder Tag zählt."
					: "Heute schon " + today + " Trainings geschafft. Stark!";
		}
		int streak = stats.currentStreak();
		if (streak > 0) {
			return "Halte deine Serie am Leben: " + (streak == 1 ? "1 Tag" : streak + " Tage") + " am Stück. Ein kurzes Training reicht.";
		}
		return "Schön, dass du wieder da bist. Ein Aim-Warm-up dauert nur eine Minute.";
	}

	private static int chip(UiContext ui, int x, int y, String icon, String text, int color) {
		GuiGraphicsExtractor g = ui.g();
		int w = UiFont.STRONG.width(text) + 26;
		Ui.round(g, x, y, w, 16, 8, Theme.alpha(color, 0.13F));
		Ui.icon(g, icon, x + 6, y + 4, 9, color);
		Ui.text(g, UiFont.STRONG, text, x + 19, y + (16 - UiFont.STRONG.height() + 1) / 2, Theme.mix(color, Theme.TEXT, 0.35F));
		return w;
	}

	// ------------------------------------------------------------------------------------------------------------
	// Plan
	// ------------------------------------------------------------------------------------------------------------

	private List<Step> plan(Stats stats) {
		Set<String> today = new HashSet<>();
		for (Stats.Run run : stats.recent(80)) {
			if (Labels.today(run.time)) {
				today.add(run.category);
				today.add(run.key);
				int colon = run.key.indexOf(':', run.key.indexOf(':') + 1);
				if (colon > 0) {
					today.add(run.key.substring(0, colon));
				}
			}
		}
		Difficulty aim = difficulty("aim.difficulty");
		Difficulty hotbar = difficulty("hotbar.difficulty");
		Difficulty fight = difficulty("fight.difficulty");
		PvpMode mode = fightMode();
		boolean server = TrainingClient.available();
		List<Step> steps = new ArrayList<>();
		steps.add(new Step("Aufwärmen", "Gridshot, 60 Sekunden auf " + aim.label, today.contains("aim:gridshot"), true,
				() -> this.startAndClose(() -> Trainers.start(new AimTrainer(AimEngine.Mode.GRIDSHOT, aim, 60)))));
		steps.add(new Step("Hotbar", "20 Calls auf " + hotbar.label + ": Taste drücken, sobald das Item genannt wird", today.contains("hotbar"), true,
				() -> this.startAndClose(() -> Trainers.start(new HotbarTrainer(hotbar, 20)))));
		if (server) {
			steps.add(new Step("Technik", "Combo-Drill am Dummy: W-Tap, volle Schläge und Krits", today.contains("drill"), true,
					() -> this.startAndClose(() -> TrainingClient.drill("COMBO", "", fight))));
			steps.add(new Step("Kampf", "1 gegen 1 im Sektor " + mode.label + " auf " + fight.label, today.contains("fight"), true,
					() -> this.startAndClose(() -> TrainingClient.fight(mode, 1, fight))));
		} else {
			steps.add(new Step("Tracking", "60 Sekunden ein strafendes Ziel verfolgen", today.contains("aim:tracking"), true,
					() -> this.startAndClose(() -> Trainers.start(new AimTrainer(AimEngine.Mode.TRACKING, aim, 60)))));
			steps.add(new Step("Flicks", "60 Sekunden schnelle Flicks auf neue Ziele", today.contains("aim:flick"), true,
					() -> this.startAndClose(() -> Trainers.start(new AimTrainer(AimEngine.Mode.FLICK, aim, 60)))));
		}
		steps.add(new Step("Wissen", "Einen Guide lesen oder ein Video aus der Playlist schauen", Config.get().learnedToday(), true,
				() -> this.hub.select(HubScreen.KNOWLEDGE)));
		return steps;
	}

	/** The mode used for bot fights from the start page (the last one picked in the bots page). */
	static PvpMode fightMode() {
		PvpMode mode = PvpMode.values()[Math.clamp(choice("fight.mode", 0), 0, PvpMode.values().length - 1)];
		return mode.botFights ? mode : PvpMode.SWORD;
	}

	private int planRow(UiContext ui, String id, int x, int y, int w, int number, Step step) {
		GuiGraphicsExtractor g = ui.g();
		int h = 34;
		boolean hot = step.enabled && !step.done && ui.clickable(id, x - 6, y, w + 12, h - 2, step.action);
		float hover = hot ? ui.hoverAnim(id) : ui.anim(id + "#hover", 0.0F, 16.0F);
		if (hover > 0.01F) {
			Ui.round(g, x - 6, y, w + 12, h - 2, 6, Theme.alpha(Theme.HOVER, hover * 0.45F));
		}
		int cy = y + (h - 2) / 2;
		if (step.done) {
			Ui.circle(g, x + 8, cy, 8, Theme.alpha(Theme.GREEN, 0.9F));
			Ui.icon(g, "check", x + 3, cy - 5, 10, 0xFF0E2A1B);
		} else {
			Ui.ring(g, x + 8, cy, 8, Theme.alpha(Theme.LINE, 1.0F));
			Ui.textCentered(g, UiFont.STRONG, String.valueOf(number), x + 8, cy - UiFont.STRONG.height() / 2, Theme.MUTED);
		}
		int textX = x + 26;
		int right = x + w;
		String status = step.done ? "Erledigt" : step.enabled ? "Starten" : "Nicht verfügbar";
		int statusColor = step.done ? Theme.GREEN : step.enabled ? Theme.mix(Theme.MUTED, Theme.VIOLET, hover) : Theme.FAINT;
		int statusW = UiFont.STRONG.width(status);
		Ui.text(g, UiFont.STRONG, status, right - statusW, cy - UiFont.STRONG.height() / 2, statusColor);
		int textW = right - statusW - 12 - textX;
		Ui.text(g, UiFont.STRONG, Ui.ellipsize(UiFont.STRONG, step.title, textW), textX, y + 6, step.done ? Theme.MUTED : Theme.TEXT);
		Ui.text(g, UiFont.BODY, Ui.ellipsize(UiFont.BODY, step.detail, textW), textX, y + 18, Theme.FAINT);
		g.fill(textX, y + h - 1, right, y + h, Theme.alpha(Theme.LINE, 0.45F));
		return h;
	}

	private int resultRow(UiContext ui, String id, int x, int y, int w, Stats.Run run) {
		GuiGraphicsExtractor g = ui.g();
		int h = 30;
		ui.clickable(id, x - 6, y, w + 12, h - 2, () -> this.hub.select(HubScreen.STATS));
		float hover = ui.hoverAnim(id);
		if (hover > 0.01F) {
			Ui.round(g, x - 6, y, w + 12, h - 2, 6, Theme.alpha(Theme.HOVER, hover * 0.45F));
		}
		Ui.item(g, Labels.icon(run.category), x, y + 6, 16.0F);
		String value = run.scoreLabel.isEmpty() ? null : Stats.format(run.score, run.scoreFormat);
		int right = x + w;
		int valueW = 0;
		if (value != null) {
			valueW = Math.max(UiFont.STRONG.width(value), UiFont.BODY.width(run.scoreLabel));
			Ui.textRight(g, UiFont.STRONG, value, right, y + 6, run.success ? Theme.TEXT : Theme.MUTED);
			Ui.textRight(g, UiFont.BODY, Ui.ellipsize(UiFont.BODY, run.scoreLabel, 90), right, y + 17, Theme.FAINT);
		}
		int textX = x + 24;
		int textW = right - valueW - 14 - textX;
		Ui.text(g, UiFont.STRONG, Ui.ellipsize(UiFont.STRONG, run.headline, textW), textX, y + 6, Theme.TEXT);
		Ui.text(g, UiFont.BODY, Labels.category(run.category) + ", " + Labels.ago(run.time), textX, y + 17, Theme.FAINT);
		return h;
	}

	/** Visible for the result screen: what "Menü" should open for a category. */
	static int tabFor(@Nullable String category) {
		if (category == null) {
			return HubScreen.START;
		}
		return switch (category) {
			case "aim", "sens" -> HubScreen.AIM;
			case "hotbar" -> HubScreen.HOTBAR;
			case "fight" -> HubScreen.BOTS;
			case "drill", "parkour", "mlg", "bow" -> HubScreen.SKILLS;
			case "kit" -> HubScreen.SECTORS;
			default -> HubScreen.START;
		};
	}
}
