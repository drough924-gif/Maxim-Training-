package maxim.training.client.train;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import maxim.training.client.config.ModConfig;
import maxim.training.client.config.Stats;
import maxim.training.client.data.ItemNames;
import maxim.training.client.hud.TrainingHud;
import maxim.training.client.screen.ResultScreen;
import maxim.training.client.screen.TrainingResult;
import maxim.training.client.ui.Anim;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;
import maxim.training.core.Difficulty;
import net.minecraft.client.KeyMapping;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Hotbar trainer: calls out a slot number or the item in it ("Schwert", "Goldapfel", ...) and
 * measures how fast and how accurately the right hotbar key is hit. Reaction times come straight
 * from the input callback, so they are exact to the millisecond.
 */
public class HotbarSession extends Session {
	public static final String[] MODES = {"Zahlen", "Items", "Gemischt"};
	public static final int[] ROUNDS = {10, 20, 30, 50};
	public static final int MODE_NUMBERS = 0;
	public static final int MODE_ITEMS = 1;
	public static final int MODE_MIXED = 2;

	/** Time to answer one prompt, per level. */
	public static final int[] LIMIT_MS = {3000, 2200, 1600, 1200, 900, 700};
	/** Slots used for number prompts (1..n), per level. */
	public static final int[] SLOTS = {5, 6, 9, 9, 9, 9};
	private static final int[] GAP_MS = {950, 800, 650, 520, 400, 300};
	private static final float[] COMBO_CHANCE = {0.0F, 0.0F, 0.0F, 0.2F, 0.35F, 0.5F};
	private static final int[] COMBO_MAX = {1, 1, 1, 2, 2, 3};

	private static final long MS = 1_000_000L;
	private static final long COUNTDOWN_STEP = 750;
	private static final long FEEDBACK_MS = 650;
	private static final long FLASH_MS = 380;

	/** What one start of the trainer uses. */
	public record Settings(int difficulty, int rounds, int mode, boolean voice) {
		public static Settings fromConfig() {
			ModConfig c = ModConfig.get();
			return new Settings(c.hotbarDifficulty, ROUNDS[Math.clamp(c.hotbarRounds, 0, ROUNDS.length - 1)], Math.clamp(c.hotbarMode, 0, 2), c.hotbarVoice);
		}
	}

	/** One key to hit. {@code mask} holds every slot that counts as right (same item twice). */
	private record Step(String label, int mask, int slot, ItemStack icon, boolean item) {
	}

	/** One key press (or timeout). */
	private record Pick(int slot, int pressed, int ms, boolean ok) {
	}

	private record Floater(String text, int color, long at) {
	}

	private enum Phase {
		COUNTDOWN,
		GAP,
		PROMPT,
		DONE
	}

	private final Settings settings;
	private final Difficulty difficulty;
	private final Random random = new Random();
	private final List<Pick> picks = new ArrayList<>();
	private final List<Floater> floaters = new ArrayList<>();
	private Phase phase = Phase.COUNTDOWN;
	private long phaseStart;
	private long nextAt;
	private List<Step> steps = List.of();
	private int stepIndex;
	private long stepActivated;
	private long stepShown;
	private long promptStart;
	private int round;
	private int previous = -1;
	private int lastCount = -1;
	private boolean paused;
	private boolean noItems;
	private int streak;
	private int bestStreak;
	private int flashSlot = -1;
	private boolean flashOk;
	private long flashAt;
	private long startedMillis;

	public HotbarSession(Settings settings) {
		this.settings = settings;
		this.difficulty = Difficulty.byId(settings.difficulty);
	}

	@Override
	public String title() {
		return "Hotbar-Trainer";
	}

	@Override
	public void start() {
		this.phaseStart = System.nanoTime();
		this.startedMillis = System.currentTimeMillis();
		if (this.settings.voice) {
			Voice.warmUp();
		}
		if (this.settings.mode != MODE_NUMBERS && this.itemGroups().size() < 2) {
			this.noItems = true;
		}
	}

	@Override
	public void tick() {
		super.tick();
		this.update(System.nanoTime());
	}

	@Override
	public void stop(boolean aborted) {
		Voice.stop();
		if (!aborted) {
			this.showResult();
		}
	}

	// ------------------------------------------------------------------ flow

	private void update(long now) {
		if (this.mc.gui.screen() != null) {
			if (!this.paused) {
				this.paused = true;
				if (this.phase == Phase.PROMPT) {
					// an open menu cancels the prompt without counting it
					this.round--;
					this.phase = Phase.GAP;
				}
				Voice.stop();
			}
			return;
		}
		if (this.paused) {
			this.paused = false;
			if (this.phase == Phase.COUNTDOWN) {
				this.phaseStart = now;
				this.lastCount = -1;
			} else if (this.phase == Phase.GAP) {
				this.nextAt = now + 1200 * MS;
			}
		}
		switch (this.phase) {
			case COUNTDOWN -> {
				long elapsed = (now - this.phaseStart) / MS;
				int n = 3 - (int) (elapsed / COUNTDOWN_STEP);
				if (n >= 1 && n != this.lastCount) {
					this.lastCount = n;
					this.play(SoundEvents.NOTE_BLOCK_HAT, 1.0F, 0.6F);
				}
				if (elapsed >= COUNTDOWN_STEP * 3) {
					this.play(SoundEvents.NOTE_BLOCK_PLING, 1.5F, 0.5F);
					this.phase = Phase.GAP;
					this.nextAt = now + 250 * MS;
				}
			}
			case GAP -> {
				if (now >= this.nextAt) {
					if (this.round >= this.settings.rounds) {
						this.phase = Phase.DONE;
						this.finish();
					} else {
						this.nextPrompt(now);
					}
				}
			}
			case PROMPT -> {
				long shown = this.stepShown != 0 ? this.stepShown : this.stepActivated;
				if (now - shown > LIMIT_MS[this.difficulty.ordinal()] * MS) {
					Step step = this.steps.get(this.stepIndex);
					this.picks.add(new Pick(step.slot, -1, LIMIT_MS[this.difficulty.ordinal()], false));
					this.streak = 0;
					this.floaters.add(new Floater("Zu langsam", Theme.WARN, now));
					this.play(SoundEvents.NOTE_BLOCK_BASS, 0.7F, 0.7F);
					this.endPrompt(now);
				}
			}
			case DONE -> {
			}
		}
	}

	private void nextPrompt(long now) {
		this.round++;
		this.steps = this.buildPrompt();
		this.stepIndex = 0;
		this.stepActivated = now;
		this.stepShown = 0;
		this.promptStart = now;
		this.phase = Phase.PROMPT;
		if (this.settings.voice) {
			StringBuilder text = new StringBuilder();
			for (Step step : this.steps) {
				if (!text.isEmpty()) {
					text.append(", ");
				}
				text.append(step.label);
			}
			Voice.say(text.toString());
		}
	}

	private void endPrompt(long now) {
		int gap = GAP_MS[this.difficulty.ordinal()];
		// random pauses so the rhythm cannot be guessed
		long wait = Math.round(gap * (0.7 + this.random.nextDouble() * 0.7));
		boolean last = this.round >= this.settings.rounds;
		this.nextAt = now + (last ? FEEDBACK_MS + 250 : wait) * MS;
		this.phase = Phase.GAP;
	}

	@Override
	public void onKeyClick(InputConstants.Key key, long nanos) {
		if (this.phase != Phase.PROMPT) {
			return;
		}
		int slot = slotOf(key);
		if (slot < 0) {
			return;
		}
		Step step = this.steps.get(this.stepIndex);
		long shown = this.stepShown != 0 ? this.stepShown : this.stepActivated;
		int ms = (int) Math.max(0L, (nanos - shown) / MS);
		boolean ok = (step.mask & (1 << slot)) != 0;
		this.picks.add(new Pick(step.slot, slot, ms, ok));
		this.flashSlot = slot;
		this.flashOk = ok;
		this.flashAt = nanos;
		if (!ok) {
			this.streak = 0;
			ItemStack pressed = this.mc.player != null ? this.mc.player.getInventory().getItem(slot) : ItemStack.EMPTY;
			String what = pressed.isEmpty() ? "Slot " + (slot + 1) : ItemNames.of(pressed);
			this.floaters.add(new Floater("Falsch: " + what, Theme.DANGER, nanos));
			this.play(SoundEvents.NOTE_BLOCK_BASS, 0.5F, 0.8F);
			this.endPrompt(nanos);
			return;
		}
		this.previous = slot;
		this.stepIndex++;
		if (this.stepIndex < this.steps.size()) {
			// next part of a combo: its clock starts now
			this.stepActivated = nanos;
			this.stepShown = nanos;
			this.play(SoundEvents.NOTE_BLOCK_HAT, 1.6F, 0.5F);
			return;
		}
		this.streak++;
		this.bestStreak = Math.max(this.bestStreak, this.streak);
		int total = (int) ((nanos - this.promptStart) / MS);
		String text = this.steps.size() > 1 ? "Kombo " + total + " ms" : ms + " ms";
		this.floaters.add(new Floater(text, speedColor(ms), nanos));
		float pitch = 0.9F + 0.9F * Anim.clamp01((1000.0F - ms) / 700.0F);
		this.play(SoundEvents.EXPERIENCE_ORB_PICKUP, pitch, 0.45F);
		this.endPrompt(nanos);
	}

	private int slotOf(InputConstants.Key key) {
		KeyMapping[] slots = this.mc.options.keyHotbarSlots;
		for (int i = 0; i < slots.length; i++) {
			if (slots[i].matches(key)) {
				return i;
			}
		}
		return -1;
	}

	// ------------------------------------------------------------------ prompts

	/** Item name → slots holding it (bit mask), in hotbar order. */
	private Map<String, Integer> itemGroups() {
		Map<String, Integer> groups = new LinkedHashMap<>();
		if (this.mc.player == null) {
			return groups;
		}
		Inventory inv = this.mc.player.getInventory();
		for (int i = 0; i < 9; i++) {
			ItemStack stack = inv.getItem(i);
			if (!stack.isEmpty()) {
				groups.merge(ItemNames.of(stack), 1 << i, (a, b) -> a | b);
			}
		}
		return groups;
	}

	private List<Step> buildPrompt() {
		int level = this.difficulty.ordinal();
		Map<String, Integer> groups = this.itemGroups();
		boolean items = groups.size() >= 2 && this.settings.mode != MODE_NUMBERS;
		int count = 1;
		if (this.random.nextFloat() < COMBO_CHANCE[level]) {
			count = COMBO_MAX[level] >= 3 && this.random.nextBoolean() ? 3 : 2;
		}
		int current = this.mc.player != null ? this.mc.player.getInventory().getSelectedSlot() : -1;
		List<Step> out = new ArrayList<>(count);
		// the classic shield break: axe, then straight back to the sword
		if (count >= 2 && items && groups.containsKey("Axt") && groups.containsKey("Schwert") && this.random.nextFloat() < 0.4F) {
			out.add(this.itemStep("Axt", groups.get("Axt")));
			out.add(this.itemStep("Schwert", groups.get("Schwert")));
			return out;
		}
		for (int k = 0; k < count; k++) {
			boolean useItem = items && (this.settings.mode == MODE_ITEMS || this.random.nextBoolean());
			Step step = useItem ? this.randomItemStep(groups, current) : this.numberStep(current);
			out.add(step);
			current = step.slot;
		}
		return out;
	}

	private Step numberStep(int current) {
		int slots = SLOTS[this.difficulty.ordinal()];
		int slot;
		int tries = 0;
		do {
			slot = this.random.nextInt(slots);
		} while ((slot == current || slot == this.previous) && ++tries < 20);
		return new Step(String.valueOf(slot + 1), 1 << slot, slot, ItemStack.EMPTY, false);
	}

	private Step randomItemStep(Map<String, Integer> groups, int current) {
		List<String> names = new ArrayList<>();
		for (Map.Entry<String, Integer> e : groups.entrySet()) {
			boolean holdsCurrent = current >= 0 && (e.getValue() & (1 << current)) != 0;
			boolean holdsPrevious = this.previous >= 0 && (e.getValue() & (1 << this.previous)) != 0;
			if (!holdsCurrent && !holdsPrevious) {
				names.add(e.getKey());
			}
		}
		if (names.isEmpty()) {
			names.addAll(groups.keySet());
		}
		String name = names.get(this.random.nextInt(names.size()));
		return this.itemStep(name, groups.get(name));
	}

	private Step itemStep(String name, int mask) {
		int slot = Integer.numberOfTrailingZeros(mask);
		ItemStack icon = this.mc.player != null ? this.mc.player.getInventory().getItem(slot).copy() : ItemStack.EMPTY;
		return new Step(name, mask, slot, icon, true);
	}

	// ------------------------------------------------------------------ hud

	@Override
	public void renderHud(Gfx g, float partialTick) {
		long now = System.nanoTime();
		this.update(now);
		if (this.phase == Phase.PROMPT && this.stepShown == 0) {
			// the clock starts with the first frame that shows the prompt
			this.stepShown = now;
		}
		int hits = 0;
		long sum = 0;
		for (Pick p : this.picks) {
			if (p.ok) {
				hits++;
				sum += p.ms;
			}
		}
		String line = this.picks.isEmpty() ? (this.noItems ? "Keine Items in der Hotbar: Zahlen-Modus" : "Augen aufs Fadenkreuz, Finger auf die Tasten")
			: "Treffer " + hits + "/" + this.picks.size() + "   \u2022   \u00d8 " + (hits == 0 ? "-" : sum / hits + " ms") + "   \u2022   Serie " + this.streak;
		TrainingHud.sessionBar(g, this.title(), this.difficulty, Math.min(this.round, this.settings.rounds) + " / " + this.settings.rounds, line,
			this.round / (float) this.settings.rounds);

		if (this.phase == Phase.COUNTDOWN) {
			TrainingHud.countdown(g, (now - this.phaseStart) / MS, COUNTDOWN_STEP, 3, this.modeCaption(), this.difficulty.color);
		}
		if (this.phase == Phase.PROMPT) {
			this.drawPrompt(g, now);
		}
		// feedback below the prompt
		float fy = g.height / 2.0F - g.dpf(66);
		this.floaters.removeIf(f -> (now - f.at) / MS > FEEDBACK_MS);
		for (Floater f : this.floaters) {
			TrainingHud.floater(g, f.text, Fonts.H3, g.width / 2.0F, fy, f.color, (now - f.at) / (float) MS, FEEDBACK_MS);
		}
		// hotbar: hint for beginners, flash after every press
		if (this.phase == Phase.PROMPT && this.difficulty.ordinal() == 0) {
			Step step = this.steps.get(this.stepIndex);
			float pulse = 0.55F + 0.45F * (float) Math.sin(now / 1.6e8);
			for (int i = 0; i < 9; i++) {
				if ((step.mask & (1 << i)) != 0) {
					TrainingHud.highlightSlot(g, i, Theme.VIOLET, pulse * 0.8F);
				}
			}
		}
		if (this.flashSlot >= 0) {
			float age = (now - this.flashAt) / (float) MS;
			if (age < FLASH_MS) {
				TrainingHud.highlightSlot(g, this.flashSlot, this.flashOk ? Theme.SUCCESS : Theme.DANGER, 1.0F - age / FLASH_MS);
			} else {
				this.flashSlot = -1;
			}
		}
	}

	private String modeCaption() {
		return switch (this.settings.mode) {
			case MODE_ITEMS -> this.noItems ? "Zahlen-Modus" : "Achte auf die Item-Namen";
			case MODE_MIXED -> "Zahlen und Items gemischt";
			default -> "Drück die angesagte Zahl";
		};
	}

	private void drawPrompt(Gfx g, long now) {
		Step step = this.steps.get(this.stepIndex);
		long shown = this.stepShown != 0 ? this.stepShown : now;
		float elapsed = (now - shown) / (float) MS;
		int limit = LIMIT_MS[this.difficulty.ordinal()];
		float left = 1.0F - Anim.clamp01(elapsed / limit);
		float appear = Anim.easeOutCubic(Anim.clamp01(elapsed / 90.0F));
		int timeColor = left > 0.5F ? Theme.mix(Theme.WARN, Theme.SUCCESS, (left - 0.5F) * 2.0F) : Theme.mix(Theme.DANGER, Theme.WARN, left * 2.0F);

		float cx = g.width / 2.0F;
		float cy = g.height / 2.0F - g.dpf(150);
		Fonts.Style big = step.item ? Fonts.H1.withSize(34) : Fonts.DISPLAY.withSize(52);
		float labelW = g.width(step.label, big);
		float iconS = step.item && !step.icon.isEmpty() ? g.dpf(40) : 0;
		float gap = iconS > 0 ? g.dpf(14) : 0;
		float contentW = labelW + iconS + gap;
		float w = Math.max(g.dpf(step.item ? 200 : 112), contentW + g.dpf(60));
		float h = g.dpf(step.item ? 84 : 104);
		Rect card = Rect.centered(Math.round(cx), Math.round(cy + g.dpf(6) * (1.0F - appear)), Math.round(w), Math.round(h));

		g.glow(card.cx(), card.cy(), w * 0.9F, h * 1.4F, Theme.withAlpha(this.difficulty.color, Math.round(38 * appear)));
		g.shadow(card, 1, Theme.withAlpha(0x000000, Math.round(120 * appear)));
		float radius = g.dpf(22);
		g.round(card, radius, Theme.withAlpha(0x0B0D14, Math.round(232 * appear)));
		g.border(card, radius, Theme.withAlpha(timeColor, Math.round(110 * appear)));
		float x = card.cx() - contentW / 2.0F;
		if (iconS > 0) {
			g.item(step.icon, x, card.cy() - iconS / 2.0F, iconS);
			x += iconS + gap;
		}
		g.text(step.label, big, x, card.cy(), Theme.fade(Theme.TEXT, appear));

		// time left: the bar shrinks towards the middle
		Rect bar = new Rect(card.x() + g.dpf(24), card.bottom() + g.dpf(12), card.w() - g.dpf(48), g.dpf(4));
		g.round(bar, bar.h() / 2.0F, 0x30FFFFFF);
		float bw = bar.w() * left;
		if (bw >= 1.0F) {
			g.round(bar.cx() - bw / 2.0F, bar.y(), Math.max(bw, bar.h()), bar.h(), bar.h() / 2.0F, timeColor);
		}

		// combo steps above the card
		if (this.steps.size() > 1) {
			float total = 0;
			float chipGap = g.dpf(22);
			for (Step s : this.steps) {
				total += g.width(s.label, Fonts.SMALL_B) + g.dpf(22);
			}
			total += chipGap * (this.steps.size() - 1);
			float sx = card.cx() - total / 2.0F;
			float sy = card.y() - g.dpf(22);
			for (int i = 0; i < this.steps.size(); i++) {
				Step s = this.steps.get(i);
				float cw = g.width(s.label, Fonts.SMALL_B) + g.dpf(22);
				Rect chip = new Rect(sx, sy - g.dpf(11), cw, g.dpf(22));
				int color = i < this.stepIndex ? Theme.SUCCESS : i == this.stepIndex ? 0xFFFFFFFF : Theme.TEXT_3;
				g.round(chip, chip.h() / 2.0F, i == this.stepIndex ? 0x33FFFFFF : 0xB00B0D14);
				g.border(chip, chip.h() / 2.0F, Theme.withAlpha(color, i == this.stepIndex ? 160 : 70));
				g.textCenter(s.label, Fonts.SMALL_B, chip.cx(), chip.cy(), color);
				if (i < this.steps.size() - 1) {
					g.iconC("chev_right", chip.right() + chipGap / 2.0F, chip.cy(), g.dp(14), Theme.TEXT_3);
				}
				sx += cw + chipGap;
			}
		}

		// key hint: always when the key is not simply the slot number, and on the easy levels
		String keyName = this.mc.options.keyHotbarSlots[step.slot].getTranslatedKeyMessage().getString();
		boolean plainDigit = keyName.equals(String.valueOf(step.slot + 1));
		String hint = null;
		if (!step.item && !plainDigit) {
			hint = "Taste " + keyName;
		} else if (step.item && this.difficulty.ordinal() <= 1) {
			hint = "Slot " + (step.slot + 1) + (plainDigit ? "" : "  \u2022  Taste " + keyName);
		}
		if (hint != null) {
			g.textCenter(hint, Fonts.SMALL_B, card.cx(), bar.bottom() + g.dpf(16), Theme.fade(Theme.TEXT_2, appear));
		}
	}

	private static int speedColor(int ms) {
		if (ms < 400) {
			return Theme.SUCCESS;
		}
		if (ms < 650) {
			return 0xFF86EFAC;
		}
		if (ms < 900) {
			return Theme.WARN;
		}
		return 0xFFFB923C;
	}

	// ------------------------------------------------------------------ result

	private void showResult() {
		int hits = 0;
		int wrong = 0;
		int late = 0;
		long sum = 0;
		int fastest = Integer.MAX_VALUE;
		int[] slotSum = new int[9];
		int[] slotHits = new int[9];
		int[] slotMiss = new int[9];
		for (Pick p : this.picks) {
			if (p.ok) {
				hits++;
				sum += p.ms;
				fastest = Math.min(fastest, p.ms);
				slotSum[p.pressed] += p.ms;
				slotHits[p.pressed]++;
			} else {
				if (p.pressed < 0) {
					late++;
				} else {
					wrong++;
				}
				slotMiss[p.slot]++;
			}
		}
		int total = this.picks.size();
		if (total == 0) {
			return;
		}
		float accuracy = hits / (float) total;
		int avg = hits == 0 ? LIMIT_MS[this.difficulty.ordinal()] : (int) (sum / hits);
		// reading item names takes a bit longer than numbers
		int base = this.settings.mode == MODE_NUMBERS || this.noItems ? 1100 : 1250;
		float speed = Anim.clamp01((base - avg) / 800.0F);
		int score = Math.round(100.0F * (float) Math.pow(accuracy, 1.5) * (0.35F + 0.65F * speed));
		boolean success = accuracy >= 0.8F;

		int slowest = -1;
		int slowestAvg = 0;
		for (int i = 0; i < 9; i++) {
			if (slotHits[i] > 0 && slotSum[i] / slotHits[i] > slowestAvg) {
				slowestAvg = slotSum[i] / slotHits[i];
				slowest = i;
			}
		}

		List<TrainingResult.Stat> stats = new ArrayList<>();
		stats.add(new TrainingResult.Stat("Treffer", hits + " / " + total));
		stats.add(new TrainingResult.Stat("\u00d8 Reaktion", hits == 0 ? "-" : avg + " ms"));
		stats.add(new TrainingResult.Stat("Schnellste", hits == 0 ? "-" : fastest + " ms"));
		stats.add(new TrainingResult.Stat("Beste Serie", String.valueOf(this.bestStreak)));
		stats.add(new TrainingResult.Stat("Fehlgriffe", String.valueOf(wrong)));
		stats.add(new TrainingResult.Stat("Zu langsam", String.valueOf(late)));
		List<String> details = new ArrayList<>();
		for (TrainingResult.Stat s : stats) {
			details.add(s.label() + "|" + s.value());
		}
		if (slowest >= 0) {
			details.add("Langsamster Slot|" + (slowest + 1) + " (" + slowestAvg + " ms)");
		}

		int seconds = (int) ((System.currentTimeMillis() - this.startedMillis) / 1000L);
		String mode = "hotbar." + (this.noItems ? "zahlen" : MODES[this.settings.mode].toLowerCase()) + "." + this.difficulty.ordinal();
		String title = this.title() + " \u2022 " + (this.noItems ? MODES[0] : MODES[this.settings.mode]);
		Stats.Outcome outcome = Stats.get().record(mode, title, this.difficulty.ordinal(), success, score, details, seconds);

		ItemStack[] icons = new ItemStack[9];
		for (int i = 0; i < 9; i++) {
			icons[i] = this.mc.player != null ? this.mc.player.getInventory().getItem(i).copy() : ItemStack.EMPTY;
		}
		int[] slotAvg = new int[9];
		for (int i = 0; i < 9; i++) {
			slotAvg[i] = slotHits[i] > 0 ? slotSum[i] / slotHits[i] : -1;
		}
		Settings again = this.settings;
		TrainingResult result = new TrainingResult(title, this.difficulty.label, this.difficulty.ordinal(), success, score, stats, outcome,
			() -> Sessions.start(new HotbarSession(again)), new SlotChart(slotAvg, slotMiss, icons, slowest));
		this.mc.gui.setScreen(new ResultScreen(result));
	}

	/** Reaction time per slot as bars, so the slow fingers stand out. */
	private record SlotChart(int[] avg, int[] miss, ItemStack[] icons, int slowest) implements TrainingResult.Extra {
		@Override
		public float height(Gfx g, float width) {
			return g.dpf(150);
		}

		@Override
		public void render(Ui ui, Gfx g, Rect area) {
			g.round(area, g.dpf(12), Theme.CARD);
			g.border(area, g.dpf(12), Theme.BORDER_SOFT);
			g.text("REAKTION PRO SLOT", Fonts.TINY, area.x() + g.dpf(14), area.y() + g.dpf(18), Theme.TEXT_3);
			if (this.slowest >= 0) {
				g.textRight("Langsamster Slot: " + (this.slowest + 1), Fonts.SMALL_B, area.right() - g.dpf(14), area.y() + g.dpf(18), Theme.WARN);
			}
			int max = 400;
			for (int v : this.avg) {
				max = Math.max(max, v);
			}
			Rect plot = new Rect(area.x() + g.dpf(14), area.y() + g.dpf(34), area.w() - g.dpf(28), area.h() - g.dpf(48));
			Rect[] cols = plot.columns(9, g.dpf(8));
			float barArea = plot.h() - g.dpf(40);
			for (int i = 0; i < 9; i++) {
				Rect c = cols[i];
				float bx = c.cx() - g.dpf(9);
				float bottom = c.y() + g.dpf(14) + barArea;
				if (this.avg[i] >= 0) {
					float bh = Math.max(g.dpf(6), barArea * this.avg[i] / (float) max);
					int color = speedColor(this.avg[i]);
					g.round(bx, bottom - bh, g.dpf(18), bh, g.dpf(5), Theme.withAlpha(color, i == this.slowest ? 255 : 190));
					g.textCenter(String.valueOf(this.avg[i]), Fonts.TINY, c.cx(), bottom - bh - g.dpf(8), Theme.TEXT_2);
				} else {
					g.round(bx, bottom - g.dpf(4), g.dpf(18), g.dpf(4), g.dpf(2), 0x30FFFFFF);
					g.textCenter("-", Fonts.TINY, c.cx(), bottom - g.dpf(12), Theme.TEXT_4);
				}
				if (this.miss[i] > 0) {
					g.textCenter("\u00d7" + this.miss[i], Fonts.TINY, c.cx(), c.y() + g.dpf(2), Theme.DANGER);
				}
				float iy = bottom + g.dpf(5);
				if (!this.icons[i].isEmpty()) {
					float s = g.dpf(18);
					g.item(this.icons[i], c.cx() - s / 2.0F, iy, s);
				} else {
					g.textCenter(String.valueOf(i + 1), Fonts.SMALL_B, c.cx(), iy + g.dpf(9), Theme.TEXT_3);
				}
			}
		}
	}
}
