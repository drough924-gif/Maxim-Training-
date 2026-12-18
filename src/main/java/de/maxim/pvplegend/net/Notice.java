package de.maxim.pvplegend.net;

import de.maxim.pvplegend.PvpLegend;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server → client: a short message. {@link Style#TOAST} slides in at the top right, {@link Style#FLASH} is a short
 * callout in the middle of the screen (for hit feedback like "Krit!" or "Schild aus!").
 */
public record Notice(String title, String text, int color, Style style) implements CustomPacketPayload {
	public static final Type<Notice> TYPE = new Type<>(PvpLegend.id("notice"));

	public enum Style {
		TOAST,
		FLASH
	}

	public static final StreamCodec<RegistryFriendlyByteBuf, Notice> CODEC = StreamCodec.composite(
			ByteBufCodecs.stringUtf8(128), Notice::title,
			ByteBufCodecs.stringUtf8(512), Notice::text,
			ByteBufCodecs.INT, Notice::color,
			ByteBufCodecs.idMapper(i -> Style.values()[i], Style::ordinal), Notice::style,
			Notice::new);

	public static Notice toast(String title, String text, int color) {
		return new Notice(title, text, color, Style.TOAST);
	}

	public static Notice flash(String title, String text, int color) {
		return new Notice(title, text, color, Style.FLASH);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
