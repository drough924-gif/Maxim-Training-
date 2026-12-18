package de.maxim.pvplegend.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import de.maxim.pvplegend.PvpLegend;
import de.maxim.pvplegend.client.trainer.AimEngine;
import de.maxim.pvplegend.client.trainer.AimView;
import de.maxim.pvplegend.client.trainer.Trainers;
import de.maxim.pvplegend.client.ui.Anim;
import de.maxim.pvplegend.client.ui.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Draws the aim targets as glowing camera-facing orbs. They are drawn through blocks on purpose: a target hidden
 * behind a wall would only teach bad habits, and the trainer must work anywhere.
 */
public final class OrbRenderer {
	private static final Identifier ORB = PvpLegend.id("textures/world/orb.png");
	/** The texture has a soft glow around the sphere; the sphere itself fills about 60 % of it. */
	private static final float TEXTURE_SCALE = 1.0F / 0.6F;

	private OrbRenderer() {
	}

	public static void submit(LevelSubmitContext context) {
		Trainers.frame();
		if (!(Trainers.active() instanceof AimView view)) {
			return;
		}
		AimEngine engine = view.engine();
		if (engine == null) {
			return;
		}
		CameraRenderState camera = context.levelState().cameraRenderState;
		Vec3 cameraPos = camera.pos;
		Quaternionf orientation = camera.orientation;
		PoseStack pose = context.poseStack();
		RenderType type = RenderTypes.textSeeThrough(ORB);
		long now = view.engineTime();
		boolean tracking = engine.mode == AimEngine.Mode.TRACKING;
		for (AimEngine.Orb orb : engine.orbs()) {
			float appear = Anim.easeOutCubic(Anim.clamp01((now - orb.born) / 140.0F));
			float size = orb.radius * TEXTURE_SCALE * (0.55F + 0.45F * appear);
			int color;
			if (tracking) {
				color = Theme.mix(0xFF4FA8E3, 0xFFFFFFFF, orb.glow * 0.7F);
			} else {
				float urgency = orb.lifetime > 0L ? Anim.clamp01((now - orb.born) / (float) orb.lifetime) : 0.0F;
				color = Theme.mix(Theme.CYAN, Theme.mix(0xFFFFB86B, Theme.RED, urgency), urgency * urgency);
			}
			quad(context, pose, orb.position.subtract(cameraPos), orientation, size, Theme.alpha(color, 0.35F + 0.65F * appear), type);
		}
		for (AimEngine.Burst burst : engine.bursts()) {
			float t = Anim.clamp01((now - burst.start()) / 400.0F);
			float size = burst.radius() * TEXTURE_SCALE * (1.0F + Anim.easeOutCubic(t) * 1.4F);
			int color = burst.hit() ? 0xFFFFFFFF : Theme.RED;
			quad(context, pose, burst.position().subtract(cameraPos), orientation, size, Theme.alpha(color, (1.0F - t) * 0.8F), type);
		}
	}

	private static void quad(LevelSubmitContext context, PoseStack pose, Vec3 relative, Quaternionf orientation, float size, int argb,
			RenderType type) {
		pose.pushPose();
		pose.translate(relative.x, relative.y, relative.z);
		pose.rotate(orientation);
		pose.scale(size, size, size);
		int light = LightCoordsUtil.FULL_BRIGHT;
		context.submitNodeCollector().submitCustomGeometry(pose, type, (p, buffer) -> {
			buffer.addVertex(p, -1.0F, -1.0F, 0.0F).setColor(argb).setUv(0.0F, 1.0F).setLight(light);
			buffer.addVertex(p, 1.0F, -1.0F, 0.0F).setColor(argb).setUv(1.0F, 1.0F).setLight(light);
			buffer.addVertex(p, 1.0F, 1.0F, 0.0F).setColor(argb).setUv(1.0F, 0.0F).setLight(light);
			buffer.addVertex(p, -1.0F, 1.0F, 0.0F).setColor(argb).setUv(0.0F, 0.0F).setLight(light);
		});
		pose.popPose();
	}
}
