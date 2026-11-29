package dev.rustjaw.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.rustjaw.Rustjaw;
import dev.rustjaw.entity.RustjawEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

public class RustjawRenderer extends MobRenderer<RustjawEntity, RustjawRenderState, RustjawModel> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(Rustjaw.id("rustjaw"), "main");
	private static final Identifier TEXTURE = Rustjaw.id("textures/entity/rustjaw.png");
	private static final RenderType EYES = RenderTypes.eyes(Rustjaw.id("textures/entity/rustjaw_eyes.png"));
	/** Model is authored ~2.9 blocks tall; scaled so the faceplate sits ~2.3 blocks up. */
	private static final float RENDER_SCALE = 0.8F;

	public RustjawRenderer(EntityRendererProvider.Context context) {
		super(context, new RustjawModel(context.bakeLayer(LAYER)), 0.7F);
		this.addLayer(new EyesLayer<>(this) {
			@Override
			public RenderType renderType() {
				return EYES;
			}
		});
	}

	@Override
	public RustjawRenderState createRenderState() {
		return new RustjawRenderState();
	}

	@Override
	public void extractRenderState(RustjawEntity entity, RustjawRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.chasing = entity.isChasing();
		state.frozen = entity.isFrozen();
		state.ducking = entity.isUnderLowCeiling();
		state.slam = entity.getSlamProgress(partialTicks);
		state.seed = entity.getId();
	}

	@Override
	protected void scale(RustjawRenderState state, PoseStack poseStack) {
		poseStack.scale(RENDER_SCALE, RENDER_SCALE, RENDER_SCALE);
	}

	@Override
	public Identifier getTextureLocation(RustjawRenderState state) {
		return TEXTURE;
	}
}
