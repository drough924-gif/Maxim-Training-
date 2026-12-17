package maxim.training.net;

import java.util.List;
import maxim.training.MaximTraining;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Final result of a drill, stored in the client statistics.
 *
 * @param drill      drill id
 * @param variant    sector / variant id
 * @param title      readable title
 * @param difficulty difficulty ordinal
 * @param success    won / finished
 * @param score      0..100 performance score
 * @param stats      "label|value" pairs
 */
public record DrillResultPayload(String drill, String variant, String title, int difficulty, boolean success, int score, List<String> stats)
	implements CustomPacketPayload {
	public static final Type<DrillResultPayload> TYPE = new Type<>(MaximTraining.id("drill_result"));
	public static final StreamCodec<RegistryFriendlyByteBuf, DrillResultPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.STRING_UTF8, DrillResultPayload::drill,
		ByteBufCodecs.STRING_UTF8, DrillResultPayload::variant,
		ByteBufCodecs.STRING_UTF8, DrillResultPayload::title,
		ByteBufCodecs.VAR_INT, DrillResultPayload::difficulty,
		ByteBufCodecs.BOOL, DrillResultPayload::success,
		ByteBufCodecs.VAR_INT, DrillResultPayload::score,
		ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), DrillResultPayload::stats,
		DrillResultPayload::new
	);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
