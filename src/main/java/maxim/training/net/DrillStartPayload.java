package maxim.training.net;

import maxim.training.MaximTraining;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client asks the server to start a drill. */
public record DrillStartPayload(String drill, int difficulty, int count, String variant) implements CustomPacketPayload {
	public static final Type<DrillStartPayload> TYPE = new Type<>(MaximTraining.id("drill_start"));
	public static final StreamCodec<RegistryFriendlyByteBuf, DrillStartPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.STRING_UTF8, DrillStartPayload::drill,
		ByteBufCodecs.VAR_INT, DrillStartPayload::difficulty,
		ByteBufCodecs.VAR_INT, DrillStartPayload::count,
		ByteBufCodecs.STRING_UTF8, DrillStartPayload::variant,
		DrillStartPayload::new
	);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
