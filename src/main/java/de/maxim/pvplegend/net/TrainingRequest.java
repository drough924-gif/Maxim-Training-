package de.maxim.pvplegend.net;

import de.maxim.pvplegend.PvpLegend;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client → server: "start/stop this training". One small record covers every server-side trainer; the meaning of
 * {@code count}, {@code variant} and {@code flag} depends on {@link Kind} and is documented there.
 */
public record TrainingRequest(Kind kind, String mode, int difficulty, int count, String variant, boolean flag)
		implements CustomPacketPayload {
	public static final Type<TrainingRequest> TYPE = new Type<>(PvpLegend.id("training_request"));

	public enum Kind {
		/** Bot fight. mode = PvpMode, count = opponents, flag = build an arena. */
		FIGHT,
		/** Moving aim bots. count = bots, variant = movement pattern, difficulty = speed level. */
		AIM_BOTS,
		/** Practice dummy. variant = dummy type, flag = dummy hits back. */
		DUMMY,
		/** Removes every training bot of the player. */
		CLEAR_BOTS,
		/** Parkour course. count = number of jumps, variant = style. */
		PARKOUR,
		/** MLG / clutch trainer. variant = clutch item, flag = moving (horizontal speed). */
		MLG,
		/** Bow trainer. variant = target layout. */
		BOW,
		/** A mode specific drill. variant = drill id. */
		DRILL,
		/** Gives the kit of a mode (inventory is restored when the next training ends). mode = PvpMode. */
		KIT,
		/** Gives back the inventory that was saved before the first kit/training. */
		RESTORE_INVENTORY,
		/** Stops the running server-side training. */
		STOP
	}

	private static final StreamCodec<ByteBuf, Kind> KIND_CODEC = ByteBufCodecs.idMapper(i -> Kind.values()[i], Kind::ordinal);

	public static final StreamCodec<RegistryFriendlyByteBuf, TrainingRequest> CODEC = StreamCodec.composite(
			KIND_CODEC, TrainingRequest::kind,
			ByteBufCodecs.stringUtf8(64), TrainingRequest::mode,
			ByteBufCodecs.VAR_INT, TrainingRequest::difficulty,
			ByteBufCodecs.VAR_INT, TrainingRequest::count,
			ByteBufCodecs.stringUtf8(64), TrainingRequest::variant,
			ByteBufCodecs.BOOL, TrainingRequest::flag,
			TrainingRequest::new);

	public static TrainingRequest simple(Kind kind) {
		return new TrainingRequest(kind, "", 0, 0, "", false);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
