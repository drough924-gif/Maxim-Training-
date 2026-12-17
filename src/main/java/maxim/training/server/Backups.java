package maxim.training.server;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import maxim.training.MaximTraining;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;

/**
 * Crash safety: while a drill runs, the original inventory and all temporary blocks are also
 * stored in the world folder. If the game crashes, everything is restored on the next join.
 */
public final class Backups {
	private Backups() {
	}

	private static Path file(MinecraftServer server, UUID id) {
		return server.getWorldPath(LevelResource.ROOT).resolve("maximtraining").resolve("backup-" + id + ".nbt");
	}

	public static void write(ServerPlayer player, PlayerSnapshot snapshot, @Nullable BlockRestorer blocks) {
		MinecraftServer server = player.level().getServer();
		if (server == null) {
			return;
		}
		CompoundTag tag = new CompoundTag();
		tag.put("player", snapshot.save(server.registryAccess()));
		if (blocks != null && !blocks.isEmpty()) {
			tag.put("blocks", blocks.save());
		}
		Path path = file(server, player.getUUID());
		try {
			Files.createDirectories(path.getParent());
			NbtIo.writeCompressed(tag, path);
		} catch (IOException e) {
			MaximTraining.LOGGER.warn("Konnte Backup nicht schreiben: {}", path, e);
		}
	}

	public static void delete(MinecraftServer server, UUID id) {
		try {
			Files.deleteIfExists(file(server, id));
		} catch (IOException e) {
			MaximTraining.LOGGER.warn("Konnte Backup nicht löschen", e);
		}
	}

	/** Called on join: restores a backup left behind by a crash. */
	public static boolean restoreIfPresent(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		if (server == null) {
			return false;
		}
		Path path = file(server, player.getUUID());
		if (!Files.exists(path)) {
			return false;
		}
		try {
			CompoundTag tag = NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap());
			tag.getCompound("blocks").ifPresent(blocks -> {
				ResourceKey<net.minecraft.world.level.Level> dim = ResourceKey.create(Registries.DIMENSION,
					Identifier.parse(blocks.getStringOr("dimension", "minecraft:overworld")));
				ServerLevel level = server.getLevel(dim);
				if (level != null) {
					BlockRestorer.restoreSaved(level, blocks);
				}
			});
			tag.getCompound("player").ifPresent(p -> PlayerSnapshot.load(p, server.registryAccess()).restore(player));
			Files.deleteIfExists(path);
			MaximTraining.LOGGER.info("Training-Backup für {} wiederhergestellt", player.getName().getString());
			return true;
		} catch (IOException e) {
			MaximTraining.LOGGER.error("Backup konnte nicht gelesen werden: {}", path, e);
			return false;
		}
	}
}
