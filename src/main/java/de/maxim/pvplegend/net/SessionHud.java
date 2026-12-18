package de.maxim.pvplegend.net;

import de.maxim.pvplegend.PvpLegend;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server → client: live state of a server-side training, drawn as a small panel in the corner.
 *
 * @param kind      which trainer runs ("fight", "aim", "dummy", "parkour", "mlg", "bow", "drill", "kit")
 * @param lines     info rows as {@code "label\tvalue"}; rows without a tab are shown as plain text
 * @param progress  0..1, or a negative value for no progress bar
 * @param countdown seconds left in the start countdown, 0 when the training runs
 */
public record SessionHud(boolean active, String kind, String title, String subtitle, List<String> lines, float progress, int accent,
		int countdown) implements CustomPacketPayload {
	public static final Type<SessionHud> TYPE = new Type<>(PvpLegend.id("session_hud"));
	public static final SessionHud INACTIVE = new SessionHud(false, "", "", "", List.of(), -1.0F, 0, 0);

	public static final StreamCodec<RegistryFriendlyByteBuf, SessionHud> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, SessionHud::active,
			ByteBufCodecs.stringUtf8(32), SessionHud::kind,
			ByteBufCodecs.stringUtf8(256), SessionHud::title,
			ByteBufCodecs.stringUtf8(256), SessionHud::subtitle,
			ByteBufCodecs.stringUtf8(256).apply(ByteBufCodecs.list(16)), SessionHud::lines,
			ByteBufCodecs.FLOAT, SessionHud::progress,
			ByteBufCodecs.INT, SessionHud::accent,
			ByteBufCodecs.VAR_INT, SessionHud::countdown,
			SessionHud::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
