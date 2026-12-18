package maxim.training.client.mods;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import maxim.training.MaximTraining;
import maxim.training.client.mods.list.ArmorMod;
import maxim.training.client.mods.list.CameraMods;
import maxim.training.client.mods.list.ChatMods;
import maxim.training.client.mods.list.ComfortMods;
import maxim.training.client.mods.list.CooldownsMod;
import maxim.training.client.mods.list.CrosshairMod;
import maxim.training.client.mods.list.DirectionMod;
import maxim.training.client.mods.list.FreelookMod;
import maxim.training.client.mods.list.GraphicsMods;
import maxim.training.client.mods.list.HitColorMod;
import maxim.training.client.mods.list.HitParticlesMod;
import maxim.training.client.mods.list.HitboxMod;
import maxim.training.client.mods.list.InfoMods;
import maxim.training.client.mods.list.ItemCounterMod;
import maxim.training.client.mods.list.ItemTrackerMod;
import maxim.training.client.mods.list.KeystrokesMod;
import maxim.training.client.mods.list.LightOverlayMod;
import maxim.training.client.mods.list.LookAtMod;
import maxim.training.client.mods.list.NameTagsMod;
import maxim.training.client.mods.list.PackDisplayMod;
import maxim.training.client.mods.list.PotionsMod;
import maxim.training.client.mods.list.ScoreboardMod;
import maxim.training.client.mods.list.ScreenMods;
import maxim.training.client.mods.list.TargetHudMod;
import maxim.training.client.mods.list.TntTimerMod;
import maxim.training.client.mods.list.ToggleSprintMod;
import maxim.training.client.mods.list.TotemPopMod;
import maxim.training.client.mods.list.ZoomMod;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/** All client mods, their saved state and the hooks that drive them. */
public final class ClientMods {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("maximtraining-mods.json");
	private static final List<ClientMod> ALL = new ArrayList<>();
	private static final List<HudMod> HUD = new ArrayList<>();
	private static boolean dirty;
	private static long dirtySince;

	private ClientMods() {
	}

	public static void init() {
		if (!ALL.isEmpty()) {
			return;
		}
		// HUD
		add(new InfoMods.Fps());
		add(new InfoMods.CpsDisplay());
		add(new InfoMods.Ping());
		add(new KeystrokesMod());
		add(new ArmorMod());
		add(new PotionsMod());
		add(new InfoMods.Coordinates());
		add(new DirectionMod());
		add(new InfoMods.Clock());
		add(new InfoMods.Speed());
		add(new InfoMods.Memory());
		add(new InfoMods.Playtime());
		add(new InfoMods.ServerAddress());
		add(new InfoMods.Saturation());
		add(new InfoMods.DayCounter());
		add(new ScoreboardMod());
		add(new LookAtMod());
		add(new ItemTrackerMod());
		add(new PackDisplayMod());
		// PvP
		add(new TargetHudMod());
		add(new InfoMods.Combo());
		add(new InfoMods.Reach());
		add(new ItemCounterMod());
		add(new CooldownsMod());
		add(new TotemPopMod());
		add(new TntTimerMod());
		add(new CrosshairMod());
		add(new HitboxMod());
		add(new HitColorMod());
		add(new HitParticlesMod());
		// graphics
		add(new GraphicsMods.Fullbright());
		add(new GraphicsMods.LowFire());
		add(new GraphicsMods.HurtCam());
		add(new GraphicsMods.PotionParticles());
		add(new GraphicsMods.ShinyPots());
		add(new GraphicsMods.NoFog());
		add(new GraphicsMods.BlockOutline());
		add(new NameTagsMod());
		add(new GraphicsMods.TimeChanger());
		add(new GraphicsMods.Weather());
		// comfort
		add(new ToggleSprintMod());
		add(new ZoomMod());
		add(new FreelookMod());
		add(new ComfortMods.Stopwatch());
		add(new ComfortMods.BossBar());
		add(new ComfortMods.OwnNametag());
		add(new ComfortMods.ChunkBorders());
		add(new CameraMods.Fov());
		add(new CameraMods.Snaplook());
		add(new ScreenMods.Titles());
		add(new ScreenMods.ActionBar());
		add(new ComfortMods.SmartDisconnect());
		add(new ComfortMods.HeightLimit());
		add(new ChatMods.Chat());
		add(new ChatMods.NickHider());
		add(new ChatMods.TextKeys());
		add(new LightOverlayMod());
		load();
		CombatTracker.init();
	}

	private static void add(ClientMod mod) {
		ALL.add(mod);
		if (mod instanceof HudMod hud) {
			HUD.add(hud);
		}
	}

	public static List<ClientMod> all() {
		init();
		return ALL;
	}

	public static List<HudMod> hud() {
		init();
		return HUD;
	}

	public static @Nullable ClientMod byId(String id) {
		for (ClientMod mod : all()) {
			if (mod.id.equals(id)) {
				return mod;
			}
		}
		return null;
	}

	public static int enabledCount() {
		int n = 0;
		for (ClientMod mod : all()) {
			if (mod.enabled()) {
				n++;
			}
		}
		return n;
	}

	public static void tick(Minecraft mc) {
		init();
		CombatTracker.tick(mc);
		for (ClientMod mod : ALL) {
			if (mod.enabled()) {
				try {
					mod.tick(mc);
				} catch (RuntimeException e) {
					MaximTraining.LOGGER.warn("Client mod {} failed, switching it off", mod.id, e);
					mod.setEnabled(false);
				}
			}
		}
		if (dirty && System.currentTimeMillis() - dirtySince > 1500L) {
			save();
		}
	}

	static void markDirty() {
		if (!dirty) {
			dirty = true;
			dirtySince = System.currentTimeMillis();
		}
	}

	// ------------------------------------------------------------------ save file

	public static void save() {
		dirty = false;
		JsonObject root = new JsonObject();
		root.addProperty("version", 2);
		JsonObject mods = new JsonObject();
		for (ClientMod mod : ALL) {
			JsonObject o = new JsonObject();
			o.addProperty("on", mod.enabled());
			if (mod instanceof HudMod hud) {
				o.addProperty("ax", hud.anchorX());
				o.addProperty("ay", hud.anchorY());
				o.addProperty("ox", hud.offsetX());
				o.addProperty("oy", hud.offsetY());
				o.addProperty("scale", hud.scale());
			}
			JsonObject settings = new JsonObject();
			for (Setting<?> setting : mod.settings()) {
				settings.add(setting.id, setting.save());
			}
			o.add("settings", settings);
			mods.add(mod.id, o);
		}
		root.add("mods", mods);
		try {
			Path tmp = FILE.resolveSibling(FILE.getFileName() + ".tmp");
			Files.writeString(tmp, GSON.toJson(root), StandardCharsets.UTF_8);
			Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException e) {
			MaximTraining.LOGGER.warn("Could not save the client mods", e);
		}
	}

	private static void load() {
		if (!Files.isRegularFile(FILE)) {
			return;
		}
		try {
			JsonObject root = JsonParser.parseString(Files.readString(FILE, StandardCharsets.UTF_8)).getAsJsonObject();
			JsonObject mods = root.getAsJsonObject("mods");
			if (mods == null) {
				return;
			}
			for (ClientMod mod : ALL) {
				JsonObject o = mods.getAsJsonObject(mod.id);
				if (o == null) {
					continue;
				}
				try {
					if (o.has("on")) {
						mod.loadEnabled(o.get("on").getAsBoolean());
					}
					if (mod instanceof HudMod hud && o.has("ax") && o.has("ay") && o.has("ox") && o.has("oy")) {
						hud.load(o.get("ax").getAsFloat(), o.get("ay").getAsFloat(), o.get("ox").getAsFloat(), o.get("oy").getAsFloat(),
							o.has("scale") ? o.get("scale").getAsFloat() : 1.0F);
					}
					JsonObject settings = o.getAsJsonObject("settings");
					if (settings != null) {
						for (Setting<?> setting : mod.settings()) {
							JsonElement value = settings.get(setting.id);
							if (value != null) {
								setting.load(value);
							}
						}
					}
				} catch (RuntimeException e) {
					MaximTraining.LOGGER.warn("Bad saved state for client mod {}", mod.id, e);
				}
			}
		} catch (IOException | RuntimeException e) {
			MaximTraining.LOGGER.warn("Could not read the client mods", e);
		}
	}
}
