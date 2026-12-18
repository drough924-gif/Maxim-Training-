package de.maxim.pvplegend.client.content;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import de.maxim.pvplegend.PvpLegend;
import de.maxim.pvplegend.client.data.Config;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.PrioritizeChunkUpdates;
import net.minecraft.server.level.ParticleStatus;
import org.jspecify.annotations.Nullable;

/**
 * One-click video profiles. Before the first profile is applied the touched options are saved (as their own codec
 * values) so "Rückgängig" brings back exactly what was there. Mipmaps and texture filtering are left alone: changing
 * them would reload every texture.
 */
public final class FpsOptimizer {
	/** An option this optimizer may change. */
	public record Setting<T>(String key, Function<Options, OptionInstance<T>> option) {
		OptionInstance<T> get(Options options) {
			return this.option.apply(options);
		}
	}

	private static final Setting<Integer> RENDER = new Setting<>("renderDistance", Options::renderDistance);
	private static final Setting<Integer> SIMULATION = new Setting<>("simulationDistance", Options::simulationDistance);
	private static final Setting<Double> ENTITY_DISTANCE = new Setting<>("entityDistanceScaling", Options::entityDistanceScaling);
	private static final Setting<Integer> FPS_LIMIT = new Setting<>("framerateLimit", Options::framerateLimit);
	private static final Setting<Boolean> VSYNC = new Setting<>("enableVsync", Options::enableVsync);
	private static final Setting<CloudStatus> CLOUDS = new Setting<>("cloudStatus", Options::cloudStatus);
	private static final Setting<ParticleStatus> PARTICLES = new Setting<>("particles", Options::particles);
	private static final Setting<Boolean> SHADOWS = new Setting<>("entityShadows", Options::entityShadows);
	private static final Setting<Boolean> SMOOTH_LIGHT = new Setting<>("ambientOcclusion", Options::ambientOcclusion);
	private static final Setting<Integer> BIOME_BLEND = new Setting<>("biomeBlendRadius", Options::biomeBlendRadius);
	private static final Setting<Boolean> BOBBING = new Setting<>("bobView", Options::bobView);
	private static final Setting<Double> FOV_EFFECTS = new Setting<>("fovEffectScale", Options::fovEffectScale);
	private static final Setting<Double> SCREEN_EFFECTS = new Setting<>("screenEffectScale", Options::screenEffectScale);
	private static final Setting<Double> DAMAGE_TILT = new Setting<>("damageTiltStrength", Options::damageTiltStrength);
	private static final Setting<Integer> MENU_BLUR = new Setting<>("menuBackgroundBlurriness", Options::menuBackgroundBlurriness);
	private static final Setting<Boolean> LEAVES = new Setting<>("cutoutLeaves", Options::cutoutLeaves);
	private static final Setting<Boolean> TRANSPARENCY = new Setting<>("improvedTransparency", Options::improvedTransparency);
	private static final Setting<Boolean> FOG = new Setting<>("improvedFog", Options::improvedFog);
	private static final Setting<Integer> WEATHER = new Setting<>("weatherRadius", Options::weatherRadius);
	private static final Setting<Double> CHUNK_FADE = new Setting<>("chunkSectionFadeInTime", Options::chunkSectionFadeInTime);
	private static final Setting<PrioritizeChunkUpdates> CHUNK_UPDATES = new Setting<>("prioritizeChunkUpdates", Options::prioritizeChunkUpdates);
	private static final Setting<AttackIndicatorStatus> ATTACK_INDICATOR = new Setting<>("attackIndicator", Options::attackIndicator);

	private static final List<Setting<?>> ALL = List.of(RENDER, SIMULATION, ENTITY_DISTANCE, FPS_LIMIT, VSYNC, CLOUDS, PARTICLES, SHADOWS,
			SMOOTH_LIGHT, BIOME_BLEND, BOBBING, FOV_EFFECTS, SCREEN_EFFECTS, DAMAGE_TILT, MENU_BLUR, LEAVES, TRANSPARENCY, FOG, WEATHER, CHUNK_FADE,
			CHUNK_UPDATES, ATTACK_INDICATOR);

	/** One value of a profile. */
	public record Change<T>(Setting<T> setting, T value, String label) {
		void apply(Options options) {
			this.setting.get(options).set(this.value);
		}

		boolean active(Options options) {
			return Objects.equals(this.setting.get(options).get(), this.value);
		}
	}

	public enum Profile {
		PVP("PvP", "Maximale FPS für Kämpfe: weniger Sichtweite, keine Wolken, kein Wackeln und Kippen der Kamera.", List.of(
				new Change<>(RENDER, 8, "Sichtweite 8 Chunks"),
				new Change<>(SIMULATION, 6, "Simulationsdistanz 6"),
				new Change<>(ENTITY_DISTANCE, 0.75, "Objekte bis 75 % Entfernung"),
				new Change<>(FPS_LIMIT, 260, "FPS unbegrenzt"),
				new Change<>(VSYNC, false, "VSync aus"),
				new Change<>(CLOUDS, CloudStatus.OFF, "Wolken aus"),
				new Change<>(PARTICLES, ParticleStatus.DECREASED, "Partikel verringert"),
				new Change<>(SHADOWS, false, "Objektschatten aus"),
				new Change<>(SMOOTH_LIGHT, false, "Weiche Beleuchtung aus"),
				new Change<>(BIOME_BLEND, 0, "Biomübergang aus"),
				new Change<>(LEAVES, false, "Einfaches Laub"),
				new Change<>(TRANSPARENCY, false, "Verbesserte Transparenz aus"),
				new Change<>(FOG, false, "Verbesserter Nebel aus"),
				new Change<>(WEATHER, 5, "Wetter-Radius 5"),
				new Change<>(CHUNK_FADE, 0.0, "Chunks ohne Einblenden"),
				new Change<>(CHUNK_UPDATES, PrioritizeChunkUpdates.NONE, "Chunk-Updates im Hintergrund"),
				new Change<>(MENU_BLUR, 0, "Menü-Unschärfe aus"),
				new Change<>(BOBBING, false, "Kamera-Wackeln aus"),
				new Change<>(FOV_EFFECTS, 0.0, "Sichtfeld-Effekte aus (kein Zoom beim Sprinten)"),
				new Change<>(SCREEN_EFFECTS, 0.0, "Bildschirm-Verzerrung aus"),
				new Change<>(DAMAGE_TILT, 0.0, "Kein Kippen bei Treffern"),
				new Change<>(ATTACK_INDICATOR, AttackIndicatorStatus.CROSSHAIR, "Schlag-Anzeige am Fadenkreuz"))),
		BALANCED("Ausgewogen", "Spürbar mehr FPS, ohne dass die Welt hässlich wird.", List.of(
				new Change<>(RENDER, 12, "Sichtweite 12 Chunks"),
				new Change<>(SIMULATION, 8, "Simulationsdistanz 8"),
				new Change<>(FPS_LIMIT, 260, "FPS unbegrenzt"),
				new Change<>(VSYNC, false, "VSync aus"),
				new Change<>(CLOUDS, CloudStatus.FAST, "Einfache Wolken"),
				new Change<>(PARTICLES, ParticleStatus.DECREASED, "Partikel verringert"),
				new Change<>(BIOME_BLEND, 1, "Biomübergang klein"),
				new Change<>(TRANSPARENCY, false, "Verbesserte Transparenz aus"),
				new Change<>(WEATHER, 5, "Wetter-Radius 5"),
				new Change<>(CHUNK_FADE, 0.0, "Chunks ohne Einblenden"))),
		LOW_END("Schwacher PC", "Alles runter, was Leistung frisst. Für Laptops und ältere PCs.", List.of(
				new Change<>(RENDER, 6, "Sichtweite 6 Chunks"),
				new Change<>(SIMULATION, 5, "Simulationsdistanz 5"),
				new Change<>(ENTITY_DISTANCE, 0.5, "Objekte bis 50 % Entfernung"),
				new Change<>(FPS_LIMIT, 260, "FPS unbegrenzt"),
				new Change<>(VSYNC, false, "VSync aus"),
				new Change<>(CLOUDS, CloudStatus.OFF, "Wolken aus"),
				new Change<>(PARTICLES, ParticleStatus.MINIMAL, "Partikel minimal"),
				new Change<>(SHADOWS, false, "Objektschatten aus"),
				new Change<>(SMOOTH_LIGHT, false, "Weiche Beleuchtung aus"),
				new Change<>(BIOME_BLEND, 0, "Biomübergang aus"),
				new Change<>(LEAVES, false, "Einfaches Laub"),
				new Change<>(TRANSPARENCY, false, "Verbesserte Transparenz aus"),
				new Change<>(FOG, false, "Verbesserter Nebel aus"),
				new Change<>(WEATHER, 3, "Wetter-Radius 3"),
				new Change<>(CHUNK_FADE, 0.0, "Chunks ohne Einblenden"),
				new Change<>(CHUNK_UPDATES, PrioritizeChunkUpdates.NONE, "Chunk-Updates im Hintergrund"),
				new Change<>(MENU_BLUR, 0, "Menü-Unschärfe aus")));

		public final String label;
		public final String description;
		public final List<Change<?>> changes;

		Profile(String label, String description, List<Change<?>> changes) {
			this.label = label;
			this.description = description;
			this.changes = changes;
		}
	}

	private FpsOptimizer() {
	}

	/** Applies a profile, saving the previous values first (only once, so undo always goes back to the original). */
	public static void apply(Profile profile) {
		Minecraft minecraft = Minecraft.getInstance();
		Options options = minecraft.options;
		Config config = Config.get();
		if (config.fpsBackup == null) {
			config.fpsBackup = backup(options);
		}
		for (Change<?> change : profile.changes) {
			change.apply(options);
		}
		options.save();
		config.fpsProfile = profile.name();
		config.save();
	}

	/** Puts every option back the way it was before the first profile. */
	public static boolean undo() {
		Config config = Config.get();
		Map<String, String> backup = config.fpsBackup;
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
		config.fpsBackup = null;
		config.fpsProfile = null;
		config.save();
		return true;
	}

	public static boolean canUndo() {
		return Config.get().fpsBackup != null;
	}

	/** The applied profile, if its values are all still set. */
	public static @Nullable Profile active() {
		String name = Config.get().fpsProfile;
		if (name == null) {
			return null;
		}
		for (Profile profile : Profile.values()) {
			if (profile.name().equals(name)) {
				Options options = Minecraft.getInstance().options;
				return profile.changes.stream().allMatch(change -> change.active(options)) ? profile : null;
			}
		}
		return null;
	}

	/** How many changes of a profile differ from the current settings. */
	public static int pending(Profile profile) {
		Options options = Minecraft.getInstance().options;
		return (int) profile.changes.stream().filter(change -> !change.active(options)).count();
	}

	/** The labels of a profile that would change something right now. */
	public static List<String> preview(Profile profile) {
		Options options = Minecraft.getInstance().options;
		List<String> labels = new ArrayList<>();
		for (Change<?> change : profile.changes) {
			if (!change.active(options)) {
				labels.add(change.label());
			}
		}
		return labels;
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
			PvpLegend.LOG.warn("Konnte {} nicht zurücksetzen", setting.key(), e);
		}
	}
}
