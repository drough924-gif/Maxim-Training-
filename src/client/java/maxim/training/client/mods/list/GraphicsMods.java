package maxim.training.client.mods.list;

import maxim.training.client.mods.ClientMod;
import maxim.training.client.mods.Setting;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.material.FogType;

/**
 * The mods of the "Grafik" group. Each one only changes what you see on your screen; the world, the server and other
 * players are not touched. The mixins in {@code maxim.training.client.mixin} ask these classes what to do.
 */
public final class GraphicsMods {
	private GraphicsMods() {
	}

	private static boolean on(ClientMod mod) {
		return mod != null && mod.enabled();
	}

	/** Everything bright as day, in caves and at night, like a night vision potion. */
	public static final class Fullbright extends ClientMod {
		private static Fullbright instance;
		private final Setting.Slider strength;

		public Fullbright() {
			super("fullbright", "Fullbright", "sun", Category.GRAPHICS, false,
				"Macht alles hell wie am Tag, auch in Höhlen und nachts. So siehst du Gegner in dunklen Ecken.");
			this.strength = this.slider("strength", "Stärke", "Wie hell es wird", 100.0F, 10.0F, 100.0F, 10.0F, " %");
			instance = this;
		}

		/** Night vision strength to use at least (0 when the mod is off). */
		public static float strength() {
			return on(instance) ? instance.strength.value() / 100.0F : 0.0F;
		}
	}

	/** The fire on your screen while you burn sits lower and is see-through. */
	public static final class LowFire extends ClientMod {
		private static LowFire instance;
		private final Setting.Slider lower;
		private final Setting.Slider opacity;
		private final Setting.Bool hide;

		public LowFire() {
			super("low_fire", "Weniger Feuer", "flame", Category.GRAPHICS, true,
				"Wenn du brennst, sitzt das Feuer tiefer und ist durchsichtiger. Du siehst deinen Gegner trotzdem.");
			this.lower = this.slider("lower", "Tiefer", "Wie weit das Feuer nach unten rutscht", 60.0F, 0.0F, 100.0F, 10.0F, " %");
			this.opacity = this.slider("opacity", "Deckkraft", "Wie stark das Feuer zu sehen ist", 60.0F, 10.0F, 100.0F, 10.0F, " %");
			this.hide = this.bool("hide", "Ganz ausblenden", "Kein Feuer mehr auf dem Bildschirm", false);
			instance = this;
		}

		public static boolean active() {
			return on(instance);
		}

		public static boolean hidden() {
			return on(instance) && instance.hide.on();
		}

		/** How far down the two fire sheets move, in their own units (a sheet is 1 high). */
		public static float drop() {
			return on(instance) ? instance.lower.value() / 100.0F * 0.4F : 0.0F;
		}

		/** The fire colour with the chosen opacity. */
		public static int color(int argb) {
			if (!on(instance)) {
				return argb;
			}
			int alpha = Math.round((argb >>> 24) * instance.opacity.value() / 100.0F);
			return alpha << 24 | argb & 0xFFFFFF;
		}
	}

	/** Less or no screen tilt when you take damage. */
	public static final class HurtCam extends ClientMod {
		private static HurtCam instance;
		private final Setting.Slider strength;

		public HurtCam() {
			super("hurt_cam", "Kamera-Wackeln", "vibrate", Category.GRAPHICS, true,
				"Wenn du getroffen wirst, wackelt das Bild weniger oder gar nicht. Du verlierst deinen Gegner nicht aus dem Blick.");
			this.strength = this.slider("strength", "Stärke", "0 % heißt gar kein Wackeln", 0.0F, 0.0F, 100.0F, 10.0F, " %");
			instance = this;
		}

		/** Factor for the game's tilt (1 = unchanged). */
		public static double factor() {
			return on(instance) ? instance.strength.value() / 100.0 : 1.0;
		}
	}

	/** A fixed time of day, only for you. */
	public static final class TimeChanger extends ClientMod {
		private static final long[] TICKS = {1000L, 6000L, 12500L, 18000L};
		private static TimeChanger instance;
		private final Setting.Choice time;

		public TimeChanger() {
			super("time_changer", "Uhrzeit", "clock", Category.GRAPHICS, false,
				"Stellt für dich eine feste Tageszeit ein, zum Beispiel immer Mittag. Auf dem Server läuft die Zeit normal weiter.");
			this.time = this.choice("time", "Tageszeit", "Welche Zeit du sehen willst", 1, "Morgen", "Mittag", "Abend", "Nacht");
			instance = this;
		}

		/** The clock value to show instead of {@code ticks}; the day count stays, so the moon phase is still right. */
		public static long apply(long ticks) {
			if (!on(instance)) {
				return ticks;
			}
			return Math.floorDiv(ticks, 24000L) * 24000L + TICKS[Math.clamp(instance.time.index(), 0, TICKS.length - 1)];
		}

		public static boolean active() {
			return on(instance);
		}
	}

	/** Clear sky, rain or a thunderstorm, only for you. */
	public static final class Weather extends ClientMod {
		private static Weather instance;
		private final Setting.Choice weather;

		public Weather() {
			super("weather", "Wetter", "cloud", Category.GRAPHICS, false,
				"Stellt für dich das Wetter ein. Klar heißt: kein Regen, der die Sicht stört. Der Server merkt davon nichts.");
			this.weather = this.choice("weather", "Wetter", "Was du sehen willst", 0, "Klar", "Regen", "Gewitter");
			instance = this;
		}

		/** Rain level to show instead of {@code level}. */
		public static float rain(float level) {
			if (!on(instance)) {
				return level;
			}
			return instance.weather.index() == 0 ? 0.0F : 1.0F;
		}

		/** Thunder level to show instead of {@code level}. */
		public static float thunder(float level) {
			if (!on(instance)) {
				return level;
			}
			return instance.weather.index() == 2 ? 1.0F : 0.0F;
		}
	}

	/** Colour and thickness of the outline around the block you look at. */
	public static final class BlockOutline extends ClientMod {
		private static BlockOutline instance;
		private final Setting.Color color;
		private final Setting.Slider opacity;
		private final Setting.Slider width;

		public BlockOutline() {
			super("block_outline", "Block-Umrandung", "box", Category.GRAPHICS, false,
				"Ändert Farbe und Dicke der Linie um den Block, auf den du schaust. Gut sichtbar beim Bauen und Clutchen.");
			this.color = this.color("color", "Farbe", "Farbe der Umrandung", 1);
			this.opacity = this.slider("opacity", "Deckkraft", "Wie kräftig die Linie ist", 80.0F, 20.0F, 100.0F, 10.0F, " %");
			this.width = this.slider("width", "Dicke", "Wie dick die Linie ist", 2.0F, 1.0F, 5.0F, 0.5F, "×");
			instance = this;
		}

		public static int color(int argb) {
			if (!on(instance)) {
				return argb;
			}
			int alpha = Math.round(255 * instance.opacity.value() / 100.0F);
			return alpha << 24 | instance.color.color() & 0xFFFFFF;
		}

		public static float width(float width) {
			return on(instance) ? width * instance.width.value() : width;
		}
	}

	/** Less fog: far sight in the open air, optionally up to the edge of the render distance and under water. */
	public static final class NoFog extends ClientMod {
		private static final float FAR = 1.0E6F;
		private static NoFog instance;
		private final Setting.Bool world;
		private final Setting.Bool edge;
		private final Setting.Bool water;

		public NoFog() {
			super("no_fog", "Kein Nebel", "cloud_off", Category.GRAPHICS, false,
				"Nimmt den Nebel weg, der die Sicht verkürzt, etwa bei Regen. Blindheit und Dunkelheit bleiben, wie sie sind.");
			this.world = this.bool("world", "Wetter- und Biom-Nebel", "Kein Nebel bei Regen und in nebligen Gegenden", true);
			this.edge = this.bool("edge", "Nebel am Sichtrand", "Auch der Übergang am Ende der Sichtweite fällt weg", false);
			this.water = this.bool("water", "Klarer unter Wasser", "Unter Wasser siehst du weiter", false);
			instance = this;
		}

		/** Changes the fog the game set up for this frame. */
		public static void apply(FogData fog, Camera camera) {
			if (!on(instance)) {
				return;
			}
			Entity entity = camera.entity();
			if (entity instanceof LivingEntity living && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS))) {
				return;
			}
			FogType type = camera.getFogType();
			if (type == FogType.ATMOSPHERIC || type == FogType.NONE) {
				if (instance.world.on()) {
					fog.environmentalStart = FAR;
					fog.environmentalEnd = FAR * 2.0F;
				}
				if (instance.edge.on()) {
					fog.renderDistanceStart = FAR;
					fog.renderDistanceEnd = FAR * 2.0F;
				}
			} else if (type == FogType.WATER && instance.water.on()) {
				fog.environmentalStart *= 3.0F;
				fog.environmentalEnd *= 3.0F;
			}
		}
	}

	/** Hides the swirls of your own potion effects, which fly right in front of the camera. */
	public static final class PotionParticles extends ClientMod {
		private static PotionParticles instance;
		private final Setting.Bool firstPersonOnly;

		public PotionParticles() {
			super("potion_particles", "Trank-Partikel", "flask", Category.GRAPHICS, true,
				"Blendet die Wirbel deiner eigenen Tränke aus. Die fliegen sonst direkt vor deinen Augen herum, etwa bei Feuerschutz.");
			this.firstPersonOnly = this.bool("first_person", "Nur in der Ich-Ansicht", "In F5 siehst du deine Partikel weiter", true);
			instance = this;
		}

		/** Whether the effect particles of {@code entity} should be left out. */
		public static boolean hides(Entity entity) {
			if (!on(instance)) {
				return false;
			}
			Minecraft mc = Minecraft.getInstance();
			return entity == mc.player && (!instance.firstPersonOnly.on() || mc.options.getCameraType().isFirstPerson());
		}
	}

	/** Shiny pots: potions shimmer like enchanted items again, as in old versions, so you find them faster. */
	public static final class ShinyPots extends ClientMod {
		private static ShinyPots instance;
		private final Setting.Bool arrows;

		public ShinyPots() {
			super("shiny_pots", "Glänzende Tränke", "sparkles", Category.GRAPHICS, false,
				"Tränke glänzen wieder wie verzauberte Items, so wie früher. Im Inventar und in der Hotbar findest du sie schneller.");
			this.arrows = this.bool("arrows", "Auch Pfeile", "Pfeile mit Trank-Effekt glänzen auch", false);
			instance = this;
		}

		/** Whether {@code stack} should get the enchantment shimmer. */
		public static boolean shiny(ItemStack stack) {
			if (!on(instance)) {
				return false;
			}
			boolean potion = stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION)
				|| instance.arrows.on() && stack.is(Items.TIPPED_ARROW);
			if (!potion) {
				return false;
			}
			PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
			return contents != null && contents.hasEffects();
		}
	}
}
