package maxim.training.client.data;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;
import maxim.training.MaximTraining;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.server.network.EventLoopGroupHolder;
import org.jspecify.annotations.Nullable;

/**
 * Compares the ping of the saved servers, the current one and any address typed in: each is asked three times the
 * way the server list does it (status request, then a ping), and the best answer counts. Runs on its own thread
 * because the address lookup blocks; the connections are ticked from the client thread.
 */
public final class ServerPing {
	private static final int ROUNDS = 3;
	private static final long TIMEOUT_MS = 4000L;
	private static final int MAX_SERVERS = 16;

	/** Ping of one server: {@link #PENDING} while measuring, {@link #FAILED} when it never answered. */
	public record Result(String name, String address, boolean current, int ping) {
		public static final int PENDING = -1;
		public static final int FAILED = -2;
	}

	private static final class Entry {
		final String name;
		final String address;
		final boolean current;
		volatile int best = Result.PENDING;
		volatile int answers;
		volatile int tries;

		Entry(String name, String address, boolean current) {
			this.name = name;
			this.address = address;
			this.current = current;
		}

		Result result() {
			int ping = this.best >= 0 ? this.best : this.tries >= ROUNDS ? Result.FAILED : Result.PENDING;
			return new Result(this.name, this.address, this.current, ping);
		}
	}

	private static final List<Entry> ENTRIES = new ArrayList<>();
	private static volatile @Nullable ServerStatusPinger pinger;
	private static volatile boolean running;
	private static volatile float progress;
	private static volatile long finishedAt;

	private ServerPing() {
	}

	public static boolean running() {
		return running;
	}

	public static float progress() {
		return progress;
	}

	public static long finishedAt() {
		return finishedAt;
	}

	/** The servers, fastest first; still measured ones and dead ones at the end. */
	public static List<Result> results() {
		List<Result> out = new ArrayList<>();
		synchronized (ENTRIES) {
			for (Entry entry : ENTRIES) {
				out.add(entry.result());
			}
		}
		out.sort(Comparator.comparingInt((Result r) -> r.ping() >= 0 ? r.ping() : r.ping() == Result.PENDING ? 100_000 : 200_000));
		return out;
	}

	/** Saved servers plus the current one, without duplicates. */
	public static int knownServers() {
		return collect(null).size();
	}

	/** Tests all saved servers, plus {@code extra} (an address typed in) when given. */
	public static void start(@Nullable String extra) {
		if (running) {
			return;
		}
		List<Entry> entries = collect(extra);
		if (entries.isEmpty()) {
			return;
		}
		synchronized (ENTRIES) {
			ENTRIES.clear();
			ENTRIES.addAll(entries);
		}
		running = true;
		progress = 0.0F;
		ServerStatusPinger p = new ServerStatusPinger();
		pinger = p;
		Thread thread = new Thread(() -> run(p, entries), "Maxim Training server ping");
		thread.setDaemon(true);
		thread.start();
	}

	/** Keeps the status connections going; call every client tick. */
	public static void tick() {
		ServerStatusPinger p = pinger;
		if (p != null) {
			p.tick();
		}
	}

	private static List<Entry> collect(@Nullable String extra) {
		Minecraft mc = Minecraft.getInstance();
		List<Entry> entries = new ArrayList<>();
		List<String> seen = new ArrayList<>();
		ServerData current = mc.getCurrentServer();
		String currentIp = current != null && !mc.isLocalServer() ? normalize(current.ip) : null;
		if (extra != null && !extra.isBlank()) {
			String ip = normalize(extra);
			seen.add(ip);
			entries.add(new Entry(extra.trim(), extra.trim(), ip.equals(currentIp)));
		}
		try {
			ServerList list = new ServerList(mc);
			list.load();
			for (int i = 0; i < list.size() && entries.size() < MAX_SERVERS; i++) {
				ServerData data = list.get(i);
				String ip = normalize(data.ip);
				if (ip.isEmpty() || seen.contains(ip)) {
					continue;
				}
				seen.add(ip);
				entries.add(new Entry(data.name, data.ip, ip.equals(currentIp)));
			}
		} catch (RuntimeException e) {
			MaximTraining.LOGGER.warn("Could not read the server list", e);
		}
		if (current != null && currentIp != null && !seen.contains(currentIp)) {
			entries.add(new Entry(current.name, current.ip, true));
		}
		return entries;
	}

	private static String normalize(String ip) {
		String s = ip.trim().toLowerCase(Locale.ROOT);
		return s.endsWith(":25565") ? s.substring(0, s.length() - 6) : s;
	}

	private static void run(ServerStatusPinger p, List<Entry> entries) {
		EventLoopGroupHolder group = EventLoopGroupHolder.remote(Minecraft.getInstance().options.useNativeTransport());
		int total = entries.size() * ROUNDS;
		int done = 0;
		try {
			for (int round = 0; round < ROUNDS; round++) {
				for (Entry entry : entries) {
					// a dead server gets no second and third try
					if (round > 0 && entry.answers == 0) {
						entry.tries = ROUNDS;
					} else {
						pingOnce(p, group, entry);
					}
					done++;
					progress = done / (float) total;
				}
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} finally {
			p.removeAll();
			for (Entry entry : entries) {
				entry.tries = ROUNDS;
			}
			finishedAt = System.currentTimeMillis();
			running = false;
			// let the last connections close before ticking stops
			Thread cleanup = new Thread(() -> {
				try {
					Thread.sleep(3000L);
				} catch (InterruptedException ignored) {
					Thread.currentThread().interrupt();
				}
				if (pinger == p && !running) {
					pinger = null;
				}
			}, "Maxim Training server ping cleanup");
			cleanup.setDaemon(true);
			cleanup.start();
		}
	}

	private static void pingOnce(ServerStatusPinger p, EventLoopGroupHolder group, Entry entry) throws InterruptedException {
		// a fresh copy, so the saved server keeps its own data
		ServerData data = new ServerData(entry.name, entry.address, ServerData.Type.OTHER);
		AtomicLong answered = new AtomicLong(-1L);
		try {
			p.pingServer(data, () -> {
			}, () -> answered.set(data.ping), group);
		} catch (Exception e) {
			// unknown host or refused: counts as no answer
			entry.tries = ROUNDS;
			return;
		}
		long until = System.currentTimeMillis() + TIMEOUT_MS;
		while (answered.get() < 0L && System.currentTimeMillis() < until) {
			Thread.sleep(20L);
		}
		long ping = answered.get();
		if (ping >= 0L) {
			entry.answers++;
			entry.best = entry.best < 0 ? (int) ping : Math.min(entry.best, (int) ping);
		}
		entry.tries++;
		Thread.sleep(80L);
	}
}
