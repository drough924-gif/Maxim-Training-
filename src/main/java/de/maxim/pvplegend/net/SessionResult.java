package de.maxim.pvplegend.net;

import de.maxim.pvplegend.PvpLegend;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server → client: result of a finished server-side training. The client shows it on the result screen and stores
 * every stat marked as {@link Stat#record()} in the local statistics (so records survive across worlds).
 *
 * @param category statistics category, e.g. {@code bots}, {@code parkour}
 * @param key      statistics key inside the category, e.g. {@code sword.1v2.MEDIUM}
 */
public record SessionResult(String category, String key, boolean success, String headline, String detail, List<Stat> stats)
		implements CustomPacketPayload {
	public static final Type<SessionResult> TYPE = new Type<>(PvpLegend.id("session_result"));

	/**
	 * One number of a result.
	 *
	 * @param format         how the client formats the value: {@code int}, {@code pct}, {@code sec}, {@code ms}, {@code dec}
	 * @param higherIsBetter direction used for personal records
	 * @param record         whether the value is tracked as personal record
	 */
	public record Stat(String id, String label, double value, String format, boolean higherIsBetter, boolean record) {
		public static final StreamCodec<RegistryFriendlyByteBuf, Stat> CODEC = StreamCodec.composite(
				ByteBufCodecs.stringUtf8(64), Stat::id,
				ByteBufCodecs.stringUtf8(128), Stat::label,
				ByteBufCodecs.DOUBLE, Stat::value,
				ByteBufCodecs.stringUtf8(16), Stat::format,
				ByteBufCodecs.BOOL, Stat::higherIsBetter,
				ByteBufCodecs.BOOL, Stat::record,
				Stat::new);

		/** A value that is only shown. */
		public static Stat info(String id, String label, double value, String format) {
			return new Stat(id, label, value, format, true, false);
		}

		/** A value tracked as personal record where more is better. */
		public static Stat high(String id, String label, double value, String format) {
			return new Stat(id, label, value, format, true, true);
		}

		/** A value tracked as personal record where less is better (times, reaction). */
		public static Stat low(String id, String label, double value, String format) {
			return new Stat(id, label, value, format, false, true);
		}
	}

	public static final StreamCodec<RegistryFriendlyByteBuf, SessionResult> CODEC = StreamCodec.composite(
			ByteBufCodecs.stringUtf8(64), SessionResult::category,
			ByteBufCodecs.stringUtf8(128), SessionResult::key,
			ByteBufCodecs.BOOL, SessionResult::success,
			ByteBufCodecs.stringUtf8(256), SessionResult::headline,
			ByteBufCodecs.stringUtf8(512), SessionResult::detail,
			Stat.CODEC.apply(ByteBufCodecs.list(32)), SessionResult::stats,
			SessionResult::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
