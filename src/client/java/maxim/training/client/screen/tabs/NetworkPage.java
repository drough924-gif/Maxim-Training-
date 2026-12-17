package maxim.training.client.screen.tabs;

import java.util.List;
import java.util.Locale;
import maxim.training.client.data.NetCheck;
import maxim.training.client.data.NetMeter;
import maxim.training.client.data.ServerPing;
import maxim.training.client.data.SystemCheck;
import maxim.training.client.screen.Widgets;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

/**
 * The network page of the FPS tab: the real ping, measured every second, a connection test, a comparison of the
 * saved servers and the tips that really lower the ping. No mod can make the internet itself faster; this page shows
 * what slows it down.
 */
final class NetworkPage {
	private static final List<FpsTab.Tip> TIPS = List.of(
		new FpsTab.Tip("router", Theme.SUCCESS, "LAN-Kabel statt WLAN",
			"Bringt am meisten: weniger Schwankung und kein Paketverlust. Ein langes Kabel kostet ein paar Euro. Geht kein Kabel, hilft ein "
				+ "Powerline-Adapter (Internet über die Steckdose)."),
		new FpsTab.Tip("wifi", Theme.CYAN, "WLAN: 5 GHz und nah am Router",
			"Nimm das 5-GHz-Netz (oft „-5G“ im Namen). Wände, Decken und Mikrowellen stören. In weit entfernten Zimmern helfen Mesh oder ein "
				+ "Repeater."),
		new FpsTab.Tip("download", Theme.WARN, "Downloads pausieren",
			"Steam, Windows-Updates, OneDrive und Google Drive, aber auch Streams in 4K auf anderen Geräten fressen deine Leitung. Beim Zocken "
				+ "pausieren."),
		new FpsTab.Tip("globe", Theme.VIOLET, "Server in deiner Nähe",
			"Der Weg zum Server macht den Großteil vom Ping aus. In Europa EU-Server nehmen (oft 20 bis 40 ms), NA-Server liegen meist über "
				+ "100 ms. Der Server-Vergleich oben zeigt dir den schnellsten."),
		new FpsTab.Tip("sliders", Theme.SKY, "Router: Spiele bevorzugen",
			"Viele Router können Spiele vor Downloads lassen. FRITZ!Box: Internet > Filter > Priorisierung > Echtzeitanwendungen > deinen PC "
				+ "hinzufügen. Bei anderen Routern heißt das oft QoS oder Gaming-Modus."),
		new FpsTab.Tip("refresh", Theme.SUCCESS, "Router neu starten",
			"Klingt banal, hilft aber oft gegen Paketverlust und Lag-Spitzen: Stecker 30 Sekunden ziehen. Ab und zu die Router-Software "
				+ "aktualisieren."),
		new FpsTab.Tip("monitor", Theme.CYAN, "Weniger Sichtweite auf Servern",
			"Der Server schickt dir nur so viele Chunks, wie deine Sichtweite erlaubt. Weniger Sichtweite heißt weniger Daten, das hilft bei "
				+ "schwacher Leitung. Für PvP reichen 6 bis 8 Chunks."),
		new FpsTab.Tip("x", Theme.DANGER, "Finger weg von Ping-Boostern",
			"Programme, die weniger Ping versprechen, bringen fast nie etwas. Echt helfen nur Kabel, ein guter Router und ein Server in der Nähe. "
				+ "Teste vorher und nachher mit dem Server-Vergleich."));

	private static String address = "";

	private NetworkPage() {
	}

	/** Colour of a ping value: green up to 40 ms, cyan to 80, orange to 150, then red. */
	static int pingColor(int ping) {
		return ping <= 40 ? Theme.SUCCESS : ping <= 80 ? Theme.CYAN : ping <= 150 ? Theme.WARN : Theme.DANGER;
	}

	static float render(Ui ui, Gfx g, Rect area) {
		NetMeter.want();
		SystemCheck.start();
		float gap = g.dpf(14);
		float y = area.y();
		float sideW = Math.min(g.dpf(300), area.w() * 0.38F);
		Rect live = new Rect(area.x(), y, area.w() - sideW - gap, g.dpf(158));
		live(ui, g, live);
		server(g, new Rect(live.right() + gap, y, sideW, live.h()));
		y += live.h() + gap;
		y += test(ui, g, new Rect(area.x(), y, area.w(), 0.0F)) + gap;
		y += compare(ui, g, new Rect(area.x(), y, area.w(), 0.0F)) + gap + g.dpf(6);
		Widgets.label(g, area.x() + g.dpf(4), y + g.dpf(6), "Was wirklich hilft");
		y += g.dpf(22);
		y += FpsTab.tipCards(g, new Rect(area.x(), y, area.w(), 0.0F), TIPS);
		return y - area.y();
	}

	// ------------------------------------------------------------------ live ping

	private static void live(Ui ui, Gfx g, Rect r) {
		Widgets.panel(g, r);
		float x = r.x() + g.dpf(22);
		g.text("LIVE-PING", Fonts.TINY, x, r.y() + g.dpf(26), Theme.TEXT_3);
		if (!NetMeter.online()) {
			boolean world = Minecraft.getInstance().player != null;
			// a big faded symbol on the right
			float cx = r.right() - g.dpf(84);
			g.circle(cx, r.cy(), g.dpf(92), Theme.withAlpha(Theme.SKY, 16));
			g.iconC(world ? "globe" : "wifi_off", cx, r.cy(), g.dp(40), Theme.withAlpha(Theme.SKY, 150));
			float textW = r.w() - g.dpf(44) - g.dpf(150);
			g.text(world ? "Einzelspieler" : "Nicht verbunden", Fonts.H2, x, r.y() + g.dpf(58), Theme.TEXT);
			g.paragraph(world ? "In deiner eigenen Welt gibt es keinen Ping, alles läuft auf deinem PC. Auf einem Server misst die Mod hier jede Sekunde "
				+ "deinen echten Ping." : "Tritt einem Server bei, dann misst die Mod hier jede Sekunde deinen echten Ping. Den Server-Vergleich unten "
				+ "kannst du jederzeit starten.", Fonts.SMALL, x, r.y() + g.dpf(78), textW, g.dpf(16), Theme.TEXT_3);
			return;
		}
		int ping = NetMeter.current();
		int color = ping < 0 ? Theme.TEXT_3 : pingColor(ping);
		String num = ping < 0 ? "–" : String.valueOf(ping);
		g.text(num, Fonts.STAT_BIG, x, r.y() + g.dpf(62), Theme.TEXT);
		float mx = x + g.width(num, Fonts.STAT_BIG) + g.dpf(8);
		g.text("ms", Fonts.BODY_B, mx, r.y() + g.dpf(66), color);
		if (ping >= 0) {
			ui.chip(mx + g.width("ms", Fonts.BODY_B) + g.dpf(10), r.y() + g.dpf(62), NetMeter.verdict(ping), color, false);
		}
		float textW = r.w() * 0.42F - g.dpf(30);
		int avg = NetMeter.average();
		int jitter = NetMeter.jitter();
		int loss = NetMeter.lossPercent();
		String line = "Ø " + (avg < 0 ? "–" : avg + " ms") + "  ·  Schwankung " + (jitter < 0 ? "–" : jitter + " ms");
		g.text(g.ellipsize(line, Fonts.SMALL_B, textW), Fonts.SMALL_B, x, r.y() + g.dpf(96), Theme.TEXT_2);
		String lossLine = loss < 0 ? "Paketverlust: wird gemessen" : "Paketverlust: " + loss + " %";
		g.text(g.ellipsize(lossLine, Fonts.SMALL_B, textW), Fonts.SMALL_B, x, r.y() + g.dpf(114), loss > 0 ? Theme.WARN : Theme.TEXT_2);
		g.text("Letzte 60 Sekunden", Fonts.SMALL, x, r.bottom() - g.dpf(22), Theme.TEXT_4);

		// one bar per second; lower is better
		Rect chart = new Rect(r.x() + r.w() * 0.42F, r.y() + g.dpf(22), r.w() * 0.58F - g.dpf(22), r.h() - g.dpf(44));
		int[] values = NetMeter.values();
		int max = 60;
		for (int v : values) {
			max = Math.max(max, v);
		}
		float bw = chart.w() / 60.0F;
		g.rect(chart.x(), chart.bottom(), chart.w(), Math.max(1, g.dpf(1)), Theme.BORDER_SOFT);
		int offset = 60 - values.length;
		for (int i = 0; i < values.length; i++) {
			int v = values[i];
			float bh = Math.max(g.dpf(2), chart.h() * v / (float) max);
			float bx = chart.x() + (offset + i) * bw;
			g.round(bx + bw * 0.18F, chart.bottom() - bh, Math.max(1.0F, bw * 0.64F), bh, Math.min(g.dpf(2), bw * 0.3F), Theme.withAlpha(pingColor(v), 200));
		}
		g.textRight(max + " ms", Fonts.TINY, chart.right(), chart.y() - g.dpf(2), Theme.TEXT_4);
		if (values.length == 0) {
			g.textCenter("Erste Werte kommen gleich ...", Fonts.SMALL, chart.cx(), chart.cy(), Theme.TEXT_4);
		}
	}

	private static void server(Gfx g, Rect r) {
		Widgets.panel(g, r);
		Minecraft mc = Minecraft.getInstance();
		float x = r.x() + g.dpf(20);
		float w = r.w() - g.dpf(40);
		g.text("DEIN SERVER", Fonts.TINY, x, r.y() + g.dpf(26), Theme.TEXT_3);
		ServerData data = mc.getCurrentServer();
		String name;
		String sub;
		if (NetMeter.online() && data != null) {
			name = data.name;
			sub = data.ip;
		} else if (mc.player != null) {
			name = "Eigene Welt";
			sub = "Einzelspieler, ohne Netzwerk";
		} else {
			name = "Kein Server";
			sub = "Du bist gerade im Menü";
		}
		g.text(g.ellipsize(name, Fonts.H3, w), Fonts.H3, x, r.y() + g.dpf(54), Theme.TEXT);
		g.text(g.ellipsize(sub, Fonts.SMALL, w), Fonts.SMALL, x, r.y() + g.dpf(75), Theme.TEXT_3);
		int ping = NetMeter.online() ? NetMeter.current() : -1;
		if (ping >= 0) {
			String advice = ping <= 40 ? "Perfekt für PvP" : ping <= 80 ? "Gut spielbar" : ping <= 150 ? "Spürbar: Treffer kommen später an"
				: "Zu hoch für faires PvP";
			g.text(g.ellipsize(advice, Fonts.SMALL_B, w), Fonts.SMALL_B, x, r.y() + g.dpf(98), pingColor(ping));
		}

		SystemCheck.Link link = SystemCheck.link();
		String icon = link == SystemCheck.Link.WLAN ? "wifi" : link == SystemCheck.Link.LAN ? "router" : "globe";
		String text = link == SystemCheck.Link.WLAN ? "Über WLAN verbunden" : link == SystemCheck.Link.LAN ? "Über LAN-Kabel verbunden"
			: SystemCheck.ready() ? "Verbindungsart unbekannt" : "Verbindung wird erkannt ...";
		int color = link == SystemCheck.Link.WLAN ? Theme.WARN : link == SystemCheck.Link.LAN ? Theme.SUCCESS : Theme.TEXT_3;
		float by = r.bottom() - g.dpf(22);
		g.rect(x, by - g.dpf(19), w, Math.max(1, g.dpf(1)), Theme.withAlpha(0xFFFFFFFF, 14));
		g.iconC(icon, x + g.dpf(8), by, g.dp(15), color);
		g.text(g.ellipsize(text, Fonts.SMALL_B, w - g.dpf(24)), Fonts.SMALL_B, x + g.dpf(24), by, Theme.TEXT_2);
	}

	// ------------------------------------------------------------------ connection test

	private static float test(Ui ui, Gfx g, Rect top) {
		NetCheck.State state = NetCheck.state();
		List<SystemCheck.Row> rows = state == NetCheck.State.DONE ? NetCheck.rows() : List.of();
		int cols = top.w() > g.dpf(700) ? 2 : 1;
		float pad = g.dpf(18);
		float colGap = g.dpf(10);
		float colW = (top.w() - pad * 2 - colGap * (cols - 1)) / cols;
		float textW = colW - g.dpf(14 + 36 + 14) - g.dpf(18);
		float head = g.dpf(86);

		// row heights, per line of columns
		int lines = (rows.size() + cols - 1) / cols;
		float[] lineH = new float[lines];
		for (int i = 0; i < rows.size(); i++) {
			float h = Math.max(g.dpf(64), g.dpf(56) + g.paragraphHeight(rows.get(i).hint(), Fonts.SMALL, textW, g.dpf(16)));
			lineH[i / cols] = Math.max(lineH[i / cols], h);
		}
		float body = 0.0F;
		for (float h : lineH) {
			body += h + colGap;
		}
		float foot = rows.isEmpty() ? 0.0F : g.dpf(30);
		Rect r = new Rect(top.x(), top.y(), top.w(), head + body + foot + (rows.isEmpty() ? 0.0F : g.dpf(6)));
		Widgets.panel(g, r);

		// header
		int problems = NetCheck.problems();
		int color = state != NetCheck.State.DONE ? Theme.SKY : problems == 0 ? Theme.SUCCESS : Theme.WARN;
		Rect tile = new Rect(r.x() + pad, r.y() + g.dpf(20), g.dpf(44), g.dpf(44));
		g.round(tile, g.dpf(13), Theme.withAlpha(color, 38));
		g.iconC(state == NetCheck.State.DONE && problems == 0 ? "check" : "activity", tile.cx(), tile.cy(), g.dp(22), color);
		float tx = tile.right() + g.dpf(16);
		String label = switch (state) {
			case IDLE -> "Verbindung testen";
			case RUNNING -> "Test starten";
			case DONE -> "Nochmal testen";
		};
		float bw = g.width(label, Fonts.BODY_B) + g.dpf(62);
		Rect button = new Rect(r.right() - pad - bw, tile.cy() - g.dpf(18), bw, g.dpf(36));
		float titleW = button.x() - g.dpf(16) - tx;
		String title = switch (state) {
			case IDLE -> "Verbindungstest";
			case RUNNING -> "Teste deine Verbindung ...";
			case DONE -> problems == 0 ? "Deine Verbindung ist top" : problems == 1 ? "1 Sache bremst deine Verbindung"
				: problems + " Sachen bremsen deine Verbindung";
		};
		g.text(g.ellipsize(title, Fonts.H3, titleW), Fonts.H3, tx, tile.cy() - g.dpf(10), Theme.TEXT);
		if (state == NetCheck.State.RUNNING) {
			g.text(g.ellipsize(NetCheck.step() + " ...", Fonts.SMALL, titleW), Fonts.SMALL, tx, tile.cy() + g.dpf(10), Theme.TEXT_3);
			ui.progress(new Rect(tx, tile.cy() + g.dpf(22), Math.min(titleW, g.dpf(320)), g.dpf(5)), NetCheck.progress(), Theme.SKY, Theme.CYAN);
		} else {
			g.text(g.ellipsize("LAN oder WLAN, Signal, Grundping, Schwankung, Paketverlust, Downloads", Fonts.SMALL, titleW), Fonts.SMALL, tx,
				tile.cy() + g.dpf(11), Theme.TEXT_3);
		}
		boolean running = state == NetCheck.State.RUNNING;
		if (ui.button("fps:net:test", button, running ? "Läuft ..." : label, running ? null : state == NetCheck.State.DONE ? "refresh" : "play",
			state == NetCheck.State.DONE ? Ui.Kind.SECONDARY : Ui.Kind.PRIMARY, !running)) {
			NetCheck.start();
		}

		// results
		float y = r.y() + head;
		for (int line = 0; line < lines; line++) {
			for (int c = 0; c < cols; c++) {
				int i = line * cols + c;
				if (i >= rows.size()) {
					break;
				}
				resultRow(ui, g, new Rect(r.x() + pad + c * (colW + colGap), y, colW, lineH[line]), rows.get(i), textW);
			}
			y += lineH[line] + colGap;
		}
		if (!rows.isEmpty()) {
			g.text(g.ellipsize("Für den Grundping verbindet sich die Mod kurz mit Cloudflare (1.1.1.1), wie ein Browser. Es werden keine Daten gesendet.",
				Fonts.SMALL, r.w() - pad * 2), Fonts.SMALL, r.x() + pad, y + g.dpf(8), Theme.TEXT_4);
		}
		return r.h();
	}

	private static void resultRow(Ui ui, Gfx g, Rect r, SystemCheck.Row row, float textW) {
		boolean hovered = ui.interact("fps:net:row:" + row.label(), r);
		float hov = ui.hoverAnim("fps:net:row:" + row.label(), hovered);
		g.round(r, g.dpf(12), Theme.mix(Theme.INPUT, Theme.CARD_HOVER, hov * 0.7F));
		g.border(r, g.dpf(12), row.level() == SystemCheck.Level.BAD ? Theme.withAlpha(Theme.DANGER, 110) : Theme.BORDER_SOFT);
		Rect box = new Rect(r.x() + g.dpf(14), r.y() + g.dpf(14), g.dpf(36), g.dpf(36));
		g.round(box, g.dpf(10), Theme.withAlpha(row.level().color, 34));
		g.iconC(row.icon(), box.cx(), box.cy(), g.dp(18), row.level().color);
		float tx = box.right() + g.dpf(14);
		g.text(row.label().toUpperCase(Locale.ROOT), Fonts.TINY, tx, r.y() + g.dpf(20), Theme.TEXT_3);
		String chip = switch (row.level()) {
			case GOOD -> "Top";
			case INFO -> "Info";
			case WARN -> "Tipp";
			case BAD -> "Problem";
		};
		float cw = g.width(chip, Fonts.TINY) + g.dpf(14);
		ui.chip(r.right() - g.dpf(14) - cw, r.y() + g.dpf(22), chip, row.level().color, row.level() == SystemCheck.Level.BAD);
		g.text(g.ellipsize(row.value(), Fonts.BODY_B, r.right() - g.dpf(24) - cw - tx), Fonts.BODY_B, tx, r.y() + g.dpf(38), Theme.TEXT);
		g.paragraph(row.hint(), Fonts.SMALL, tx, r.y() + g.dpf(48), textW, g.dpf(16), Theme.TEXT_3);
	}

	// ------------------------------------------------------------------ server comparison

	private static float compare(Ui ui, Gfx g, Rect top) {
		List<ServerPing.Result> results = ServerPing.results();
		boolean running = ServerPing.running();
		float pad = g.dpf(18);
		float head = g.dpf(86);
		float inputH = g.dpf(36);
		float rowH = g.dpf(50);
		float listH = results.isEmpty() ? g.dpf(46) : results.size() * rowH;
		Rect r = new Rect(top.x(), top.y(), top.w(), head + inputH + g.dpf(14) + listH + g.dpf(12));
		Widgets.panel(g, r);

		Rect tile = new Rect(r.x() + pad, r.y() + g.dpf(20), g.dpf(44), g.dpf(44));
		g.round(tile, g.dpf(13), Theme.withAlpha(Theme.VIOLET, 38));
		g.iconC("server", tile.cx(), tile.cy(), g.dp(22), Theme.VIOLET);
		float tx = tile.right() + g.dpf(16);
		int known = ServerPing.knownServers();
		boolean canStart = !running && (known > 0 || !address.isBlank());
		String label = running ? "Misst ..." : results.isEmpty() ? "Alle testen" : "Nochmal testen";
		float bw = g.width(label, Fonts.BODY_B) + g.dpf(62);
		Rect button = new Rect(r.right() - pad - bw, tile.cy() - g.dpf(18), bw, g.dpf(36));
		float titleW = button.x() - g.dpf(16) - tx;
		g.text(g.ellipsize("Server-Vergleich", Fonts.H3, titleW), Fonts.H3, tx, tile.cy() - g.dpf(10), Theme.TEXT);
		g.text(g.ellipsize("Welcher Server ist für dich am schnellsten? Jeder wird dreimal angepingt, der beste Wert zählt.", Fonts.SMALL, titleW),
			Fonts.SMALL, tx, tile.cy() + g.dpf(11), Theme.TEXT_3);
		if (ui.button("fps:net:compare", button, label, running ? null : results.isEmpty() ? "play" : "refresh",
			results.isEmpty() ? Ui.Kind.PRIMARY : Ui.Kind.SECONDARY, canStart)) {
			ServerPing.start(address.isBlank() ? null : address.trim());
		}

		// address input and progress
		float y = r.y() + head;
		float fieldW = Math.min(g.dpf(360), r.w() * 0.5F);
		Rect field = new Rect(r.x() + pad, y, fieldW, inputH);
		address = ui.textField("fps:net:address", field, address, "Weitere Adresse (optional)", 64);
		float ix = field.right() + g.dpf(16);
		if (running) {
			float pw = Math.min(g.dpf(220), r.right() - pad - ix);
			g.text("Pinge Server ...", Fonts.SMALL_B, ix, field.cy() - g.dpf(8), Theme.TEXT_2);
			ui.progress(new Rect(ix, field.cy() + g.dpf(6), pw, g.dpf(5)), ServerPing.progress(), Theme.VIOLET, Theme.CYAN);
		} else {
			String info = known == 0 ? "Keine gespeicherten Server" : known == 1 ? "1 gespeicherter Server" : known + " gespeicherte Server";
			g.text(g.ellipsize(info, Fonts.SMALL, r.right() - pad - ix), Fonts.SMALL, ix, field.cy(), Theme.TEXT_3);
		}
		y += inputH + g.dpf(14);

		if (results.isEmpty()) {
			String text = known == 0 ? "Füge unter Mehrspieler Server hinzu oder tipp oben eine Adresse ein, dann siehst du hier, welcher am schnellsten ist."
				: "Drück auf „Alle testen“, dann siehst du hier, welcher Server für dich am schnellsten ist.";
			Widgets.notice(g, new Rect(r.x() + pad, y, r.w() - pad * 2, g.dpf(40)), "info", Theme.SKY, text);
			return r.h();
		}
		int max = 100;
		for (ServerPing.Result res : results) {
			max = Math.max(max, res.ping());
		}
		boolean ranked = results.size() > 1 && results.get(0).ping() >= 0;
		for (int i = 0; i < results.size(); i++) {
			ServerPing.Result res = results.get(i);
			Rect row = new Rect(r.x() + pad, y, r.w() - pad * 2, rowH - g.dpf(6));
			boolean best = ranked && i == 0;
			g.round(row, g.dpf(12), best ? Theme.mix(Theme.INPUT, Theme.SUCCESS, 0.08F) : Theme.INPUT);
			g.border(row, g.dpf(12), best ? Theme.withAlpha(Theme.SUCCESS, 70) : Theme.BORDER_SOFT);
			g.textCenter(String.valueOf(i + 1), Fonts.SMALL_B, row.x() + g.dpf(20), row.cy(), best ? Theme.SUCCESS : Theme.TEXT_3);
			float nx = row.x() + g.dpf(40);
			float nameW = row.w() * 0.36F;
			String name = g.ellipsize(res.name(), Fonts.BODY_B, nameW);
			g.text(name, Fonts.BODY_B, nx, row.cy() - g.dpf(8), Theme.TEXT);
			float chipX = nx + g.width(name, Fonts.BODY_B) + g.dpf(10);
			if (best) {
				chipX += ui.chip(chipX, row.cy() - g.dpf(8), "Am schnellsten", Theme.SUCCESS, false) + g.dpf(6);
			}
			if (res.current()) {
				ui.chip(chipX, row.cy() - g.dpf(8), "Verbunden", Theme.SKY, false);
			}
			g.text(g.ellipsize(res.address(), Fonts.SMALL, nameW), Fonts.SMALL, nx, row.cy() + g.dpf(10), Theme.TEXT_3);

			float barX = nx + nameW + g.dpf(130);
			Rect bar = new Rect(barX, row.cy() - g.dpf(3), Math.max(0.0F, row.right() - g.dpf(110) - barX), g.dpf(6));
			if (res.ping() >= 0) {
				int c = pingColor(res.ping());
				if (bar.w() > g.dpf(20)) {
					g.round(bar, g.dpf(3), Theme.withAlpha(0xFFFFFFFF, 12));
					g.round(bar.x(), bar.y(), Math.max(bar.h(), bar.w() * Math.min(1.0F, res.ping() / (float) max)), bar.h(), g.dpf(3), c);
				}
				g.textRight(res.ping() + " ms", Fonts.BODY_B, row.right() - g.dpf(16), row.cy(), c);
			} else if (res.ping() == ServerPing.Result.PENDING) {
				double t = (System.currentTimeMillis() % 1400L) / 1400.0 * Math.PI * 2.0;
				float sweep = 0.15F + 0.7F * (float) (0.5 - 0.5 * Math.cos(t));
				float sx = row.right() - g.dpf(16) - g.width("misst ...", Fonts.SMALL_B) - g.dpf(16);
				g.arc(sx, row.cy(), g.dpf(6), g.dpf(2), sweep, Theme.withAlpha(Theme.VIOLET, 50), Theme.VIOLET);
				g.textRight("misst ...", Fonts.SMALL_B, row.right() - g.dpf(16), row.cy(), Theme.TEXT_3);
			} else {
				g.textRight("keine Antwort", Fonts.SMALL_B, row.right() - g.dpf(16), row.cy(), Theme.TEXT_4);
			}
			y += rowH;
		}
		return r.h();
	}
}
