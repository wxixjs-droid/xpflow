package dev.xpflow.mixin;

import dev.xpflow.config.XpFlowConfig;
import dev.xpflow.hud.XpFlowHud;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.contextualbar.ContextualBar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ContextualBar.class)
public interface ContextualBarMixin {
	@Inject(method = "extractExperienceLevel", at = @At("HEAD"), cancellable = true)
	private static void xpflow$renderLevel(GuiGraphicsExtractor gui, Font font, int level, CallbackInfo ci) {
		if (!XpFlowConfig.get().enabled) {
			return;
		}
		XpFlowHud.renderExperienceLevel(gui, font, level);
		ci.cancel();
	}
}
