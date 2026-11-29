package dev.rustjaw.client.render;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class RustjawRenderState extends LivingEntityRenderState {
	public boolean chasing;
	public boolean frozen;
	public boolean ducking;
	public float slam;
	public int seed;
}
