package de.maxim.pvplegend.client.trainer;

import de.maxim.pvplegend.client.ClientState;
import de.maxim.pvplegend.client.hud.HudKit;
import de.maxim.pvplegend.client.ui.Anim;
import de.maxim.pvplegend.client.ui.Theme;
import de.maxim.pvplegend.client.ui.Ui;
import de.maxim.pvplegend.client.ui.UiFont;
import de.maxim.pvplegend.common.Difficulty;
import de.maxim.pvplegend.net.SessionResult;
import de.maxim.pvplegend.net.SessionResult.Stat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Hotbar callouts: the trainer names an item of your own hotbar ("Schwert!", "Perle!") and you press its key as
 * fast as you can. Higher levels hide the slot number, then the icon, then speak only, and chain two or three
 * callouts. Reaction times are measured on the key event itself, not on the next game tick.
 */
public final class HotbarTrainer extends ClientTrainer {
	private static final long COUNTDOWN = 3000L;
	private static final long[] LIMITS = {2600L, 1900L, 1350L, 1000L, 760L, 560L};

	/** One thing to call out: all slots holding it count as correct. */
	private record Target(String name, List<Integer> slots, ItemStack icon) {
	}

	private final Difficulty difficulty;
	private final int rounds;
	private final RandomSource random = RandomSource.create();
	private final List<Target> targets = new ArrayList<>();
	private final List<Long> reactions = new ArrayList<>();
	private boolean numbersOnly;
	private int done;
	private int correct;
	private int wrong;
	private int timeouts;
	private List<Target> sequence = List.of();
	private int step;
	private long calloutAt = -1L;
	private long stepAt;
	private long nextAt = COUNTDOWN;
	private @Nullable String feedback;
	private int feedbackColor;
	private long feedbackAt;
	private int lastBeep = -1;

	public HotbarTrainer(Difficulty difficulty, int rounds) {
		this.difficulty = difficulty;
		this.rounds = rounds;
	}

	@Override
	public String title() {
		return "Hotbar-Trainer";
	}

	@Override
	public void start() {
		ClientState.setRepeat(() -> Trainers.start(new HotbarTrainer(this.difficulty, this.rounds)));
		this.readHotbar();
	}

	/** Groups the hotbar by callout name; falls back to slot numbers for an (almost) empty hotbar. */
	private void readHotbar() {
		this.targets.clear();
		LocalPlayer player = this.minecraft.player;
		Map<String, Target> byName = new LinkedHashMap<>();
		if (player != null) {
			for (int slot = 0; slot < 9; slot++) {
				ItemStack stack = player.getInventory().getItem(slot);
				if (stack.isEmpty()) {
					continue;
				}
				String name = Callouts.name(stack);
				Target existing = byName.get(name);
				if (existing == null) {
					List<Integer> slots = new ArrayList<>();
					slots.add(slot);
					byName.put(name, new Target(name, slots, stack.copy()));
				} else {
					existing.slots.add(slot);
				}
			}
		}
		if (byName.size() < 3) {
			this.numbersOnly = true;
			for (int slot = 0; slot < 9; slot++) {
				this.targets.add(new Target(String.valueOf(slot + 1), List.of(slot), ItemStack.EMPTY));
			}
		} else {
			this.targets.addAll(byName.values());
		}
	}

	/** The callouts the current hotbar produces (for the preview in the menu). */
	public static List<String> preview(LocalPlayer player) {
		List<String> names = new ArrayList<>();
		for (int slot = 0; slot < 9; slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			names.add(stack.isEmpty() ? "" : Callouts.name(stack));
		}
		return names;
	}

	// ------------------------------------------------------------------------------------------------------------
	// Flow
	// ------------------------------------------------------------------------------------------------------------

	@Override
	protected void frame() {
		long clock = this.clock();
		if (clock < COUNTDOWN) {
			int second = (int) ((COUNTDOWN - clock + 999L) / 1000L);
			if (second != this.lastBeep) {
				this.lastBeep = second;
				Sounds.tick(1.0F);
			}
			return;
		}
		if (this.calloutAt < 0L) {
			if (clock >= this.nextAt) {
				if (this.done >= this.rounds) {
					Trainers.stop(true);
					return;
				}
				this.callout(clock);
			}
			return;
		}
		long limit = LIMITS[this.difficulty.ordinal()];
		if (clock - this.stepAt > limit) {
			this.timeouts++;
			this.feedback("Zu langsam", Theme.RED, clock);
			Sounds.miss();
			this.endCallout(clock);
		}
	}

	private void callout(long clock) {
		LocalPlayer player = this.minecraft.player;
		int selected = player == null ? -1 : player.getInventory().getSelectedSlot();
		int length = 1;
		if (this.difficulty == Difficulty.ULTRA && this.random.nextFloat() < 0.35F) {
			length = 2;
		} else if (this.difficulty == Difficulty.LEGEND) {
			float roll = this.random.nextFloat();
			length = roll < 0.25F ? 3 : roll < 0.65F ? 2 : 1;
		}
		List<Target> chain = new ArrayList<>();
		int current = selected;
		for (int i = 0; i < length; i++) {
			Target target = this.pick(current, chain.isEmpty() ? null : chain.getLast());
			chain.add(target);
			current = target.slots.getFirst();
		}
		this.sequence = chain;
		this.step = 0;
		this.calloutAt = clock;
		this.stepAt = clock;
		StringBuilder spoken = new StringBuilder();
		for (Target target : chain) {
			if (!spoken.isEmpty()) {
				spoken.append(", ");
			}
			spoken.append(target.name);
		}
		Voice.say(spoken.toString());
	}

	/** A random target that needs a key press (not the slot you already hold, not the previous one). */
	private Target pick(int heldSlot, @Nullable Target previous) {
		Target pick;
		int tries = 0;
		do {
			pick = this.targets.get(this.random.nextInt(this.targets.size()));
			tries++;
		} while ((pick.slots.contains(heldSlot) || pick == previous) && tries < 40);
		return pick;
	}

	@Override
	public void onHotbarKey(int slot) {
		long clock = this.clock();
		if (this.calloutAt < 0L || clock < COUNTDOWN) {
			return;
		}
		Target target = this.sequence.get(this.step);
		if (target.slots.contains(slot)) {
			this.step++;
			this.stepAt = clock;
			if (this.step >= this.sequence.size()) {
				long reaction = clock - this.calloutAt;
				this.reactions.add(reaction);
				this.correct++;
				this.feedback(reaction + " ms", reaction <= LIMITS[this.difficulty.ordinal()] * 0.55 ? Theme.GOLD : Theme.GREEN, clock);
				Sounds.hit(1.2F);
				this.endCallout(clock);
			} else {
				Sounds.tick(1.4F);
			}
		} else {
			this.wrong++;
			this.feedback("Falsche Taste", Theme.RED, clock);
			Sounds.miss();
		}
	}

	private void endCallout(long clock) {
		this.done++;
		this.calloutAt = -1L;
		this.sequence = List.of();
		long gap = 260L + this.random.nextInt(this.difficulty.ordinal() >= Difficulty.HARD.ordinal() ? 380 : 520);
		this.nextAt = clock + gap;
	}

	private void feedback(String text, int color, long clock) {
		this.feedback = text;
		this.feedbackColor = color;
		this.feedbackAt = clock;
	}

	@Override
	public void stop(boolean finished) {
		Voice.clear();
		if (finished) {
			Sounds.done();
			ClientState.onResult(this.result());
		}
	}

	// ------------------------------------------------------------------------------------------------------------
	// HUD
	// ------------------------------------------------------------------------------------------------------------

	@Override
	public void renderHud(GuiGraphicsExtractor g) {
		long clock = this.clock();
		if (clock < COUNTDOWN) {
			HudKit.countdown(g, COUNTDOWN - clock, "Hotbar · " + this.difficulty.label + (this.numbersOnly ? " · Zahlen-Modus" : ""));
			return;
		}
		int cx = g.guiWidth() / 2;
		int w = 150;
		HudKit.glass(g, cx - w / 2, 8, w, 34);
		Ui.textCentered(g, UiFont.BOLD, Math.min(this.done + 1, this.rounds) + " / " + this.rounds, cx, 15, 0xFFFFFFFF);
		String average = this.reactions.isEmpty() ? "–" : this.average() + " ms";
		Ui.textCentered(g, UiFont.BODY, "Ø " + average + "  ·  " + this.wrong + " Fehler", cx, 27, Theme.MUTED);
		HudKit.progress(g, cx - w / 2 + 8, 38, w - 16, this.done / (float) this.rounds, Theme.VIOLET);

		if (this.calloutAt >= 0L && !this.sequence.isEmpty()) {
			this.drawCallout(g, clock);
		}
		if (this.feedback != null && clock - this.feedbackAt < 700L) {
			float alpha = 1.0F - Anim.clamp01((clock - this.feedbackAt - 350L) / 350.0F);
			Ui.textCentered(g, UiFont.BOLD, this.feedback, cx, g.guiHeight() / 2 + 18, Theme.alpha(this.feedbackColor, alpha));
		}
	}

	private void drawCallout(GuiGraphicsExtractor g, long clock) {
		Target target = this.sequence.get(this.step);
		int level = this.difficulty.ordinal();
		boolean voiceOnly = level == Difficulty.LEGEND.ordinal() && Voice.available() && !this.numbersOnly;
		float appear = Anim.easeOutCubic(Anim.clamp01((clock - this.stepAt) / 120.0F));
		float scale = 0.85F + 0.15F * appear;
		StringBuilder rest = new StringBuilder();
		for (int i = this.step + 1; i < this.sequence.size(); i++) {
			rest.append(i == this.step + 1 ? "dann " : ", ").append(this.sequence.get(i).name);
		}
		String small = rest.toString();
		if (level <= Difficulty.EASY.ordinal() && !this.numbersOnly) {
			String key = this.minecraft.options.keyHotbarSlots[target.slots.getFirst()].getTranslatedKeyMessage().getString();
			small = "Taste " + key + (small.isEmpty() ? "" : "  ·  " + small);
		}
		String text = voiceOnly ? "Hör hin!" : target.name;
		HudKit.callout(g, text, small, voiceOnly ? Theme.MUTED : 0xFFFFFFFF, appear, scale);
		if (level <= Difficulty.MEDIUM.ordinal() && !target.icon.isEmpty()) {
			int cx = g.guiWidth() / 2;
			int cy = g.guiHeight() / 2 - 46;
			Ui.item(g, target.icon, cx - 16, cy - UiFont.DISPLAY.height() / 2 - 40, 32.0F);
		}
		// time left as a shrinking line under the callout
		long limit = LIMITS[level];
		float left = 1.0F - Anim.clamp01((clock - this.stepAt) / (float) limit);
		int barW = 90;
		Ui.bar(g, g.guiWidth() / 2 - barW / 2, g.guiHeight() / 2 - 8, barW, 2, left, Theme.alpha(Theme.LINE, 0.6F),
				left < 0.3F ? Theme.RED : Theme.VIOLET);
		if (level == Difficulty.BEGINNER.ordinal()) {
			for (int slot : target.slots) {
				int x = g.guiWidth() / 2 - 80 + slot * 20;
				int y = g.guiHeight() - 30;
				float bob = (float) Math.sin(clock / 120.0) * 1.5F;
				Ui.circle(g, x, Math.round(y + bob), 3, Theme.GOLD);
			}
		}
	}

	// ------------------------------------------------------------------------------------------------------------
	// Result
	// ------------------------------------------------------------------------------------------------------------

	private long average() {
		long total = 0L;
		for (long reaction : this.reactions) {
			total += reaction;
		}
		return this.reactions.isEmpty() ? 0L : total / this.reactions.size();
	}

	private SessionResult result() {
		long average = this.average();
		long best = Long.MAX_VALUE;
		for (long reaction : this.reactions) {
			best = Math.min(best, reaction);
		}
		float rate = this.rounds == 0 ? 0.0F : this.correct / (float) this.rounds;
		List<Stat> stats = new ArrayList<>();
		if (!this.reactions.isEmpty()) {
			stats.add(Stat.low("avg", "Ø Reaktion", average, "ms"));
			stats.add(Stat.low("best", "Schnellste", best, "ms"));
		}
		stats.add(Stat.high("rate", "Richtig", rate, "pct"));
		stats.add(Stat.info("wrong", "Falsche Tasten", this.wrong, "int"));
		stats.add(Stat.info("timeouts", "Zu langsam", this.timeouts, "int"));
		long limit = LIMITS[this.difficulty.ordinal()];
		boolean success = rate >= 0.8F && average <= limit * 0.75;
		String tip;
		if (this.wrong > this.rounds / 5) {
			tip = "Oft die falsche Taste. Leg feste Plätze fest (zum Beispiel Schwert 1, Perle 4, Goldapfel 5) und ändere sie nie wieder.";
		} else if (this.timeouts > this.rounds / 5) {
			tip = "Einige Callouts waren zu schnell. Bleib ein paar Runden auf dieser Stufe, bis kaum noch etwas abläuft.";
		} else if (success && this.difficulty != Difficulty.LEGEND) {
			tip = "Stark! Du bist bereit für „" + Difficulty.byIndex(this.difficulty.ordinal() + 1).label + "“.";
		} else {
			tip = "Leg die Finger in Ruhe auf die Tasten, die du am meisten brauchst, und drück ohne hinzuschauen.";
		}
		String headline = this.reactions.isEmpty() ? "Keine Treffer" : "Ø " + average + " ms";
		String key = "hotbar:" + this.difficulty.ordinal() + ":" + this.rounds;
		return new SessionResult("hotbar", key, success, headline, tip, stats);
	}
}
