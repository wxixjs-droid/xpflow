package dev.xpflow.mixin;

import dev.xpflow.world.OrbRenderExtras;
import net.minecraft.client.renderer.entity.state.ExperienceOrbRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ExperienceOrbRenderState.class)
public class ExperienceOrbRenderStateMixin implements OrbRenderExtras {
	@Unique private boolean xpflow$active;
	@Unique private float xpflow$offX;
	@Unique private float xpflow$offY;
	@Unique private float xpflow$offZ;
	@Unique private float xpflow$scale = 1.0f;
	@Unique private float xpflow$squash = 1.0f;
	@Unique private float xpflow$roll;

	@Override
	public boolean xpflow$active() {
		return this.xpflow$active;
	}

	@Override
	public void xpflow$set(boolean active, float offX, float offY, float offZ, float scale, float squash, float roll) {
		this.xpflow$active = active;
		this.xpflow$offX = offX;
		this.xpflow$offY = offY;
		this.xpflow$offZ = offZ;
		this.xpflow$scale = scale;
		this.xpflow$squash = squash;
		this.xpflow$roll = roll;
	}

	@Override
	public float xpflow$offX() {
		return this.xpflow$offX;
	}

	@Override
	public float xpflow$offY() {
		return this.xpflow$offY;
	}

	@Override
	public float xpflow$offZ() {
		return this.xpflow$offZ;
	}

	@Override
	public float xpflow$scale() {
		return this.xpflow$scale;
	}

	@Override
	public float xpflow$squash() {
		return this.xpflow$squash;
	}

	@Override
	public float xpflow$roll() {
		return this.xpflow$roll;
	}
}
