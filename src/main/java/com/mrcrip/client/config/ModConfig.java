package com.mrcrip.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.mrcrip.client.MrCripClient;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class ModConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("mr_crip_client.json");

	public boolean discordRpcEnabled = true;
	public boolean showGameVersion = true;
	public boolean showServerIp = true;

	public static ModConfig load() {
		if (!Files.exists(CONFIG_PATH)) {
			ModConfig config = new ModConfig();
			config.save();
			return config;
		}

		try {
			String json = Files.readString(CONFIG_PATH, StandardCharsets.UTF_8);
			ModConfig config = GSON.fromJson(json, ModConfig.class);
			if (config == null) {
				config = new ModConfig();
				config.save();
			}
			return config;
		} catch (IOException | JsonParseException e) {
			MrCripClient.LOGGER.warn("Failed to read config {}, using defaults: {}", CONFIG_PATH, e.getMessage());
			return new ModConfig();
		}
	}

	public void save() {
		try {
			Files.createDirectories(CONFIG_PATH.getParent());
			Files.writeString(CONFIG_PATH, GSON.toJson(this), StandardCharsets.UTF_8);
		} catch (IOException e) {
			MrCripClient.LOGGER.warn("Failed to save config {}: {}", CONFIG_PATH, e.getMessage());
		}
	}
}
