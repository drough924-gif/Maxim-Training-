package maxim.training.client.data;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import maxim.training.client.config.Stats;
import maxim.training.client.train.aim.AimMode;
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

	private static Task aim(AimMode mode, String detail) {
		return new Task("aim." + mode.id, mode.label, detail, mode.icon, mode.color, "aim", false);
	}

	private static final Task[] AIM = {
		aim(AimMode.GRIDSHOT, "60 Sekunden Ziele abschießen"),
		aim(AimMode.TRACKING, "Fadenkreuz auf dem Ziel halten"),
		aim(AimMode.FLICK, "Schnelle, präzise Zielwechsel"),
		aim(AimMode.BOTS, "Laufende Bots im Fadenkreuz halten"),
		aim(AimMode.MICRO, "Kleine Ziele, saubere Präzision"),
		aim(AimMode.PLACEMENT, "Fadenkreuz immer auf Kopfhöhe"),
	};
	private static final Task[] SKILL = {
		new Task("hotbar", "Hotbar-Trainer", "Slots blind und blitzschnell treffen", "keyboard", Theme.WARN, "hotbar", false),
		aim(AimMode.REACTION, "Wie schnell reagierst du?"),
		aim(AimMode.CPS, "Klickrhythmus und Konstanz"),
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
