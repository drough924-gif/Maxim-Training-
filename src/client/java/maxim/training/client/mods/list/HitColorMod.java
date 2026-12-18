package maxim.training.client.mods.list;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import maxim.training.client.mods.ClientMod;
import maxim.training.client.mods.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ARGB;
import org.jspecify.annotations.Nullable;

/**
 * Hit colour: the tint a mob or player gets while it is hurt (red in Minecraft) in your own colour and strength.
 * Minecraft takes that tint from a tiny 16x16 overlay texture; while the mod is on, the game gets a copy of it whose
 * hurt rows have the chosen colour (see {@code OverlayTextureMixin}).
 */
public final class HitColorMod extends ClientMod {
	private static HitColorMod instance;
	private final Setting.Color color;
	private final Setting.Slider opacity;
	private @Nullable GpuTexture texture;
	private @Nullable GpuTextureView view;
	private int wanted;
	private int uploaded;

	public HitColorMod() {
		super("hit_color", "Treffer-Farbe", "droplet", Category.PVP, false,
			"Getroffene Gegner leuchten in deiner Farbe statt rot. So siehst du auf einen Blick, ob dein Schlag gesessen hat.");
		this.color = this.color("color", "Farbe", "Farbe, in der Getroffene aufleuchten", 1);
		this.opacity = this.slider("opacity", "Stärke", "Wie kräftig die Farbe ist (Minecraft hat 30 %)", 45.0F, 10.0F, 100.0F, 5.0F, " %");
		instance = this;
	}

	@Override
	protected void onEnable() {
		this.wanted = this.argb();
	}

	@Override
	public void tick(Minecraft mc) {
		// the rainbow colour moves, so the texture follows it 20 times a second
		this.wanted = this.argb();
	}

	/**
	 * The texel for the hurt rows. The entity shader keeps {@code alpha} of the mob's own colour and paints the rest in
	 * the tint ({@code mix(tint, own, alpha)}), so a strong tint needs a low alpha. Never 0, which means "not set".
	 */
	private int argb() {
		int alpha = Math.max(1, Math.round((1.0F - this.opacity.value() / 100.0F) * 255.0F));
		return alpha << 24 | this.color.color() & 0xFFFFFF;
	}

	/** The overlay texture to use instead of Minecraft's, or null to keep Minecraft's. Render thread only. */
	public static @Nullable GpuTextureView view() {
		HitColorMod mod = instance;
		if (mod == null || !mod.enabled() || mod.wanted == 0) {
			return null;
		}
		if (mod.view == null || mod.uploaded != mod.wanted) {
			mod.upload(mod.wanted);
		}
		return mod.view;
	}

	private void upload(int argb) {
		GpuDevice device = RenderSystem.getDevice();
		if (this.texture == null) {
			this.texture = device.createTexture("Maxim Hit Color", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, 16, 16, 1, 1);
			this.view = device.createTextureView(this.texture);
		}
		// the same layout as Minecraft's overlay: rows 0-7 are the hurt tint, rows 8-15 the white flash (creeper, TNT)
		try (NativeImage pixels = new NativeImage(16, 16, false)) {
			for (int y = 0; y < 16; y++) {
				for (int x = 0; x < 16; x++) {
					pixels.setPixel(x, y, y < 8 ? argb : ARGB.white((int) ((1.0F - x / 15.0F * 0.75F) * 255.0F)));
				}
			}
			pixels.writeToGpuTexture(device.createCommandEncoder(), this.texture);
		}
		this.uploaded = argb;
	}
}
