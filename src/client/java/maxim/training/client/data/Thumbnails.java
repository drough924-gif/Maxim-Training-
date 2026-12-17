package maxim.training.client.data;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import maxim.training.MaximTraining;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/**
 * Preview pictures of the playlist videos. They are downloaded in the background the first time
 * they are shown, kept on disk, and turned into textures on the render thread. Without internet
 * the rows simply keep their coloured placeholder.
 */
public final class Thumbnails {
	public static final int WIDTH = 320;
	public static final int HEIGHT = 180;
	private static final Path DIR = FabricLoader.getInstance().getGameDir().resolve("maximtraining-cache").resolve("thumbnails");
	private static final Map<String, Entry> ENTRIES = new ConcurrentHashMap<>();
	private static final ExecutorService WORKER = Executors.newFixedThreadPool(2, runnable -> {
		Thread thread = new Thread(runnable, "Maxim Training thumbnails");
		thread.setDaemon(true);
		return thread;
	});

	private Thumbnails() {
	}

	private static final class Entry {
		volatile @Nullable NativeImage decoded;
		volatile boolean failed;
		@Nullable Identifier texture;
		/** When a fade-in starts (ms), for a soft appearance. */
		long readyAt;
	}

	/** The texture of a video's preview picture, or null while it loads (or without internet). */
	public static @Nullable Identifier get(Videos.Video video) {
		Entry entry = ENTRIES.computeIfAbsent(video.id(), id -> {
			Entry created = new Entry();
			WORKER.execute(() -> load(video, created));
			return created;
		});
		NativeImage image = entry.decoded;
		if (entry.texture == null && image != null) {
			entry.decoded = null;
			entry.texture = upload(video.id(), image);
			entry.readyAt = System.currentTimeMillis();
		}
		return entry.texture;
	}

	/** 0..1 fade of a loaded picture (0 while loading). */
	public static float fade(Videos.Video video) {
		Entry entry = ENTRIES.get(video.id());
		if (entry == null || entry.texture == null) {
			return 0.0F;
		}
		return Math.min(1.0F, (System.currentTimeMillis() - entry.readyAt) / 220.0F);
	}

	private static void load(Videos.Video video, Entry entry) {
		try {
			Path file = DIR.resolve(video.id().replaceAll("[^A-Za-z0-9_-]", "_") + ".jpg");
			byte[] bytes;
			if (Files.isRegularFile(file) && Files.size(file) > 0) {
				bytes = Files.readAllBytes(file);
			} else {
				bytes = download(video.thumbnailUrl());
				Files.createDirectories(DIR);
				Files.write(file, bytes);
			}
			entry.decoded = decode(bytes);
		} catch (Exception e) {
			entry.failed = true;
			MaximTraining.LOGGER.debug("Vorschaubild {} nicht geladen: {}", video.id(), e.toString());
		}
	}

	private static byte[] download(String url) throws IOException {
		// plain java.base networking: works in every Java runtime the launcher ships
		HttpURLConnection connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
		connection.setConnectTimeout(8000);
		connection.setReadTimeout(12000);
		connection.setInstanceFollowRedirects(true);
		try {
			int status = connection.getResponseCode();
			if (status != HttpURLConnection.HTTP_OK) {
				throw new IOException("HTTP " + status);
			}
			try (InputStream in = connection.getInputStream()) {
				byte[] bytes = in.readNBytes(2_000_000);
				if (bytes.length == 0) {
					throw new IOException("leer");
				}
				return bytes;
			}
		} finally {
			connection.disconnect();
		}
	}

	/** JPEG (or PNG) to an RGBA image; the game's own reader only takes PNG. */
	private static NativeImage decode(byte[] bytes) throws IOException {
		ByteBuffer input = MemoryUtil.memAlloc(bytes.length);
		try (MemoryStack stack = MemoryStack.stackPush()) {
			input.put(bytes).flip();
			IntBuffer w = stack.mallocInt(1);
			IntBuffer h = stack.mallocInt(1);
			IntBuffer channels = stack.mallocInt(1);
			ByteBuffer pixels = STBImage.stbi_load_from_memory(input, w, h, channels, 4);
			if (pixels == null) {
				throw new IOException(String.valueOf(STBImage.stbi_failure_reason()).toLowerCase(Locale.ROOT));
			}
			try {
				int width = w.get(0);
				int height = h.get(0);
				NativeImage image = new NativeImage(width, height, false);
				IntBuffer abgr = pixels.order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();
				for (int y = 0; y < height; y++) {
					for (int x = 0; x < width; x++) {
						// RGBA bytes read little endian are exactly the ABGR ints NativeImage stores
						image.setPixelABGR(x, y, abgr.get(y * width + x) | 0xFF000000);
					}
				}
				return image;
			} finally {
				STBImage.stbi_image_free(pixels);
			}
		} finally {
			MemoryUtil.memFree(input);
		}
	}

	private static Identifier upload(String id, NativeImage image) {
		Identifier location = MaximTraining.id("thumbnail/" + id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "_")
			+ "_" + Integer.toHexString(id.hashCode()));
		try (image) {
			GpuSampler sampler = RenderSystem.getSamplerCache().getSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
				FilterMode.LINEAR, FilterMode.LINEAR, false);
			TextureResources resources = TextureResources.from2dImage(() -> "Maxim Training thumbnail " + id, image, sampler);
			Minecraft.getInstance().getTextureManager().registerProvider(location, new ExternalTextureProvider(resources));
		}
		return location;
	}
}
