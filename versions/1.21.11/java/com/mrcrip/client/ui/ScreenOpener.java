package com.mrcrip.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

final class ScreenOpener {
	private ScreenOpener() {
	}

	static void open(Minecraft minecraft, Screen screen) {
		minecraft.setScreen(screen);
	}
}
