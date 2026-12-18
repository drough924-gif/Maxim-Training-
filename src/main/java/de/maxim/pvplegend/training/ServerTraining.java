package de.maxim.pvplegend.training;

import de.maxim.pvplegend.PvpLegend;
import de.maxim.pvplegend.net.TrainingRequest;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;

/**
 * Runs the server-side trainings: one {@link TrainingSession} per player at most. Also makes sure nothing is ever
 * lost: snapshots and block journals are written to the world folder and restored after a crash.
 */
public final class ServerTraining {
	private static final Map<UUID, TrainingSession> SESSIONS = new HashMap<>();
	private static final Map<UUID, EndReason> STOP_NEXT_TICK = new HashMap<>();
	private static final Map<UUID, PendingRestore> RESTORE_ON_RESPAWN = new HashMap<>();

	private record PendingRestore(PlayerSnapshot snapshot, boolean teleport) {
	}

	private ServerTraining() {
	}

	public static void init() {
		ServerPlayNetworking.registerGlobalReceiver(TrainingRequest.TYPE, (payload, context) -> handleRequest(context.player(), payload));
		ServerTickEvents.END_SERVER_TICK.register(ServerTraining::tick);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> onJoin(handler.player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> stop(handler.player, EndReason.DISCONNECT));
		ServerLifecycleEvents.SERVER_STARTED.register(ServerTraining::recoverBlocks);
		ServerLifecycleEvents.SERVER_STOPPING.register(ServerTraining::stopAll);
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> stop(player, EndReason.DIMENSION));
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			PendingRestore pending = RESTORE_ON_RESPAWN.remove(newPlayer.getUUID());
			if (pending != null) {
				pending.snapshot().restore(newPlayer, pending.teleport());
				deleteSnapshot(newPlayer.level().getServer(), newPlayer.getUUID());
			}
		});
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (entity instanceof ServerPlayer player) {
				TrainingSession session = SESSIONS.get(player.getUUID());
				if (session != null) {
					return session.allowPlayerDeath(player, source, amount);
				}
			}
			return true;
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (entity instanceof ServerPlayer player) {
				TrainingSession session = SESSIONS.get(player.getUUID());
				if (session != null) {
					return session.allowPlayerDamage(player, source, amount);
				}
			}
			return true;
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, dealt, taken, blocked) -> {
			if (entity instanceof ServerPlayer player) {
				TrainingSession session = SESSIONS.get(player.getUUID());
				if (session != null) {
					session.afterPlayerDamage(player, source, dealt, taken, blocked);
				}
			}
		});
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
				TrainingSession session = SESSIONS.get(player.getUUID());
				if (session != null) {
					session.beforePlayerAttack(serverPlayer, entity);
				}
			}
			return InteractionResult.PASS;
		});
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (SESSIONS.isEmpty()) {
				return;
			}
			for (Map.Entry<UUID, TrainingSession> entry : SESSIONS.entrySet()) {
				ServerPlayer player = level.getServer().getPlayerList().getPlayer(entry.getKey());
				if (player != null && player.level() == level && entity.distanceToSqr(player) < 160.0 * 160.0) {
					entry.getValue().onPlayerEntitySpawned(player, entity);
				}
			}
		});
	}

	// ------------------------------------------------------------------------------------------------------------
	// Requests
	// ------------------------------------------------------------------------------------------------------------

	/** Only the owner of a singleplayer/LAN world and operators may train: trainings build blocks and swap inventories. */
	public static boolean mayTrain(ServerPlayer player) {
		return player.level().getServer().isSingleplayerOwner(player.nameAndId())
				|| player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
	}

	private static void handleRequest(ServerPlayer player, TrainingRequest request) {
		if (!mayTrain(player)) {
			TrainingSession.toast(player, "Keine Berechtigung", "Auf diesem Server dürfen nur Operatoren Trainings starten.", TrainingSession.RED);
			return;
		}
		try {
			switch (request.kind()) {
				case STOP, RESTORE_INVENTORY -> {
					if (!stop(player, EndReason.STOPPED)) {
						TrainingSession.toast(player, "Kein Training aktiv", "Es läuft gerade nichts, das beendet werden müsste.", TrainingSession.WHITE);
					}
				}
				case CLEAR_BOTS -> {
					TrainingSession session = SESSIONS.get(player.getUUID());
					if (session == null) {
						return;
					}
					if (request.count() == 0) {
						session.clearBots();
					} else {
						session.removeBot(request.count());
					}
				}
				default -> {
					TrainingSession current = SESSIONS.get(player.getUUID());
					if (current != null && !current.hasEnded() && current.handleRequest(player, request)) {
						return;
					}
					TrainingSession session = create(player, request);
					if (session != null) {
						start(player, session);
					}
				}
			}
		} catch (RuntimeException e) {
			PvpLegend.LOG.error("Training request {} failed", request.kind(), e);
			stop(player, EndReason.ERROR);
			TrainingSession.toast(player, "Training abgebrochen", "Es ist ein Fehler aufgetreten. Alles wurde zurückgesetzt.", TrainingSession.RED);
		}
	}

	private static @Nullable TrainingSession create(ServerPlayer player, TrainingRequest request) {
		return switch (request.kind()) {
			case FIGHT -> new FightSession(player, request);
			case AIM_BOTS -> new AimBotSession(player, request);
			case DUMMY, DRILL -> new DummySession(player, request);
			case PARKOUR -> new ParkourSession(player, request);
			case MLG -> new MlgSession(player, request);
			case BOW -> new BowSession(player, request);
			case KIT -> new KitSession(player, request);
			default -> null;
		};
	}

	private static void start(ServerPlayer player, TrainingSession session) {
		stop(player, EndReason.REPLACED);
		if (player.isDeadOrDying()) {
			return;
		}
		SESSIONS.put(player.getUUID(), session);
		boolean started;
		try {
			started = session.start(player);
		} catch (RuntimeException e) {
			PvpLegend.LOG.error("Training {} could not start", session.kind(), e);
			TrainingSession.toast(player, "Training abgebrochen", "Beim Start ist ein Fehler aufgetreten. Alles wurde zurückgesetzt.", TrainingSession.RED);
			started = false;
		}
		if (!started) {
			SESSIONS.remove(player.getUUID());
			session.end(player, EndReason.ERROR);
		}
	}

	/** Ends the player's training and restores everything. Returns false if no training was running. */
	public static boolean stop(ServerPlayer player, EndReason reason) {
		TrainingSession session = SESSIONS.remove(player.getUUID());
		STOP_NEXT_TICK.remove(player.getUUID());
		if (session == null) {
			return false;
		}
		session.end(player, reason);
		return true;
	}

	static void stopNextTick(ServerPlayer player, EndReason reason) {
		STOP_NEXT_TICK.put(player.getUUID(), reason);
	}

	public static @Nullable TrainingSession session(ServerPlayer player) {
		return SESSIONS.get(player.getUUID());
	}

	private static void tick(MinecraftServer server) {
		if (!STOP_NEXT_TICK.isEmpty()) {
			for (Map.Entry<UUID, EndReason> entry : new ArrayList<>(STOP_NEXT_TICK.entrySet())) {
				ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
				TrainingSession session = SESSIONS.remove(entry.getKey());
				if (session != null) {
					session.end(player, entry.getValue());
				}
			}
			STOP_NEXT_TICK.clear();
		}
		if (SESSIONS.isEmpty()) {
			return;
		}
		for (UUID id : new ArrayList<>(SESSIONS.keySet())) {
			TrainingSession session = SESSIONS.get(id);
			if (session == null) {
				continue;
			}
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player == null) {
				SESSIONS.remove(id);
				session.end(null, EndReason.DISCONNECT);
				continue;
			}
			try {
				session.tick(player);
			} catch (RuntimeException e) {
				PvpLegend.LOG.error("Training {} crashed", session.kind(), e);
				stop(player, EndReason.ERROR);
				TrainingSession.toast(player, "Training abgebrochen", "Es ist ein Fehler aufgetreten. Alles wurde zurückgesetzt.", TrainingSession.RED);
			}
		}
	}

	private static void stopAll(MinecraftServer server) {
		for (UUID id : new ArrayList<>(SESSIONS.keySet())) {
			TrainingSession session = SESSIONS.remove(id);
			if (session != null) {
				session.end(server.getPlayerList().getPlayer(id), EndReason.SERVER_STOP);
			}
		}
		STOP_NEXT_TICK.clear();
		// Snapshots that still wait for a respawn stay on disk and are restored on the next join.
		RESTORE_ON_RESPAWN.clear();
	}

	static void restoreAfterRespawn(UUID playerId, PlayerSnapshot snapshot, boolean teleport) {
		RESTORE_ON_RESPAWN.put(playerId, new PendingRestore(snapshot, teleport));
	}

	// ------------------------------------------------------------------------------------------------------------
	// Crash safety: snapshots and block journals in <world>/pvplegend/
	// ------------------------------------------------------------------------------------------------------------

	private static Path folder(MinecraftServer server) {
		return server.getWorldPath(LevelResource.ROOT).resolve(PvpLegend.MOD_ID);
	}

	private static Path snapshotFile(MinecraftServer server, UUID id) {
		return folder(server).resolve("snapshot-" + id + ".dat");
	}

	private static Path blocksFile(MinecraftServer server, UUID id) {
		return folder(server).resolve("blocks-" + id + ".dat");
	}

	static void saveSnapshot(ServerPlayer player, PlayerSnapshot snapshot) {
		MinecraftServer server = player.level().getServer();
		write(snapshotFile(server, player.getUUID()), snapshot.save(server.registryAccess()));
	}

	static void deleteSnapshot(MinecraftServer server, UUID id) {
		delete(snapshotFile(server, id));
	}

	static void saveBlockJournal(MinecraftServer server, UUID id, TempBlocks blocks) {
		write(blocksFile(server, id), blocks.save());
	}

	static void deleteBlockJournal(MinecraftServer server, UUID id) {
		delete(blocksFile(server, id));
	}

	private static void write(Path file, CompoundTag tag) {
		try {
			Files.createDirectories(file.getParent());
			Path temp = file.resolveSibling(file.getFileName() + ".tmp");
			NbtIo.writeCompressed(tag, temp);
			Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException e) {
			PvpLegend.LOG.error("Could not write {}", file, e);
		}
	}

	private static void delete(Path file) {
		try {
			Files.deleteIfExists(file);
		} catch (IOException e) {
			PvpLegend.LOG.warn("Could not delete {}", file, e);
		}
	}

	/** A player who left (or crashed) during a training gets inventory, health and position back on the next join. */
	private static void onJoin(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		Path file = snapshotFile(server, player.getUUID());
		if (!Files.isRegularFile(file) || SESSIONS.containsKey(player.getUUID())) {
			return;
		}
		try {
			PlayerSnapshot snapshot = PlayerSnapshot.load(NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()), server.registryAccess());
			if (player.isDeadOrDying()) {
				RESTORE_ON_RESPAWN.put(player.getUUID(), new PendingRestore(snapshot, true));
				return;
			}
			snapshot.restore(player, true);
			delete(file);
			TrainingSession.toast(player, "Training zurückgesetzt", "Dein Inventar und deine Position sind wieder wie vor dem Training.",
					TrainingSession.GOLD);
		} catch (IOException | RuntimeException e) {
			PvpLegend.LOG.error("Could not restore the training snapshot of {}", player.getPlainTextName(), e);
		}
	}

	/** Removes training blocks that are still in the world after a crash. */
	private static void recoverBlocks(MinecraftServer server) {
		Path folder = folder(server);
		if (!Files.isDirectory(folder)) {
			return;
		}
		List<Path> journals = new ArrayList<>();
		try (DirectoryStream<Path> stream = Files.newDirectoryStream(folder, "blocks-*.dat")) {
			stream.forEach(journals::add);
		} catch (IOException e) {
			PvpLegend.LOG.error("Could not read {}", folder, e);
			return;
		}
		for (Path journal : journals) {
			try {
				TempBlocks blocks = TempBlocks.load(server, NbtIo.readCompressed(journal, NbtAccounter.unlimitedHeap()));
				if (blocks != null) {
					blocks.restore();
					PvpLegend.LOG.info("Removed leftover training blocks from {}", journal.getFileName());
				}
				delete(journal);
			} catch (IOException | RuntimeException e) {
				PvpLegend.LOG.error("Could not restore {}", journal, e);
			}
		}
	}
}
