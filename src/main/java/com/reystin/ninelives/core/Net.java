package com.reystin.ninelives.core;

import com.reystin.ninelives.advancement.AdvancementCounter;
import com.reystin.ninelives.net.PayloadTypes;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Сетевой слой серверной части: регистрация кодеков (на обеих сторонах) и
 * отправка только тем клиентам, у которых есть мод.
 */
public final class Net {
	private Net() {
	}

	/** Регистрация payload-типов. Вызывается в общем инициализаторе — кодеки нужны обеим сторонам. */
	public static void registerTypes() {
		// C2S
		PayloadTypeRegistry.serverboundPlay().register(PayloadTypes.HelloPayload.TYPE, PayloadTypes.HelloPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(PayloadTypes.OpenScreenPayload.TYPE, PayloadTypes.OpenScreenPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(PayloadTypes.GivePayload.TYPE, PayloadTypes.GivePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(PayloadTypes.ModeSelectPayload.TYPE, PayloadTypes.ModeSelectPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(PayloadTypes.SelectBadgePayload.TYPE, PayloadTypes.SelectBadgePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(PayloadTypes.SetBadgeStylePayload.TYPE, PayloadTypes.SetBadgeStylePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(PayloadTypes.CompletionChoicePayload.TYPE, PayloadTypes.CompletionChoicePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(PayloadTypes.DatapackInstallPayload.TYPE, PayloadTypes.DatapackInstallPayload.CODEC);
		// S2C
		PayloadTypeRegistry.clientboundPlay().register(PayloadTypes.SyncPayload.TYPE, PayloadTypes.SyncPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PayloadTypes.ScreenDataPayload.TYPE, PayloadTypes.ScreenDataPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PayloadTypes.LifeEventPayload.TYPE, PayloadTypes.LifeEventPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PayloadTypes.TransferFxPayload.TYPE, PayloadTypes.TransferFxPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PayloadTypes.DownloadProgressPayload.TYPE, PayloadTypes.DownloadProgressPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PayloadTypes.ModePromptPayload.TYPE, PayloadTypes.ModePromptPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PayloadTypes.BadgesSyncPayload.TYPE, PayloadTypes.BadgesSyncPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PayloadTypes.CompletionPromptPayload.TYPE, PayloadTypes.CompletionPromptPayload.CODEC);
	}

	/** У клиента игрока есть мод (handshake получен)? */
	public static boolean isModded(ServerPlayer player) {
		if (player == null) return false;
		Boolean modded = player.getAttached(Attachments.MODDED_CLIENT);
		return modded != null && modded;
	}

	/** Отправка payload игроку с модом; ванильному клиенту ничего не шлём. */
	public static void sendIfModded(ServerPlayer player, CustomPacketPayload payload) {
		if (player != null && isModded(player)) {
			ServerPlayNetworking.send(player, payload);
		}
	}

	/** Полная синхронизация данных игрока его клиенту (если у него есть мод). */
	public static void syncTo(ServerPlayer player) {
		sendIfModded(player, ServerMessages.buildSync(player));
	}

	/** Сборка пакета бейджей и стилей 3D-бейджей всех игроков + списка хард/супер-челленджей. */
	public static PayloadTypes.BadgesSyncPayload buildBadgesSync(MinecraftServer server) {
		Map<UUID, String> badges = new HashMap<>();
		Map<UUID, Integer> states = new HashMap<>();
		Map<UUID, BadgeStyle> styles = new HashMap<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			PlayerData data = p.getAttached(Attachments.PLAYER_DATA);
			if (data == null) continue;
			states.put(p.getUUID(), data.completion().wireId);
			if (data.completion() != CompletionState.OPTED_OUT
					&& data.activeBadge() != null && !data.activeBadge().isEmpty()) {
				badges.put(p.getUUID(), data.activeBadge());
				styles.put(p.getUUID(), data.badgeStyle() == null ? BadgeStyle.DEFAULT : data.badgeStyle().sanitized());
			}
		}
		Set<String> hardIds = AdvancementCounter.collectHardIds(server);
		return new PayloadTypes.BadgesSyncPayload(badges, states, hardIds, styles);
	}

	public static void sendBadgesTo(ServerPlayer player) {
		if (player == null || !isModded(player)) return;
		var server = com.reystin.ninelives.NineLives.serverOf(player);
		if (server != null) {
			sendIfModded(player, buildBadgesSync(server));
		}
	}

	public static void broadcastBadges(MinecraftServer server) {
		if (server == null) return;
		var payload = buildBadgesSync(server);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			sendIfModded(p, payload);
		}
	}
}
