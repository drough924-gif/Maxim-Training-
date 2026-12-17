package maxim.training.client.ui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import maxim.training.MaximTraining;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.font.providers.FreeTypeUtil;
import net.minecraft.client.renderer.texture.DynamicAtlasTree;
import net.minecraft.client.renderer.texture.DynamicAtlasTreeSlot;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.freetype.FT_Bitmap;
import org.lwjgl.util.freetype.FT_Face;
import org.lwjgl.util.freetype.FT_GlyphSlot;
import org.lwjgl.util.freetype.FreeType;

/**
 * Pixel exact text with the bundled Inter font.
 * <p>
 * Minecraft's own TTF provider only accepts TrueType outlines and rasterises one fixed size, so
 * the mod renders its glyphs itself with FreeType (the same library Minecraft ships) into its
 * own atlas, at exactly the pixel size that ends up on screen. Glyphs are placed with fractional
 * advances plus GPOS kerning and snapped to whole pixels, which keeps every stem sharp.
 */
public final class TextRenderer {
	public enum Weight {
		SEMIBOLD("inter_semibold"),
		BOLD("inter_bold"),
		EXTRABOLD("inter_extrabold");

		final String file;

		Weight(String file) {
			this.file = file;
		}
	}

	private static final int PAGE = 1024;
	private static final int MAX_PAGES = 6;
	private static final int LOAD_FLAGS = FreeType.FT_LOAD_TARGET_LIGHT;

	private static @Nullable TextRenderer instance;

	private final Face[] faces = new Face[Weight.values().length];
	private final Long2ObjectOpenHashMap<Glyph> glyphs = new Long2ObjectOpenHashMap<>();
	private final Long2ObjectOpenHashMap<Metrics> metrics = new Long2ObjectOpenHashMap<>();
	private final List<Page> pages = new ArrayList<>();
	private boolean broken;

	public static TextRenderer get() {
		if (instance == null) {
			instance = new TextRenderer();
		}
		return instance;
	}

	private TextRenderer() {
	}

	// ------------------------------------------------------------------ public API

	/** Line metrics of a weight at a pixel size. */
	public Metrics metrics(Weight weight, int px) {
		long key = ((long) weight.ordinal() << 16) | px;
		Metrics m = this.metrics.get(key);
		if (m == null) {
			m = this.computeMetrics(weight, px);
			this.metrics.put(key, m);
		}
		return m;
	}

	/** Width of a string in pixels, kerning included. */
	public float width(String text, Weight weight, int px) {
		Face face = this.face(weight);
		float pen = 0.0F;
		int prev = -1;
		for (int i = 0; i < text.length(); i++) {
			int c = text.charAt(i);
			Glyph g = this.glyph(weight, px, c);
			if (prev >= 0 && face != null) {
				pen += face.kerning(prev, c) * px;
			}
			pen += g.advance;
			prev = c;
		}
		return pen;
	}

	/**
	 * Draws a string with its baseline at {@code baseline}. Coordinates are physical pixels (the
	 * caller has the 1/guiScale pose pushed).
	 *
	 * @return the pen position after the last glyph
	 */
	public float draw(GuiGraphicsExtractor g, String text, float x, float baseline, Weight weight, int px, int color) {
		if ((color >>> 24) == 0 || text.isEmpty()) {
			return x + this.width(text, weight, px);
		}
		Face face = this.face(weight);
		float pen = x;
		int prev = -1;
		int by = Math.round(baseline);
		for (int i = 0; i < text.length(); i++) {
			int c = text.charAt(i);
			Glyph glyph = this.glyph(weight, px, c);
			if (prev >= 0 && face != null) {
				pen += face.kerning(prev, c) * px;
			}
			if (glyph.width > 0) {
				int gx = Math.round(pen) + glyph.left;
				int gy = by - glyph.top;
				g.blit(GuiPipeline.TEXTURED, glyph.page.id, gx, gy, glyph.u, glyph.v, glyph.width, glyph.height,
					glyph.width, glyph.height, PAGE, PAGE, color);
			}
			pen += glyph.advance;
			prev = c;
		}
		return pen;
	}

	// ------------------------------------------------------------------ glyph cache

	private Glyph glyph(Weight weight, int px, int c) {
		long key = ((long) weight.ordinal() << 40) | ((long) px << 20) | c;
		Glyph glyph = this.glyphs.get(key);
		if (glyph == null) {
			glyph = this.rasterize(weight, px, c);
			this.glyphs.put(key, glyph);
		}
		return glyph;
	}

	private Glyph rasterize(Weight weight, int px, int c) {
		Face face = this.face(weight);
		if (face == null) {
			return Glyph.empty(px * 0.55F);
		}
		synchronized (FreeTypeUtil.LIBRARY_LOCK) {
			FT_Face ft = face.ft;
			FreeType.FT_Set_Pixel_Sizes(ft, 0, px);
			int index = FreeType.FT_Get_Char_Index(ft, c);
			if (index == 0) {
				// not in the subset: fall back to '?'
				index = FreeType.FT_Get_Char_Index(ft, '?');
			}
			if (FreeType.FT_Load_Glyph(ft, index, LOAD_FLAGS) != 0) {
				return Glyph.empty(px * 0.55F);
			}
			FT_GlyphSlot slot = ft.glyph();
			if (slot == null) {
				return Glyph.empty(px * 0.55F);
			}
			// linear (unhinted) advance keeps spacing precise; positions are snapped per glyph
			float advance = slot.linearHoriAdvance() / 65536.0F;
			if (FreeType.FT_Render_Glyph(slot, FreeType.FT_RENDER_MODE_LIGHT) != 0) {
				return Glyph.empty(advance);
			}
			FT_Bitmap bitmap = slot.bitmap();
			int w = bitmap.width();
			int h = bitmap.rows();
			if (w <= 0 || h <= 0) {
				return Glyph.empty(advance);
			}
			int pitch = bitmap.pitch();
			ByteBuffer buffer = bitmap.buffer(Math.abs(pitch) * h);
			if (buffer == null) {
				return Glyph.empty(advance);
			}
			Page page = null;
			DynamicAtlasTreeSlot place = null;
			for (Page p : this.pages) {
				place = p.tree.insert(w, h, 1);
				if (place != null) {
					page = p;
					break;
				}
			}
			if (place == null) {
				if (this.pages.size() >= MAX_PAGES) {
					this.clearCache();
				}
				page = this.newPage();
				place = page.tree.insert(w, h, 1);
				if (place == null) {
					return Glyph.empty(advance);
				}
			}
			try (NativeImage image = new NativeImage(NativeImage.Format.RGBA, w, h, false)) {
				for (int y = 0; y < h; y++) {
					int row = pitch >= 0 ? y * pitch : (h - 1 - y) * -pitch;
					for (int x = 0; x < w; x++) {
						int a = GAMMA[buffer.get(row + x) & 0xFF];
						image.setPixelABGR(x, y, (a << 24) | 0x00FFFFFF);
					}
				}
				GpuDevice device = RenderSystem.getDevice();
				image.writeToGpuTexture(device.createCommandEncoder(), page.texture, 0, 0, place.x(), place.y());
			}
			return new Glyph(page, place.x(), place.y(), w, h, slot.bitmap_left(), slot.bitmap_top(), advance);
		}
	}

	/**
	 * Coverage curve: light text on dark panels looks thinner than it is when blended in sRGB,
	 * a mild boost of the mid tones restores the intended weight.
	 */
	private static final int[] GAMMA = new int[256];

	static {
		for (int i = 0; i < 256; i++) {
			GAMMA[i] = Math.round((float) Math.pow(i / 255.0, 0.8) * 255.0F);
		}
	}

	private Page newPage() {
		GpuDevice device = RenderSystem.getDevice();
		int index = this.pages.size();
		Identifier id = MaximTraining.id("dynamic/text_" + index);
		GpuTexture texture = device.createTexture(id::toString, 7, GpuFormat.RGBA8_UNORM, PAGE, PAGE, 1, 1);
		GpuTextureView view = device.createTextureView(texture);
		GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
		// start fully transparent
		try (NativeImage clear = new NativeImage(NativeImage.Format.RGBA, PAGE, PAGE, true)) {
			clear.writeToGpuTexture(device.createCommandEncoder(), texture);
		}
		TextureResources resources = new TextureResources(texture, view, sampler);
		Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(resources));
		Page page = new Page(id, texture, new DynamicAtlasTree(0, 0, PAGE, PAGE));
		this.pages.add(page);
		return page;
	}

	private void clearCache() {
		this.glyphs.clear();
		for (Page page : this.pages) {
			Minecraft.getInstance().getTextureManager().release(page.id);
			page.texture.close();
		}
		this.pages.clear();
	}

	private Metrics computeMetrics(Weight weight, int px) {
		Face face = this.face(weight);
		if (face == null) {
			return new Metrics(px * 0.97F, px * 0.24F, px * 0.73F, px * 0.55F);
		}
		Glyph cap = this.glyph(weight, px, 'H');
		Glyph ex = this.glyph(weight, px, 'x');
		float ascent = face.ascender * px;
		float descent = face.descender * px;
		return new Metrics(ascent, descent, cap.top > 0 ? cap.top : px * 0.73F, ex.top > 0 ? ex.top : px * 0.55F);
	}

	private @Nullable Face face(Weight weight) {
		if (this.broken) {
			return null;
		}
		Face face = this.faces[weight.ordinal()];
		if (face == null) {
			try {
				face = Face.load(weight);
				this.faces[weight.ordinal()] = face;
			} catch (Exception e) {
				MaximTraining.LOGGER.error("Schrift {} konnte nicht geladen werden", weight.file, e);
				this.broken = true;
				return null;
			}
		}
		return face;
	}

	// ------------------------------------------------------------------ types

	/** Font wide metrics in pixels (positive values). */
	public record Metrics(float ascent, float descent, float capHeight, float xHeight) {
		public float lineHeight() {
			return this.ascent + this.descent;
		}
	}

	private record Page(Identifier id, GpuTexture texture, DynamicAtlasTree tree) {
	}

	private record Glyph(@Nullable Page page, int u, int v, int width, int height, int left, int top, float advance) {
		static Glyph empty(float advance) {
			return new Glyph(null, 0, 0, 0, 0, 0, 0, advance);
		}
	}

	private static final class Face {
		final FT_Face ft;
		/** Kept alive for the face's lifetime (FreeType reads from it). */
		final ByteBuffer data;
		final float ascender;
		final float descender;
		final Int2IntOpenHashMap kerning;
		final float upem;

		private Face(FT_Face ft, ByteBuffer data, Int2IntOpenHashMap kerning) {
			this.ft = ft;
			this.data = data;
			this.kerning = kerning;
			this.upem = ft.units_per_EM();
			this.ascender = ft.ascender() / this.upem;
			this.descender = -ft.descender() / this.upem;
		}

		/** Kerning between two chars, as a fraction of the em size. */
		float kerning(int left, int right) {
			int k = this.kerning.get((left << 16) | right);
			return k == 0 ? 0.0F : k / this.upem;
		}

		static Face load(Weight weight) throws IOException {
			Minecraft mc = Minecraft.getInstance();
			ByteBuffer data;
			try (InputStream in = mc.getResourceManager().open(MaximTraining.id("font/" + weight.file + ".otf"))) {
				data = TextureUtil.readResource(in);
			}
			FT_Face ft;
			synchronized (FreeTypeUtil.LIBRARY_LOCK) {
				try (MemoryStack stack = MemoryStack.stackPush()) {
					PointerBuffer ptr = stack.mallocPointer(1);
					int error = FreeType.FT_New_Memory_Face(FreeTypeUtil.getLibrary(), data, 0L, ptr);
					if (error != 0) {
						MemoryUtil.memFree(data);
						throw new IOException("FreeType error " + error);
					}
					ft = FT_Face.create(ptr.get());
				}
				FreeType.FT_Select_Charmap(ft, FreeType.FT_ENCODING_UNICODE);
			}
			Int2IntOpenHashMap kerning = new Int2IntOpenHashMap();
			try (InputStream in = mc.getResourceManager().open(MaximTraining.id("font/" + weight.file + ".kern"));
				 DataInputStream din = new DataInputStream(in)) {
				int count = din.readInt();
				for (int i = 0; i < count; i++) {
					int a = din.readUnsignedShort();
					int b = din.readUnsignedShort();
					kerning.put((a << 16) | b, din.readShort());
				}
			} catch (IOException e) {
				MaximTraining.LOGGER.warn("Keine Kerning-Tabelle für {}", weight.file);
			}
			return new Face(ft, data, kerning);
		}
	}
}
