package dev.xpflow.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public final class XpFlowConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("xpflow.json");

	private static XpFlowConfig instance = new XpFlowConfig();

	public boolean enabled = true;
	public boolean physics = true;
	public boolean barSound = true;
	public float bounciness = 0.5f;
	public float orbScale = 0.7f;
	public float flightTime = 0.55f;
	public float waveStrength = 1.0f;

	public static XpFlowConfig get() {
		return instance;
	}

	public static void load() {
		if (Files.exists(PATH)) {
			try (Reader reader = Files.newBufferedReader(PATH)) {
				XpFlowConfig loaded = GSON.fromJson(reader, XpFlowConfig.class);
				if (loaded != null) {
					instance = loaded;
				}
			} catch (Exception ignored) {
				instance = new XpFlowConfig();
			}
		}
		instance.sanitize();
		save();
	}

	public static void save() {
		try {
			Files.createDirectories(PATH.getParent());
			try (Writer writer = Files.newBufferedWriter(PATH)) {
				GSON.toJson(instance, writer);
			}
		} catch (Exception ignored) {
		}
	}

	public static void reset() {
		instance = new XpFlowConfig();
		save();
	}

	private void sanitize() {
		bounciness = Math.clamp(bounciness, 0.1f, 0.85f);
		orbScale = Math.clamp(orbScale, 0.3f, 1.5f);
		flightTime = Math.clamp(flightTime, 0.25f, 1.2f);
		waveStrength = Math.clamp(waveStrength, 0.0f, 2.0f);
	}
}
