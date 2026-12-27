package dev.xpflow.mixin;

import dev.xpflow.config.XpFlowConfig;
import dev.xpflow.hud.XpFlowHud;
import dev.xpflow.world.OrbBodies;
import dev.xpflow.world.OrbBody;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetExperiencePacket;
import net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {
	@Shadow
	private ClientLevel level;

	@Inject(
			method = "handleTakeItemEntity",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
					shift = At.Shift.AFTER
			),
			cancellable = true
	)
	private void xpflow$onTakeOrb(ClientboundTakeItemEntityPacket packet, CallbackInfo ci) {
		XpFlowConfig config = XpFlowConfig.get();
		if (!config.enabled || this.level == null) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || packet.playerId() != client.player.getId()) {
			return;
		}
		Entity entity = this.level.getEntity(packet.itemId());
		if (!(entity instanceof ExperienceOrb orb)) {
			return;
		}

		float pt = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		OrbBody body = OrbBodies.peek(orb.getId());
		Vec3 startPos = body != null
				? new Vec3(body.renderX(pt), body.renderY(pt), body.renderZ(pt))
				: orb.position().add(0.0, 0.12, 0.0);

		XpFlowHud.launchOrb(startPos, orb.getValue(), orb.getIcon(), orb.tickCount + pt);

		// Play pickup sound immediately only when barSound is disabled; otherwise it plays when the orb hits the XP bar.
		if (!config.barSound && !orb.isSilent() && !client.player.isSilent()) {
			float pitch = (client.level.getRandom().nextFloat() - client.level.getRandom().nextFloat()) * 0.35f + 0.9f;
			this.level.playLocalSound(orb.getX(), orb.getY(), orb.getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.1f, pitch, false);
		}

		// Skip vanilla ItemPickupParticle so the orb flies straight into the XP bar instead of snapping into the player's feet.
		ci.cancel();
	}

	@Inject(method = "handleSetExperience", at = @At("TAIL"))
	private void xpflow$onSetExperience(ClientboundSetExperiencePacket packet, CallbackInfo ci) {
		XpFlowHud.onServerXpUpdate(packet.getExperienceProgress(), packet.getExperienceLevel());
	}
}
