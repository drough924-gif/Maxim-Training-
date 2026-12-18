package de.maxim.pvplegend.client.screen;

import de.maxim.pvplegend.client.ui.Theme;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Names, icons and colors for statistics categories, plus German relative times. */
public final class Labels {
	private Labels() {
	}

	public static String category(String category) {
		return switch (category) {
			case "aim" -> "Aim";
			case "sens" -> "Sensitivity";
			case "hotbar" -> "Hotbar";
			case "fight" -> "Bot-Kampf";
			case "drill" -> "Drill";
			case "parkour" -> "Parkour";
			case "mlg" -> "MLG";
			case "bow" -> "Bogen";
			case "kit" -> "Kit";
			default -> category;
		};
	}

	public static Item icon(String category) {
		return switch (category) {
			case "aim" -> Items.TARGET;
			case "sens" -> Items.SPYGLASS;
			case "hotbar" -> Items.CLOCK;
			case "fight" -> Items.IRON_SWORD;
			case "drill" -> Items.ARMOR_STAND;
			case "parkour" -> Items.LEATHER_BOOTS;
			case "mlg" -> Items.WATER_BUCKET;
			case "bow" -> Items.BOW;
			case "kit" -> Items.CHEST;
			default -> Items.NETHER_STAR;
		};
	}

	public static int color(String category) {
		return switch (category) {
			case "aim", "sens" -> Theme.CYAN;
			case "hotbar" -> Theme.GOLD;
			case "fight" -> Theme.RED;
			case "drill" -> 0xFFF97316;
			case "parkour", "mlg" -> Theme.GREEN;
			case "bow" -> 0xFFFBBF24;
			default -> Theme.VIOLET;
		};
	}

	/** "gerade eben", "vor 5 Min.", "gestern", ... */
	public static String ago(long time) {
		long now = System.currentTimeMillis();
		long minutes = Math.max(0L, (now - time) / 60000L);
		if (minutes < 1L) {
			return "gerade eben";
		}
		if (minutes < 60L) {
			return "vor " + minutes + " Min.";
		}
		LocalDate day = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate();
		long days = ChronoUnit.DAYS.between(day, LocalDate.now());
		if (days == 0L) {
			long hours = minutes / 60L;
			return "vor " + hours + (hours == 1L ? " Stunde" : " Stunden");
		}
		if (days == 1L) {
			return "gestern";
		}
		return "vor " + days + " Tagen";
	}

	/** Whether a timestamp lies on today's date. */
	public static boolean today(long time) {
		return Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate().equals(LocalDate.now());
	}
}
