package maxim.training.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import maxim.training.MaximTraining;
import maxim.training.entity.AimTargetEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * Draws aim targets as shaded spheres with a pop-in and a hit flash. They are drawn on top of
 * the world (trees and walls never hide a target), so the back faces are culled by hand.
 */
public class AimTargetRenderer extends EntityRenderer<AimTargetEntity, AimTargetRenderer.State> {
	private static final Identifier WHITE = MaximTraining.id("textures/gui/ui/white.png");
	private static final int FULL_BRIGHT = 0xF000F0;
	private static final int RINGS = 14;
	private static final int SEGMENTS = 22;
	/** Unit sphere vertices, [ring][segment] -> xyz. */
	private static final float[][][] SPHERE = new float[RINGS + 1][SEGMENTS + 1][];

	static {
		for (int i = 0; i <= RINGS; i++) {
			float phi = (float) Math.PI * i / RINGS;
			float y = Mth.cos(phi);
			float r = Mth.sin(phi);
			for (int j = 0; j <= SEGMENTS; j++) {
				float theta = (float) Math.PI * 2.0F * j / SEGMENTS;
				SPHERE[i][j] = new float[]{r * Mth.cos(theta), y, r * Mth.sin(theta)};
			}
		}
	}

	public AimTargetRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.0F;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(AimTargetEntity entity, State state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.radius = entity.radius;
		state.color = entity.color;
		float age = entity.age + partialTicks;
		state.scale = Math.min(1.0F, age / 4.0F);
		state.scale = 1.0F - (1.0F - state.scale) * (1.0F - state.scale);
		state.highlight = Mth.lerp(partialTicks, entity.prevHighlight, entity.highlight);
		state.dying = entity.dying >= 0 ? (entity.dying + partialTicks) / 5.0F : -1.0F;
	}

	@Override
	protected AABB getBoundingBoxForCulling(AimTargetEntity entity, float partialTicks) {
		return entity.cullingBox();
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		float radius = state.radius * state.scale;
		int alpha = 255;
		int color = state.color;
		if (state.dying >= 0.0F) {
			float t = Math.min(1.0F, state.dying);
			radius = state.radius * (1.0F + t * 0.6F);
			alpha = Math.round(255 * (1.0F - t));
			color = 0xFFFFFFFF;
		}
		if (alpha <= 2 || radius <= 0.001F) {
			return;
		}
		float cr = (color >> 16 & 0xFF) / 255.0F;
		float cg = (color >> 8 & 0xFF) / 255.0F;
		float cb = (color & 0xFF) / 255.0F;
		float boost = 1.0F + state.highlight * 0.35F;
		float finalRadius = radius;
		int finalAlpha = alpha;
		// light from above, slightly in front
		float lx = 0.35F;
		float ly = 0.85F;
		float lz = 0.4F;
		// camera position seen from the sphere center, to skip the faces turned away
		float cx = (float) (camera.pos.x - state.x);
		float cy = (float) (camera.pos.y - state.y);
		float cz = (float) (camera.pos.z - state.z);
		collector.submitCustomGeometry(poseStack, RenderTypes.textSeeThrough(WHITE), (pose, buffer) -> {
			for (int i = 0; i < RINGS; i++) {
				for (int j = 0; j < SEGMENTS; j++) {
					float[] a = SPHERE[i][j];
					float[] b = SPHERE[i + 1][j];
					float[] c = SPHERE[i + 1][j + 1];
					float[] d = SPHERE[i][j + 1];
					if (!facing(a, cx, cy, cz, finalRadius) && !facing(b, cx, cy, cz, finalRadius)
						&& !facing(c, cx, cy, cz, finalRadius) && !facing(d, cx, cy, cz, finalRadius)) {
						continue;
					}
					// counter-clockwise seen from outside, in case the pipeline culls
					vertex(buffer, pose, a, finalRadius, cr, cg, cb, boost, finalAlpha, lx, ly, lz);
					vertex(buffer, pose, d, finalRadius, cr, cg, cb, boost, finalAlpha, lx, ly, lz);
					vertex(buffer, pose, c, finalRadius, cr, cg, cb, boost, finalAlpha, lx, ly, lz);
					vertex(buffer, pose, b, finalRadius, cr, cg, cb, boost, finalAlpha, lx, ly, lz);
				}
			}
		});
	}

	private static boolean facing(float[] n, float cx, float cy, float cz, float radius) {
		return n[0] * cx + n[1] * cy + n[2] * cz > radius;
	}

	private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float[] n, float radius,
							   float r, float g, float b, float boost, int alpha, float lx, float ly, float lz) {
		float diffuse = Math.max(0.0F, n[0] * lx + n[1] * ly + n[2] * lz);
		float light = (0.42F + 0.7F * diffuse) * boost;
		// specular-ish highlight near the light direction
		float spec = (float) Math.pow(Math.max(0.0F, diffuse), 24.0) * 0.55F;
		int cr = Math.clamp(Math.round((r * light + spec) * 255.0F), 0, 255);
		int cg = Math.clamp(Math.round((g * light + spec) * 255.0F), 0, 255);
		int cb = Math.clamp(Math.round((b * light + spec) * 255.0F), 0, 255);
		buffer.addVertex(pose, n[0] * radius, n[1] * radius, n[2] * radius).setColor(cr, cg, cb, alpha).setUv(0.5F, 0.5F).setLight(FULL_BRIGHT);
	}

	public static class State extends EntityRenderState {
		float radius;
		int color;
		float scale;
		float highlight;
		float dying;
	}
}
