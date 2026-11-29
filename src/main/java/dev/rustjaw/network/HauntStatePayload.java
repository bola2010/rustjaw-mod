package dev.rustjaw.network;

import dev.rustjaw.Rustjaw;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server -> client: whether the haunted ambience (fog, vignette...) is active. */
public record HauntStatePayload(boolean active) implements CustomPacketPayload {
	public static final Type<HauntStatePayload> TYPE = new Type<>(Rustjaw.id("haunt_state"));
	public static final StreamCodec<RegistryFriendlyByteBuf, HauntStatePayload> CODEC =
		StreamCodec.composite(ByteBufCodecs.BOOL, HauntStatePayload::active, HauntStatePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
