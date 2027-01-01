package com.reystin.ninelives.core;

import com.reystin.ninelives.NineLives;
import com.reystin.ninelives.net.PayloadTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/**
 * Серверные сообщения для всех клиентов (в т.ч. ванильных): чат, action bar,
 * title. Текст — translatableWithFallback: клиент с модом показывает перевод
 * из lang-файлов, ванильный — fallback с языком серверного конфига.
 */
public final class ServerMessages {
	private ServerMessages() {
	}

	/** Локализованное сообщение с fallback'ом по серверному конфигу. */
	public static MutableComponent tr(String key, Object... args) {
		return Component.translatableWithFallback(key, com.reystin.ninelives.config.L10n.fallback(key), args);
	}

	public static void chat(ServerPlayer player, String key, Object... args) {
		player.sendSystemMessage(tr(key, args));
	}

	public static void broadcast(String key, Object... args) {
		for (ServerPlayer player : playerList()) {
			player.sendSystemMessage(tr(key, args));
		}
	}

	public static void actionbar(ServerPlayer player, String key, Object... args) {
		player.connection.send(new ClientboundSetActionBarTextPacket(tr(key, args)));
	}

	public static void title(ServerPlayer player, String titleKey, String subtitleKey, Object... args) {
		player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
		player.connection.send(new ClientboundSetSubtitleTextPacket(tr(subtitleKey, args)));
		player.connection.send(new ClientboundSetTitleTextPacket(tr(titleKey)));
	}

	/** Локальный контекст зрителя при сборке ClientboundPlayerInfoUpdatePacket. */
	private static final ThreadLocal<Boolean> TAB_VIEWER_MODDED = new ThreadLocal<>();

	/**
	 * Tab: имя в списке игроков — «♥12 · ★45 Ник». Используются глифы,
	 * которые есть в шрифте Minecraft (★ U+2605, а не эмодзи ⭐).
	 * Для ванильных зрителей добавляется Unicode-глиф бейджа; для модовых —
	 * компактный отступ под анимированный 9×9 спрайт в PlayerTabOverlayMixin.
	 */
	public static Component tabName(ServerPlayer player) {
		Boolean viewerModded = TAB_VIEWER_MODDED.get();
		return tabName(player, viewerModded != null && viewerModded);
	}

	/** Явная сборка Tab-имени для конкретного типа зрителя (модовый vs ванильный). */
	public static Component tabName(ServerPlayer player, boolean viewerModded) {
		PlayerData data = player.getAttached(Attachments.PLAYER_DATA);
		if (data == null) return player.getName();
		CompletionState state = data.completion();
		// Полное отключение мода (OPTED_OUT): абсолютно чистое ванильное имя в Tab.
		if (state == CompletionState.OPTED_OUT) {
			return player.getName();
		}

		int lives = data.lives();
		int adv = data.counted().size();
		Badge badge = Badge.byId(data.activeBadge());

		boolean spectator = data.eliminated() || player.isSpectator();
		MutableComponent out;
		if (spectator) {
			out = Component.empty()
					.append(Component.literal("♥" + lives + " · ★").withStyle(ChatFormatting.DARK_GRAY))
					.append(Component.literal(String.valueOf(adv)).withStyle(ChatFormatting.GRAY))
					.append(Component.literal(" "))
					.append(player.getName().copy().withStyle(ChatFormatting.GRAY));
		} else if (state == CompletionState.MASTER_HALF_HEART) {
			out = Component.empty()
					.append(Component.literal("♥∞").withStyle(ChatFormatting.GOLD))
					.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
					.append(Component.literal("★" + adv).withStyle(ChatFormatting.GOLD))
					.append(Component.literal(" "))
					.append(player.getName().copy().withStyle(ChatFormatting.WHITE));
		} else {
			ChatFormatting livesColor = lives <= 2 ? ChatFormatting.RED : lives >= 15 ? ChatFormatting.GOLD : ChatFormatting.WHITE;
			ChatFormatting advColor = adv >= 30 ? ChatFormatting.GOLD : ChatFormatting.YELLOW;
			out = Component.empty()
					.append(Component.literal("♥").withStyle(ChatFormatting.RED))
					.append(Component.literal(String.valueOf(lives)).withStyle(livesColor))
					.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
					.append(Component.literal("★" + adv).withStyle(advColor))
					.append(Component.literal(" "))
					.append(player.getName().copy().withStyle(ChatFormatting.WHITE));
		}
		if (badge != null) {
			if (!viewerModded) {
				out.append(Component.literal(" " + badge.vanillaGlyph).withStyle(badge.vanillaColor));
			} else {
				out.append(Component.literal("   "));
			}
		}
		return out;
	}

	/** Звук только для ванильных клиентов: полная версия проигрывает его сама. */
	public static void notifySound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
		if (Net.isModded(player)) return;
		var holder = player.level().registryAccess()
				.lookupOrThrow(net.minecraft.core.registries.Registries.SOUND_EVENT)
				.wrapAsHolder(sound);
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
				holder, SoundSource.PLAYERS, player.getX(), player.getY(), player.getZ(),
				volume, pitch, player.getRandom().nextLong()));
	}

	/** Оператор (или владелец одиночного мира без читов — он тоже хост). */
	public static boolean isOperator(ServerPlayer player) {
		var server = NineLives.serverOf(player);
		return server != null && server.getPlayerList().isOp(player.nameAndId());
	}

	public static boolean isHost(ServerPlayer player) {
		var server = NineLives.serverOf(player);
		return server != null && server.isSingleplayer()
				&& server.getSingleplayerProfile() != null
				&& server.getSingleplayerProfile().id().equals(player.getUUID());
	}

	/** Кто вправе выбирать режим и запускать установку датапака. */
	public static boolean isPrompter(ServerPlayer player) {
		return isPrompter(isHost(player), isOperator(player));
	}

	/** Правило выбора: хост без OP тоже вправе (host здесь — владелец мира). */
	public static boolean isPrompter(boolean host, boolean operator) {
		return host || operator;
	}

	/** Обновить имя в Tab у всех зрителей с учётом того, модовый ли конкретный зритель. */
	public static void updateTabName(ServerPlayer player) {
		var server = NineLives.serverOf(player);
		if (server == null) return;
		var players = server.getPlayerList().getPlayers();
		if (players.isEmpty()) return;

		ClientboundPlayerInfoUpdatePacket vanillaPacket = null;
		ClientboundPlayerInfoUpdatePacket moddedPacket = null;
		for (ServerPlayer viewer : players) {
			if (Net.isModded(viewer)) {
				if (moddedPacket == null) moddedPacket = buildTabPacket(player, true);
				viewer.connection.send(moddedPacket);
			} else {
				if (vanillaPacket == null) vanillaPacket = buildTabPacket(player, false);
				viewer.connection.send(vanillaPacket);
			}
		}
	}

	/** Обновить Tab-имена всех онлайн-игроков для конкретного зрителя (вызывается после handshake). */
	public static void refreshAllTabNamesFor(ServerPlayer viewer) {
		var server = NineLives.serverOf(viewer);
		if (server == null) return;
		boolean modded = Net.isModded(viewer);
		for (ServerPlayer other : server.getPlayerList().getPlayers()) {
			viewer.connection.send(buildTabPacket(other, modded));
		}
	}

	private static ClientboundPlayerInfoUpdatePacket buildTabPacket(ServerPlayer target, boolean viewerModded) {
		TAB_VIEWER_MODDED.set(viewerModded);
		try {
			return new ClientboundPlayerInfoUpdatePacket(
					ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME, target);
		} finally {
			TAB_VIEWER_MODDED.remove();
		}
	}

	private static java.util.List<ServerPlayer> playerList() {
		return NineLives.server() != null ? NineLives.server().getPlayerList().getPlayers() : java.util.List.of();
	}

	/** Sync-payload с текущими данными игрока. */
	public static PayloadTypes.SyncPayload buildSync(ServerPlayer player) {
		PlayerData data = player.getAttached(Attachments.PLAYER_DATA);
		if (data == null) data = PlayerData.DEFAULT;
		var server = NineLives.serverOf(player);
		int mode = ModeManager.modeId(player);
		int perLife = Math.max(1, ModeManager.effectiveMode(server)
				.advancementsPerLife(NineLives.config()));
		int progress = ModeManager.currentPeriodic(player) % perLife;
		int maxProtection = Math.max(0, NineLives.config().protectionSeconds);
		long worldTick = LivesManager.worldTick(server);
		long protectionTicks = data.eliminated() || data.completion() == CompletionState.OPTED_OUT ? 0L
				: Math.max(0L, data.protectionUntil() - worldTick);
		int protection = Math.min(maxProtection, (int) ((protectionTicks + 19L) / 20L));
		var mp = com.reystin.ninelives.advancement.NineLivesAdvancements.modeProgress(player);
		long aegisTicks = data.completion() == CompletionState.MASTER_HALF_HEART
				? Math.max(0L, data.aegisReadyAt() - worldTick) : 0L;
		int aegisCooldown = (int) ((aegisTicks + 19L) / 20L);
		return new PayloadTypes.SyncPayload(
				data.lives(), data.counted().size(),
				progress, perLife,
				mode, protection, maxProtection, data.eliminated(), data.newLifePulse(),
				mp.done(), mp.total(),
				data.completion().wireId, data.fullHeartUnlocked(), aegisCooldown,
				data.activeBadge(), java.util.List.copyOf(data.unlockedBadges()),
				data.badgeStyle() == null ? BadgeStyle.DEFAULT : data.badgeStyle().sanitized());
	}
}
