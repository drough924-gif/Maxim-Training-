package maxim.training.client.data;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import maxim.training.client.config.Stats;
import maxim.training.client.ui.Theme;

/** Three training tasks per day, picked by date. */
public final class DailyPlan {
	/**
	 * @param prefix stats mode prefix that marks the task done
	 * @param tab    hub tab that starts it
	 * @param server needs the arena (single player / OP)
	 */
	public record Task(String prefix, String title, String detail, String icon, int color, String tab, boolean server) {
		public boolean done() {
			return Stats.get().doneToday(this.prefix);
		}
	}

	private static final Task[] AIM = {
		new Task("aim.gridshot", "Gridshot", "60 Sekunden Ziele abschießen", "target", Theme.VIOLET, "aim", false),
		new Task("aim.tracking", "Tracking", "Fadenkreuz auf dem Ziel halten", "locate", Theme.SKY, "aim", false),
		new Task("aim.flick", "Flick-Shots", "Schnelle, präzise Zielwechsel", "zap", Theme.PINK, "aim", false),
		new Task("aim.bots", "Bot-Tracking", "Strafende Bots mit dem Crosshair verfolgen", "bot", Theme.CYAN, "aim", false),
		new Task("aim.micro", "Microshots", "Kleine Ziele, saubere Präzision", "dot", 0xFFA78BFA, "aim", false),
	};
	private static final Task[] SKILL = {
		new Task("hotbar", "Hotbar-Trainer", "Slots blind und blitzschnell treffen", "keyboard", Theme.WARN, "hotbar", false),
		new Task("aim.reaction", "Reaktionstest", "Wie schnell reagierst du?", "timer", Theme.SUCCESS, "aim", false),
		new Task("aim.cps", "CPS-Test", "Klickrhythmus und Konstanz", "click", 0xFF22D3EE, "aim", false),
	};
	private static final Task[] FIGHT = {
		new Task("drill.fight", "Bot-Kampf", "1v1 gegen einen Bot in deinem Sektor", "swords", Theme.DANGER, "sectors", true),
		new Task("drill.parkour", "Parkour", "Movement-Kurs bis zum Ziel", "move", Theme.SUCCESS, "drills", true),
		new Task("drill.shield", "Schild-Stun", "Schild brechen, sofort treffen", "shield", Theme.INDIGO, "drills", true),
		new Task("drill.mlg", "MLG-Training", "Clutches aus großer Höhe", "droplet", Theme.SKY, "drills", true),
		new Task("drill.bow", "Bogen-Training", "Bewegliche Ziele treffen", "bow", 0xFFFB923C, "drills", true),
		new Task("drill.sector.combo", "Combo-Trainer", "W-Taps und Treffer-Ketten", "activity", Theme.VIOLET, "drills", true),
	};

	private DailyPlan() {
	}

	public static List<Task> today(boolean serverDrills) {
		Random random = new Random(LocalDate.now().toEpochDay() * 31 + 7);
		List<Task> tasks = new ArrayList<>();
		tasks.add(AIM[random.nextInt(AIM.length)]);
		tasks.add(SKILL[random.nextInt(SKILL.length)]);
		Task fight = FIGHT[random.nextInt(FIGHT.length)];
		if (serverDrills) {
			tasks.add(fight);
		} else {
			Task other;
			do {
				other = AIM[random.nextInt(AIM.length)];
			} while (other == tasks.getFirst());
			tasks.add(other);
		}
		return tasks;
	}
}
