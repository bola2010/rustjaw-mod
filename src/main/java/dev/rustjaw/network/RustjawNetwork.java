package dev.rustjaw.network;

import dev.rustjaw.RustjawActions;
import dev.rustjaw.haunt.HauntManager;
import dev.rustjaw.registry.RustjawItems;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

public final class RustjawNetwork {
	private RustjawNetwork() {
	}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(JumpscarePayload.TYPE, JumpscarePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(HauntStatePayload.TYPE, HauntStatePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(RemoteActionPayload.TYPE, RemoteActionPayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(RemoteActionPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			boolean holdingRemote = player.getMainHandItem().is(RustjawItems.SHOWTIME_REMOTE)
				|| player.getOffhandItem().is(RustjawItems.SHOWTIME_REMOTE);
			if (holdingRemote) {
				RustjawActions.handleRemote(player, payload.action());
			}
		});

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
			sender.sendPacket(new HauntStatePayload(HauntManager.isActive(server))));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> RustjawActions.forget(handler.getPlayer().getUUID()));
	}

	public static void sendJumpscare(ServerPlayer player, int intensity) {
		if (ServerPlayNetworking.canSend(player, JumpscarePayload.TYPE)) {
			ServerPlayNetworking.send(player, new JumpscarePayload(intensity));
		}
	}

	public static void sendHauntState(ServerPlayer player, boolean active) {
		if (ServerPlayNetworking.canSend(player, HauntStatePayload.TYPE)) {
			ServerPlayNetworking.send(player, new HauntStatePayload(active));
		}
	}
}
