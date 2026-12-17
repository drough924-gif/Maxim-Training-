package maxim.training.server;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import maxim.training.MaximTraining;
import maxim.training.core.Difficulty;
import maxim.training.entity.TrainingBot;
import maxim.training.net.DrillStartPayload;
import maxim.training.net.DrillStopPayload;
import maxim.training.server.drill.BowDrill;
import maxim.training.server.drill.FightDrill;
import maxim.training.server.drill.KitDrill;
import maxim.training.server.drill.MlgDrill;
import maxim.training.server.drill.ParkourDrill;
import maxim.training.server.drill.ShieldDrill;
import maxim.training.server.drill.SectorDrill;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.InteractionResult;
import org.jspecify.annotations.Nullable;

/**
 * Owns all running drills (one per player) and wires them to the game events.
 */
public final class TrainingServer {
	private static final Map<UUID, Drill> DRILLS = new HashMap<>();

	@FunctionalInterface
	public interface DrillFactory {
		Drill create(ServerPlayer player, Difficulty difficulty, int count, String variant);
	}

	private static final Map<String, DrillFactory> FACTORIES = new HashMap<>();

	static {
		FACTORIES.put("fight", FightDrill::new);
		FACTORIES.put("shield", ShieldDrill::new);
		FACTORIES.put("bow", BowDrill::new);
		FACTORIES.put("mlg", MlgDrill::new);
		FACTORIES.put("parkour", ParkourDrill::new);
		FACTORIES.put("sector", SectorDrill::new);
		FACTORIES.put("kit", KitDrill::new);
	}

	private TrainingServer() {
	}

	public static void init() {
		ServerPlayNetworking.registerGlobalReceiver(DrillStartPayload.TYPE, (payload, context) -> start(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(DrillStopPayload.TYPE, (payload, context) -> stop(context.player(), true));

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (DRILLS.isEmpty()) {
				return;
			}
			for (Drill drill : DRILLS.values().toArray(new Drill[0])) {
				try {
					drill.tick();
				} catch (Exception e) {
					MaximTraining.LOGGER.error("Drill {} ist abgestürzt, wird beendet", drill.id(), e);
					stop(drill.player, false);
				}
			}
		});

		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (entity instanceof ServerPlayer player) {
				Drill drill = DRILLS.get(player.getUUID());
				return drill == null || drill.allowPlayerDamage(source, amount);
			}
			return true;
		});

		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (entity instanceof ServerPlayer player) {
				Drill drill = DRILLS.get(player.getUUID());
				if (drill != null) {
					if (hasDeathProtection(player, source)) {
						// let the totem pop like in a real fight
						if (drill instanceof FightDrill fight) {
							fight.onTotemPop();
						}
						return true;
					}
					player.setHealth(player.getMaxHealth());
					drill.onPlayerWouldDie(source);
					return false;
				}
			}
			return true;
		});

		AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
			if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
				Drill drill = DRILLS.get(serverPlayer.getUUID());
				if (drill != null) {
					drill.onPlayerAttack(entity);
				}
			}
			return InteractionResult.PASS;
		});

		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
			Drill drill = DRILLS.get(player.getUUID());
			return drill == null || drill.canBreak(pos);
		});

		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> stop(handler.player, false));
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			if (!DRILLS.containsKey(handler.player.getUUID()) && Backups.restoreIfPresent(handler.player)) {
				handler.player.sendSystemMessage(Component.literal("\u00a7d[Maxim Training] \u00a7fDein Inventar wurde nach einem Absturz wiederhergestellt."));
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(TrainingServer::stopAll);
	}

	private static boolean hasDeathProtection(ServerPlayer player, net.minecraft.world.damagesource.DamageSource source) {
		if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}
		for (net.minecraft.world.InteractionHand hand : net.minecraft.world.InteractionHand.values()) {
			if (player.getItemInHand(hand).has(net.minecraft.core.component.DataComponents.DEATH_PROTECTION)) {
				return true;
			}
		}
		return false;
	}

	public static boolean mayTrain(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		return server != null && (server.isSingleplayer() || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER));
	}

	private static void start(ServerPlayer player, DrillStartPayload payload) {
		if (!mayTrain(player)) {
			player.sendSystemMessage(Component.literal("\u00a7c[Maxim Training] Drills gehen nur im Einzelspieler oder als OP."));
			return;
		}
		if (!player.isAlive() || player.isSpectator() || player.isSleeping() || player.isPassenger()) {
			player.sendSystemMessage(Component.literal("\u00a7c[Maxim Training] Gerade kann kein Drill starten."));
			return;
		}
		DrillFactory factory = FACTORIES.get(payload.drill());
		if (factory == null) {
			return;
		}
		stop(player, false);
		Drill drill = factory.create(player, Difficulty.byId(payload.difficulty()), Math.clamp(payload.count(), 1, 8), payload.variant());
		DRILLS.put(player.getUUID(), drill);
		try {
			drill.start();
		} catch (Exception e) {
			MaximTraining.LOGGER.error("Drill {} konnte nicht starten", payload.drill(), e);
			stop(player, false);
			player.sendSystemMessage(Component.literal("\u00a7c[Maxim Training] Drill konnte nicht starten: " + e.getMessage()));
		}
	}

	public static void stop(ServerPlayer player, boolean byPlayer) {
		Drill drill = DRILLS.remove(player.getUUID());
		if (drill != null) {
			drill.end();
		}
	}

	public static @Nullable Drill get(ServerPlayer player) {
		return DRILLS.get(player.getUUID());
	}

	private static void stopAll(MinecraftServer server) {
		for (Drill drill : DRILLS.values().toArray(new Drill[0])) {
			drill.end();
		}
		DRILLS.clear();
	}

	/** True when the entity is a bot of a running drill (bots never live without one). */
	public static boolean isDrillBot(TrainingBot bot) {
		for (Drill drill : DRILLS.values()) {
			if (drill.spawned.contains(bot)) {
				return true;
			}
		}
		return false;
	}
}
