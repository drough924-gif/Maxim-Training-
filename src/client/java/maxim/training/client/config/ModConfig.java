package maxim.training.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import maxim.training.MaximTraining;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;

/** Settings of the mod, stored in {@code config/maximtraining.json}. */
public final class ModConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("maximtraining.json");
	private static @Nullable ModConfig instance;

	// --- personal ---
	public String name = "Maxim";
	public boolean welcomeSeen;

	// --- interface ---
	public boolean animations = true;
	public boolean uiSounds = true;
	public boolean blur = true;
	/** 0 small, 1 normal, 2 large. */
	public int uiSize = 1;
	/** HUD corner: 0 top left, 1 top right. */
	public int hudCorner = 0;
	public boolean hudEnabled = true;

	// --- hotbar trainer ---
	public int hotbarDifficulty = 1;
	public int hotbarRounds = 1;
	/** 0 numbers, 1 item names, 2 mixed. */
	public int hotbarMode = 2;
	public boolean hotbarVoice = true;
	/** Sector whose kit the hotbar page loads (crystal has nine different items). */
	public String hotbarKit = "crystal";

	// --- aim lab ---
	public String aimMode = "gridshot";
	public int aimDifficulty = 2;
	/** Index into the duration options. */
	public int aimDuration = 1;
	/** Bots at the start of bot tracking (more can be added during the session). */
	public int trackerBots = 1;

	// --- fights & drills ---
	public String sector = "sword";
	public int fightDifficulty = 1;
	public int fightCount = 1;
	public int drillDifficulty = 1;
	public String mlgVariant = "water";
	public int bowTargets = 1;

	// --- sensitivity ---
	/** Sensitivity before the last sens finder change (Minecraft option value 0..1), or -1. */
	public double sensBackup = -1.0;
	public double sensRecommended = -1.0;

	// --- knowledge ---
	/** Technique ids that were opened at least once. */
	public List<String> readTechniques = new ArrayList<>();
	/** 0 all levels, 1 beginner, 2 advanced, 3 pro. */
	public int techniqueLevel = 0;
	/** Video ids that were opened at least once. */
	public List<String> watchedVideos = new ArrayList<>();
	/** Topic filter of the video page, "" for all. */
	public String videoTopic = "";
	public boolean videoThumbnails = true;

	// --- fps ---
	/** Video options before the first FPS preset, null when nothing was changed. */
	public @Nullable Map<String, String> fpsBackup;
	public String fpsPreset = "";

	public static ModConfig get() {
		if (instance == null) {
			instance = load();
		}
		return instance;
	}

	private static ModConfig load() {
		if (Files.exists(FILE)) {
			try (Reader reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
				ModConfig config = GSON.fromJson(reader, ModConfig.class);
				if (config != null) {
					config.sanitize();
					return config;
				}
			} catch (Exception e) {
				MaximTraining.LOGGER.warn("Konfiguration unlesbar, Standardwerte werden benutzt", e);
			}
		}
		return new ModConfig();
	}

	private void sanitize() {
		if (this.name == null || this.name.isBlank()) {
			this.name = "Maxim";
		}
		this.name = this.name.strip();
		if (this.name.length() > 20) {
			this.name = this.name.substring(0, 20);
		}
		this.uiSize = Math.clamp(this.uiSize, 0, 2);
		this.hudCorner = Math.clamp(this.hudCorner, 0, 1);
		this.hotbarDifficulty = Math.clamp(this.hotbarDifficulty, 0, 5);
		this.hotbarRounds = Math.clamp(this.hotbarRounds, 0, 3);
		this.hotbarMode = Math.clamp(this.hotbarMode, 0, 2);
		this.aimDifficulty = Math.clamp(this.aimDifficulty, 0, 5);
		this.aimDuration = Math.clamp(this.aimDuration, 0, 2);
		this.trackerBots = Math.clamp(this.trackerBots, 1, 5);
		this.fightDifficulty = Math.clamp(this.fightDifficulty, 0, 5);
		this.fightCount = Math.clamp(this.fightCount, 1, 4);
		this.drillDifficulty = Math.clamp(this.drillDifficulty, 0, 5);
		this.bowTargets = Math.clamp(this.bowTargets, 1, 3);
		if (this.aimMode == null) {
			this.aimMode = "gridshot";
		}
		if (this.sector == null) {
			this.sector = "sword";
		}
		if (this.mlgVariant == null) {
			this.mlgVariant = "water";
		}
		if (this.fpsPreset == null) {
			this.fpsPreset = "";
		}
		if (this.readTechniques == null) {
			this.readTechniques = new ArrayList<>();
		}
		if (this.watchedVideos == null) {
			this.watchedVideos = new ArrayList<>();
		}
		if (this.videoTopic == null) {
			this.videoTopic = "";
		}
		this.techniqueLevel = Math.clamp(this.techniqueLevel, 0, 3);
	}

	public void save() {
		try {
			Files.createDirectories(FILE.getParent());
			Path tmp = FILE.resolveSibling("maximtraining.json.tmp");
			try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
				GSON.toJson(this, writer);
			}
			Files.move(tmp, FILE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			MaximTraining.LOGGER.warn("Konfiguration konnte nicht gespeichert werden", e);
		}
	}

	/** Remembers a video or technique as seen (no duplicates). */
	public static void mark(List<String> list, String id) {
		if (!list.contains(id)) {
			list.add(id);
		}
	}

	public Map<String, String> fpsBackupOrCreate() {
		if (this.fpsBackup == null) {
			this.fpsBackup = new LinkedHashMap<>();
		}
		return this.fpsBackup;
	}
}
