package com.reystin.ninelives.client.ui;

import com.reystin.ninelives.client.ClientNet;
import com.reystin.ninelives.net.PayloadTypes;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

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

	/** Выбрать активный бейдж для Tab ("" = скрыть). */
	public static void selectBadge(String badgeId) {
		if (!ClientPlayNetworking.canSend(PayloadTypes.SelectBadgePayload.TYPE)) return;
		ClientPlayNetworking.send(new PayloadTypes.SelectBadgePayload(badgeId == null ? "" : badgeId));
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
