package dev.xpflow.hud;

import dev.xpflow.config.XpFlowConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Handles smooth flight of picked-up XP orbs straight into the live filling tip of the XP bar,
 * plus a smooth wave fill animation on top of the active resource pack's XP bar sprites.
 */
public final class XpFlowHud {
	private static final int BAR_WIDTH = 182;
	private static final int BAR_HEIGHT = 5;
	private static final int BAR_MARGIN_BOTTOM = 29; // 24 + 5 from ContextualBar.top()

	private static final Identifier VANILLA_BG_SPRITE = Identifier.withDefaultNamespace("hud/experience_bar_background");
	private static final Identifier VANILLA_PROGRESS_SPRITE = Identifier.withDefaultNamespace("hud/experience_bar_progress");
	private static final Identifier EXPERIENCE_ORB_TEX = Identifier.withDefaultNamespace("textures/entity/experience/experience_orb.png");

	private static final List<FlyingOrb> FLYING_ORBS = new ArrayList<>();
	private static final List<WavePulse> PULSES = new ArrayList<>();
	private static final Random RANDOM = new Random();

	private static boolean initialized;
	private static double visualValue;   // continuous: level + progress shown on screen
	private static double unlockedValue; // continuous value unlocked by orbs that have reached the bar
	private static double targetValue;   // authoritative server level + progress
	private static int targetLevel;
	private static double pendingGain;
	private static long lastServerGainNanos;

	private static long lastFrameNanos = System.nanoTime();
	private static float timeSec;
	private static float wavePhase;
	private static float waveEnergy;
	private static float levelUpGlow;
	private static float levelBounce;
	private static float levelBounceVel;

	private XpFlowHud() {
	}

	public static void reset() {
		FLYING_ORBS.clear();
		PULSES.clear();
		initialized = false;
		visualValue = 0.0;
		unlockedValue = 0.0;
		targetValue = 0.0;
		targetLevel = 0;
		pendingGain = 0.0;
		waveEnergy = 0.0f;
		levelUpGlow = 0.0f;
		levelBounce = 0.0f;
		levelBounceVel = 0.0f;
	}

	public static void onServerXpUpdate(float progress, int level) {
		long now = System.nanoTime();
		double next = level + Math.clamp(progress, 0.0f, 0.9999f);

		if (!initialized) {
			initialized = true;
			visualValue = unlockedValue = targetValue = next;
			targetLevel = level;
			return;
		}

		double delta = next - targetValue;
		targetValue = next;
		targetLevel = level;

		if (!XpFlowConfig.get().enabled) {
			visualValue = unlockedValue = next;
			pendingGain = 0.0;
			return;
		}

		if (delta > 0.0001) {
			pendingGain += delta;
			lastServerGainNanos = now;
		} else if (delta < -0.0001) {
			if (level == 0 && progress <= 0.001f) {
				FLYING_ORBS.clear();
				PULSES.clear();
				pendingGain = 0.0;
				visualValue = unlockedValue = 0.0;
			} else {
				pendingGain = 0.0;
				unlockedValue = Math.min(unlockedValue, next);
			}
		}
	}

	private static void syncFromPlayer(LocalPlayer player) {
		if (player == null) {
			return;
		}
		double current = player.experienceLevel + Math.clamp(player.experienceProgress, 0.0f, 0.9999f);
		if (!initialized) {
			initialized = true;
			visualValue = unlockedValue = targetValue = current;
			targetLevel = player.experienceLevel;
			return;
		}
		if (Math.abs(current - targetValue) > 0.0005 || player.experienceLevel != targetLevel) {
			onServerXpUpdate(player.experienceProgress, player.experienceLevel);
		}
	}

	public static void launchOrb(Vec3 worldPos, int xpValue, int icon, float ageInTicks) {
		XpFlowConfig config = XpFlowConfig.get();
		if (!config.enabled) {
			return;
		}

		Minecraft client = Minecraft.getInstance();
		int guiW = client.getWindow().getGuiScaledWidth();
		int guiH = client.getWindow().getGuiScaledHeight();

		if (FLYING_ORBS.size() >= 32) {
			FlyingOrb last = FLYING_ORBS.get(FLYING_ORBS.size() - 1);
			last.xpValue += Math.max(1, xpValue);
			return;
		}

		Projected proj = projectWorldToScreen(worldPos, guiW, guiH);
		float startX;
		float startY;
		float baseSize;
		boolean behind = proj == null;
		if (proj != null) {
			startX = proj.x;
			startY = proj.y;
			baseSize = Math.clamp(proj.scale * 0.28f * config.orbScale, 5.0f, 11.5f);
		} else {
			startX = guiW * (0.36f + RANDOM.nextFloat() * 0.28f);
			startY = guiH * (0.62f + RANDOM.nextFloat() * 0.12f);
			baseSize = 7.0f * config.orbScale;
		}

		float duration = Math.clamp(config.flightTime + (RANDOM.nextFloat() - 0.5f) * 0.12f, 0.22f, 1.35f);
		float side = startX < guiW * 0.5f ? -1.0f : 1.0f;
		float arcX = side * (16.0f + RANDOM.nextFloat() * 34.0f) + (RANDOM.nextFloat() - 0.5f) * 18.0f;
		float arcY = -(24.0f + RANDOM.nextFloat() * 36.0f);

		FLYING_ORBS.add(new FlyingOrb(
				worldPos,
				startX,
				startY,
				behind,
				System.nanoTime(),
				duration,
				Math.max(1, xpValue),
				Math.clamp(icon, 0, 10),
				ageInTicks,
				baseSize,
				arcX,
				arcY
		));
	}

	public static int getDisplayLevel(int serverLevel) {
		if (!XpFlowConfig.get().enabled || !initialized) {
			return serverLevel;
		}
		return (int) Math.floor(Math.max(0.0, visualValue) + 1.0E-5);
	}

	public static void updateFrame(int guiWidth, int guiHeight) {
		long now = System.nanoTime();
		float dt = Math.clamp((now - lastFrameNanos) / 1.0E9f, 0.001f, 0.05f);
		lastFrameNanos = now;

		timeSec += dt;
		wavePhase += dt * (4.6f + waveEnergy * 6.5f);

		Minecraft client = Minecraft.getInstance();
		syncFromPlayer(client.player);

		int barLeft = (guiWidth - BAR_WIDTH) / 2;
		int barTop = guiHeight - BAR_MARGIN_BOTTOM;

		// Release server XP gain even if no orb entity was caught (e.g. /xp command or furnace)
		if (FLYING_ORBS.isEmpty() && pendingGain > 0.0001) {
			float sinceGain = (now - lastServerGainNanos) / 1.0E9f;
			if (sinceGain > 0.10f) {
				unlockedValue = Math.min(targetValue, unlockedValue + pendingGain);
				pendingGain = 0.0;
				waveEnergy = Math.min(1.5f, waveEnergy + 0.65f);
				float tip = Math.clamp((float) (visualValue - Math.floor(visualValue)), 0.0f, 1.0f);
				PULSES.add(new WavePulse(tip, 0.48f, 0.8f));
			}
		}

		// Advance flying orbs toward the live tip of the XP bar
		Iterator<FlyingOrb> it = FLYING_ORBS.iterator();
		while (it.hasNext()) {
			FlyingOrb orb = it.next();
			float rawT = (now - orb.startNanos) / (orb.durationSec * 1.0E9f);
			if (rawT >= 1.0f) {
				onOrbEnteredBar(orb, client);
				it.remove();
				continue;
			}

			// Gently follow the 3D anchor early in flight so camera movement feels seamless
			if (!orb.wasBehind && rawT < 0.35f) {
				Projected proj = projectWorldToScreen(orb.startWorld, guiWidth, guiHeight);
				if (proj != null) {
					float follow = (1.0f - rawT / 0.35f) * 0.4f;
					orb.startX = Mth.lerp(follow, orb.startX, proj.x);
					orb.startY = Mth.lerp(follow, orb.startY, proj.y);
				}
			}

			float progress = Math.clamp((float) (visualValue - Math.floor(visualValue)), 0.0f, 1.0f);
			float targetX = barLeft + Math.clamp(progress * BAR_WIDTH, 2.0f, BAR_WIDTH - 2.0f);
			float targetY = barTop + BAR_HEIGHT * 0.5f;

			float t = easeInOutCubic(Math.clamp(rawT, 0.0f, 1.0f));
			float inv = 1.0f - t;

			float p0x = orb.startX;
			float p0y = orb.startY;
			float p1x = Mth.lerp(0.32f, p0x, targetX) + orb.arcX;
			float p1y = Mth.lerp(0.32f, p0y, targetY) + orb.arcY;
			float p2x = Mth.lerp(0.84f, p0x, targetX) + orb.arcX * 0.2f;
			float p2y = Math.min(targetY - 18.0f, Mth.lerp(0.82f, p0y, targetY) - 12.0f);

			float nx = inv * inv * inv * p0x
					+ 3.0f * inv * inv * t * p1x
					+ 3.0f * inv * t * t * p2x
					+ t * t * t * targetX;
			float ny = inv * inv * inv * p0y
					+ 3.0f * inv * inv * t * p1y
					+ 3.0f * inv * t * t * p2y
					+ t * t * t * targetY;

			float dx = nx - orb.curX;
			float dy = ny - orb.curY;
			if (dx * dx + dy * dy > 0.001f) {
				orb.velAngle = (float) Math.atan2(dy, dx);
			}
			orb.curX = nx;
			orb.curY = ny;

			// Gently tuck and absorb into the bar at the very end without harsh popping
			float absorb = Math.clamp((rawT - 0.76f) / 0.24f, 0.0f, 1.0f);
			float lift = 1.0f + 0.14f * Mth.sin(Math.clamp(rawT, 0.0f, 1.0f) * Mth.PI);
			orb.curStretch = 1.0f + absorb * 0.75f;
			orb.curSize = orb.baseSize * lift * Mth.lerp(absorb * absorb, 1.0f, 0.32f);
			orb.curAlpha = 1.0f - absorb * absorb * 0.65f;
			orb.ageInTicks += dt * 20.0f;

			orb.trail.add(new TrailSample(orb.curX, orb.curY, orb.curSize * 0.78f));
			while (orb.trail.size() > 9) {
				orb.trail.remove(0);
			}
		}

		if (FLYING_ORBS.isEmpty() && unlockedValue < targetValue && pendingGain <= 0.0001) {
			unlockedValue = targetValue;
		}

		// Smoothly slide visualValue toward unlockedValue so the bar fills like a flowing wave
		double diff = unlockedValue - visualValue;
		if (Math.abs(diff) < 0.0002) {
			visualValue = unlockedValue;
		} else if (diff > 0.0) {
			double speed = Math.max(0.24, diff * 4.8);
			double step = Math.min(diff, speed * dt);
			int prevLvl = (int) Math.floor(visualValue + 1.0E-5);
			visualValue += step;
			int newLvl = (int) Math.floor(visualValue + 1.0E-5);
			waveEnergy = Math.min(1.8f, waveEnergy + (float) (step * 4.0));
			if (newLvl > prevLvl) {
				triggerLevelUp();
			}
		} else {
			double speed = Math.max(0.75, Math.abs(diff) * 7.2);
			visualValue = Math.max(unlockedValue, visualValue - speed * dt);
		}

		// Update propagating wave pulses along the bar
		Iterator<WavePulse> pit = PULSES.iterator();
		while (pit.hasNext()) {
			WavePulse p = pit.next();
			p.age += dt;
			if (p.age >= p.duration) {
				pit.remove();
			}
		}

		waveEnergy = Math.max(0.0f, waveEnergy - dt * 1.45f);
		levelUpGlow = Math.max(0.0f, levelUpGlow - dt * 1.15f);

		// Spring animation for level number on level-up
		float force = -levelBounce * 120.0f;
		levelBounceVel = (levelBounceVel + force * dt) * (float) Math.pow(0.07, dt);
		levelBounce += levelBounceVel * dt;
		if (Math.abs(levelBounce) < 0.002f && Math.abs(levelBounceVel) < 0.02f) {
			levelBounce = 0.0f;
			levelBounceVel = 0.0f;
		}
	}

	private static void onOrbEnteredBar(FlyingOrb orb, Minecraft client) {
		int remaining = Math.max(1, FLYING_ORBS.size());
		double release;
		if (remaining == 1) {
			release = Math.max(0.0, targetValue - unlockedValue);
			pendingGain = 0.0;
		} else {
			double available = Math.max(0.0, targetValue - unlockedValue);
			double totalPendingXp = 0.0;
			for (FlyingOrb f : FLYING_ORBS) {
				totalPendingXp += f.xpValue;
			}
			double share = totalPendingXp > 0.0 ? (orb.xpValue / totalPendingXp) : (1.0 / remaining);
			release = available * share;
			pendingGain = Math.max(0.0, pendingGain - release);
		}
		unlockedValue = Math.min(targetValue, unlockedValue + release);

		float tip = Math.clamp((float) (visualValue - Math.floor(visualValue)), 0.0f, 1.0f);
		float strength = Math.clamp(0.75f + orb.xpValue * 0.03f, 0.75f, 1.35f);
		waveEnergy = Math.min(1.8f, waveEnergy + 0.65f);
		PULSES.add(new WavePulse(tip, 0.55f, strength));
		while (PULSES.size() > 10) {
			PULSES.remove(0);
		}

		if (XpFlowConfig.get().barSound && client.getSoundManager() != null) {
			float pitch = 0.78f + RANDOM.nextFloat() * 0.42f + tip * 0.25f;
			client.getSoundManager().play(SimpleSoundInstance.forUI(
					net.minecraft.core.Holder.direct(SoundEvents.EXPERIENCE_ORB_PICKUP), pitch, 0.14f
			));
		}
	}

	private static void triggerLevelUp() {
		levelUpGlow = 1.0f;
		levelBounce = 0.55f;
		levelBounceVel = 3.8f;
		waveEnergy = 1.8f;
		PULSES.add(new WavePulse(0.5f, 0.72f, 1.45f));
	}

	public static void renderXpBar(GuiGraphicsExtractor gui, int left, int top) {
		updateFrame(gui.guiWidth(), gui.guiHeight());

		XpFlowConfig config = XpFlowConfig.get();
		if (!config.enabled) {
			return;
		}

		// Background from active resource pack
		gui.blitSprite(GuiPipeline.TEXTURED, VANILLA_BG_SPRITE, left, top, BAR_WIDTH, BAR_HEIGHT);

		float progress = Math.clamp((float) (visualValue - Math.floor(visualValue)), 0.0f, 1.0f);
		int fillWidth = Math.min(BAR_WIDTH, Math.round(progress * BAR_WIDTH));
		if (fillWidth <= 0) {
			return;
		}

		float waveCfg = config.waveStrength;
		if (waveCfg <= 0.01f || (waveEnergy <= 0.02f && PULSES.isEmpty() && levelUpGlow <= 0.02f)) {
			gui.blitSprite(GuiPipeline.TEXTURED, VANILLA_PROGRESS_SPRITE, BAR_WIDTH, BAR_HEIGHT, 0, 0, left, top, fillWidth, BAR_HEIGHT);
			return;
		}

		// Render the active resource pack's progress sprite in crisp vertical slices with a smooth traveling wave
		int slice = 2;
		for (int dx = 0; dx < fillWidth; dx += slice) {
			int w = Math.min(slice, fillWidth - dx);
			float u = (dx + w * 0.5f) / (float) BAR_WIDTH;

			// Sum traveling wave ripples radiating out from each orb impact point
			float waveLift = 0.0f;
			float sheen = 0.0f;
			for (WavePulse p : PULSES) {
				float pt = p.age / p.duration;
				float radius = pt * 0.85f;
				float dist = Math.abs(u - p.origin);
				float band = Math.abs(dist - radius);
				float envelope = (float) Math.exp(-(band * band) / 0.0045f) * (1.0f - pt) * p.strength;
				waveLift += envelope;
				sheen += envelope * 0.55f;
			}

			// Continuous liquid crest flowing toward the leading tip while filling
			float flow = 0.5f + 0.5f * Mth.sin(u * 16.0f - wavePhase * 1.45f);
			float edgeDist = Math.abs(u - progress);
			float tipGlow = Math.max(0.0f, 1.0f - edgeDist * 14.0f) * Math.clamp(waveEnergy * 0.7f, 0.0f, 1.0f);

			float totalLift = (waveLift * 0.85f + flow * waveEnergy * 0.35f + tipGlow * 0.45f) * waveCfg;
			int yOffset = totalLift > 0.45f ? -1 : 0;

			// Draw the exact slice of the resource pack's experience_bar_progress sprite
			gui.blitSprite(GuiPipeline.TEXTURED, VANILLA_PROGRESS_SPRITE, BAR_WIDTH, BAR_HEIGHT, dx, 0, left + dx, top + yOffset, w, BAR_HEIGHT);

			// Subtle translucent light wave shimmer over the sprite (preserves resource pack colors!)
			float highlight = Math.clamp((sheen + flow * flow * waveEnergy * 0.22f + tipGlow * 0.35f) * waveCfg, 0.0f, 0.55f);
			if (highlight > 0.03f) {
				int alpha = (int) (highlight * 255.0f);
				gui.fill(left + dx, top + yOffset, left + dx + w, top + yOffset + BAR_HEIGHT, (alpha << 24) | 0xFFFFFF);
			}
		}

		// Soft golden sweep across the bar on level up
		if (levelUpGlow > 0.02f) {
			float sweep = 1.0f - levelUpGlow;
			int sx = left + (int) (sweep * BAR_WIDTH);
			int halfSpan = 16;
			int x0 = Math.max(left, sx - halfSpan);
			int x1 = Math.min(left + BAR_WIDTH, sx + halfSpan);
			if (x1 > x0) {
				int a = (int) (levelUpGlow * 105.0f);
				gui.fill(x0, top, x1, top + BAR_HEIGHT, (a << 24) | 0xFFF48C);
			}
		}
	}

	public static void renderExperienceLevel(GuiGraphicsExtractor gui, Font font, int serverLevel) {
		int level = getDisplayLevel(serverLevel);
		if (level <= 0) {
			return;
		}

		Component text = Component.translatable("gui.experience.level", level);
		int textW = font.width(text);
		int cx = gui.guiWidth() / 2;
		int y = gui.guiHeight() - 24 - 9 - 2;

		float scale = 1.0f + Math.max(-0.08f, levelBounce * 0.28f);
		int color = levelUpGlow > 0.05f ? lerpColor(0x80FF20, 0xFFF278, levelUpGlow) : 0xFF80FF20;

		Matrix3x2fStack pose = gui.pose();
		pose.pushMatrix();
		pose.translate(cx, y + 4.5f);
		pose.scale(scale, scale);
		int dx = -textW / 2;
		int dy = -4;

		gui.text(font, text, dx + 1, dy, 0xFF000000, false);
		gui.text(font, text, dx - 1, dy, 0xFF000000, false);
		gui.text(font, text, dx, dy + 1, 0xFF000000, false);
		gui.text(font, text, dx, dy - 1, 0xFF000000, false);
		gui.text(font, text, dx, dy, color, false);
		pose.popMatrix();
	}

	public static void renderOverlay(GuiGraphicsExtractor gui) {
		if (!XpFlowConfig.get().enabled) {
			return;
		}
		if (System.nanoTime() - lastFrameNanos > 8_000_000L) {
			updateFrame(gui.guiWidth(), gui.guiHeight());
		}

		// Render flying XP orbs using the active resource pack's own experience_orb.png atlas
		for (FlyingOrb orb : FLYING_ORBS) {
			int u = (orb.icon % 4) * 16;
			int v = (orb.icon / 4) * 16;

			// Exact vanilla experience orb color oscillation
			float phase = orb.ageInTicks * 0.5f;
			int r = (int) ((Mth.sin(phase) + 1.0f) * 0.5f * 255.0f);
			int g = 255;
			int b = (int) ((Mth.sin(phase + 4.1887903f) + 1.0f) * 0.1f * 255.0f);
			int rgb = (r << 16) | (g << 8) | b;

			// Soft fading afterimage trail using the same orb sprite
			int n = orb.trail.size();
			for (int i = 0; i < n; i++) {
				TrailSample sample = orb.trail.get(i);
				float frac = (i + 1.0f) / (n + 1.0f);
				int trailAlpha = (int) (frac * frac * 115.0f * orb.curAlpha);
				if (trailAlpha <= 4) {
					continue;
				}
				float ts = sample.size * (0.45f + 0.55f * frac);
				drawOrbSprite(gui, u, v, sample.x, sample.y, ts, ts, 0.0f, (trailAlpha << 24) | rgb);
			}

			int mainAlpha = Math.clamp((int) (235.0f * orb.curAlpha), 0, 255);
			float w = orb.curSize * orb.curStretch;
			float h = orb.curSize / (float) Math.sqrt(orb.curStretch);
			drawOrbSprite(gui, u, v, orb.curX, orb.curY, w, h, orb.velAngle, (mainAlpha << 24) | rgb);
		}
	}

	private static void drawOrbSprite(
			GuiGraphicsExtractor gui,
			int u,
			int v,
			float cx,
			float cy,
			float width,
			float height,
			float angleRad,
			int argb
	) {
		if (width <= 0.4f || height <= 0.4f || ((argb >>> 24) & 0xFF) <= 2) {
			return;
		}
		Matrix3x2fStack pose = gui.pose();
		pose.pushMatrix();
		pose.translate(cx, cy);
		if (angleRad != 0.0f) {
			pose.rotate(angleRad);
		}
		pose.scale(width / 16.0f, height / 16.0f);
		gui.blit(GuiPipeline.TEXTURED, EXPERIENCE_ORB_TEX, -8, -8, (float) u, (float) v, 16, 16, 16, 16, 64, 64, argb);
		pose.popMatrix();
	}

	private static Projected projectWorldToScreen(Vec3 worldPos, int guiWidth, int guiHeight) {
		Minecraft client = Minecraft.getInstance();
		if (client.gameRenderer == null || client.gameRenderer.gameRenderState() == null) {
			return null;
		}
		CameraRenderState cam = client.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
		if (cam == null || !cam.initialized || cam.pos == null || cam.viewRotationMatrix == null || cam.projectionMatrix == null) {
			return null;
		}

		float relX = (float) (worldPos.x - cam.pos.x);
		float relY = (float) (worldPos.y - cam.pos.y);
		float relZ = (float) (worldPos.z - cam.pos.z);

		Vector4f clip = new Vector4f(relX, relY, relZ, 1.0f);
		Matrix4f viewProj = new Matrix4f(cam.projectionMatrix).mul(cam.viewRotationMatrix);
		viewProj.transform(clip);

		if (clip.w <= 0.05f) {
			return null;
		}
		float ndcX = clip.x / clip.w;
		float ndcY = clip.y / clip.w;
		float screenX = (ndcX * 0.5f + 0.5f) * guiWidth;
		float screenY = (-ndcY * 0.5f + 0.5f) * guiHeight;
		float scale = (guiHeight * 0.5f) / Math.max(0.25f, clip.w);
		return new Projected(screenX, screenY, scale);
	}

	private static float easeInOutCubic(float t) {
		return t < 0.5f ? 4.0f * t * t * t : 1.0f - (float) Math.pow(-2.0f * t + 2.0f, 3.0) * 0.5f;
	}

	private static int lerpColor(int rgbA, int rgbB, float t) {
		float k = Math.clamp(t, 0.0f, 1.0f);
		int r = (int) Mth.lerp(k, (rgbA >> 16) & 0xFF, (rgbB >> 16) & 0xFF);
		int g = (int) Mth.lerp(k, (rgbA >> 8) & 0xFF, (rgbB >> 8) & 0xFF);
		int b = (int) Mth.lerp(k, rgbA & 0xFF, rgbB & 0xFF);
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	private record Projected(float x, float y, float scale) {
	}

	private record TrailSample(float x, float y, float size) {
	}

	private static final class WavePulse {
		final float origin;
		final float duration;
		final float strength;
		float age;

		WavePulse(float origin, float duration, float strength) {
			this.origin = origin;
			this.duration = duration;
			this.strength = strength;
		}
	}

	private static final class FlyingOrb {
		final Vec3 startWorld;
		float startX;
		float startY;
		final boolean wasBehind;
		final long startNanos;
		final float durationSec;
		int xpValue;
		final int icon;
		float ageInTicks;
		final float baseSize;
		final float arcX;
		final float arcY;
		float curX;
		float curY;
		float curSize;
		float curStretch = 1.0f;
		float curAlpha = 1.0f;
		float velAngle;
		final List<TrailSample> trail = new ArrayList<>();

		FlyingOrb(
				Vec3 startWorld, float startX, float startY, boolean wasBehind,
				long startNanos, float durationSec, int xpValue, int icon,
				float ageInTicks, float baseSize, float arcX, float arcY
		) {
			this.startWorld = startWorld;
			this.startX = startX;
			this.startY = startY;
			this.wasBehind = wasBehind;
			this.startNanos = startNanos;
			this.durationSec = durationSec;
			this.xpValue = xpValue;
			this.icon = icon;
			this.ageInTicks = ageInTicks;
			this.baseSize = baseSize;
			this.arcX = arcX;
			this.arcY = arcY;
			this.curX = startX;
			this.curY = startY;
			this.curSize = baseSize;
		}
	}
}
