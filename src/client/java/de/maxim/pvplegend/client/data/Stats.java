package de.maxim.pvplegend.client.data;

import de.maxim.pvplegend.PvpLegend;
import de.maxim.pvplegend.common.PvpMode;
import de.maxim.pvplegend.net.SessionResult;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Local statistics: personal records, a history of results (for the charts) and the PvP tier of every mode.
 * Stored as {@code config/pvplegend/stats.json}, so records survive across worlds and servers.
 */
public final class Stats {
	private static final int HISTORY_LIMIT = 400;
	private static final String[] TIERS = {"LT5", "HT5", "LT4", "HT4", "LT3", "HT3", "LT2", "HT2", "LT1", "HT1"};
	private static @Nullable Stats instance;

	public Map<String, Best> records = new LinkedHashMap<>();
	public List<Run> history = new ArrayList<>();
	/** Best tier score per mode (1..10). */
	public Map<String, Integer> tiers = new LinkedHashMap<>();
	/** Number of finished trainings per category. */
	public Map<String, Integer> plays = new LinkedHashMap<>();
	public int streak;
	public @Nullable String lastDay;

	/** A personal record. */
	public static final class Best {
		public double value;
		public boolean higherIsBetter;
		public String label = "";
		public String format = "int";
		public long time;
	}

	/** One finished training. {@code score} is its main number (first record stat). */
	public static final class Run {
		public long time;
		public String category = "";
		public String key = "";
		public boolean success;
		public String headline = "";
		public double score;
		public String scoreLabel = "";
		public String scoreFormat = "int";
	}

	public static Stats get() {
		if (instance == null) {
			instance = load();
		}
		return instance;
	}

	private static Stats load() {
		Path file = Config.dir().resolve("stats.json");
		if (Files.isRegularFile(file)) {
			try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
				Stats stats = Config.gson().fromJson(reader, Stats.class);
				if (stats != null) {
					stats.sanitize();
					return stats;
				}
			} catch (Exception e) {
				PvpLegend.LOG.warn("Statistik konnte nicht gelesen werden", e);
			}
		}
		return new Stats();
	}

	private void sanitize() {
		if (this.records == null) {
			this.records = new LinkedHashMap<>();
		}
		if (this.history == null) {
			this.history = new ArrayList<>();
		}
		if (this.tiers == null) {
			this.tiers = new LinkedHashMap<>();
		}
		if (this.plays == null) {
			this.plays = new LinkedHashMap<>();
		}
	}

	public void save() {
		Config.writeJson(Config.dir().resolve("stats.json"), this);
	}

	/** Deletes every record, the history, tiers and the streak. */
	public void reset() {
		this.records.clear();
		this.history.clear();
		this.tiers.clear();
		this.plays.clear();
		this.streak = 0;
		this.lastDay = null;
		this.save();
	}

	// ------------------------------------------------------------------------------------------------------------
	// Recording
	// ------------------------------------------------------------------------------------------------------------

	/**
	 * Stores a result.
	 *
	 * @return ids of the stats that set a new personal record (empty on the very first run, nothing to beat yet)
	 */
	public Set<String> record(SessionResult result) {
		Set<String> newRecords = new HashSet<>();
		long now = System.currentTimeMillis();
		Run run = new Run();
		run.time = now;
		run.category = result.category();
		run.key = result.key();
		run.success = result.success();
		run.headline = result.headline();
		boolean scored = false;
		for (SessionResult.Stat stat : result.stats()) {
			if (!stat.record()) {
				continue;
			}
			if (!scored) {
				run.score = stat.value();
				run.scoreLabel = stat.label();
				run.scoreFormat = stat.format();
				scored = true;
			}
			String id = recordId(result.category(), result.key(), stat.id());
			Best best = this.records.get(id);
			boolean better = best != null && (stat.higherIsBetter() ? stat.value() > best.value : stat.value() < best.value);
			if (best == null || better) {
				if (better) {
					newRecords.add(stat.id());
				}
				Best updated = new Best();
				updated.value = stat.value();
				updated.higherIsBetter = stat.higherIsBetter();
				updated.label = stat.label();
				updated.format = stat.format();
				updated.time = now;
				this.records.put(id, updated);
			}
		}
		this.history.add(run);
		if (this.history.size() > HISTORY_LIMIT) {
			this.history.subList(0, this.history.size() - HISTORY_LIMIT).clear();
		}
		this.plays.merge(result.category(), 1, Integer::sum);
		this.updateTier(result);
		this.updateStreak();
		this.save();
		return newRecords;
	}

	private void updateStreak() {
		String today = LocalDate.now().toString();
		if (today.equals(this.lastDay)) {
			return;
		}
		String yesterday = LocalDate.now().minusDays(1).toString();
		this.streak = yesterday.equals(this.lastDay) ? this.streak + 1 : 1;
		this.lastDay = today;
	}

	/** Current streak of training days (0 when the last training was before yesterday). */
	public int currentStreak() {
		if (this.lastDay == null) {
			return 0;
		}
		LocalDate last = LocalDate.parse(this.lastDay);
		return last.isBefore(LocalDate.now().minusDays(1)) ? 0 : this.streak;
	}

	public boolean trainedToday() {
		return LocalDate.now().toString().equals(this.lastDay);
	}

	// ------------------------------------------------------------------------------------------------------------
	// Tiers
	// ------------------------------------------------------------------------------------------------------------

	/**
	 * Tier score 1..10 a result is worth. Bot fights: difficulty (0..5) + 1 + extra opponents, so "Legende 1v1" is
	 * 6 and "Legende 1v5" is 10. Crystal and cart: totems popped in the drill (one pop = one step).
	 */
	private void updateTier(SessionResult result) {
		String[] parts = result.key().split(":");
		int score = 0;
		String mode = null;
		if (parts.length == 4 && parts[0].equals("fight") && result.success()) {
			mode = parts[1];
			score = parseInt(parts[3]) + 1 + Math.max(0, parseInt(parts[2]) - 1);
		} else if (parts.length >= 2 && parts[0].equals("drill")) {
			String drill = parts[1];
			if (drill.equals("crystal") || drill.equals("anchor")) {
				mode = "crystal";
			} else if (drill.equals("cart")) {
				mode = "cart";
			}
			if (mode != null) {
				for (SessionResult.Stat stat : result.stats()) {
					if (stat.id().equals("pops")) {
						score = (int) Math.round(stat.value());
					}
				}
			}
		}
		if (mode != null && score > 0) {
			this.tiers.merge(mode, Math.min(score, 10), Math::max);
		}
	}

	public int tierScore(PvpMode mode) {
		return this.tiers.getOrDefault(mode.name().toLowerCase(Locale.ROOT), 0);
	}

	/** "HT3" etc., or "—" before the first win. */
	public static String tierName(int score) {
		return score <= 0 ? "—" : TIERS[Math.min(score, 10) - 1];
	}

	/** The best tier over all modes. */
	public int bestTierScore() {
		int best = 0;
		for (int score : this.tiers.values()) {
			best = Math.max(best, score);
		}
		return best;
	}

	// ------------------------------------------------------------------------------------------------------------
	// Queries
	// ------------------------------------------------------------------------------------------------------------

	public static String recordId(String category, String key, String statId) {
		return category + "|" + key + "|" + statId;
	}

	public @Nullable Best best(String category, String key, String statId) {
		return this.records.get(recordId(category, key, statId));
	}

	/** Runs whose key starts with {@code keyPrefix}, oldest first. */
	public List<Run> runs(String category, String keyPrefix) {
		List<Run> list = new ArrayList<>();
		for (Run run : this.history) {
			if (run.category.equals(category) && run.key.startsWith(keyPrefix)) {
				list.add(run);
			}
		}
		return list;
	}

	public List<Run> recent(int count) {
		int from = Math.max(0, this.history.size() - count);
		List<Run> list = new ArrayList<>(this.history.subList(from, this.history.size()));
		java.util.Collections.reverse(list);
		return list;
	}

	public int totalPlays() {
		int total = 0;
		for (int value : this.plays.values()) {
			total += value;
		}
		return total;
	}

	private static int parseInt(String text) {
		try {
			return Integer.parseInt(text);
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	// ------------------------------------------------------------------------------------------------------------
	// Formatting
	// ------------------------------------------------------------------------------------------------------------

	/** Formats a value the way {@link SessionResult.Stat#format()} asks for. */
	public static String format(double value, String format) {
		return switch (format) {
			case "pct" -> Math.round(value * 100) + " %";
			case "sec" -> String.format(Locale.GERMANY, "%.2f s", value);
			case "ms" -> Math.round(value) + " ms";
			case "dec" -> String.format(Locale.GERMANY, "%.2f", value);
			case "hearts" -> String.format(Locale.GERMANY, "%.1f ♥", value);
			case "meters" -> String.format(Locale.GERMANY, "%.1f m", value);
			case "blocks" -> String.format(Locale.GERMANY, "%.1f Blöcke", value);
			case "cm" -> String.format(Locale.GERMANY, "%.1f cm", value);
			case "deg" -> String.format(Locale.GERMANY, "%.1f°", value);
			case "sens" -> String.format(Locale.GERMANY, "%.0f %%", value * 200.0);
			default -> String.valueOf(Math.round(value));
		};
	}
}
