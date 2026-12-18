package de.maxim.pvplegend.client.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import de.maxim.pvplegend.PvpLegend;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;

/** Client settings, stored as {@code config/pvplegend/settings.json}. */
public final class Config {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static @Nullable Config instance;

	/** Name used in the greeting. */
	public String name = "Maxim";
	/** Inter instead of the Minecraft font. */
	public boolean smoothFont = true;
	/** Speak hotbar callouts. */
	public boolean voice = true;
	/** Small click/success sounds in trainers. */
	public boolean sounds = true;
	/** Training panel in the corner during server trainings. */
	public boolean showHud = true;
	/** Mouse DPI, used to show cm/360. */
	public int dpi = 800;
	/** Last opened tab of the hub. */
	public int tab = 0;
	/** Remembered choices of the hub (difficulty, mode, ...), by key. */
	public Map<String, Integer> choices = new LinkedHashMap<>();
	/** Video settings before "FPS optimieren" was applied (null when nothing to undo). */
	public @Nullable Map<String, String> fpsBackup;
	/** Name of the FPS profile that was applied last. */
	public @Nullable String fpsProfile;
	/** Day (ISO date) a guide or video was opened, for the daily plan. */
	public @Nullable String learnedDay;
	/** Guides already read, by id. */
	public Set<String> readGuides = new LinkedHashSet<>();

	/** Marks today's "Wissen" step of the plan as done. */
	public void markLearned() {
		String today = LocalDate.now().toString();
		if (!today.equals(this.learnedDay)) {
			this.learnedDay = today;
			this.save();
		}
	}

	public boolean learnedToday() {
		return LocalDate.now().toString().equals(this.learnedDay);
	}

	public static Config get() {
		if (instance == null) {
			instance = load();
		}
		return instance;
	}

	public static Path dir() {
		return FabricLoader.getInstance().getConfigDir().resolve(PvpLegend.MOD_ID);
	}

	private static Config load() {
		Path file = dir().resolve("settings.json");
		if (Files.isRegularFile(file)) {
			try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
				Config config = GSON.fromJson(reader, Config.class);
				if (config != null) {
					config.sanitize();
					return config;
				}
			} catch (Exception e) {
				PvpLegend.LOG.warn("Einstellungen konnten nicht gelesen werden, nutze Standardwerte", e);
			}
		}
		return new Config();
	}

	private void sanitize() {
		if (this.name == null || this.name.isBlank()) {
			this.name = "Maxim";
		}
		if (this.choices == null) {
			this.choices = new LinkedHashMap<>();
		}
		if (this.readGuides == null) {
			this.readGuides = new LinkedHashSet<>();
		}
		this.name = this.name.strip();
		if (this.name.length() > 16) {
			this.name = this.name.substring(0, 16);
		}
		this.dpi = Math.clamp(this.dpi, 100, 32000);
	}

	public int choice(String key, int fallback) {
		Integer value = this.choices.get(key);
		return value == null ? fallback : value;
	}

	public void choose(String key, int value) {
		Integer old = this.choices.put(key, value);
		if (old == null || old != value) {
			this.save();
		}
	}

	public void save() {
		writeJson(dir().resolve("settings.json"), this);
	}

	static void writeJson(Path file, Object value) {
		try {
			Files.createDirectories(file.getParent());
			Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
			try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
				GSON.toJson(value, writer);
			}
			try {
				Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (IOException e) {
				Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			PvpLegend.LOG.warn("Konnte {} nicht speichern", file, e);
		}
	}

	static Gson gson() {
		return GSON;
	}
}
