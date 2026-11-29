package dev.rustjaw.network;

import dev.rustjaw.Rustjaw;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server -> client: play the on-screen jumpscare (the client picks the visual style). */
public record JumpscarePayload(int intensity) implements CustomPacketPayload {
	public static final Type<JumpscarePayload> TYPE = new Type<>(Rustjaw.id("jumpscare"));
	public static final StreamCodec<RegistryFriendlyByteBuf, JumpscarePayload> CODEC =
		StreamCodec.composite(ByteBufCodecs.VAR_INT, JumpscarePayload::intensity, JumpscarePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
