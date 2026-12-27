package dev.xpflow.world;

import dev.xpflow.config.XpFlowConfig;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Random;

/**
 * Client-side visual body of an XP orb. Horizontal position follows the real entity,
 * vertical motion is simulated separately so the orb can pop out and bounce on blocks.
 */
public final class OrbBody {
	private static final double GRAVITY = 0.04;
	private static final double DRAG = 0.98;
	private static final double MIN_BOUNCE_SPEED = 0.065;
	private static final double RADIUS_PER_SCALE = 0.1;

	public final float phase;

	private double x;
	private double y;
	private double z;
	private double prevX;
	private double prevY;
	private double prevZ;
	private double vy;
	private boolean grounded;

	private float squash = 1.0f;
	private float prevSquash = 1.0f;
	private float squashVel;
	private float roll;
	private float prevRoll;
	private float spin;

	long seenStamp;

	OrbBody(ExperienceOrb orb, Random random) {
		this.phase = random.nextFloat() * Mth.TWO_PI;
		double r = radius();
		this.x = this.prevX = orb.getX();
		this.y = this.prevY = orb.getY() + r;
		this.z = this.prevZ = orb.getZ();

		Vec3 d = orb.getDeltaMovement();
		boolean fresh = orb.tickCount < 4 && (d.y > 0.02 || d.horizontalDistanceSqr() > 0.0004);
		if (fresh) {
			this.vy = Math.min(0.34, Math.max(d.y, 0.16) + 0.06 + random.nextDouble() * 0.06);
			this.spin = (random.nextFloat() - 0.5f) * 0.5f;
			this.squash = this.prevSquash = 1.25f;
		}
	}

	private static double radius() {
		return RADIUS_PER_SCALE * XpFlowConfig.get().orbScale;
	}

	void tick(ClientLevel level, ExperienceOrb orb) {
		XpFlowConfig config = XpFlowConfig.get();
		this.prevX = this.x;
		this.prevY = this.y;
		this.prevZ = this.z;
		this.prevSquash = this.squash;
		this.prevRoll = this.roll;

		double r = radius();
		this.x = orb.getX();
		this.z = orb.getZ();
		double targetY = orb.getY() + r;

		if (!config.physics || Math.abs(targetY - this.y) > 2.5) {
			this.y = targetY;
			this.vy = 0.0;
			this.grounded = true;
			this.squash = 1.0f;
			this.squashVel = 0.0f;
			updateRoll(r);
			return;
		}

		double lift = targetY - this.y;
		if (lift > 0.03) {
			// The real orb is above us (pulled towards the player or stepped up): catch up smoothly.
			this.y += lift * 0.55;
			this.vy = Math.max(orb.getDeltaMovement().y, 0.0);
			this.grounded = false;
		} else {
			this.vy = (this.vy - GRAVITY) * DRAG;
			AABB box = new AABB(this.x - r, this.y - r, this.z - r, this.x + r, this.y + r, this.z + r);
			Vec3 wanted = new Vec3(0.0, this.vy, 0.0);
			Vec3 moved = Entity.collideBoundingBox(orb, wanted, box, level, List.of());
			this.y += moved.y;

			boolean hit = Math.abs(moved.y - wanted.y) > 1.0E-6;
			if (hit && this.vy < 0.0) {
				double impact = -this.vy;
				if (impact > MIN_BOUNCE_SPEED) {
					this.vy = impact * config.bounciness;
					this.grounded = false;
					this.squash = 1.0f - (float) Math.clamp(impact * 2.4, 0.08, 0.42);
					this.squashVel = 0.0f;
					this.spin = (float) (this.spin * 0.6 + (Math.random() - 0.5) * impact * 1.5);
				} else {
					this.vy = 0.0;
					this.grounded = true;
				}
			} else if (hit) {
				this.vy = 0.0;
			} else {
				this.grounded = false;
			}
		}

		float targetSquash = this.grounded ? 1.0f : 1.0f + (float) Math.clamp(Math.abs(this.vy) * 0.8, 0.0, 0.18);
		this.squashVel = (this.squashVel + (targetSquash - this.squash) * 0.42f) * 0.68f;
		this.squash = Math.clamp(this.squash + this.squashVel, 0.5f, 1.35f);

		updateRoll(r);
	}

	private void updateRoll(double r) {
		double dx = this.x - this.prevX;
		double dz = this.z - this.prevZ;
		double horizontal = Math.sqrt(dx * dx + dz * dz);
		if (this.grounded && horizontal > 1.0E-4) {
			this.spin = (float) (horizontal / Math.max(0.02, r)) * (dx + dz >= 0.0 ? 1.0f : -1.0f) * 0.5f;
		} else if (this.grounded) {
			this.spin *= 0.8f;
		} else {
			this.spin *= 0.97f;
		}
		this.roll += this.spin;
	}

	public double renderX(float pt) {
		return Mth.lerp(pt, this.prevX, this.x);
	}

	public double renderY(float pt) {
		return Mth.lerp(pt, this.prevY, this.y);
	}

	public double renderZ(float pt) {
		return Mth.lerp(pt, this.prevZ, this.z);
	}

	public float renderSquash(float pt) {
		return Mth.lerp(pt, this.prevSquash, this.squash);
	}

	public float renderRoll(float pt) {
		return Mth.lerp(pt, this.prevRoll, this.roll);
	}
}
