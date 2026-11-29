package dev.rustjaw.network;

import dev.rustjaw.Rustjaw;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client -> server: a button pressed on the Showtime Remote. */
public record RemoteActionPayload(int action) implements CustomPacketPayload {
	public static final int SUMMON_HUNT = 1;
	public static final int SUMMON_BEHIND = 2;
	public static final int TOGGLE_HAUNT = 3;
	public static final int DISMISS = 4;
	public static final int TEST_JUMPSCARE = 5;

	public static final Type<RemoteActionPayload> TYPE = new Type<>(Rustjaw.id("remote_action"));
	public static final StreamCodec<RegistryFriendlyByteBuf, RemoteActionPayload> CODEC =
		StreamCodec.composite(ByteBufCodecs.VAR_INT, RemoteActionPayload::action, RemoteActionPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
