package dev.xpflow.world;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

public final class OrbBodies {
	private static final Map<Integer, OrbBody> BODIES = new HashMap<>();
	private static final Random RANDOM = new Random();
	private static long stamp;

	private OrbBodies() {
	}

	public static OrbBody get(ExperienceOrb orb) {
		return BODIES.computeIfAbsent(orb.getId(), id -> new OrbBody(orb, RANDOM));
	}

	public static OrbBody peek(int entityId) {
		return BODIES.get(entityId);
	}

	public static void tick(Minecraft client) {
		ClientLevel level = client.level;
		if (level == null) {
			BODIES.clear();
			return;
		}
		stamp++;
		for (Entity entity : level.entitiesForRendering()) {
			if (entity instanceof ExperienceOrb orb && !orb.isRemoved()) {
				OrbBody body = get(orb);
				body.tick(level, orb);
				body.seenStamp = stamp;
			}
		}
		BODIES.values().removeIf(body -> body.seenStamp != stamp);
	}

	public static void clear() {
		BODIES.clear();
	}
}
