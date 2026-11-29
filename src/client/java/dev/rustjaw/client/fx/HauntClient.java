package dev.rustjaw.client.fx;

import dev.rustjaw.Rustjaw;
import dev.rustjaw.entity.RustjawEntity;
import dev.rustjaw.registry.RustjawSounds;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Client half of the haunting: red fog (via FogRendererMixin), a pulsing
 * vignette, and a heartbeat that speeds up as Rustjaw gets closer.
 */
public final class HauntClient {
	private static final Identifier VIGNETTE = Rustjaw.id("textures/gui/vignette.png");
	private static final double SENSE_RANGE = 18.0;

	private static boolean active;
	private static float intensity;
	private static float proximity;
	private static int heartbeatTimer;
	private static long clientTicks;

	private HauntClient() {
	}

	public static void setActive(boolean value) {
		active = value;
	}

	public static boolean isActive() {
		return active;
	}

	/** 0..1 how strongly the haunted fog should apply right now. */
	public static float fogIntensity() {
		return Math.max(intensity, proximity * 0.6F);
	}

	public static float time() {
		return clientTicks;
	}

	public static void reset() {
		active = false;
		intensity = 0.0F;
		proximity = 0.0F;
	}

	public static void tick(Minecraft mc) {
		clientTicks++;
		intensity = Mth.approach(intensity, active ? 1.0F : 0.0F, 0.01F);
		LocalPlayer player = mc.player;
		if (player == null || mc.level == null) {
			proximity = 0.0F;
			return;
		}
		List<RustjawEntity> near = mc.level.getEntitiesOfClass(RustjawEntity.class, player.getBoundingBox().inflate(SENSE_RANGE));
		double closest = SENSE_RANGE;
		for (RustjawEntity e : near) {
			closest = Math.min(closest, e.distanceTo(player));
		}
		float target = (float) (1.0 - closest / SENSE_RANGE);
		proximity = Mth.approach(proximity, target, 0.05F);
		if (proximity > 0.05F && --heartbeatTimer <= 0) {
			mc.getSoundManager().play(SimpleSoundInstance.forUI(RustjawSounds.HEARTBEAT, 1.0F, 0.35F + proximity * 0.65F));
			heartbeatTimer = (int) Mth.lerp(proximity, 28.0F, 9.0F);
		}
	}

	public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
		float pulse = 0.85F + 0.15F * Mth.sin((clientTicks + delta.getGameTimeDeltaPartialTick(false)) * (0.08F + proximity * 0.35F));
		float a = Math.max(intensity * 0.75F, proximity * 0.9F) * pulse;
		if (a <= 0.01F) {
			return;
		}
		int argb = (Mth.clamp((int) (a * 255.0F), 0, 255) << 24) | 0xFFFFFF;
		g.blit(RenderPipelines.GUI_TEXTURED, VIGNETTE, 0, 0, 0.0F, 0.0F, g.guiWidth(), g.guiHeight(), 256, 256, 256, 256, argb);
	}
}
