package com.mrcrip.client;

import com.mrcrip.client.config.ModConfig;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MrCripClient implements ClientModInitializer {
	public static final String MOD_ID = "mr_crip_client";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static ModConfig config;

	@Override
	public void onInitializeClient() {
		config = ModConfig.load();
		LOGGER.info("MR_CRIP Client initialized");
	}

	public static ModConfig getConfig() {
		if (config == null) {
			config = ModConfig.load();
		}
		return config;
	}
}
