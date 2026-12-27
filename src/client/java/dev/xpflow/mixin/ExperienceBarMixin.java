package dev.xpflow.mixin;

import dev.xpflow.config.XpFlowConfig;
import dev.xpflow.hud.XpFlowHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.contextualbar.ContextualBar;
import net.minecraft.client.gui.contextualbar.ExperienceBar;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ExperienceBar.class)
public abstract class ExperienceBarMixin implements ContextualBar {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
	private void xpflow$renderBar(GuiGraphicsExtractor gui, CallbackInfo ci) {
		if (!XpFlowConfig.get().enabled) {
			return;
		}
		if (this.minecraft.player == null || this.minecraft.player.getXpNeededForNextLevel() <= 0) {
			return;
		}
		int left = this.left(this.minecraft.getWindow());
		int top = this.top(this.minecraft.getWindow());
		XpFlowHud.renderXpBar(gui, left, top);
		ci.cancel();
	}
}
