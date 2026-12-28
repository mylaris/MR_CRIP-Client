package com.mrcrip.client;

import com.mrcrip.client.config.ModConfig;
import com.mrcrip.client.discord.PresenceManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MrCripClient implements ClientModInitializer {
	public static final String MOD_ID = "mr_crip_client";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static ModConfig config;
	private static PresenceManager presenceManager;

	@Override
	public void onInitializeClient() {
		config = ModConfig.load();
		presenceManager = new PresenceManager(config);

		ClientLifecycleEvents.CLIENT_STARTED.register(client -> presenceManager.updateForMainMenu());
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> presenceManager.updateForCurrentWorld(client));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> presenceManager.updateForMainMenu());
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> presenceManager.shutdown());

		LOGGER.info("MR_CRIP Client initialized");
	}

	public static ModConfig getConfig() {
		if (config == null) {
			config = ModConfig.load();
		}
		return config;
	}

	public static void refreshPresence() {
		if (presenceManager != null) {
			presenceManager.refresh(Minecraft.getInstance());
		}
	}
}
