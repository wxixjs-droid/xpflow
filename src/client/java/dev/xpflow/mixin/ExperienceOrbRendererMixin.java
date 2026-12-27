package dev.xpflow.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.xpflow.config.XpFlowConfig;
import dev.xpflow.world.OrbBodies;
import dev.xpflow.world.OrbBody;
import dev.xpflow.world.OrbRenderExtras;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ExperienceOrbRenderer;
import net.minecraft.client.renderer.entity.state.ExperienceOrbRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.ExperienceOrb;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the vanilla orb sprite, texture and colors (fully resource pack compatible) and only
 * moves, resizes, squashes and rolls it according to the client-side physics body.
 */
@Mixin(ExperienceOrbRenderer.class)
public class ExperienceOrbRendererMixin {
	// Vanilla quad spans y = -0.25..0.75 in local units, scaled by 0.3 and lifted by 0.1.
	private static final float VANILLA_LIFT = 0.1f;
	private static final float QUAD_CENTER = 0.25f;
	private static final float VANILLA_SCALE = 0.3f;

	@Inject(
			method = "extractRenderState(Lnet/minecraft/world/entity/ExperienceOrb;Lnet/minecraft/client/renderer/entity/state/ExperienceOrbRenderState;F)V",
			at = @At("TAIL")
	)
	private void xpflow$extract(ExperienceOrb orb, ExperienceOrbRenderState state, float partialTick, CallbackInfo ci) {
		OrbRenderExtras extras = (OrbRenderExtras) state;
		XpFlowConfig config = XpFlowConfig.get();
		if (!config.enabled) {
			extras.xpflow$set(false, 0, 0, 0, 1, 1, 0);
			return;
		}
		OrbBody body = OrbBodies.get(orb);
		float scale = config.orbScale;
		float centerLift = VANILLA_LIFT + QUAD_CENTER * VANILLA_SCALE * scale;
		float offX = (float) (body.renderX(partialTick) - state.x);
		float offY = (float) (body.renderY(partialTick) - state.y) - centerLift;
		float offZ = (float) (body.renderZ(partialTick) - state.z);
		extras.xpflow$set(true, offX, offY, offZ, scale, body.renderSquash(partialTick), body.renderRoll(partialTick));
		state.shadowRadius = 0.15f * scale;
	}

	@Inject(
			method = "submit(Lnet/minecraft/client/renderer/entity/state/ExperienceOrbRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
			at = @At("HEAD")
	)
	private void xpflow$beginSubmit(ExperienceOrbRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
		OrbRenderExtras extras = (OrbRenderExtras) state;
		if (extras.xpflow$active()) {
			poseStack.pushPose();
			poseStack.translate(extras.xpflow$offX(), extras.xpflow$offY(), extras.xpflow$offZ());
		}
	}

	@Inject(
			method = "submit(Lnet/minecraft/client/renderer/entity/state/ExperienceOrbRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
			at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V", shift = At.Shift.AFTER)
	)
	private void xpflow$shapeQuad(ExperienceOrbRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
		OrbRenderExtras extras = (OrbRenderExtras) state;
		if (!extras.xpflow$active()) {
			return;
		}
		float s = extras.xpflow$scale();
		float squash = extras.xpflow$squash();
		poseStack.scale(s, s, s);
		// Squash and stretch around the bottom edge of the sprite so it "lands" on blocks.
		poseStack.translate(0.0f, -0.25f, 0.0f);
		poseStack.scale(1.0f / (float) Math.sqrt(squash), squash, 1.0f);
		poseStack.translate(0.0f, 0.25f, 0.0f);
		// Roll around the sprite center.
		poseStack.translate(0.0f, QUAD_CENTER, 0.0f);
		poseStack.rotate(Axis.ZP, extras.xpflow$roll());
		poseStack.translate(0.0f, -QUAD_CENTER, 0.0f);
	}

	@Inject(
			method = "submit(Lnet/minecraft/client/renderer/entity/state/ExperienceOrbRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
			at = @At("RETURN")
	)
	private void xpflow$endSubmit(ExperienceOrbRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
		if (((OrbRenderExtras) state).xpflow$active()) {
			poseStack.popPose();
		}
	}
}
