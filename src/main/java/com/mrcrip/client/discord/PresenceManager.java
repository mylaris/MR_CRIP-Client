package com.mrcrip.client.discord;

import com.mrcrip.client.config.ModConfig;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

import java.util.Objects;

public class PresenceManager {
	private static final String STATE_MAIN_MENU = "В главном меню";
	private static final String STATE_SINGLEPLAYER = "Одиночная игра";
	private static final String STATE_MULTIPLAYER_HIDDEN = "В мультиплеере";

	private final DiscordIpcClient ipcClient;
	private final ModConfig config;

	private boolean inWorld;
	private boolean hasLastPayload;
	private boolean lastEnabled;
	private String lastDetails;
	private String lastState;

	public PresenceManager(ModConfig config) {
		this.ipcClient = new DiscordIpcClient();
		this.config = config;
	}

	public void updateForMainMenu() {
		inWorld = false;
		apply(computeDetails(), STATE_MAIN_MENU);
	}

	public void updateForCurrentWorld(Minecraft client) {
		inWorld = true;
		apply(computeDetails(), computeWorldState(client));
	}

	public void refresh(Minecraft client) {
		if (!config.discordRpcEnabled) {
			apply(null, null);
			return;
		}
		if (inWorld && client != null) {
			apply(computeDetails(), computeWorldState(client));
		} else {
			apply(computeDetails(), STATE_MAIN_MENU);
		}
	}

	public void shutdown() {
		ipcClient.shutdown();
	}

	private String computeDetails() {
		if (!config.showGameVersion) {
			return null;
		}
		return SharedConstants.getCurrentVersion().name();
	}

	private String computeWorldState(Minecraft client) {
		if (client.isLocalServer() || client.getSingleplayerServer() != null) {
			return STATE_SINGLEPLAYER;
		}
		if (!config.showServerIp) {
			return STATE_MULTIPLAYER_HIDDEN;
		}
		ServerData server = client.getCurrentServer();
		if (server != null && server.ip != null && !server.ip.isBlank()) {
			return server.ip;
		}
		return STATE_MULTIPLAYER_HIDDEN;
	}

	private void apply(String details, String state) {
		boolean enabled = config.discordRpcEnabled;
		String effectiveDetails = enabled ? details : null;
		String effectiveState = enabled ? state : null;

		if (hasLastPayload
				&& lastEnabled == enabled
				&& Objects.equals(lastDetails, effectiveDetails)
				&& Objects.equals(lastState, effectiveState)) {
			return;
		}

		hasLastPayload = true;
		lastEnabled = enabled;
		lastDetails = effectiveDetails;
		lastState = effectiveState;

		if (!enabled) {
			ipcClient.clearActivity();
		} else {
			ipcClient.updateActivity(effectiveDetails, effectiveState);
		}
	}
}
