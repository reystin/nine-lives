package com.reystin.ninelives.client.ui;

import com.reystin.ninelives.client.ClientNet;
import com.reystin.ninelives.client.ClientState;
import com.reystin.ninelives.core.BadgeStyle;
import com.reystin.ninelives.net.PayloadTypes;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

import java.util.UUID;

/**
 * Мостик для отправки C2S-команд с клиентских экранов.
 */
public final class ClientPlayBridge {
	private ClientPlayBridge() {
	}

	/** Передать жизни с экрана. */
	public static void give(UUID target, int amount) {
		if (!ClientPlayNetworking.canSend(PayloadTypes.GivePayload.TYPE)) return;
		ClientPlayNetworking.send(new PayloadTypes.GivePayload(target, amount));
		ClientNet.requestScreenData();
	}

	/** Выбрать активный бейдж для Tab и 3D ("" = скрыть). */
	public static void selectBadge(String badgeId) {
		if (!ClientPlayNetworking.canSend(PayloadTypes.SelectBadgePayload.TYPE)) return;
		ClientPlayNetworking.send(new PayloadTypes.SelectBadgePayload(badgeId == null ? "" : badgeId));
	}

	/** Сохранить и синхронизировать персональный стиль 3D-бейджа игрока. */
	public static void setBadgeStyle(BadgeStyle style) {
		BadgeStyle clean = style == null ? BadgeStyle.DEFAULT : style.sanitized();
		Minecraft mc = Minecraft.getInstance();
		UUID selfId = mc.player != null ? mc.player.getUUID() : null;
		ClientState.applyOptimisticBadgeStyle(selfId, clean);
		if (!ClientPlayNetworking.canSend(PayloadTypes.SetBadgeStylePayload.TYPE)) return;
		ClientPlayNetworking.send(new PayloadTypes.SetBadgeStylePayload(clean));
	}

	/** Отправить выбор при 100%: 0 = простой режим (отключить мод), 1 = Мастер пол-сердца. */
	public static boolean chooseCompletion(int choice) {
		if (!ClientPlayNetworking.canSend(PayloadTypes.CompletionChoicePayload.TYPE)) {
			com.reystin.ninelives.NineLives.LOGGER.warn(
					"[Nine Lives] cannot send CompletionChoicePayload (choice={}): channel unavailable", choice);
			return false;
		}
		ClientPlayNetworking.send(new PayloadTypes.CompletionChoicePayload(choice));
		return true;
	}
}
