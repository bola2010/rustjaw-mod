package dev.rustjaw.client;

import dev.rustjaw.Rustjaw;
import dev.rustjaw.client.fx.ClientConfig;
import dev.rustjaw.client.fx.HauntClient;
import dev.rustjaw.client.fx.JumpscareOverlay;
import dev.rustjaw.client.render.RustjawModel;
import dev.rustjaw.client.render.RustjawRenderer;
import dev.rustjaw.client.screen.ShowtimeRemoteScreen;
import dev.rustjaw.item.ShowtimeRemoteItem;
import dev.rustjaw.network.HauntStatePayload;
import dev.rustjaw.network.JumpscarePayload;
import dev.rustjaw.registry.RustjawEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;

public class RustjawClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientConfig.load();

		ModelLayerRegistry.registerModelLayer(RustjawRenderer.LAYER, RustjawModel::createBodyLayer);
		EntityRendererRegistry.register(RustjawEntities.RUSTJAW, RustjawRenderer::new);

		ClientPlayNetworking.registerGlobalReceiver(JumpscarePayload.TYPE, (payload, context) -> JumpscareOverlay.trigger());
		ClientPlayNetworking.registerGlobalReceiver(HauntStatePayload.TYPE, (payload, context) -> HauntClient.setActive(payload.active()));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> HauntClient.reset());

		// vignette sits under the vanilla HUD, the jumpscare above everything
		HudElementRegistry.addFirst(Rustjaw.id("haunt_vignette"), HauntClient::render);
		HudElementRegistry.addLast(Rustjaw.id("jumpscare"), JumpscareOverlay::render);

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			JumpscareOverlay.tick(client);
			HauntClient.tick(client);
		});

		ShowtimeRemoteItem.clientOpenScreen = () -> Minecraft.getInstance().gui.setScreen(new ShowtimeRemoteScreen());
	}
}
