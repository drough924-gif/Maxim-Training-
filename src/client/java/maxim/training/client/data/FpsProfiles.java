package maxim.training.client.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import maxim.training.MaximTraining;
import maxim.training.client.config.ModConfig;
import maxim.training.client.ui.Theme;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.PrioritizeChunkUpdates;
import net.minecraft.server.level.ParticleStatus;
import org.jspecify.annotations.Nullable;

/**
 * One-click video profiles. Before the first profile is applied, every option a profile may touch is saved as its own
 * codec value, so "Rückgängig" brings back exactly what was there. Mipmaps and texture filtering stay alone: changing
 * them would reload every texture.
 */
public final class FpsProfiles {
	/** An option a profile may change, with its German name and how its values read. */
	public record Setting<T>(String key, String name, Function<Options, OptionInstance<T>> option, Function<T, String> format) {
		public OptionInstance<T> get(Options options) {
			return this.option.apply(options);
		}

		public String text(T value) {
			return this.format.apply(value);
		}

		public String current(Options options) {
			return this.text(this.get(options).get());
		}
	}

	/** One value of a profile. */
	public record Change<T>(Setting<T> setting, T value) {
		void apply(Options options) {
			this.setting.get(options).set(this.value);
		}

		public boolean active(Options options) {
			return Objects.equals(this.setting.get(options).get(), this.value);
		}

		public String name() {
			return this.setting.name();
		}

		public String current(Options options) {
			return this.setting.current(options);
		}

		public String target() {
			return this.setting.text(this.value);
		}
	}

	private static String onOff(boolean value) {
		return value ? "An" : "Aus";
	}

	private static String percent(double value) {
		return Math.round(value * 100.0) + " %";
	}

	private static final Setting<Integer> RENDER = new Setting<>("renderDistance", "Sichtweite", Options::renderDistance, v -> v + " Chunks");
	private static final Setting<Integer> SIMULATION = new Setting<>("simulationDistance", "Simulationsdistanz", Options::simulationDistance,
		v -> v + " Chunks");
	private static final Setting<Double> ENTITY_DISTANCE = new Setting<>("entityDistanceScaling", "Objekt-Sichtweite", Options::entityDistanceScaling,
		FpsProfiles::percent);
	private static final Setting<Integer> FPS_LIMIT = new Setting<>("framerateLimit", "FPS-Limit", Options::framerateLimit,
		v -> v >= 260 ? "Unbegrenzt" : v + " FPS");
	private static final Setting<Boolean> VSYNC = new Setting<>("enableVsync", "VSync", Options::enableVsync, FpsProfiles::onOff);
	private static final Setting<CloudStatus> CLOUDS = new Setting<>("cloudStatus", "Wolken", Options::cloudStatus, v -> switch (v) {
		case OFF -> "Aus";
		case FAST -> "Schnell";
		case FANCY -> "Schön";
	});
	private static final Setting<ParticleStatus> PARTICLES = new Setting<>("particles", "Partikel", Options::particles, v -> switch (v) {
		case ALL -> "Alle";
		case DECREASED -> "Weniger";
		case MINIMAL -> "Minimal";
	});
	private static final Setting<Boolean> SHADOWS = new Setting<>("entityShadows", "Objektschatten", Options::entityShadows, FpsProfiles::onOff);
	private static final Setting<Boolean> SMOOTH_LIGHT = new Setting<>("ambientOcclusion", "Weiche Beleuchtung", Options::ambientOcclusion,
		FpsProfiles::onOff);
	private static final Setting<Integer> BIOME_BLEND = new Setting<>("biomeBlendRadius", "Biomübergang", Options::biomeBlendRadius,
		v -> v == 0 ? "Aus" : (2 * v + 1) + "×" + (2 * v + 1));
	private static final Setting<Boolean> BOBBING = new Setting<>("bobView", "Kamera-Wackeln", Options::bobView, FpsProfiles::onOff);
	private static final Setting<Double> FOV_EFFECTS = new Setting<>("fovEffectScale", "Sichtfeld-Effekte", Options::fovEffectScale,
		FpsProfiles::percent);
	private static final Setting<Double> SCREEN_EFFECTS = new Setting<>("screenEffectScale", "Bildschirm-Verzerrung", Options::screenEffectScale,
		FpsProfiles::percent);
	private static final Setting<Double> DAMAGE_TILT = new Setting<>("damageTiltStrength", "Kippen bei Treffern", Options::damageTiltStrength,
		FpsProfiles::percent);
	private static final Setting<Integer> MENU_BLUR = new Setting<>("menuBackgroundBlurriness", "Menü-Unschärfe", Options::menuBackgroundBlurriness,
		v -> v == 0 ? "Aus" : String.valueOf(v));
	private static final Setting<Boolean> LEAVES = new Setting<>("cutoutLeaves", "Laub", Options::cutoutLeaves, v -> v ? "Durchsichtig" : "Einfach");
	private static final Setting<Boolean> TRANSPARENCY = new Setting<>("improvedTransparency", "Bessere Transparenz", Options::improvedTransparency,
		FpsProfiles::onOff);
	private static final Setting<Boolean> FOG = new Setting<>("improvedFog", "Besserer Nebel", Options::improvedFog, FpsProfiles::onOff);
	private static final Setting<Integer> WEATHER = new Setting<>("weatherRadius", "Wetter-Radius", Options::weatherRadius, v -> v + " Blöcke");
	private static final Setting<Double> CHUNK_FADE = new Setting<>("chunkSectionFadeInTime", "Chunks einblenden", Options::chunkSectionFadeInTime,
		v -> v <= 0.0 ? "Aus" : String.format(Locale.GERMAN, "%.2f s", v));
	private static final Setting<PrioritizeChunkUpdates> CHUNK_UPDATES = new Setting<>("prioritizeChunkUpdates", "Chunk-Updates",
		Options::prioritizeChunkUpdates, v -> switch (v) {
			case NONE -> "Im Hintergrund";
			case PLAYER_AFFECTED -> "Halb blockierend";
			case NEARBY -> "Blockierend";
		});
	private static final Setting<AttackIndicatorStatus> ATTACK_INDICATOR = new Setting<>("attackIndicator", "Schlag-Anzeige",
		Options::attackIndicator, v -> switch (v) {
			case OFF -> "Aus";
			case CROSSHAIR -> "Fadenkreuz";
			case HOTBAR -> "Hotbar";
		});

	private static final List<Setting<?>> ALL = List.of(RENDER, SIMULATION, ENTITY_DISTANCE, FPS_LIMIT, VSYNC, CLOUDS, PARTICLES, SHADOWS,
		SMOOTH_LIGHT, BIOME_BLEND, BOBBING, FOV_EFFECTS, SCREEN_EFFECTS, DAMAGE_TILT, MENU_BLUR, LEAVES, TRANSPARENCY, FOG, WEATHER, CHUNK_FADE,
		CHUNK_UPDATES, ATTACK_INDICATOR);

	public enum Profile {
		PVP("PvP", "swords", Theme.VIOLET, "Maximale FPS für Kämpfe: kein Wackeln, kein Zoom beim Sprinten, freie Sicht.", List.of(
			new Change<>(RENDER, 8),
			new Change<>(SIMULATION, 6),
			new Change<>(ENTITY_DISTANCE, 0.75),
			new Change<>(FPS_LIMIT, 260),
			new Change<>(VSYNC, false),
			new Change<>(CLOUDS, CloudStatus.OFF),
			new Change<>(PARTICLES, ParticleStatus.DECREASED),
			new Change<>(SHADOWS, false),
			new Change<>(SMOOTH_LIGHT, false),
			new Change<>(BIOME_BLEND, 0),
			new Change<>(LEAVES, false),
			new Change<>(TRANSPARENCY, false),
			new Change<>(FOG, false),
			new Change<>(WEATHER, 5),
			new Change<>(CHUNK_FADE, 0.0),
			new Change<>(CHUNK_UPDATES, PrioritizeChunkUpdates.NONE),
			new Change<>(MENU_BLUR, 0),
			new Change<>(BOBBING, false),
			new Change<>(FOV_EFFECTS, 0.0),
			new Change<>(SCREEN_EFFECTS, 0.0),
			new Change<>(DAMAGE_TILT, 0.0),
			new Change<>(ATTACK_INDICATOR, AttackIndicatorStatus.CROSSHAIR))),
		BALANCED("Ausgewogen", "sliders", Theme.SKY, "Spürbar mehr FPS, ohne dass die Welt hässlich wird.", List.of(
			new Change<>(RENDER, 12),
			new Change<>(SIMULATION, 8),
			new Change<>(FPS_LIMIT, 260),
			new Change<>(VSYNC, false),
			new Change<>(CLOUDS, CloudStatus.FAST),
			new Change<>(PARTICLES, ParticleStatus.DECREASED),
			new Change<>(BIOME_BLEND, 1),
			new Change<>(TRANSPARENCY, false),
			new Change<>(WEATHER, 5),
			new Change<>(CHUNK_FADE, 0.0))),
		LOW_END("Schwacher PC", "cpu", Theme.SUCCESS, "Alles runter, was Leistung frisst. Für Laptops und ältere PCs.", List.of(
			new Change<>(RENDER, 6),
			new Change<>(SIMULATION, 5),
			new Change<>(ENTITY_DISTANCE, 0.5),
			new Change<>(FPS_LIMIT, 260),
			new Change<>(VSYNC, false),
			new Change<>(CLOUDS, CloudStatus.OFF),
			new Change<>(PARTICLES, ParticleStatus.MINIMAL),
			new Change<>(SHADOWS, false),
			new Change<>(SMOOTH_LIGHT, false),
			new Change<>(BIOME_BLEND, 0),
			new Change<>(LEAVES, false),
			new Change<>(TRANSPARENCY, false),
			new Change<>(FOG, false),
			new Change<>(WEATHER, 3),
			new Change<>(CHUNK_FADE, 0.0),
			new Change<>(CHUNK_UPDATES, PrioritizeChunkUpdates.NONE),
			new Change<>(MENU_BLUR, 0)));

		public final String label;
		public final String icon;
		public final int color;
		public final String description;
		public final List<Change<?>> changes;

		Profile(String label, String icon, int color, String description, List<Change<?>> changes) {
			this.label = label;
			this.icon = icon;
			this.color = color;
			this.description = description;
			this.changes = changes;
		}
	}

	private FpsProfiles() {
	}

	/** Applies a profile; the values from before the first profile are kept, so undo always goes back to the start. */
	public static int apply(Profile profile) {
		Options options = Minecraft.getInstance().options;
		ModConfig cfg = ModConfig.get();
		if (cfg.fpsBackup == null) {
			cfg.fpsBackup = backup(options);
		}
		int changed = 0;
		for (Change<?> change : profile.changes) {
			if (!change.active(options)) {
				change.apply(options);
				changed++;
			}
		}
		options.save();
		cfg.fpsPreset = profile.name();
		cfg.save();
		return changed;
	}

	/** Puts every option back the way it was before the first profile. */
	public static boolean undo() {
		ModConfig cfg = ModConfig.get();
		Map<String, String> backup = cfg.fpsBackup;
		if (backup == null) {
			return false;
		}
		Options options = Minecraft.getInstance().options;
		for (Setting<?> setting : ALL) {
			String value = backup.get(setting.key());
			if (value != null) {
				restore(options, setting, value);
			}
		}
		options.save();
		cfg.fpsBackup = null;
		cfg.fpsPreset = "";
		cfg.save();
		return true;
	}

	/** VSync off and no FPS limit, undoable like a profile. */
	public static void fixLimits() {
		Options options = Minecraft.getInstance().options;
		ModConfig cfg = ModConfig.get();
		if (cfg.fpsBackup == null) {
			cfg.fpsBackup = backup(options);
		}
		VSYNC.get(options).set(false);
		FPS_LIMIT.get(options).set(260);
		options.save();
		cfg.save();
	}

	public static boolean canUndo() {
		return ModConfig.get().fpsBackup != null;
	}

	/** The applied profile, as long as all of its values are still set. */
	public static @Nullable Profile active() {
		String name = ModConfig.get().fpsPreset;
		Options options = Minecraft.getInstance().options;
		for (Profile profile : Profile.values()) {
			if (profile.name().equals(name)) {
				return profile.changes.stream().allMatch(change -> change.active(options)) ? profile : null;
			}
		}
		return null;
	}

	/** How many values of a profile differ from the current settings. */
	public static int pending(Profile profile) {
		Options options = Minecraft.getInstance().options;
		return (int) profile.changes.stream().filter(change -> !change.active(options)).count();
	}

	private static Map<String, String> backup(Options options) {
		Map<String, String> values = new LinkedHashMap<>();
		for (Setting<?> setting : ALL) {
			String encoded = encode(setting.get(options));
			if (encoded != null) {
				values.put(setting.key(), encoded);
			}
		}
		return values;
	}

	private static <T> @Nullable String encode(OptionInstance<T> option) {
		return option.codec().encodeStart(JsonOps.INSTANCE, option.get()).result().map(JsonElement::toString).orElse(null);
	}

	private static <T> void restore(Options options, Setting<T> setting, String value) {
		OptionInstance<T> option = setting.get(options);
		try {
			option.codec().parse(JsonOps.INSTANCE, JsonParser.parseString(value)).result().ifPresent(option::set);
		} catch (RuntimeException e) {
			MaximTraining.LOGGER.warn("Could not restore option {}", setting.key(), e);
		}
	}

	/** All values of the settings a profile may change, for the "what changes" list. */
	public static List<Change<?>> changes(Profile profile) {
		return new ArrayList<>(profile.changes);
	}
}
