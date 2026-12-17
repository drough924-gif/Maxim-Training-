package maxim.training.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import maxim.training.MaximTraining;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;

/** Training history, personal bests and the rank, stored in {@code config/maximtraining-stats.json}. */
public final class Stats {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("maximtraining-stats.json");
	private static final int HISTORY = 200;
	private static @Nullable Stats instance;

	public long xp;
	public int sessions;
	public long trainingSeconds;
	public Map<String, Best> bests = new LinkedHashMap<>();
	public List<Entry> history = new ArrayList<>();
	public List<String> days = new ArrayList<>();
	/** Per mode: how often it was played and won, and which levels were beaten (kept forever, unlike the history). */
	public Map<String, Progress> progress = new LinkedHashMap<>();

	public static final class Entry {
		public String mode = "";
		public String title = "";
		public int difficulty;
		public boolean success;
		public int score;
		public int xp;
		public long time;
		public List<String> stats = new ArrayList<>();
	}

	public static final class Best {
		public int score;
		public long time;
		public int difficulty;
	}

	/** Result of {@link #record}. */
	public static final class Progress {
		public int played;
		public int won;
		/** Bit {@code i} is set once level {@code i} was won. */
		public int beaten;

		public boolean beaten(int level) {
			return (this.beaten >> level & 1) != 0;
		}

		/** Number of different levels won. */
		public int levels() {
			return Integer.bitCount(this.beaten);
		}

		/** The hardest level won, or -1. */
		public int highest() {
			return 31 - Integer.numberOfLeadingZeros(this.beaten);
		}
	}

	private static final Progress NONE = new Progress();

	public record Outcome(int xp, boolean newBest, int previousBest, Rank rankBefore, Rank rankAfter) {
		public boolean rankUp() {
			return this.rankAfter.ordinal() > this.rankBefore.ordinal();
		}
	}

	public static Stats get() {
		if (instance == null) {
			instance = load();
		}
		return instance;
	}

	private static Stats load() {
		if (Files.exists(FILE)) {
			try (Reader reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
				Stats stats = GSON.fromJson(reader, Stats.class);
				if (stats != null) {
					if (stats.bests == null) {
						stats.bests = new LinkedHashMap<>();
					}
					if (stats.history == null) {
						stats.history = new ArrayList<>();
					}
					if (stats.days == null) {
						stats.days = new ArrayList<>();
					}
					if (stats.progress == null) {
						// files from before the progress map: rebuild it from the kept history
						stats.progress = new LinkedHashMap<>();
						for (Entry e : stats.history) {
							stats.count(e.mode, e.difficulty, e.success);
						}
					}
					return stats;
				}
			} catch (Exception e) {
				MaximTraining.LOGGER.warn("Statistik unlesbar, neue wird angelegt", e);
			}
		}
		return new Stats();
	}

	public void save() {
		try {
			Files.createDirectories(FILE.getParent());
			Path tmp = FILE.resolveSibling("maximtraining-stats.json.tmp");
			try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
				GSON.toJson(this, writer);
			}
			Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			MaximTraining.LOGGER.warn("Statistik konnte nicht gespeichert werden", e);
		}
	}

	/**
	 * Stores a finished training.
	 *
	 * @param mode    key for personal bests, e.g. "aim.gridshot" or "fight.sword.2"
	 * @param seconds how long it took
	 */
	public Outcome record(String mode, String title, int difficulty, boolean success, int score, List<String> details, int seconds) {
		Rank before = this.rank();
		int clamped = Math.clamp(score, 0, 100);
		float diff = 1.0F + Math.clamp(difficulty, 0, 5) * 0.25F;
		int gained = Math.round((12.0F + clamped * 0.9F) * diff * (success ? 1.0F : 0.6F) + Math.min(30, seconds / 6));
		Entry entry = new Entry();
		entry.mode = mode;
		entry.title = title;
		entry.difficulty = difficulty;
		entry.success = success;
		entry.score = clamped;
		entry.xp = gained;
		entry.time = System.currentTimeMillis();
		entry.stats = new ArrayList<>(details);
		this.history.addFirst(entry);
		while (this.history.size() > HISTORY) {
			this.history.removeLast();
		}
		Best best = this.bests.get(mode);
		int previous = best == null ? -1 : best.score;
		boolean newBest = best == null || clamped > best.score;
		if (newBest) {
			Best b = new Best();
			b.score = clamped;
			b.time = entry.time;
			b.difficulty = difficulty;
			this.bests.put(mode, b);
		}
		this.count(mode, difficulty, success);
		this.xp += gained;
		this.sessions++;
		this.trainingSeconds += Math.max(0, seconds);
		String today = LocalDate.now().toString();
		if (!this.days.contains(today)) {
			this.days.add(today);
		}
		this.save();
		return new Outcome(gained, newBest && previous >= 0, previous, before, this.rank());
	}

	public Rank rank() {
		return Rank.of(this.xp);
	}

	private void count(String mode, int difficulty, boolean success) {
		Progress progress = this.progress.computeIfAbsent(mode, key -> new Progress());
		progress.played++;
		if (success) {
			progress.won++;
			progress.beaten |= 1 << Math.clamp(difficulty, 0, 5);
		}
	}

	/** Played/won counts of a mode; an empty record (do not change it) when it was never played. */
	public Progress progress(String mode) {
		return this.progress.getOrDefault(mode, NONE);
	}

	public int best(String mode) {
		Best best = this.bests.get(mode);
		return best == null ? -1 : best.score;
	}

	/** Days in a row with at least one training, ending today or yesterday. */
	public int streak() {
		LocalDate day = LocalDate.now();
		if (!this.days.contains(day.toString())) {
			day = day.minusDays(1);
		}
		int streak = 0;
		while (this.days.contains(day.toString())) {
			streak++;
			day = day.minusDays(1);
		}
		return streak;
	}

	/** True when a result with a mode starting with {@code prefix} was recorded today. */
	public boolean doneToday(String prefix) {
		LocalDate today = LocalDate.now();
		for (Entry e : this.history) {
			LocalDate day = java.time.Instant.ofEpochMilli(e.time).atZone(java.time.ZoneId.systemDefault()).toLocalDate();
			if (!day.equals(today)) {
				break;
			}
			if (e.mode.startsWith(prefix)) {
				return true;
			}
		}
		return false;
	}

	/** Last scores of a mode, oldest first. */
	public List<Integer> recentScores(String prefix, int max) {
		List<Integer> out = new ArrayList<>();
		for (Entry e : this.history) {
			if (e.mode.startsWith(prefix)) {
				out.addFirst(e.score);
				if (out.size() >= max) {
					break;
				}
			}
		}
		return out;
	}

	public void reset() {
		this.xp = 0;
		this.sessions = 0;
		this.trainingSeconds = 0;
		this.bests.clear();
		this.history.clear();
		this.days.clear();
		this.progress.clear();
		this.save();
	}
}
