package maxim.training.client.data;

import com.mojang.blaze3d.platform.Monitor;
import com.mojang.blaze3d.platform.VideoMode;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.DeviceInfo;
import com.mojang.renderpearl.api.device.DeviceType;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import maxim.training.MaximTraining;
import maxim.training.client.ui.Theme;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import oshi.hardware.CentralProcessor;
import oshi.hardware.GraphicsCard;
import oshi.hardware.HardwareAbstractionLayer;
import oshi.hardware.NetworkIF;
import oshi.hardware.PowerSource;
import oshi.spi.SystemInfoFactory;

/**
 * Looks at the PC like a friend who knows computers would: which graphics chip Minecraft really uses, RAM, the
 * monitor's refresh rate, battery, LAN or WLAN, performance mods and the FPS limit. The hardware part comes from oshi
 * (shipped with Minecraft) on a background thread; the rest is read live.
 */
public final class SystemCheck {
	public enum Level {
		GOOD(Theme.SUCCESS),
		INFO(Theme.SKY),
		WARN(Theme.WARN),
		BAD(Theme.DANGER);

		public final int color;

		Level(int color) {
			this.color = color;
		}
	}

	/** What a row's button does. */
	public enum Action {
		NONE,
		/** VSync off and no FPS limit. */
		FIX_LIMITS,
		/** Opens the mods section. */
		MODS
	}

	/** One line of the check. */
	public record Row(String icon, String label, String value, Level level, String hint, Action action) {
		Row(String icon, String label, String value, Level level, String hint) {
			this(icon, label, value, level, hint, Action.NONE);
		}
	}

	/** Connection type of the active network adapter. */
	public enum Link {
		LAN,
		WLAN,
		UNKNOWN
	}

	private record Gpu(String name, boolean dedicated) {
	}

	private record Hardware(String cpu, int cores, int threads, long ram, List<Gpu> gpus, boolean onBattery, int battery, Link link, String adapter) {
	}

	private static volatile @Nullable Hardware hardware;
	private static volatile boolean started;
	private static volatile boolean finished;
	private static List<Row> cache = List.of();
	private static long cacheAt;

	private SystemCheck() {
	}

	/** Starts reading the hardware once; cheap to call every frame. */
	public static void start() {
		if (started) {
			return;
		}
		started = true;
		Thread thread = new Thread(SystemCheck::gather, "Maxim Training system check");
		thread.setDaemon(true);
		thread.start();
	}

	public static boolean ready() {
		return finished;
	}

	/** The connection type, once known. */
	public static Link link() {
		Hardware hw = hardware;
		return hw == null ? Link.UNKNOWN : hw.link;
	}

	public static String adapter() {
		Hardware hw = hardware;
		return hw == null ? "" : hw.adapter;
	}

	private static void gather() {
		try {
			HardwareAbstractionLayer hal = SystemInfoFactory.create().getHardware();
			CentralProcessor cpu = hal.getProcessor();
			String cpuName = cleanGpu(cpu.getProcessorIdentifier().getName());
			List<Gpu> gpus = new ArrayList<>();
			for (GraphicsCard card : hal.getGraphicsCards()) {
				gpus.add(new Gpu(card.getName().trim(), dedicated(card.getName(), card.getVendor())));
			}
			boolean onBattery = false;
			int battery = -1;
			try {
				for (PowerSource source : hal.getPowerSources()) {
					if (source.isDischarging()) {
						onBattery = true;
						battery = (int) Math.round(source.getRemainingCapacityPercent() * 100.0);
					}
				}
			} catch (Throwable t) {
				MaximTraining.LOGGER.debug("No power info", t);
			}
			Link link = Link.UNKNOWN;
			String adapter = "";
			try {
				for (NetworkIF net : hal.getNetworkIFs(false)) {
					if (net.isKnownVmMacAddr() || net.getIPv4addr().length == 0 || net.getIfOperStatus() != NetworkIF.IfOperStatus.UP) {
						continue;
					}
					Link type = linkOf(net);
					if (type == Link.UNKNOWN) {
						continue;
					}
					// a cable wins: with both connected, Windows prefers it
					if (link != Link.LAN) {
						link = type;
						adapter = net.getDisplayName();
					}
				}
			} catch (Throwable t) {
				MaximTraining.LOGGER.debug("No network info", t);
			}
			hardware = new Hardware(cpuName, cpu.getPhysicalProcessorCount(), cpu.getLogicalProcessorCount(), hal.getMemory().getTotal(), gpus,
				onBattery, battery, link, adapter == null ? "" : adapter);
		} catch (Throwable t) {
			MaximTraining.LOGGER.warn("System check failed", t);
		}
		finished = true;
	}

	private static Link linkOf(NetworkIF net) {
		String name = (net.getName() + " " + net.getDisplayName()).toLowerCase(Locale.ROOT);
		if (name.contains("virtual") || name.contains("vpn") || name.contains("bluetooth") || name.contains("loopback") || name.contains("hyper-v")) {
			return Link.UNKNOWN;
		}
		// 71 = IEEE 802.11, 9 = native 802.11 medium (Windows)
		if (net.getIfType() == 71 || net.getNdisPhysicalMediumType() == 9 || name.contains("wi-fi") || name.contains("wifi") || name.contains("wlan")
			|| name.contains("wireless") || name.contains("802.11") || name.startsWith("wl")) {
			return Link.WLAN;
		}
		if (net.getIfType() == 6 || name.contains("ethernet") || name.startsWith("en") || name.startsWith("eth")) {
			return Link.LAN;
		}
		return Link.UNKNOWN;
	}

	private static boolean dedicated(String name, String vendor) {
		String n = (name + " " + vendor).toLowerCase(Locale.ROOT);
		if (n.contains("nvidia") || n.contains("geforce") || n.contains("quadro")) {
			return true;
		}
		if (n.contains("radeon") || n.contains("amd") || n.contains("advanced micro devices")) {
			return n.contains(" rx ") || n.contains(" rx") || n.contains("pro w");
		}
		return n.contains("arc(tm) a") || n.contains("arc a") || n.contains("arc(tm) b") || n.contains("arc b");
	}

	/** The rows, refreshed every two seconds. */
	public static List<Row> rows() {
		long now = Util.getMillis();
		if (now - cacheAt > 2000L || cache.isEmpty()) {
			cacheAt = now;
			try {
				cache = compute();
			} catch (RuntimeException e) {
				MaximTraining.LOGGER.warn("System check rows failed", e);
				cache = List.of();
			}
		}
		return cache;
	}

	/** Rows that need attention. */
	public static int problems() {
		int n = 0;
		for (Row row : rows()) {
			if (row.level == Level.WARN || row.level == Level.BAD) {
				n++;
			}
		}
		return n;
	}

	private static List<Row> compute() {
		Minecraft mc = Minecraft.getInstance();
		Options options = mc.options;
		Hardware hw = hardware;
		List<Row> rows = new ArrayList<>();

		// graphics
		DeviceInfo info = RenderSystem.getDevice().getDeviceInfo();
		String gpu = cleanGpu(info.name());
		String api = info.backendName();
		Gpu other = null;
		if (hw != null) {
			for (Gpu g : hw.gpus) {
				if (g.dedicated && !sameChip(g.name, info.name())) {
					other = g;
				}
			}
		}
		if (info.type() == DeviceType.CPU) {
			rows.add(new Row("monitor", "Grafik", gpu, Level.BAD,
				"Minecraft rechnet die Grafik auf dem Prozessor. Installiere den Treiber deiner Grafikkarte."));
		} else if (info.type() == DeviceType.INTEGRATED && other != null) {
			rows.add(new Row("monitor", "Grafik", gpu, Level.BAD, "Du hast eine " + cleanGpu(other.name)
				+ ", aber Minecraft nutzt die Onboard-Grafik! Windows: Einstellungen > System > Anzeige > Grafik > Java (javaw.exe) > Hohe Leistung."));
		} else if (info.type() == DeviceType.INTEGRATED) {
			rows.add(new Row("monitor", "Grafik", gpu, Level.INFO, "Onboard-Grafik: Profil „Schwacher PC“ und Sodium holen am meisten raus."));
		} else if (info.type() == DeviceType.VIRTUAL) {
			rows.add(new Row("monitor", "Grafik", gpu, Level.WARN, "Virtuelle Grafik (VM oder Fernzugriff): spiel lieber direkt am PC."));
		} else {
			rows.add(new Row("monitor", "Grafik", gpu, Level.GOOD, api + " · Treiber " + shortDriver(info.driverInfo())));
		}

		// processor
		int threads = Runtime.getRuntime().availableProcessors();
		if (hw != null) {
			String detail = hw.cores + " Kerne · " + hw.threads + " Threads";
			rows.add(new Row("cpu", "Prozessor", hw.cpu, hw.threads <= 2 ? Level.WARN : Level.GOOD,
				hw.threads <= 2 ? detail + ". Wenige Kerne: schließ Programme im Hintergrund." : detail));
		} else {
			rows.add(new Row("cpu", "Prozessor", threads + " Threads", Level.INFO, finished ? "Details nicht lesbar" : "Wird geprüft ..."));
		}

		// memory
		long heap = Runtime.getRuntime().maxMemory();
		double heapGb = heap / 1073741824.0;
		String heapText = String.format(Locale.GERMAN, "%.1f GB für Minecraft", heapGb);
		long ram = hw != null ? hw.ram : -1L;
		String value = ram > 0 ? heapText + String.format(Locale.GERMAN, " · %.0f GB im PC", ram / 1073741824.0) : heapText;
		if (heapGb < 2.5 && (ram < 0 || ram >= 6L * 1073741824L)) {
			rows.add(new Row("layers", "Arbeitsspeicher", value, Level.WARN,
				"Zu wenig: gib Minecraft 4 GB. Launcher > Installationen > Bearbeiten > Weitere Optionen > JVM-Argumente: -Xmx4G"));
		} else if (heapGb > 10.0) {
			rows.add(new Row("layers", "Arbeitsspeicher", value, Level.WARN,
				"Zu viel RAM macht Ruckler, weil Java seltener, aber länger aufräumt. 4 bis 6 GB reichen."));
		} else if (ram > 0 && heap > ram * 0.7) {
			rows.add(new Row("layers", "Arbeitsspeicher", value, Level.WARN, "Minecraft hat fast den ganzen Speicher. Lass Windows mindestens die Hälfte."));
		} else {
			rows.add(new Row("layers", "Arbeitsspeicher", value, Level.GOOD, "Passt. 4 bis 6 GB sind ideal."));
		}

		// monitor
		Window window = mc.getWindow();
		Monitor monitor = window.findBestMonitor();
		if (monitor != null) {
			VideoMode mode = monitor.currentMode();
			int hz = Math.round(mode.getRefreshRate());
			int best = hz;
			for (VideoMode m : monitor.videoModes()) {
				if (m.getWidth() == mode.getWidth() && m.getHeight() == mode.getHeight()) {
					best = Math.max(best, Math.round(m.getRefreshRate()));
				}
			}
			String text = mode.getWidth() + "×" + mode.getHeight() + (hz > 0 ? " · " + hz + " Hz" : "");
			if (hz <= 0) {
				rows.add(new Row("monitor", "Monitor", text, Level.INFO, "Die Bildwiederholrate lässt sich hier nicht auslesen."));
			} else if (best > hz + 1) {
				rows.add(new Row("monitor", "Monitor", text, Level.WARN, "Dein Monitor kann " + best + " Hz, läuft aber mit " + hz
					+ " Hz! Windows: Einstellungen > System > Anzeige > Erweiterte Anzeige > Bildwiederholrate."));
			} else {
				rows.add(new Row("monitor", "Monitor", text, Level.GOOD, "Für PvP: mindestens so viele FPS wie Hz."));
			}
		}

		// fps limit and vsync
		int limit = options.framerateLimit().get();
		if (options.enableVsync().get()) {
			rows.add(new Row("gauge", "VSync", "An", Level.WARN, "VSync bremst auf die Hz deines Monitors und macht Input-Lag. Für PvP aus.",
				Action.FIX_LIMITS));
		} else if (limit < 260) {
			rows.add(new Row("gauge", "FPS-Limit", limit + " FPS", Level.WARN, "Ein Limit kostet FPS. Für PvP auf Unbegrenzt stellen.",
				Action.FIX_LIMITS));
		} else {
			rows.add(new Row("gauge", "FPS-Limit", "Unbegrenzt, VSync aus", Level.GOOD, "So gibt Minecraft alles, was dein PC schafft."));
		}

		// battery
		if (hw != null && hw.onBattery) {
			rows.add(new Row("power", "Strom", "Akku" + (hw.battery >= 0 ? " · " + hw.battery + " %" : ""), Level.WARN,
				"Auf Akku drosselt der Laptop die Leistung. Steck das Netzteil ein."));
		}

		// connection
		if (hw != null && hw.link != Link.UNKNOWN) {
			if (hw.link == Link.WLAN) {
				rows.add(new Row("wind", "Verbindung", "WLAN", Level.WARN, "WLAN schwankt mehr. Für PvP ist ein LAN-Kabel am stabilsten."));
			} else {
				rows.add(new Row("activity", "Verbindung", "LAN-Kabel", Level.GOOD, "Am stabilsten für PvP."));
			}
		}

		// performance mods
		if (FabricLoader.getInstance().isModLoaded("sodium")) {
			rows.add(new Row("rocket", "Leistungs-Mods", "Sodium ist drin", Level.GOOD, PerfMods.installedCount() + " von " + PerfMods.ALL.size()
				+ " empfohlenen Mods installiert"));
		} else {
			rows.add(new Row("rocket", "Leistungs-Mods", "Sodium fehlt", Level.WARN, "Sodium bringt oft doppelt so viele FPS. Mit einem Klick im Bereich „Mods“.",
				Action.MODS));
		}

		// java
		rows.add(new Row("flask", "Java", "Java " + Runtime.version().feature(), Level.INFO, System.getProperty("os.name", "")));
		return rows;
	}

	private static boolean sameChip(String a, String b) {
		String x = cleanGpu(a).toLowerCase(Locale.ROOT);
		String y = cleanGpu(b).toLowerCase(Locale.ROOT);
		return x.contains(y) || y.contains(x);
	}

	/** "NVIDIA GeForce RTX 3060/PCIe/SSE2" reads better as "NVIDIA GeForce RTX 3060". */
	public static String cleanGpu(String name) {
		String n = name;
		int slash = n.indexOf('/');
		if (slash > 0) {
			n = n.substring(0, slash);
		}
		return n.replace("(R)", "").replace("(TM)", "").replace("(tm)", "").replace(" CPU ", " ").replaceAll("\\s+", " ").trim();
	}

	private static String shortDriver(String driver) {
		String d = driver.trim();
		return d.length() > 40 ? d.substring(0, 40) + "…" : d;
	}
}
