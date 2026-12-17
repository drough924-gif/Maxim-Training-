package maxim.training.net;

import maxim.training.MaximTraining;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client ends its running drill ("Beenden"). */
public record DrillStopPayload() implements CustomPacketPayload {
	public static final DrillStopPayload INSTANCE = new DrillStopPayload();
	public static final Type<DrillStopPayload> TYPE = new Type<>(MaximTraining.id("drill_stop"));
	public static final StreamCodec<RegistryFriendlyByteBuf, DrillStopPayload> CODEC = StreamCodec.unit(INSTANCE);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
