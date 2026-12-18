package maxim.training.client.mods.list;

import maxim.training.client.mods.ClientMod;
import maxim.training.client.mods.Setting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.feature.TextFeatureRenderer;

/** Name tags: the names above players with a text shadow, a lighter or darker box and the size you like. */
public final class NameTagsMod extends ClientMod {
	private static NameTagsMod instance;
	private final Setting.Bool shadow;
	private final Setting.Slider background;
	private final Setting.Slider size;

	public NameTagsMod() {
		super("nametags", "Namensschilder", "id_card", Category.GRAPHICS, false,
			"Macht die Namen über Spielern besser lesbar: mit Schatten hinter der Schrift, heller oder dunkler Box und in der Größe, "
				+ "die dir passt. Größere Namen siehst du auch von weit weg.");
		this.shadow = this.bool("shadow", "Schatten", "Dunkler Schatten hinter der Schrift", true);
		this.background = this.slider("background", "Hintergrund", "Wie dunkel die Box hinter dem Namen ist (Minecraft hat 25 %)", 25.0F, 0.0F,
			80.0F, 5.0F, " %");
		this.size = this.slider("size", "Größe", "Wie groß die Namen sind", 100.0F, 50.0F, 200.0F, 10.0F, " %");
		instance = this;
	}

	private static boolean on() {
		return instance != null && instance.enabled();
	}

	/** Factor for the size of name tags; 1 while the mod is off. */
	public static float scale() {
		return on() ? instance.size.value() / 100.0F : 1.0F;
	}

	/** How opaque the box behind a name is, from 0 to 1; {@code vanilla} while the mod is off. */
	public static float background(float vanilla) {
		return on() ? instance.background.value() / 100.0F : vanilla;
	}

	/** The name tag text, with a shadow where it is drawn normally (not the faint copy seen through walls). */
	public static TextFeatureRenderer.Submit shadow(TextFeatureRenderer.Submit submit) {
		if (!on() || !instance.shadow.on() || submit.displayMode() != Font.DisplayMode.NORMAL
			|| !(submit.content() instanceof TextFeatureRenderer.Content.Text text) || text.dropShadow()) {
			return submit;
		}
		TextFeatureRenderer.Content.Text shadowed = new TextFeatureRenderer.Content.Text(text.x(), text.y(), text.string(), true, text.color(),
			text.backgroundColor(), text.outlineColor());
		return new TextFeatureRenderer.Submit(submit.pose(), submit.displayMode(), submit.lightCoords(), shadowed);
	}
}
