package maxim.training.client.data;

import java.util.List;
import maxim.training.client.ui.Theme;
import maxim.training.core.Sector;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * The playlist: the best improvement videos on YouTube, sorted by topic. Every id was checked
 * against YouTube (title and channel below are the real ones).
 */
public final class Videos {
	public enum Topic {
		BASICS("Grundlagen", Items.WOODEN_SWORD, Theme.SKY),
		TECHNIQUE("Technik", Items.FEATHER, Theme.VIOLET),
		AIM("Aim & Hotbar", Items.TARGET, Theme.CYAN),
		SWORD("Sword", Items.DIAMOND_SWORD, Sector.SWORD.color),
		AXE("Axe", Items.DIAMOND_AXE, Sector.AXE.color),
		MACE("Mace", Items.MACE, Sector.MACE.color),
		CRYSTAL("Crystal", Items.END_CRYSTAL, Sector.CRYSTAL.color),
		CART("Cart", Items.TNT_MINECART, Sector.CART.color),
		UHC("UHC", Items.GOLDEN_APPLE, Sector.UHC.color),
		POT("Pot", Items.SPLASH_POTION, Sector.POT.color),
		NETHPOT("NethPot", Items.NETHERITE_CHESTPLATE, Sector.NETH_POT.color),
		SMP("SMP", Items.ENDER_PEARL, Sector.SMP.color),
		MOVEMENT("MLG & Parkour", Items.WATER_BUCKET, 0xFF38BDF8),
		BOW("Bogen", Items.BOW, Theme.WARN),
		FPS("FPS", Items.COMPARATOR, Theme.SUCCESS);

		public final String label;
		public final Item icon;
		public final int color;

		Topic(String label, Item icon, int color) {
			this.label = label;
			this.icon = icon;
			this.color = color;
		}

		/** The topic of a game mode; Dia SMP shares the SMP videos. */
		public static Topic of(Sector sector) {
			return switch (sector) {
				case SWORD -> SWORD;
				case AXE -> AXE;
				case MACE -> MACE;
				case CRYSTAL -> CRYSTAL;
				case CART -> CART;
				case UHC -> UHC;
				case POT -> POT;
				case NETH_POT -> NETHPOT;
				case SMP, DIA_SMP -> SMP;
			};
		}
	}

	/**
	 * @param id     YouTube video id
	 * @param length running time as YouTube shows it
	 * @param german whether the video is in German (everything else is English)
	 * @param note   what the video is good for, in one line
	 */
	public record Video(String id, String title, String channel, String length, boolean german, Topic topic, String note) {
		public String url() {
			return "https://www.youtube.com/watch?v=" + this.id;
		}

		/** 320 x 180 preview picture. */
		public String thumbnailUrl() {
			return "https://i.ytimg.com/vi/" + this.id + "/mqdefault.jpg";
		}
	}

	public static final List<Video> ALL = List.of(
		// basics
		new Video("aS90GA264dY", "so WIRST DU BESSER in MINECRAFT PVP!", "TriDan", "25:14", true, Topic.BASICS,
			"Ausführlicher deutscher Einstieg ins PvP."),
		new Video("dOJTOdfKkSA", "Diese 12 Minuten Werden Dich Besser Als 91% Machen", "DontTouchMyLife", "11:21", true, Topic.BASICS,
			"Die wichtigsten Grundlagen kompakt auf Deutsch."),
		new Video("rA_7wmPG_bg", "How to DOMINATE Minecraft PvP! (1.9-1.21)", "Intel Edits", "15:58", false, Topic.BASICS,
			"Der Klassiker zum 1.9+-Kampfsystem."),
		new Video("OLQfk1ls3Nc", "The Only PvP Guide You’ll Ever Need", "SBros", "11:04", false, Topic.BASICS,
			"Alle Grundtechniken in einem Video."),
		new Video("HcCdtMfduRM", "5 Minecraft PVP Strategies You NEED TO KNOW", "Swight", "3:52", false, Topic.BASICS,
			"Fünf Strategien, die sofort helfen."),
		// techniques
		new Video("klNiH3YNUTw", "How to W-TAP in Minecraft! (PvP Tutorial)", "Guiny", "4:45", false, Topic.TECHNIQUE,
			"W-Tap Schritt für Schritt."),
		new Video("C9CY7rnCLLs", "How to S-TAP In Minecraft PvP! | S-Tapping Tutorial", "Guiny", "4:18", false, Topic.TECHNIQUE,
			"S-Tap und wann er besser ist als W-Tap."),
		new Video("fOvafhkcmzk", "Why Your Minecraft Combos Suck", "TheobaldTheBird", "7:32", false, Topic.TECHNIQUE,
			"Warum Combos abreißen und wie du sie hältst."),
		new Video("96FUKq_IZFg", "Crit Chain Guide for Minecraft PVP", "Rajesh", "3:18", false, Topic.TECHNIQUE,
			"Krit-Ketten: Krits hintereinander landen."),
		new Video("reySHwbuKXk", "How to STRAFE in Minecraft! [PVP Guide/Tutorial]", "Guiny", "4:04", false, Topic.TECHNIQUE,
			"Seitlich laufen, schwer zu treffen sein."),
		new Video("JGmnKDC8dN4", "Hit Selecting - The BEST PVP Technique (and how to do it)", "limefrog", "1:57", false, Topic.TECHNIQUE,
			"Hit-Select in unter zwei Minuten."),
		new Video("59zrvydQgAg", "How to Jump Reset Perfectly (+ Hit Select)", "Crispy Thyme", "4:17", false, Topic.TECHNIQUE,
			"Weniger Rückstoß durch Springen im richtigen Moment."),
		new Video("oakkN7nESfs", "The SECRET to Winning 2v1s in Minecraft PvP", "SBros", "3:14", false, Topic.TECHNIQUE,
			"So gewinnst du gegen zwei Gegner."),
		// aim & hotbar
		new Video("EUTIBubvqlU", "How to Master Minecraft's Aim", "Osian", "4:33", false, Topic.AIM,
			"Zielen, Tracking und Crosshair-Platzierung."),
		new Video("YIRsRIlyPQE", "How to ACTUALLY Improve Your Aim in Minecraft PvP", "mikagoated", "11:31", false, Topic.AIM,
			"Wie man Aim gezielt trainiert."),
		new Video("RVmQnDtNxKo", "How Your Hotbar Order Impacts Minecraft PVP", "Marlow", "6:25", false, Topic.AIM,
			"Warum die Hotbar-Reihenfolge Kämpfe entscheidet."),
		new Video("471bVlFOpwY", "The ULTIMATE Minecraft PVP Keybind Guide! (1.9+)", "TheobaldTheBird", "4:26", false, Topic.AIM,
			"Tastenbelegung für schnellere Wechsel."),
		// sword
		new Video("xnj60gtvUMU", "PVP Becomes EASY When you Learn This - 1.9+ Sword PVP Tutorial", "ApeSlash", "2:54", false, Topic.SWORD,
			"Sword-PvP in drei Minuten."),
		new Video("aPAoguH5EkM", "Everything You Need To Know To Get LT3+ In Sword PvP", "Gpplesauce", "4:45", false, Topic.SWORD,
			"Was man für Tier 3 im Sword-PvP braucht."),
		// axe
		new Video("mLZ5vtzO93Y", "How To DOMINATE Minecraft Shield PvP", "Swight", "6:42", false, Topic.AXE,
			"Schild, Axt und Timing."),
		new Video("PdoGB23Q5Ic", "The Ultimate Axe PvP Guide", "Nevoy", "4:45", false, Topic.AXE,
			"Kompletter Axt-Guide."),
		// mace
		new Video("ZHfS8Q8-OtQ", "How To Master The Mace In 2 Minutes", "Speaden", "2:12", false, Topic.MACE,
			"Mace-Grundlagen in zwei Minuten."),
		new Video("ttkeMY68JwU", "How to Stun Slam Consistently in Minecraft (Secret Technique)", "Voyeo", "5:39", false, Topic.MACE,
			"Stun-Slams zuverlässig landen."),
		new Video("rJdGouYfnQI", "Minecraft Mace PVP Tutorial deutsch", "RamonPvP", "3:25", true, Topic.MACE,
			"Mace-PvP auf Deutsch erklärt."),
		new Video("T3_qXtRmlow", "The ULTIMATE Spear-Mace PvP Guide for Minecraft", "Voyeo", "8:38", false, Topic.MACE,
			"Speer und Streitkolben kombinieren."),
		// crystal
		new Video("pERpMJMlTVU", "The ULTIMATE Crystal PvP Guide (1.21+)", "Wayfinder", "17:07", false, Topic.CRYSTAL,
			"Der große Crystal-Guide."),
		new Video("CcFT5KuQoZk", "How to CRYSTAL FAST in Minecraft PVP", "Marlow", "0:42", false, Topic.CRYSTAL,
			"Schneller Kristalle setzen und zünden."),
		new Video("pgr2v_E9vuw", "Minecraft 1.21 Respawn Anchor PvP Guide", "Rasplin", "4:04", false, Topic.CRYSTAL,
			"Respawn-Anker als Waffe."),
		new Video("Knem3AZVLsk", "Flick Toteming Guide | Crystal PvP Guide", "Try2H4rd", "2:03", false, Topic.CRYSTAL,
			"Totems blitzschnell nachlegen."),
		// cart
		new Video("eMEid9sN2i4", "Learn Cart PVP in 1 Minute!", "Speaden", "1:37", false, Topic.CART,
			"Cart-PvP im Schnelldurchlauf."),
		new Video("Nzw7sW5NIJg", "[HT2] The BEST Cart PVP Guide (Beginner-Advanced) - 1.21.6+", "Tuftyy", "22:26", false, Topic.CART,
			"Vom Anfänger bis Fortgeschritten."),
		// uhc
		new Video("22wS7Kl8xAQ", "How to DOMINATE Minecraft UHC PvP!", "Swight", "10:20", false, Topic.UHC,
			"Angel, Eimer, Goldäpfel und Bogen."),
		new Video("ZY-MKQKcT8c", "Minecraft 1.21 UHC PvP Guide - LT3+ Tutorial", "brhh", "10:14", false, Topic.UHC,
			"UHC auf Tier-3-Niveau."),
		// pot
		new Video("2P6eEFEOwyg", "The ONLY Diamond Pot Guide YOU Need...", "Xicz", "11:12", false, Topic.POT,
			"Diamant-Pot von vorne bis hinten."),
		// nethpot
		new Video("h4XrJPGVUDU", "The Complete Netherite Pot Guide (2026)", "Xicz", "11:48", false, Topic.NETHPOT,
			"Aktueller NethPot-Guide."),
		// smp
		new Video("SKdG0TRgBYc", "How to Master SMP PvP | Full Guide", "Nevoy", "4:29", false, Topic.SMP,
			"SMP-Kämpfe gewinnen."),
		new Video("pgrROsKOb5w", "The Complete SMP PvP Guide | 1.21+", "Spawnplayer", "9:41", false, Topic.SMP,
			"Perlen, Totems und Taktik."),
		// mlg & parkour
		new Video("oTbOF70i1XA", "How to Water Bucket Clutch EVERY TIME in Minecraft", "earthtotom", "3:33", false, Topic.MOVEMENT,
			"Wasser-MLG zuverlässig landen."),
		new Video("6nKE-HDuS60", "How to do Every MLG Jump in Minecraft", "Eyecraftmc", "12:30", false, Topic.MOVEMENT,
			"Alle MLG-Arten im Überblick."),
		new Video("KLH5FNiJ0Po", "Minecraft Parkour Fundamentals | Tips and Tricks", "Zeltrix", "15:12", false, Topic.MOVEMENT,
			"Parkour-Grundlagen und Momentum."),
		new Video("p2uUs6urV04", "Most useful Parkour setups in Minecraft", "Heppe", "4:29", false, Topic.MOVEMENT,
			"Anlauf-Setups für schwere Sprünge."),
		// bow
		new Video("7ZUB3I4zcDw", "How to become a GOD with the Bow in Minecraft PvP", "Night.", "14:32", false, Topic.BOW,
			"Vorhalten, Timing und Bogen-Taktik."),
		// fps
		new Video("-xKiXOMd0Yw", "The Only Minecraft FPS Guide You’ll Ever Need", "JunD", "13:45", false, Topic.FPS,
			"Mehr FPS: Einstellungen und Mods."),
		new Video("DJ8I3tXZo-E", "Best Sodium Settings for Minecraft (2026)", "The Breakdown", "7:31", false, Topic.FPS,
			"Sodium richtig einstellen."));

	private Videos() {
	}

	public static List<Video> of(Topic topic) {
		return ALL.stream().filter(video -> video.topic() == topic).toList();
	}

	public static @Nullable Video byId(String id) {
		for (Video video : ALL) {
			if (video.id().equals(id)) {
				return video;
			}
		}
		return null;
	}

	/** Videos in a list of ids, unknown ids skipped. */
	public static List<Video> byIds(List<String> ids) {
		return ids.stream().map(Videos::byId).filter(video -> video != null).toList();
	}
}
