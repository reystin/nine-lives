package com.reystin.ninelives.client;

import com.reystin.ninelives.NineLives;
import com.reystin.ninelives.client.compat.BetterAdvancementsCompat;
import com.reystin.ninelives.client.hud.HudElements;
import com.reystin.ninelives.client.render.OverheadBadgeRenderLayer;
import com.reystin.ninelives.client.ui.InventoryButton;
import com.reystin.ninelives.client.ui.LivesScreen;
import com.reystin.ninelives.config.NLClientConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.resources.Identifier;

/**
 * Полный клиентский интерфейс мода. Отсутствует в серверной сборке: серверный
 * jar не содержит пакет client, поэтому на выделенном сервере этот код
 * никогда не загружается.
 */
public class NineLivesClient implements ClientModInitializer {
	/** Клавиша открытия экрана жизней (настраивается в управлении). */
	public static KeyMapping openScreenKey;

	@Override
	public void onInitializeClient() {
		NLClientConfig.load();

		openScreenKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.ninelives.open",
				com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD,
				com.mojang.blaze3d.platform.InputConstants.KEY_O,
				KeyMapping.Category.register(Identifier.fromNamespaceAndPath(NineLives.MOD_ID, "main"))));

		ClientNet.register();
		HudElements.register();
		BetterAdvancementsCompat.register();
		Showcase.init();

		// 3D-бейджи над/вокруг скинов игроков (регистрируется на обеих моделях скина: wide и slim).
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((entityType, renderer, helper, context) -> {
			if (renderer instanceof AvatarRenderer<?> avatarRenderer) {
				helper.register(new OverheadBadgeRenderLayer(avatarRenderer));
			}
		});

		// Клавиша O: игнорируется, если игрок полностью отключил мод (OPTED_OUT).
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (openScreenKey.consumeClick()) {
				if (!ClientState.isModDisabled()) {
					openLivesScreen();
				}
			}
		});

		// Кнопка в инвентаре (справа сверху; скрыта при OPTED_OUT).
		ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			if (!ClientState.isModDisabled() && screen instanceof InventoryScreen inventoryScreen) {
				InventoryButton.addTo(inventoryScreen, client);
			}
		});

		NineLives.LOGGER.info("[Nine Lives] client initialized");
	}

	/** Открыть экран жизней: сразу показываем окно, данные подтянутся с сервера. */
	public static void openLivesScreen() {
		if (ClientState.isModDisabled()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		ClientNet.requestScreenData();
		mc.gui.setScreen(new LivesScreen());
	}
}
