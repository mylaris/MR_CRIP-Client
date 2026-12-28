package com.mrcrip.client.ui;

import com.mrcrip.client.MrCripClient;
import com.mrcrip.client.config.ModConfig;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public class MrCripConfigScreen extends Screen {
	private static final int BUTTON_WIDTH = 220;
	private static final int BUTTON_HEIGHT = 20;
	private static final int ROW_SPACING = 24;

	private final Screen parent;
	private final ModConfig config;

	public MrCripConfigScreen(Screen parent) {
		super(Component.translatable("screen.mr_crip_client.config.title"));
		this.parent = parent;
		this.config = MrCripClient.getConfig();
	}

	@Override
	protected void init() {
		int centerX = (width - BUTTON_WIDTH) / 2;
		int startY = height / 2 - 42;

		int titleWidth = font.width(title);
		addRenderableWidget(new StringWidget(
				(width - titleWidth) / 2,
				Math.max(20, startY - 36),
				titleWidth,
				font.lineHeight,
				title,
				font
		));

		addRenderableWidget(CycleButton.onOffBuilder(config.discordRpcEnabled)
				.create(
						centerX,
						startY,
						BUTTON_WIDTH,
						BUTTON_HEIGHT,
						Component.translatable("option.mr_crip_client.discord_rpc"),
						(button, value) -> config.discordRpcEnabled = value
				));

		addRenderableWidget(CycleButton.onOffBuilder(config.showGameVersion)
				.create(
						centerX,
						startY + ROW_SPACING,
						BUTTON_WIDTH,
						BUTTON_HEIGHT,
						Component.translatable("option.mr_crip_client.show_game_version"),
						(button, value) -> config.showGameVersion = value
				));

		addRenderableWidget(CycleButton.onOffBuilder(config.showServerIp)
				.create(
						centerX,
						startY + ROW_SPACING * 2,
						BUTTON_WIDTH,
						BUTTON_HEIGHT,
						Component.translatable("option.mr_crip_client.show_server_ip"),
						(button, value) -> config.showServerIp = value
				));

		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
				.bounds(centerX, startY + ROW_SPACING * 3 + 12, BUTTON_WIDTH, BUTTON_HEIGHT)
				.build());
	}

	@Override
	public void onClose() {
		config.save();
		MrCripClient.refreshPresence();
		ScreenOpener.open(minecraft, parent);
	}
}
