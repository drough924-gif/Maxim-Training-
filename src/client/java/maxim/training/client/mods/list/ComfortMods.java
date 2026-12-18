package maxim.training.client.mods.list;

import java.util.Locale;
import maxim.training.client.mods.ClientMod;
import maxim.training.client.mods.Setting;
import maxim.training.client.mods.TextHud;
import maxim.training.client.ui.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/** Smaller comfort mods: boss bar, own name tag, chunk borders and the stopwatch. */
public final class ComfortMods {
	private ComfortMods() {
	}

	/** Hides the boss bar or makes it smaller, so it covers less of the screen. */
	public static final class BossBar extends ClientMod {
		private static BossBar instance;
		private final Setting.Choice mode;
		private final Setting.Slider size;

		public BossBar() {
			super("boss_bar", "Bossleiste", "skull", Category.COMFORT, false,
				"Blendet die Bossleiste oben aus oder macht sie kleiner. Server nutzen sie oft für Werbung, die nur stört.");
			this.mode = this.choice("mode", "Modus", "Ganz weg oder nur kleiner", 1, "Ausblenden", "Kleiner");
			this.size = this.slider("size", "Größe", "Wie groß die Leiste im Modus „Kleiner“ ist", 70.0F, 40.0F, 90.0F, 5.0F, " %");
			instance = this;
		}

		/** Draws the vanilla boss bars the way the mod says. */
		public static void render(GuiGraphicsExtractor graphics, HudElement original) {
			BossBar mod = instance;
			if (mod == null || !mod.enabled()) {
				original.extractRenderState(graphics);
				return;
			}
			if (mod.mode.index() == 0) {
				return;
			}
			float scale = mod.size.value() / 100.0F;
			float center = graphics.guiWidth() / 2.0F;
			graphics.pose().pushMatrix();
			graphics.pose().translate(center, 0.0F);
			graphics.pose().scale(scale, scale);
			graphics.pose().translate(-center, 0.0F);
			try {
				original.extractRenderState(graphics);
			} finally {
				graphics.pose().popMatrix();
			}
		}
	}

	/** Shows your own name above your head in third person. */
	public static final class OwnNametag extends ClientMod {
		private static OwnNametag instance;

		public OwnNametag() {
			super("own_nametag", "Name in F5", "tag", Category.COMFORT, false,
				"Zeigt in der Ansicht von außen (F5) deinen eigenen Namen über deinem Kopf, so wie andere ihn sehen.");
			instance = this;
		}

		public static boolean shows(Entity entity) {
			if (instance == null || !instance.enabled()) {
				return false;
			}
			Minecraft mc = Minecraft.getInstance();
			return entity == mc.player && !mc.options.getCameraType().isFirstPerson() && !mc.gui.hud.isHidden() && !entity.isInvisible();
		}
	}

	/** The game's chunk border lines (F3 + G), switched on as a mod. */
	public static final class ChunkBorders extends ClientMod {
		private boolean applied;

		public ChunkBorders() {
			super("chunk_borders", "Chunk-Grenzen", "map", Category.COMFORT, false,
				"Zeigt die Grenzen der Chunks als Linien, wie mit F3 + G. Praktisch für Farmen und zum Bauen.");
		}

		@Override
		public void tick(Minecraft mc) {
			if (!this.applied) {
				this.set(mc, DebugScreenEntryStatus.ALWAYS_ON);
			}
		}

		@Override
		protected void onDisable() {
			this.set(Minecraft.getInstance(), DebugScreenEntryStatus.NEVER);
		}

		private void set(Minecraft mc, DebugScreenEntryStatus status) {
			mc.debugEntries.setStatus(DebugScreenEntries.CHUNK_BORDERS, status);
			this.applied = status == DebugScreenEntryStatus.ALWAYS_ON;
		}
	}

	/** A stopwatch on a key (K by default): start, stop, reset. */
	public static final class Stopwatch extends TextHud {
		private static @Nullable KeyMapping key;
		private final Setting.Bool onlyWhenUsed;
		private long start;
		private long elapsed;
		private boolean running;

		public Stopwatch() {
			super("stopwatch", "Stoppuhr", "timer", Category.COMFORT, false, Anchor.TOP, 0, 34,
				"Eine Stoppuhr auf Tastendruck: einmal drücken startet, nochmal stoppt, ein drittes Mal setzt sie zurück. Ideal für Parkour.");
			this.onlyWhenUsed = this.bool("only_used", "Nur wenn benutzt", "Erst sichtbar, wenn du sie startest", true);
		}

		public static void bind(KeyMapping mapping) {
			key = mapping;
		}

		@Override
		public @Nullable KeyMapping key() {
			return key;
		}

		@Override
		public String hint() {
			return "Start, Stopp, dann zurück auf null";
		}

		@Override
		protected void onEnable() {
			// presses made while the mod was off do not count
			while (key != null && key.consumeClick()) {
				continue;
			}
		}

		@Override
		public void tick(Minecraft mc) {
			while (key != null && key.consumeClick()) {
				long now = System.currentTimeMillis();
				if (this.running) {
					this.elapsed = now - this.start;
					this.running = false;
				} else if (this.elapsed > 0L) {
					this.elapsed = 0L;
				} else {
					this.start = now;
					this.running = true;
				}
			}
		}

		private long millis() {
			return this.running ? System.currentTimeMillis() - this.start : this.elapsed;
		}

		@Override
		public boolean visible(boolean preview) {
			return preview || !this.onlyWhenUsed.on() || this.running || this.elapsed > 0L;
		}

		@Override
		protected String label() {
			return "Zeit";
		}

		@Override
		protected String value(boolean preview) {
			long ms = preview && !this.running && this.elapsed == 0L ? 83_450L : this.millis();
			long minutes = ms / 60_000L;
			long seconds = ms / 1000L % 60L;
			long hundredths = ms / 10L % 100L;
			if (minutes >= 60L) {
				return String.format(Locale.ROOT, "%d:%02d:%02d", minutes / 60L, minutes % 60L, seconds);
			}
			return String.format(Locale.ROOT, "%d:%02d,%02d", minutes, seconds, hundredths);
		}

		@Override
		protected int color(boolean preview) {
			return !this.running && this.elapsed > 0L ? Theme.WARN : super.color(preview);
		}
	}
}
