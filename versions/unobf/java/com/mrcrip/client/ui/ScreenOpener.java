package com.mrcrip.client.ui;

import com.mrcrip.client.MrCripClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

import java.lang.reflect.Method;

final class ScreenOpener {
	private ScreenOpener() {
	}

	static void open(Minecraft minecraft, Screen screen) {
		try {
			// Minecraft 26.2+ moved setScreen from Minecraft to Minecraft.gui
			if (minecraft.gui != null) {
				try {
					Method guiSetScreen = minecraft.gui.getClass().getMethod("setScreen", Screen.class);
					guiSetScreen.invoke(minecraft.gui, screen);
					return;
				} catch (NoSuchMethodException ignored) {
					// Fall back to Minecraft#setScreen on 26.1 - 26.1.2
				}
			}
			Method minecraftSetScreen = minecraft.getClass().getMethod("setScreen", Screen.class);
			minecraftSetScreen.invoke(minecraft, screen);
		} catch (ReflectiveOperationException e) {
			MrCripClient.LOGGER.warn("Failed to open screen {}: {}", screen, e.getMessage());
		}
	}
}
