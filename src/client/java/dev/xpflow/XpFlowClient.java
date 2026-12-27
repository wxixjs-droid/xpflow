package dev.xpflow;

import com.mojang.blaze3d.platform.InputConstants;
import dev.xpflow.config.XpFlowConfig;
import dev.xpflow.config.XpFlowConfigScreen;
import dev.xpflow.hud.XpFlowHud;
import dev.xpflow.world.OrbBodies;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public class XpFlowClient implements ClientModInitializer {
	public static final String MOD_ID = "xpflow";
	private static KeyMapping configKey;

	@Override
	public void onInitializeClient() {
		XpFlowConfig.load();

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
		configKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.xpflow.config",
				InputConstants.Type.KEYBOARD,
				InputConstants.KEY_O,
				category
		));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (configKey.consumeClick()) {
				if (client.gui.screen() == null) {
					client.gui.setScreen(new XpFlowConfigScreen(null));
				}
			}
			OrbBodies.tick(client);
		});

		ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, level) -> {
			OrbBodies.clear();
			XpFlowHud.reset();
		});

		HudElementRegistry.attachElementAfter(
				VanillaHudElements.EXPERIENCE_LEVEL,
				Identifier.fromNamespaceAndPath(MOD_ID, "orb_flight"),
				XpFlowHud::renderOverlay
		);
	}
}
