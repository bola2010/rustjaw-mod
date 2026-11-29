package dev.rustjaw.client.fx;

import dev.rustjaw.Rustjaw;
import dev.rustjaw.registry.RustjawSounds;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * Full-screen jumpscare drawn on top of the HUD, in the style the player picked
 * on the Showtime Remote. Also shakes the camera while it plays.
 */
public final class JumpscareOverlay {
	private static final Identifier FACE = Rustjaw.id("textures/gui/jumpscare_face.png");
	private static final Identifier GLITCH = Rustjaw.id("textures/gui/jumpscare_glitch.png");
	private static final Identifier STATIC = Rustjaw.id("textures/gui/static.png");
	private static final int FACE_SIZE = 1024;
	private static final int STATIC_SIZE = 512;
	private static final int DURATION = 42;

	private static final RandomSource RANDOM = RandomSource.create();
	private static int ticks = -1;
	private static JumpscareStyle playing = JumpscareStyle.LUNGE;
	private static float shakeYaw;
	private static float shakePitch;

	private JumpscareOverlay() {
	}

	public static boolean isPlaying() {
		return ticks >= 0;
	}

	public static void trigger() {
		trigger(ClientConfig.style());
	}

	public static void trigger(JumpscareStyle style) {
		if (style == JumpscareStyle.RANDOM) {
			JumpscareStyle[] visual = {JumpscareStyle.LUNGE, JumpscareStyle.STATIC, JumpscareStyle.GLITCH};
			style = visual[RANDOM.nextInt(visual.length)];
		}
		playing = style;
		ticks = 0;
		Minecraft mc = Minecraft.getInstance();
		mc.getSoundManager().play(SimpleSoundInstance.forUI(RustjawSounds.JUMPSCARE, 0.95F + RANDOM.nextFloat() * 0.1F, 1.0F));
		if (style == JumpscareStyle.STATIC) {
			mc.getSoundManager().play(SimpleSoundInstance.forUI(RustjawSounds.STATIC_BURST, 1.0F, 0.9F));
		}
	}

	public static void tick(Minecraft mc) {
		if (ticks < 0) {
			return;
		}
		ticks++;
		LocalPlayer player = mc.player;
		float amp = ticks < DURATION - 10 ? 6.0F * (1.0F - ticks / (float) DURATION) + 1.0F : 0.0F;
		float yaw = (RANDOM.nextFloat() - 0.5F) * amp;
		float pitch = (RANDOM.nextFloat() - 0.5F) * amp * 0.6F;
		if (ticks > DURATION) {
			yaw = 0.0F;
			pitch = 0.0F;
			ticks = -1;
		}
		if (player != null) {
			// apply the new shake offset and undo the previous one so the view doesn't drift
			player.setYRot(player.getYRot() - shakeYaw + yaw);
			player.setXRot(Mth.clamp(player.getXRot() - shakePitch + pitch, -90.0F, 90.0F));
		}
		shakeYaw = yaw;
		shakePitch = pitch;
	}

	public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (ticks < 0) {
			return;
		}
		float t = ticks + delta.getGameTimeDeltaPartialTick(false);
		int w = g.guiWidth();
		int h = g.guiHeight();
		float fadeOut = t > DURATION - 8 ? Mth.clamp((DURATION - t) / 8.0F, 0.0F, 1.0F) : 1.0F;
		int jx = (int) ((RANDOM.nextFloat() - 0.5F) * 14.0F * fadeOut);
		int jy = (int) ((RANDOM.nextFloat() - 0.5F) * 14.0F * fadeOut);

		switch (playing) {
			case LUNGE -> renderLunge(g, t, w, h, jx, jy, fadeOut);
			case STATIC -> renderStatic(g, t, w, h, jx, jy, fadeOut);
			case GLITCH -> renderGlitch(g, t, w, h, jx, jy, fadeOut);
			case SOUND_ONLY, RANDOM -> renderFlash(g, t, w, h, fadeOut);
		}
	}

	private static int alpha(float a, int rgb) {
		return (Mth.clamp((int) (a * 255.0F), 0, 255) << 24) | (rgb & 0xFFFFFF);
	}

	private static void face(GuiGraphicsExtractor g, Identifier tex, int w, int h, float scale, int jx, int jy, int color) {
		int size = (int) (Math.max(w, h) * scale);
		int x = (w - size) / 2 + jx;
		int y = (h - size) / 2 + jy;
		g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0.0F, 0.0F, size, size, FACE_SIZE, FACE_SIZE, FACE_SIZE, FACE_SIZE, color);
	}

	private static void staticNoise(GuiGraphicsExtractor g, int w, int h, float a) {
		float u = RANDOM.nextInt(STATIC_SIZE - 256);
		float v = RANDOM.nextInt(STATIC_SIZE - 144);
		g.blit(RenderPipelines.GUI_TEXTURED, STATIC, 0, 0, u, v, w, h, 256, 144, STATIC_SIZE, STATIC_SIZE, alpha(a, 0xFFFFFF));
	}

	private static void renderLunge(GuiGraphicsExtractor g, float t, int w, int h, int jx, int jy, float fade) {
		g.fill(0, 0, w, h, alpha(fade, 0x000000));
		float p = Mth.clamp(t / 7.0F, 0.0F, 1.0F);
		float ease = 1.0F - (1.0F - p) * (1.0F - p) * (1.0F - p);
		float scale = Mth.lerp(ease, 0.25F, 1.25F) + (p >= 1.0F ? Mth.sin(t * 2.3F) * 0.015F : 0.0F);
		face(g, FACE, w, h, scale, jx, jy, alpha(fade, 0xFFFFFF));
		if (t < 2.0F) {
			g.fill(0, 0, w, h, alpha(0.8F * (1.0F - t / 2.0F), 0xFFFFFF)); // camera-flash pop
		}
	}

	private static void renderStatic(GuiGraphicsExtractor g, float t, int w, int h, int jx, int jy, float fade) {
		g.fill(0, 0, w, h, alpha(fade, 0x000000));
		if (t < 9.0F) {
			staticNoise(g, w, h, fade);
			if (RANDOM.nextInt(3) == 0) {
				face(g, FACE, w, h, 1.15F, jx * 3, jy, alpha(0.25F, 0xFFFFFF)); // subliminal flash
			}
			return;
		}
		face(g, FACE, w, h, 1.2F + (t - 9.0F) * 0.006F, jx, jy, alpha(fade, 0xFFFFFF));
		staticNoise(g, w, h, 0.28F * fade);
	}

	private static void renderGlitch(GuiGraphicsExtractor g, float t, int w, int h, int jx, int jy, float fade) {
		g.fill(0, 0, w, h, alpha(fade, 0x000000));
		int frame = (int) t;
		if (frame % 7 == 3) {
			return; // dead frame
		}
		if (frame % 3 == 0) {
			face(g, GLITCH, w, h, 1.25F, jx * 4, jy, alpha(fade, 0xFFFFFF));
		} else {
			face(g, FACE, w, h, 1.2F + (frame % 2) * 0.08F, jx * 2, jy, alpha(fade, 0xFF7070));
		}
		// horizontal tear bands
		for (int i = 0; i < 4; i++) {
			int y = RANDOM.nextInt(Math.max(1, h));
			g.fill(0, y, w, y + 1 + RANDOM.nextInt(4), alpha(0.6F * fade, RANDOM.nextBoolean() ? 0xFF0000 : 0x000000));
		}
		staticNoise(g, w, h, 0.15F * fade);
	}

	private static void renderFlash(GuiGraphicsExtractor g, float t, int w, int h, float fade) {
		float a = Mth.clamp(1.0F - t / 20.0F, 0.0F, 1.0F) * 0.7F * fade;
		g.fill(0, 0, w, h, alpha(a, 0x8A0000));
	}
}
