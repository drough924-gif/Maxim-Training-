package maxim.training.client.mods.list;

import java.time.LocalTime;
import java.util.Locale;
import maxim.training.client.data.NetMeter;
import maxim.training.client.mods.CombatTracker;
import maxim.training.client.mods.Cps;
import maxim.training.client.mods.Setting;
import maxim.training.client.mods.TextHud;
import maxim.training.client.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** The small one-value HUD mods. */
public final class InfoMods {
	private InfoMods() {
	}

	private static Minecraft mc() {
		return Minecraft.getInstance();
	}

	public static final class Fps extends TextHud {
		private final Setting.Bool traffic;

		public Fps() {
			super("fps", "FPS", "gauge", true, Anchor.TOP_LEFT, 0, 0, "Zeigt deine Bilder pro Sekunde.");
			this.traffic = this.bool("traffic", "Ampelfarben", "Grün ab 120, gelb ab 60, sonst rot", false);
		}

		@Override
		protected String label() {
			return "FPS";
		}

		@Override
		protected String value(boolean preview) {
			return String.valueOf(mc().getFps());
		}

		@Override
		protected int color(boolean preview) {
			if (this.traffic.on()) {
				int fps = mc().getFps();
				return fps >= 120 ? Theme.SUCCESS : fps >= 60 ? Theme.WARN : Theme.DANGER;
			}
			return super.color(preview);
		}
	}

	public static final class CpsDisplay extends TextHud {
		private final Setting.Bool both;

		public CpsDisplay() {
			super("cps", "CPS", "click", true, Anchor.TOP_LEFT, 0, 26, "Deine Klicks pro Sekunde, links und rechts.");
			this.both = this.bool("right", "Rechtsklick zeigen", "Zeigt auch die Klicks der rechten Maustaste", true);
		}

		@Override
		protected String label() {
			return "CPS";
		}

		@Override
		protected String value(boolean preview) {
			return this.both.on() ? Cps.left() + " | " + Cps.right() : String.valueOf(Cps.left());
		}
	}

	public static final class Ping extends TextHud {
		private final Setting.Bool traffic;

		public Ping() {
			super("ping", "Ping", "wifi", true, Anchor.TOP_LEFT, 0, 52, "Dein echter Ping zum Server, jede Sekunde gemessen.");
			this.traffic = this.bool("traffic", "Ampelfarben", "Grün bis 40 ms, dann cyan, orange und rot", true);
		}

		@Override
		protected String label() {
			return "Ping";
		}

		@Override
		protected String value(boolean preview) {
			if (!NetMeter.online()) {
				return preview ? "23 ms" : "lokal";
			}
			int ping = NetMeter.current();
			return ping < 0 ? "..." : ping + " ms";
		}

		@Override
		protected int color(boolean preview) {
			int ping = NetMeter.online() ? NetMeter.current() : preview ? 23 : -1;
			if (this.traffic.on() && ping >= 0) {
				return ping <= 40 ? Theme.SUCCESS : ping <= 80 ? Theme.CYAN : ping <= 150 ? Theme.WARN : Theme.DANGER;
			}
			return super.color(preview);
		}

		@Override
		public void tick(Minecraft mc) {
			NetMeter.want();
		}
	}

	public static final class Combo extends TextHud {
		public Combo() {
			super("combo", "Combo", "zap", Category.PVP, true, Anchor.TOP_LEFT, 0, 78, "Zählt deine Treffer am Stück. Wirst du getroffen, fängt es von vorn an.");
		}

		@Override
		protected String label() {
			return "Combo";
		}

		@Override
		protected String value(boolean preview) {
			int combo = CombatTracker.combo();
			return combo == 0 && preview ? "3 Treffer" : combo == 1 ? "1 Treffer" : combo + " Treffer";
		}

		@Override
		protected int color(boolean preview) {
			int combo = CombatTracker.combo();
			return combo >= 5 ? Theme.GOLD : combo >= 3 ? Theme.SUCCESS : super.color(preview);
		}
	}

	public static final class Reach extends TextHud {
		public Reach() {
			super("reach", "Reichweite", "crosshair", Category.PVP, true, Anchor.TOP_LEFT, 0, 104, "Wie weit dein letzter Treffer war, gemessen wie auf dem Server.");
		}

		@Override
		protected String label() {
			return "Reach";
		}

		@Override
		protected String value(boolean preview) {
			double reach = CombatTracker.lastReach();
			if (reach < 0) {
				return preview ? "2,87 Blöcke" : "–";
			}
			return String.format(Locale.GERMANY, "%.2f Blöcke", reach);
		}
	}

	public static final class Coordinates extends TextHud {
		private final Setting.Bool facing;

		public Coordinates() {
			super("coords", "Koordinaten", "locate", false, Anchor.TOP_RIGHT, 0, 110, "Deine Position X, Y, Z und die Himmelsrichtung.");
			this.facing = this.bool("facing", "Himmelsrichtung", "Zeigt, wohin du schaust", true);
		}

		@Override
		protected String label() {
			return "XYZ";
		}

		@Override
		protected String value(boolean preview) {
			LocalPlayer player = mc().player;
			if (player == null) {
				return "120  64  -45";
			}
			BlockPos pos = player.blockPosition();
			String text = pos.getX() + "  " + pos.getY() + "  " + pos.getZ();
			if (this.facing.on()) {
				text += "  ·  " + DirectionMod.name(player.getYRot());
			}
			return text;
		}
	}

	public static final class Clock extends TextHud {
		private final Setting.Bool seconds;

		public Clock() {
			super("clock", "Uhr", "timer", false, Anchor.TOP_RIGHT, 0, 136, "Die echte Uhrzeit.");
			this.seconds = this.bool("seconds", "Sekunden", "Zeigt auch die Sekunden", false);
		}

		@Override
		protected String label() {
			return "Uhr";
		}

		@Override
		protected String value(boolean preview) {
			LocalTime now = LocalTime.now();
			return this.seconds.on() ? String.format("%02d:%02d:%02d", now.getHour(), now.getMinute(), now.getSecond())
				: String.format("%02d:%02d", now.getHour(), now.getMinute());
		}
	}

	public static final class Speed extends TextHud {
		private double speed;
		private Vec3 last = Vec3.ZERO;

		public Speed() {
			super("speed", "Tempo", "wind", false, Anchor.TOP_RIGHT, 0, 162, "Wie schnell du läufst, in Blöcken pro Sekunde.");
		}

		@Override
		public void tick(Minecraft mc) {
			LocalPlayer player = mc.player;
			if (player == null) {
				return;
			}
			Vec3 pos = player.position();
			double dx = pos.x - this.last.x;
			double dz = pos.z - this.last.z;
			double now = Math.sqrt(dx * dx + dz * dz) * 20.0;
			// a teleport is not a speed
			this.speed = now > 100.0 ? this.speed : this.speed * 0.6 + now * 0.4;
			this.last = pos;
		}

		@Override
		protected String label() {
			return "Tempo";
		}

		@Override
		protected String value(boolean preview) {
			return String.format(Locale.GERMANY, "%.1f m/s", preview && this.speed < 0.05 ? 5.6 : this.speed);
		}
	}

	public static final class Memory extends TextHud {
		public Memory() {
			super("memory", "Arbeitsspeicher", "cpu", false, Anchor.TOP_RIGHT, 0, 188, "Wie viel RAM Minecraft gerade nutzt.");
		}

		@Override
		protected String label() {
			return "RAM";
		}

		@Override
		protected String value(boolean preview) {
			Runtime rt = Runtime.getRuntime();
			long used = rt.totalMemory() - rt.freeMemory();
			long max = rt.maxMemory();
			return String.format(Locale.GERMANY, "%d %%  ·  %.1f / %.1f GB", Math.round(100.0 * used / max), used / 1.0e9, max / 1.0e9);
		}

		@Override
		protected int color(boolean preview) {
			Runtime rt = Runtime.getRuntime();
			double share = (rt.totalMemory() - rt.freeMemory()) / (double) rt.maxMemory();
			return share > 0.9 ? Theme.DANGER : super.color(preview);
		}
	}

	public static final class Playtime extends TextHud {
		private long since;

		public Playtime() {
			super("playtime", "Spielzeit", "hourglass", false, Anchor.TOP_RIGHT, 0, 214, "Wie lange du heute schon spielst (seit dem Start von Minecraft).");
		}

		@Override
		protected String label() {
			return "Zeit";
		}

		@Override
		protected String value(boolean preview) {
			if (this.since == 0) {
				this.since = System.currentTimeMillis();
			}
			long minutes = (System.currentTimeMillis() - this.since) / 60_000L;
			return minutes < 60 ? minutes + " min" : minutes / 60 + " h " + minutes % 60 + " min";
		}
	}

	public static final class ServerAddress extends TextHud {
		public ServerAddress() {
			super("server", "Server-Adresse", "server", false, Anchor.TOP_RIGHT, 0, 240, "Auf welchem Server du gerade bist.");
		}

		@Override
		protected String label() {
			return "Server";
		}

		@Override
		protected String value(boolean preview) {
			ServerData data = mc().getCurrentServer();
			if (data == null || mc().isLocalServer()) {
				return preview ? "server.de" : "Einzelspieler";
			}
			return data.ip;
		}
	}

	public static final class Saturation extends TextHud {
		public Saturation() {
			super("saturation", "Sättigung", "food", false, Anchor.TOP_RIGHT, 0, 266,
				"Die versteckte Sättigung: Solange sie über 0 ist, heilst du schnell und dein Hunger sinkt nicht.");
		}

		@Override
		protected String label() {
			return "Sättigung";
		}

		@Override
		protected String value(boolean preview) {
			LocalPlayer player = mc().player;
			return player == null ? "12,6" : String.format(Locale.GERMANY, "%.1f", player.getFoodData().getSaturationLevel());
		}
	}

	public static final class DayCounter extends TextHud {
		public DayCounter() {
			super("day", "Tag-Zähler", "calendar", false, Anchor.TOP_RIGHT, 0, 292, "Der wievielte Tag es in der Welt ist.");
		}

		@Override
		protected String label() {
			return "Tag";
		}

		@Override
		protected String value(boolean preview) {
			if (mc().level == null) {
				return "12";
			}
			return String.valueOf(mc().level.getOverworldClockTime() / 24000L + 1);
		}
	}
}
