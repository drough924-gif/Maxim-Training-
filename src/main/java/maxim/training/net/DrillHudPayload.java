package maxim.training.net;

import java.util.List;
import maxim.training.MaximTraining;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Live state of the running drill for the HUD card.
 *
 * @param active   false clears the HUD
 * @param title    e.g. "Sword 1v2"
 * @param subtitle e.g. difficulty label
 * @param lines    "label|value" pairs
 * @param progress 0..1, or below 0 for none
 * @param color    accent colour (ARGB)
 */
public record DrillHudPayload(boolean active, String title, String subtitle, List<String> lines, float progress, int color)
	implements CustomPacketPayload {
	public static final DrillHudPayload CLEAR = new DrillHudPayload(false, "", "", List.of(), -1.0F, 0);
	public static final Type<DrillHudPayload> TYPE = new Type<>(MaximTraining.id("drill_hud"));
	public static final StreamCodec<RegistryFriendlyByteBuf, DrillHudPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.BOOL, DrillHudPayload::active,
		ByteBufCodecs.STRING_UTF8, DrillHudPayload::title,
		ByteBufCodecs.STRING_UTF8, DrillHudPayload::subtitle,
		ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), DrillHudPayload::lines,
		ByteBufCodecs.FLOAT, DrillHudPayload::progress,
		ByteBufCodecs.INT, DrillHudPayload::color,
		DrillHudPayload::new
	);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
