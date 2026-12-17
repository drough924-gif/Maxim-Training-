package maxim.training.client.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import maxim.training.MaximTraining;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import org.jspecify.annotations.Nullable;

/**
 * The mods that really bring FPS (checked on Modrinth for this Minecraft version) and a one-click install: the newest
 * Fabric file for this game version is downloaded from Modrinth into the mods folder and checked against its SHA-512.
 * New mods load on the next start.
 */
public final class PerfMods {
	public enum Impact {
		HIGH("Riesig", 3),
		MEDIUM("Spürbar", 2),
		LOW("Klein", 1),
		COMFORT("Komfort", 0);

		public final String label;
		public final int bars;

		Impact(String label, int bars) {
			this.label = label;
			this.bars = bars;
		}
	}

	/** A recommended mod; {@code essential} ones are part of the one-click FPS pack. */
	public record Mod(String id, String slug, String name, String icon, Impact impact, boolean essential, @Nullable String requires, String what) {
		public String url() {
			return "https://modrinth.com/mod/" + this.slug;
		}
	}

	public enum State {
		MISSING,
		INSTALLING,
		/** Downloaded this session; loads after a restart. */
		DOWNLOADED,
		INSTALLED,
		FAILED
	}

	public static final List<Mod> ALL = List.of(
		new Mod("sodium", "sodium", "Sodium", "rocket", Impact.HIGH, true, null,
			"Neuer Grafik-Motor: oft doppelt bis dreifach so viele FPS. Die wichtigste Mod überhaupt."),
		new Mod("immediatelyfast", "immediatelyfast", "ImmediatelyFast", "zap", Impact.MEDIUM, true, null,
			"Zeichnet HUD, Text, Items und Namensschilder viel schneller. Hilft in vollen Lobbys."),
		new Mod("entityculling", "entityculling", "EntityCulling", "eye", Impact.MEDIUM, true, null,
			"Lässt Spieler, Mobs und Truhen hinter Wänden weg. Mehr FPS, wenn viel los ist."),
		new Mod("ferritecore", "ferrite-core", "FerriteCore", "layers", Impact.MEDIUM, true, null,
			"Braucht viel weniger Arbeitsspeicher. Weniger kleine Ruckler."),
		new Mod("lithium", "lithium", "Lithium", "cpu", Impact.MEDIUM, true, null,
			"Schnellere Spiel-Logik für Physik, Mobs und Redstone. Hilft in Einzelspieler-Welten und beim Bot-Training."),
		new Mod("dynamic_fps", "dynamic-fps", "Dynamic FPS", "power", Impact.LOW, false, null,
			"Spart Leistung, wenn Minecraft im Hintergrund läuft. Gut für Laptops und Discord daneben."),
		new Mod("badoptimizations", "badoptimizations", "BadOptimizations", "sparkles", Impact.LOW, false, null,
			"Viele kleine Optimierungen bei Licht, Himmel und Texturen für ein paar FPS extra."),
		new Mod("sodium-extra", "sodium-extra", "Sodium Extra", "sliders", Impact.LOW, false, "sodium",
			"Mehr Schalter für Sodium: Animationen, Partikel und Nebel einzeln aus, FPS-Anzeige."),
		new Mod("reeses-sodium-options", "reeses-sodium-options", "Reese's Sodium Options", "settings", Impact.COMFORT, false, "sodium",
			"Übersichtlicheres Grafik-Menü für Sodium, mit Suche."),
		new Mod("krypton", "krypton", "Krypton", "activity", Impact.LOW, false, null,
			"Schnellerer Netzwerk-Code. Entlastet die CPU, senkt aber nicht deinen Ping."),
		new Mod("modmenu", "modmenu", "Mod Menu", "list", Impact.COMFORT, false, null,
			"Liste aller Mods mit ihren Einstellungen. Öffnet Maxim Training auch im Hauptmenü."));

	private static final String USER_AGENT = "MaximTraining/1.0 (Minecraft mod)";
	private static final long MAX_BYTES = 32L * 1024L * 1024L;
	private static final Map<String, State> STATES = new ConcurrentHashMap<>();
	private static final Map<String, String> ERRORS = new ConcurrentHashMap<>();

	private PerfMods() {
	}

	public static @Nullable Mod byId(String id) {
		for (Mod mod : ALL) {
			if (mod.id.equals(id)) {
				return mod;
			}
		}
		return null;
	}

	public static State state(Mod mod) {
		if (FabricLoader.getInstance().isModLoaded(mod.id)) {
			return State.INSTALLED;
		}
		return STATES.getOrDefault(mod.id, State.MISSING);
	}

	public static @Nullable String error(Mod mod) {
		return ERRORS.get(mod.id);
	}

	public static int installedCount() {
		int n = 0;
		for (Mod mod : ALL) {
			if (FabricLoader.getInstance().isModLoaded(mod.id)) {
				n++;
			}
		}
		return n;
	}

	/** Mods downloaded this session that wait for a restart. */
	public static int waiting() {
		int n = 0;
		for (Mod mod : ALL) {
			if (state(mod) == State.DOWNLOADED) {
				n++;
			}
		}
		return n;
	}

	public static boolean busy() {
		return STATES.containsValue(State.INSTALLING);
	}

	/** The essential mods that are neither loaded nor downloaded. */
	public static List<Mod> missingEssentials() {
		return ALL.stream().filter(mod -> mod.essential && (state(mod) == State.MISSING || state(mod) == State.FAILED)).toList();
	}

	public static Path modsDir() {
		return FabricLoader.getInstance().getGameDir().resolve("mods");
	}

	/** Downloads the mods (and Sodium first where needed) one after another on a background thread. */
	public static void install(List<Mod> mods) {
		List<Mod> todo = new java.util.ArrayList<>();
		for (Mod mod : mods) {
			Mod needed = mod.requires == null ? null : byId(mod.requires);
			if (needed != null && !todo.contains(needed) && (state(needed) == State.MISSING || state(needed) == State.FAILED)) {
				todo.add(needed);
			}
			State state = state(mod);
			if (!todo.contains(mod) && (state == State.MISSING || state == State.FAILED)) {
				todo.add(mod);
			}
		}
		if (todo.isEmpty()) {
			return;
		}
		for (Mod mod : todo) {
			STATES.put(mod.id, State.INSTALLING);
			ERRORS.remove(mod.id);
		}
		Thread thread = new Thread(() -> {
			for (Mod mod : todo) {
				try {
					download(mod);
					STATES.put(mod.id, State.DOWNLOADED);
				} catch (Exception e) {
					MaximTraining.LOGGER.warn("Could not install {}", mod.slug, e);
					STATES.put(mod.id, State.FAILED);
					ERRORS.put(mod.id, e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
				}
			}
		}, "Maxim Training mod install");
		thread.setDaemon(true);
		thread.start();
	}

	private static void download(Mod mod) throws IOException {
		String game = SharedConstants.getCurrentVersion().name();
		String query = "loaders=" + URLEncoder.encode("[\"fabric\"]", StandardCharsets.UTF_8) + "&game_versions="
			+ URLEncoder.encode("[\"" + game + "\"]", StandardCharsets.UTF_8);
		JsonElement json = JsonParser.parseString(get("https://api.modrinth.com/v2/project/" + mod.slug + "/version?" + query));
		JsonArray versions = json.getAsJsonArray();
		if (versions.isEmpty()) {
			throw new IOException("Keine Version für Minecraft " + game);
		}
		JsonObject version = versions.get(0).getAsJsonObject();
		for (JsonElement element : versions) {
			if ("release".equals(element.getAsJsonObject().get("version_type").getAsString())) {
				version = element.getAsJsonObject();
				break;
			}
		}
		JsonObject file = null;
		for (JsonElement element : version.getAsJsonArray("files")) {
			JsonObject candidate = element.getAsJsonObject();
			if (file == null || candidate.get("primary").getAsBoolean()) {
				file = candidate;
			}
		}
		if (file == null) {
			throw new IOException("Keine Datei gefunden");
		}
		URI uri = URI.create(file.get("url").getAsString());
		if (!"https".equals(uri.getScheme()) || !"cdn.modrinth.com".equals(uri.getHost())) {
			throw new IOException("Unerwartete Download-Adresse");
		}
		String name = file.get("filename").getAsString();
		if (!name.matches("[A-Za-z0-9._+\\-]+\\.jar")) {
			throw new IOException("Unerwarteter Dateiname");
		}
		String sha512 = file.getAsJsonObject("hashes").get("sha512").getAsString().toLowerCase(Locale.ROOT);
		Path dir = modsDir();
		Files.createDirectories(dir);
		Path target = dir.resolve(name);
		if (Files.exists(target)) {
			return;
		}
		Path part = dir.resolve(name + ".part");
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-512");
			HttpURLConnection connection = open(uri.toString());
			long total = 0L;
			try (InputStream in = connection.getInputStream(); OutputStream out = Files.newOutputStream(part)) {
				byte[] buffer = new byte[16384];
				int read;
				while ((read = in.read(buffer)) > 0) {
					total += read;
					if (total > MAX_BYTES) {
						throw new IOException("Datei zu groß");
					}
					digest.update(buffer, 0, read);
					out.write(buffer, 0, read);
				}
			} finally {
				connection.disconnect();
			}
			if (!HexFormat.of().formatHex(digest.digest()).equals(sha512)) {
				throw new IOException("Prüfsumme stimmt nicht");
			}
			Files.move(part, target, StandardCopyOption.ATOMIC_MOVE);
		} catch (java.security.NoSuchAlgorithmException e) {
			throw new IOException(e);
		} finally {
			Files.deleteIfExists(part);
		}
	}

	private static String get(String url) throws IOException {
		HttpURLConnection connection = open(url);
		try (InputStream in = connection.getInputStream()) {
			return new String(in.readNBytes(1024 * 1024), StandardCharsets.UTF_8);
		} finally {
			connection.disconnect();
		}
	}

	private static HttpURLConnection open(String url) throws IOException {
		HttpURLConnection connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
		connection.setConnectTimeout(10000);
		connection.setReadTimeout(20000);
		connection.setRequestProperty("User-Agent", USER_AGENT);
		connection.setInstanceFollowRedirects(true);
		int code = connection.getResponseCode();
		if (code != 200) {
			connection.disconnect();
			throw new IOException("HTTP " + code);
		}
		return connection;
	}
}
