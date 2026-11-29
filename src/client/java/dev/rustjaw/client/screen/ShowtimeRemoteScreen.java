package dev.rustjaw.client.screen;

import dev.rustjaw.client.fx.ClientConfig;
import dev.rustjaw.client.fx.HauntClient;
import dev.rustjaw.client.fx.JumpscareOverlay;
import dev.rustjaw.network.RemoteActionPayload;
import dev.rustjaw.registry.RustjawSounds;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;

/** The Showtime Remote menu: pick the jumpscare, summon Rustjaw, toggle the haunting. */
public class ShowtimeRemoteScreen extends Screen {
	private static final int BUTTON_W = 230;
	private static final int BUTTON_H = 20;
	private static final int GAP = 24;

	public ShowtimeRemoteScreen() {
		super(Component.translatable("screen.rustjaw.remote.title"));
	}

	@Override
	protected void init() {
		int x = (this.width - BUTTON_W) / 2;
		int y = this.height / 2 - 78;

		this.addRenderableWidget(Button.builder(styleLabel(), b -> {
			ClientConfig.setStyle(ClientConfig.style().next());
			b.setMessage(styleLabel());
			click();
		}).bounds(x, y, BUTTON_W, BUTTON_H).build());

		this.addRenderableWidget(Button.builder(Component.translatable("screen.rustjaw.remote.preview"), b -> {
			this.onClose();
			JumpscareOverlay.trigger();
		}).bounds(x, y + GAP, BUTTON_W, BUTTON_H).build());

		this.addRenderableWidget(Button.builder(Component.translatable("screen.rustjaw.remote.summon_hunt"), b -> send(RemoteActionPayload.SUMMON_HUNT))
			.bounds(x, y + GAP * 2, BUTTON_W, BUTTON_H).build());

		this.addRenderableWidget(Button.builder(Component.translatable("screen.rustjaw.remote.summon_behind"), b -> send(RemoteActionPayload.SUMMON_BEHIND))
			.bounds(x, y + GAP * 3, BUTTON_W, BUTTON_H).build());

		this.addRenderableWidget(Button.builder(hauntLabel(), b -> {
			send(RemoteActionPayload.TOGGLE_HAUNT);
		}).bounds(x, y + GAP * 4, BUTTON_W, BUTTON_H).build());

		this.addRenderableWidget(Button.builder(Component.translatable("screen.rustjaw.remote.dismiss"), b -> send(RemoteActionPayload.DISMISS))
			.bounds(x, y + GAP * 5, BUTTON_W, BUTTON_H).build());

		this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
			.bounds(x + BUTTON_W / 4, y + GAP * 6 + 6, BUTTON_W / 2, BUTTON_H).build());
	}

	private static Component styleLabel() {
		return Component.translatable("screen.rustjaw.remote.style", ClientConfig.style().label());
	}

	private static Component hauntLabel() {
		return Component.translatable(HauntClient.isActive() ? "screen.rustjaw.remote.haunt_off" : "screen.rustjaw.remote.haunt_on");
	}

	private void send(int action) {
		click();
		if (ClientPlayNetworking.canSend(RemoteActionPayload.TYPE)) {
			ClientPlayNetworking.send(new RemoteActionPayload(action));
		}
		this.onClose();
	}

	private static void click() {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(RustjawSounds.REMOTE_CLICK, 1.0F, 0.8F));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		int cx = this.width / 2;
		int top = this.height / 2 - 78;
		graphics.centeredText(this.font, this.title, cx, top - 34, 0xFFD8402C);
		graphics.centeredText(this.font, Component.translatable("screen.rustjaw.remote.subtitle"), cx, top - 20, 0xFF9C8F7A);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
