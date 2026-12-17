package maxim.training.client.data;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket;
import net.minecraft.util.Util;

/**
 * The real ping to the server, measured once per second the way the game's own network chart does it: a ping request
 * with the send time, answered by the server with the same time. Only runs while something shows the ping.
 */
public final class NetMeter {
	private static final int SIZE = 60;
	/** A ping without an answer after this long counts as lost. */
	private static final long LOST_AFTER = 3000L;
	private static final long WANTED_FOR = 5000L;

	// written by the network thread (pongs) and the client thread (ticks)
	private static final long[] SENT = new long[SIZE];
	private static final boolean[] ANSWERED = new boolean[SIZE];
	private static final int[] VALUES = new int[SIZE];
	private static int sentCount;
	private static int count;
	private static int head;
	private static int latest = -1;
	private static int pendingSample = -1;

	private static long wantedUntil;
	private static int ticks;
	private static boolean wasConnected;

	private NetMeter() {
	}

	/** Keeps the measurement running for a few seconds; call it every frame something shows the ping. */
	public static void want() {
		wantedUntil = Util.getMillis() + WANTED_FOR;
	}

	/** True when connected to a server over the network (singleplayer has no ping). */
	public static boolean online() {
		Minecraft mc = Minecraft.getInstance();
		return mc.getConnection() != null && mc.player != null && !mc.isLocalServer();
	}

	public static void tick() {
		boolean connected = online();
		if (connected != wasConnected) {
			wasConnected = connected;
			reset();
		}
		if (!connected || Util.getMillis() > wantedUntil) {
			return;
		}
		if (++ticks % 20 != 0) {
			return;
		}
		ClientPacketListener connection = Minecraft.getInstance().getConnection();
		if (connection == null) {
			return;
		}
		long now = Util.getMillis();
		synchronized (NetMeter.class) {
			// one value per second: the newest answer of the last second
			if (pendingSample >= 0) {
				VALUES[head] = pendingSample;
				head = (head + 1) % SIZE;
				count = Math.min(SIZE, count + 1);
				pendingSample = -1;
			}
			SENT[sentCount % SIZE] = now;
			ANSWERED[sentCount % SIZE] = false;
			sentCount++;
		}
		connection.send(new ServerboundPingRequestPacket(now));
	}

	/** An answer from the server (network thread); also the game's own pings land here. */
	public static void onPong(long time) {
		long rtt = Util.getMillis() - time;
		if (rtt < 0 || rtt > 60_000L) {
			return;
		}
		synchronized (NetMeter.class) {
			for (int i = 0; i < Math.min(sentCount, SIZE); i++) {
				if (SENT[i] == time) {
					ANSWERED[i] = true;
				}
			}
			latest = (int) rtt;
			pendingSample = pendingSample < 0 ? latest : Math.min(pendingSample, latest);
		}
	}

	private static synchronized void reset() {
		count = 0;
		head = 0;
		sentCount = 0;
		latest = -1;
		pendingSample = -1;
	}

	/** The newest ping in ms, or -1 when none was measured yet. */
	public static synchronized int current() {
		return latest;
	}

	/** One value per second, oldest first. */
	public static synchronized int[] values() {
		int[] out = new int[count];
		for (int i = 0; i < count; i++) {
			out[i] = VALUES[(head - count + i + SIZE * 2) % SIZE];
		}
		return out;
	}

	public static int average() {
		int[] v = values();
		if (v.length == 0) {
			return -1;
		}
		long sum = 0;
		for (int value : v) {
			sum += value;
		}
		return Math.round(sum / (float) v.length);
	}

	/** How much the ping jumps from one second to the next, on average (the "jitter"). */
	public static int jitter() {
		int[] v = values();
		if (v.length < 3) {
			return -1;
		}
		long sum = 0;
		for (int i = 1; i < v.length; i++) {
			sum += Math.abs(v[i] - v[i - 1]);
		}
		return Math.round(sum / (float) (v.length - 1));
	}

	/** Share of the pings of the last minute that got no answer, in percent; -1 before enough were sent. */
	public static synchronized int lossPercent() {
		long now = Util.getMillis();
		int checked = 0;
		int lost = 0;
		for (int i = 0; i < Math.min(sentCount, SIZE); i++) {
			if (now - SENT[i] < LOST_AFTER) {
				continue;
			}
			checked++;
			if (!ANSWERED[i]) {
				lost++;
			}
		}
		return checked < 5 ? -1 : Math.round(100.0F * lost / checked);
	}

	/** A word for a ping value. */
	public static String verdict(int ping) {
		if (ping < 0) {
			return "";
		}
		return ping <= 40 ? "Super" : ping <= 80 ? "Gut" : ping <= 150 ? "Spielbar" : "Hoch";
	}
}
