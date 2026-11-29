package dev.rustjaw.mixin.client;

import dev.rustjaw.client.fx.HauntClient;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Thick, blood-dark fog that breathes in and out while the haunting is active or Rustjaw is near. */
@Mixin(FogRenderer.class)
public class FogRendererMixin {
	@Inject(method = "setupFog", at = @At("RETURN"))
	private void rustjaw$hauntedFog(Camera camera, int renderDistanceInChunks, DeltaTracker deltaTracker, float darkenWorldAmount,
									ClientLevel level, CallbackInfoReturnable<FogData> cir) {
		float k = HauntClient.fogIntensity();
		if (k <= 0.001F) {
			return;
		}
		FogData fog = cir.getReturnValue();
		float breathe = 26.0F + 7.0F * Mth.sin(HauntClient.time() * 0.03F);
		fog.environmentalStart = Mth.lerp(k, fog.environmentalStart, -4.0F);
		fog.environmentalEnd = Math.min(fog.environmentalEnd, Mth.lerp(k, fog.environmentalEnd, breathe));
		fog.skyEnd = Math.min(fog.skyEnd, Mth.lerp(k, fog.skyEnd, breathe * 1.5F));
		fog.cloudEnd = Math.min(fog.cloudEnd, Mth.lerp(k, fog.cloudEnd, breathe * 1.5F));
		fog.color.set(
			Mth.lerp(k, fog.color.x(), 0.07F),
			Mth.lerp(k, fog.color.y(), 0.012F),
			Mth.lerp(k, fog.color.z(), 0.012F),
			fog.color.w()
		);
	}
}
