package maxim.training.client.mods.list;

import maxim.training.client.mods.ClientMod;
import maxim.training.client.mods.Setting;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the hitboxes of players (and on request mobs) like F3+B, but cleaner: one colour, no debug arrows, and a
 * different colour for whoever you could hit right now. The game's own gizmo lines draw them, so they sit correctly
 * in the world and fade with it.
 */
public final class HitboxMod extends ClientMod {
	private static HitboxMod instance;

	private final Setting.Bool mobs;
	private final Setting.Color color;
	private final Setting.Bool reachColor;
	private final Setting.Color inReach;
	private final Setting.Slider width;
	private final Setting.Bool look;

	public HitboxMod() {
		super("hitboxes", "Hitboxen", "scan", Category.PVP, false,
			"Zeigt die Trefferboxen von Spielern. So siehst du genau, wo du treffen kannst, auch beim Strafen und Springen.");
		this.mobs = this.bool("mobs", "Auch Mobs", "Zeigt die Boxen von Tieren und Monstern mit", false);
		this.color = this.color("color", "Farbe", "Farbe der Boxen", 0);
		this.reachColor = this.bool("reach", "Farbe in Reichweite", "Andere Farbe für den, den du gerade treffen kannst", true);
		this.inReach = this.color("reach_color", "Reichweite-Farbe", "Farbe, wenn du treffen kannst", 4);
		this.width = this.slider("width", "Liniendicke", "Wie dick die Linien sind", 2.0F, 1.0F, 5.0F, 0.5F, "");
		this.look = this.bool("look", "Blickrichtung", "Ein Strich zeigt, wohin der Spieler schaut", false);
		instance = this;
	}

	/** Called while the game collects its debug gizmos for this frame. */
	public static void emit(Frustum frustum, float partialTicks) {
		HitboxMod mod = instance;
		Minecraft mc = Minecraft.getInstance();
		if (mod == null || !mod.enabled() || mc.level == null || mc.player == null) {
			return;
		}
		Entity camera = mc.getCameraEntity();
		boolean firstPerson = mc.options.getCameraType() == CameraType.FIRST_PERSON;
		Entity target = mc.crosshairPickEntity;
		float stroke = mod.width.value();
		for (Entity entity : mc.level.entitiesForRendering()) {
			boolean player = entity instanceof Player;
			if (!(player || mod.mobs.on() && entity instanceof LivingEntity) || entity.isInvisible() || entity == camera && firstPerson) {
				continue;
			}
			Vec3 offset = entity.getPosition(partialTicks).subtract(entity.position());
			AABB box = entity.getBoundingBox().move(offset);
			if (!frustum.isVisible(box)) {
				continue;
			}
			boolean hittable = mod.reachColor.on() && entity == target;
			int argb = hittable ? mod.inReach.color() : mod.color.color(entity.getId() * 0.07F);
			Gizmos.cuboid(box, GizmoStyle.stroke(argb, stroke));
			if (mod.look.on()) {
				Vec3 eye = entity.getPosition(partialTicks).add(0.0, entity.getEyeHeight(), 0.0);
				Gizmos.line(eye, eye.add(entity.getViewVector(partialTicks).scale(2.0)), argb, stroke);
			}
		}
	}
}
