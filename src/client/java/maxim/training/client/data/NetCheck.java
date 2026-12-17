package maxim.training.client.data;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import maxim.training.MaximTraining;
import maxim.training.client.data.SystemCheck.Level;
import maxim.training.client.data.SystemCheck.Link;
import maxim.training.client.data.SystemCheck.Row;
import org.jspecify.annotations.Nullable;
import oshi.hardware.NetworkIF;
import oshi.spi.SystemInfoFactory;

/**
 * Tests the connection on request: cable or WLAN, the WLAN signal and band, the base ping and its jitter to the
 * nearest Cloudflare data centre, lost packets and whether something downloads in the background. Nothing here can
 * make the internet faster; it finds what slows it down.
 */
public final class NetCheck {
	/** Anycast address: answers from the data centre closest to the player, so it measures the line, not a route. */
	private static final String PROBE_HOST = "1.1.1.1";
	private static final int PROBE_PORT = 443;
	private static final int PROBES = 10;
	private static final int TIMEOUT_MS = 1500;

	public enum State {
		IDLE,
		RUNNING,
		DONE
	}

	/** What the WLAN reports; -1 or empty when unknown. */
	public record Wifi(int signal, String band, int channel, int rate) {
		static final Wifi UNKNOWN = new Wifi(-1, "", -1, -1);
	}

	/** Result of the ping probes: fastest, average, jitter (all ms) and lost probes in percent. */
	public record Probe(int min, int avg, int jitter, int loss) {
	}

	private static volatile State state = State.IDLE;
	private static volatile String step = "";
	private static volatile float progress;
	private static volatile List<Row> rows = List.of();
	private static volatile long finishedAt;

	private NetCheck() {
	}

	public static State state() {
		return state;
	}

	/** What the test does right now. */
	public static String step() {
		return step;
	}

	public static float progress() {
		return progress;
	}

	public static List<Row> rows() {
		return rows;
	}

	public static long finishedAt() {
		return finishedAt;
	}

	/** Problems found by the last test. */
	public static int problems() {
		int n = 0;
		for (Row row : rows) {
			if (row.level() == Level.WARN || row.level() == Level.BAD) {
				n++;
			}
		}
		return n;
	}

	public static void start() {
		if (state == State.RUNNING) {
			return;
		}
		state = State.RUNNING;
		progress = 0.0F;
		step = "Verbindung erkennen";
		SystemCheck.start();
		Thread thread = new Thread(NetCheck::run, "Maxim Training connection test");
		thread.setDaemon(true);
		thread.start();
	}

	private static void run() {
		List<Row> out = new ArrayList<>();
		try {
			// the adapter type comes from the system check, which may still be reading
			long waitUntil = System.currentTimeMillis() + 4000L;
			while (!SystemCheck.ready() && System.currentTimeMillis() < waitUntil) {
				Thread.sleep(50L);
			}
			Link link = SystemCheck.link();
			String adapter = SystemCheck.adapter();
			out.add(switch (link) {
				case LAN -> new Row("router", "Verbindung", "LAN-Kabel", Level.GOOD, adapter.isEmpty() ? "Die beste Verbindung zum Zocken." : adapter);
				case WLAN -> new Row("wifi", "Verbindung", "WLAN", Level.WARN,
					"Ein LAN-Kabel ist die beste Ping-Verbesserung überhaupt: weniger Schwankung und kein Paketverlust.");
				case UNKNOWN -> new Row("globe", "Verbindung", "Unbekannt", Level.INFO, "Die Art der Verbindung ließ sich nicht erkennen.");
			});
			progress = 0.1F;

			if (link == Link.WLAN) {
				step = "WLAN prüfen";
				Wifi wifi = wifi();
				if (wifi.signal() >= 0) {
					out.add(signalRow(wifi.signal()));
				}
				if (!wifi.band().isEmpty()) {
					boolean slow = wifi.band().startsWith("2");
					out.add(new Row("activity", "Frequenz", wifi.band() + (wifi.channel() > 0 ? "  \u00b7  Kanal " + wifi.channel() : ""),
						slow ? Level.WARN : Level.GOOD, slow
						? "Verbinde dich mit dem 5-GHz-Netz deines Routers (heißt oft „-5G“): weniger Störungen und weniger Lag-Spitzen."
						: "Gut: 5 GHz und mehr ist schneller und störungsärmer als 2,4 GHz."));
				}
			}
			progress = 0.2F;

			step = "Ping messen";
			Probe probe = probe();
			if (probe == null) {
				out.add(new Row("gauge", "Grundping", "Nicht erreichbar", Level.INFO,
					"Der Test-Server war nicht erreichbar (Firewall oder kein Internet)."));
			} else {
				out.add(basePingRow(probe.min()));
				out.add(jitterRow(probe.jitter()));
				out.add(lossRow(probe.loss()));
			}
			progress = 0.75F;

			step = "Hintergrund-Downloads suchen";
			double[] rates = traffic();
			if (rates != null) {
				out.add(trafficRow(rates[0], rates[1]));
			}
			progress = 1.0F;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (Throwable t) {
			MaximTraining.LOGGER.warn("Connection test failed", t);
			out.add(new Row("x", "Test", "Abgebrochen", Level.INFO, "Der Test ist an einer Stelle hängen geblieben. Versuch es nochmal."));
		}
		rows = List.copyOf(out);
		finishedAt = System.currentTimeMillis();
		state = State.DONE;
	}

	// ------------------------------------------------------------------ rows

	private static Row signalRow(int signal) {
		if (signal >= 75) {
			return new Row("signal", "WLAN-Signal", signal + " %  \u00b7  stark", Level.GOOD, "Das Signal ist gut.");
		}
		if (signal >= 50) {
			return new Row("signal", "WLAN-Signal", signal + " %  \u00b7  okay", Level.INFO,
				"Geht, aber näher am Router oder mit offenen Türen wird es stabiler.");
		}
		return new Row("signal", "WLAN-Signal", signal + " %  \u00b7  schwach", Level.BAD,
			"Ein schwaches Signal macht Lag-Spitzen. Geh näher an den Router, nimm einen Repeater oder am besten ein LAN-Kabel.");
	}

	private static Row basePingRow(int min) {
		String value = min + " ms";
		if (min <= 25) {
			return new Row("gauge", "Grundping", value + "  \u00b7  super", Level.GOOD, "Deine Leitung ist schnell. Der Ping im Spiel hängt dann vor allem vom Server ab.");
		}
		if (min <= 50) {
			return new Row("gauge", "Grundping", value + "  \u00b7  gut", Level.GOOD, "Deine Leitung ist in Ordnung.");
		}
		return new Row("gauge", "Grundping", value + "  \u00b7  langsam", Level.WARN,
			"Schon der Weg ins Internet dauert lange (z. B. Handy-Hotspot, schwaches WLAN oder eine ausgelastete Leitung).");
	}

	private static Row jitterRow(int jitter) {
		String value = jitter + " ms";
		if (jitter <= 5) {
			return new Row("activity", "Schwankung", value + "  \u00b7  stabil", Level.GOOD, "Dein Ping bleibt gleichmäßig. So fühlen sich Treffer sauber an.");
		}
		if (jitter <= 15) {
			return new Row("activity", "Schwankung", value, Level.INFO, "Ein bisschen Schwankung, meistens kaum spürbar.");
		}
		return new Row("activity", "Schwankung", value + "  \u00b7  hoch", Level.WARN,
			"Starke Schwankung fühlt sich wie Lag an. Häufige Gründe: WLAN, Downloads oder Streams auf anderen Geräten.");
	}

	private static Row lossRow(int loss) {
		if (loss == 0) {
			return new Row("check", "Paketverlust", "0 %", Level.GOOD, "Kein Paket ging verloren.");
		}
		return new Row("x", "Paketverlust", loss + " %", loss >= 10 ? Level.BAD : Level.WARN,
			"Verlorene Pakete machen Gummiband-Effekte und Treffer, die nicht zählen. Router neu starten, LAN-Kabel nutzen.");
	}

	private static Row trafficRow(double down, double up) {
		String value = String.format(Locale.GERMANY, "\u2193 %.1f MB/s  \u00b7  \u2191 %.1f MB/s", down, up);
		if (down >= 1.5 || up >= 0.5) {
			return new Row("download", "Hintergrund", value, Level.WARN,
				"Gerade lädt oder sendet dein PC viel (Updates, Steam, Cloud, Streams). Pausier das, während du spielst.");
		}
		return new Row("download", "Hintergrund", value + "  \u00b7  ruhig", Level.GOOD, "Nichts frisst gerade deine Leitung.");
	}

	// ------------------------------------------------------------------ measuring

	/** Times TCP connects to the probe host; null when it never answered. */
	private static @Nullable Probe probe() throws InterruptedException {
		List<Integer> times = new ArrayList<>();
		int lost = 0;
		for (int i = 0; i <= PROBES; i++) {
			long start = System.nanoTime();
			boolean ok;
			try (Socket socket = new Socket()) {
				socket.setTcpNoDelay(true);
				socket.connect(new InetSocketAddress(PROBE_HOST, PROBE_PORT), TIMEOUT_MS);
				ok = true;
			} catch (IOException e) {
				ok = false;
			}
			int ms = (int) TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
			// the first connect also sets up routes and caches: not counted
			if (i > 0) {
				if (ok) {
					times.add(ms);
				} else {
					lost++;
				}
			}
			progress = 0.2F + 0.55F * i / PROBES;
			Thread.sleep(200L);
		}
		if (times.isEmpty()) {
			return null;
		}
		int min = Integer.MAX_VALUE;
		long sum = 0;
		long jitter = 0;
		for (int i = 0; i < times.size(); i++) {
			min = Math.min(min, times.get(i));
			sum += times.get(i);
			if (i > 0) {
				jitter += Math.abs(times.get(i) - times.get(i - 1));
			}
		}
		int avg = Math.round(sum / (float) times.size());
		int jit = times.size() > 1 ? Math.round(jitter / (float) (times.size() - 1)) : 0;
		return new Probe(min, avg, jit, Math.round(100.0F * lost / PROBES));
	}

	/** Download and upload of the active adapters in MB/s over two seconds; null when unknown. */
	private static double @Nullable [] traffic() throws InterruptedException {
		try {
			List<NetworkIF> nets = new ArrayList<>();
			for (NetworkIF net : SystemInfoFactory.create().getHardware().getNetworkIFs(false)) {
				if (!net.isKnownVmMacAddr() && net.getIPv4addr().length > 0 && net.getIfOperStatus() == NetworkIF.IfOperStatus.UP) {
					nets.add(net);
				}
			}
			if (nets.isEmpty()) {
				return null;
			}
			long recv = 0;
			long sent = 0;
			for (NetworkIF net : nets) {
				recv -= net.getBytesRecv();
				sent -= net.getBytesSent();
			}
			long start = System.nanoTime();
			Thread.sleep(2000L);
			for (NetworkIF net : nets) {
				net.updateAttributes();
				recv += net.getBytesRecv();
				sent += net.getBytesSent();
			}
			double seconds = (System.nanoTime() - start) / 1.0e9;
			return new double[]{Math.max(0, recv) / seconds / 1_000_000.0, Math.max(0, sent) / seconds / 1_000_000.0};
		} catch (InterruptedException e) {
			throw e;
		} catch (Throwable t) {
			MaximTraining.LOGGER.debug("No traffic counters", t);
			return null;
		}
	}

	/** Signal and band of the WLAN, from the system's own tools. */
	private static Wifi wifi() {
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		try {
			if (os.startsWith("windows")) {
				return parseNetsh(run("netsh", "wlan", "show", "interfaces"));
			}
			if (os.contains("linux")) {
				Path wireless = Path.of("/proc/net/wireless");
				if (Files.isReadable(wireless)) {
					return new Wifi(parseProcWireless(Files.readAllLines(wireless)), "", -1, -1);
				}
			}
		} catch (Throwable t) {
			MaximTraining.LOGGER.debug("No WLAN details", t);
		}
		return Wifi.UNKNOWN;
	}

	private static List<String> run(String... command) throws IOException, InterruptedException {
		Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
		List<String> lines = new ArrayList<>();
		// netsh writes in the console code page; the keys we need are plain ASCII either way
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.ISO_8859_1))) {
			String line;
			while ((line = reader.readLine()) != null && lines.size() < 200) {
				lines.add(line);
			}
		}
		if (!process.waitFor(4, TimeUnit.SECONDS)) {
			process.destroyForcibly();
		}
		return lines;
	}

	/** Reads "netsh wlan show interfaces" in English or German. */
	static Wifi parseNetsh(List<String> lines) {
		Map<String, String> values = new HashMap<>();
		for (String line : lines) {
			int colon = line.indexOf(':');
			if (colon <= 0) {
				continue;
			}
			String key = line.substring(0, colon).trim().toLowerCase(Locale.ROOT);
			String value = line.substring(colon + 1).trim();
			// the first adapter wins
			values.putIfAbsent(key, value);
		}
		int signal = number(values.get("signal"));
		int channel = number(first(values, "channel", "kanal"));
		String band = first(values, "band");
		if (band == null && channel > 0) {
			band = channel <= 14 ? "2,4 GHz" : "5 GHz";
		}
		if (band != null) {
			band = band.replace("2.4", "2,4").replace("GHz", " GHz").replaceAll("\\s+", " ").trim();
		}
		int rate = -1;
		for (Map.Entry<String, String> e : values.entrySet()) {
			if (e.getKey().startsWith("receive rate") || e.getKey().startsWith("empfangsrate")) {
				rate = number(e.getValue());
			}
		}
		return new Wifi(signal, band == null ? "" : band, channel, rate);
	}

	/** Link quality of the first adapter in /proc/net/wireless, in percent of the usual maximum 70. */
	static int parseProcWireless(List<String> lines) {
		for (String line : lines) {
			int colon = line.indexOf(':');
			if (colon <= 0 || line.startsWith("Inter") || line.contains("|")) {
				continue;
			}
			String[] parts = line.substring(colon + 1).trim().split("\\s+");
			if (parts.length >= 2) {
				int quality = number(parts[1]);
				if (quality >= 0) {
					return Math.min(100, Math.round(quality * 100.0F / 70.0F));
				}
			}
		}
		return -1;
	}

	private static @Nullable String first(Map<String, String> values, String... keys) {
		for (String key : keys) {
			String value = values.get(key);
			if (value != null) {
				return value;
			}
		}
		return null;
	}

	/** The first whole number in a text, or -1. */
	private static int number(@Nullable String text) {
		if (text == null) {
			return -1;
		}
		int i = 0;
		while (i < text.length() && !Character.isDigit(text.charAt(i))) {
			i++;
		}
		int end = i;
		while (end < text.length() && Character.isDigit(text.charAt(end))) {
			end++;
		}
		if (i == end) {
			return -1;
		}
		try {
			return Integer.parseInt(text.substring(i, end));
		} catch (NumberFormatException e) {
			return -1;
		}
	}
}
