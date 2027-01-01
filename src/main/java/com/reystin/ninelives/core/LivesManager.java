package com.reystin.ninelives.core;

import com.reystin.ninelives.NineLives;
import com.reystin.ninelives.advancement.NineLivesAdvancements;
import com.reystin.ninelives.config.NLConfig;
import com.reystin.ninelives.net.PayloadTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.GameType;

import java.util.Optional;
import java.util.UUID;

/**
 * Все операции с жизнями, состояниями прохождения (ACTIVE / OPTED_OUT /
 * MASTER_HALF_HEART), Эгидой Мастера, бейджами, смертью, защитой и передачей.
 */
public final class LivesManager {
	/** Кулдаун «Эгиды Мастера» (1 поглощённый удар раз в 60 секунд). */
	public static final long AEGIS_COOLDOWN_TICKS = 60L * 20L;

	private LivesManager() {
	}

	/** Персистентный тик мира (не обнуляется при рестарте сервера и не меняется командой /time set). */
	public static long worldTick(MinecraftServer server) {
		return server.overworld().getLevelData().getGameTime();
	}

	public static int lives(ServerPlayer player) {
		PlayerData data = player.getAttached(Attachments.PLAYER_DATA);
		return data != null ? data.lives() : NineLives.config().startingLives;
	}

	public static PlayerData data(ServerPlayer player) {
		PlayerData data = player.getAttached(Attachments.PLAYER_DATA);
		if (data == null) {
			data = new PlayerData(NineLives.config().startingLives,
					new java.util.HashSet<>(), 0, 0, false, 0L, false);
			player.setAttached(Attachments.PLAYER_DATA, data);
		}
		return data;
	}

	public static void setLives(ServerPlayer player, int value, boolean clearPulse) {
		int clamped = Math.max(0, value);
		player.modifyAttached(Attachments.PLAYER_DATA, d ->
				clearPulse ? d.withLivesAndPulse(clamped, false) : d.withLives(clamped));
		afterLivesChanged(player);
	}

	public static void addLives(ServerPlayer player, int delta) {
		setLives(player, lives(player) + delta, false);
	}

	private static void afterLivesChanged(ServerPlayer player) {
		PlayerData data = data(player);
		if (data.completion() == CompletionState.ACTIVE && data.lives() > 0 && data.eliminated()) {
			revive(player, false, 1);
		}
		Net.syncTo(player);
		ServerMessages.updateTabName(player);
	}

	// =====================================================================
	// Состояние прохождения (100% выбор: Простой режим / Мастер пол-сердца)
	// =====================================================================

	/** Может ли сам игрок переключать режим завершения (достиг 100% или уже переключал). */
	public static boolean canSwitchMastery(ServerPlayer player) {
		PlayerData data = data(player);
		if (data.completionPrompted() || data.completion() != CompletionState.ACTIVE) return true;
		var mp = NineLivesAdvancements.modeProgress(player);
		return mp.total() > 0 && mp.done() >= mp.total();
	}

	/** Перевести игрока в выбранное состояние (OPTED_OUT / MASTER_HALF_HEART / ACTIVE). */
	public static void setCompletionState(ServerPlayer player, CompletionState target) {
		PlayerData prev = data(player);
		MinecraftServer server = NineLives.serverOf(player);

		if (target == CompletionState.OPTED_OUT) {
			player.modifyAttached(Attachments.PLAYER_DATA, d -> d
					.withCompletionState(CompletionState.OPTED_OUT)
					.withEliminatedAndProtection(false, 0L)
					.withNewLifePulse(false)
					.withAegisReadyAt(0L));
			if (player.gameMode.getGameModeForPlayer() == GameType.SPECTATOR && prev.eliminated()) {
				player.setGameMode(GameType.SURVIVAL);
			}
			HealthEnforcer.restoreVanillaHealth(player);
			ServerMessages.chat(player, "ninelives.msg.completion_opted_out");
		} else if (target == CompletionState.MASTER_HALF_HEART) {
			var badges = new java.util.HashSet<>(prev.unlockedBadges());
			badges.add(Badge.TIER_100.id);
			player.modifyAttached(Attachments.PLAYER_DATA, d -> d
					.withCompletionState(CompletionState.MASTER_HALF_HEART)
					.withCompletionPrompted(true)
					.withEliminatedAndProtection(false, 0L)
					.withAegisReadyAt(0L)
					.withBadges(badges, Badge.TIER_100.id));
			if (player.gameMode.getGameModeForPlayer() == GameType.SPECTATOR && prev.eliminated()) {
				player.setGameMode(GameType.SURVIVAL);
			}
			HealthEnforcer.enforce(player);
			ServerMessages.chat(player, "ninelives.msg.completion_master");
			WorldEffects.onMilestone(player);
			ServerMessages.notifySound(player, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, 1.05f);
		} else {
			player.modifyAttached(Attachments.PLAYER_DATA, d -> d
					.withCompletionState(CompletionState.ACTIVE)
					.withAegisReadyAt(0L));
			HealthEnforcer.enforce(player);
			ServerMessages.chat(player, "ninelives.msg.completion_active");
		}

		Net.syncTo(player);
		ServerMessages.updateTabName(player);
		Net.broadcastBadges(server);
		Net.sendIfModded(player, ScreenData.build(player));
	}

	/** Сменить активный анимированный бейдж игрока ("" = скрыть бейдж). */
	public static boolean setActiveBadge(ServerPlayer player, String badgeId) {
		PlayerData data = data(player);
		if (data.completion() == CompletionState.OPTED_OUT) return false;
		String normalized = badgeId == null ? "" : badgeId.trim().toLowerCase(java.util.Locale.ROOT);
		if (normalized.equals("none")) normalized = "";
		if (!normalized.isEmpty()) {
			Badge badge = Badge.byId(normalized);
			if (badge == null || !data.unlockedBadges().contains(badge.id)) {
				return false;
			}
			normalized = badge.id;
		}
		final String finalId = normalized;
		player.modifyAttached(Attachments.PLAYER_DATA, d -> d.withBadges(d.unlockedBadges(), finalId));
		Net.syncTo(player);
		ServerMessages.updateTabName(player);
		Net.broadcastBadges(NineLives.serverOf(player));
		return true;
	}

	/** Обновить персональный стиль 3D-бейджа игрока (отклоняется в OPTED_OUT; без изменений не рассылает). */
	public static boolean setBadgeStyle(ServerPlayer player, BadgeStyle style) {
		PlayerData data = data(player);
		if (data.completion() == CompletionState.OPTED_OUT) return false;
		applyBadgeStyleChanged(player, style);
		return true;
	}

	/**
	 * Применяет новый стиль 3D-бейджа, возвращая {@code true} только при фактическом изменении
	 * (повторная отправка того же стиля пропускает запись и серверную рассылку).
	 */
	public static boolean applyBadgeStyleChanged(ServerPlayer player, BadgeStyle style) {
		PlayerData data = data(player);
		if (data.completion() == CompletionState.OPTED_OUT) return false;
		BadgeStyle clean = style == null ? BadgeStyle.DEFAULT : style.sanitized();
		if (clean.equals(data.badgeStyle())) return false;
		player.modifyAttached(Attachments.PLAYER_DATA, d -> d.withBadgeStyle(clean));
		Net.syncTo(player);
		Net.broadcastBadges(NineLives.serverOf(player));
		return true;
	}

	/**
	 * Эгида Мастера: в режиме MASTER_HALF_HEART раз в 60 секунд поглощает один
	 * удар (кроме /kill и пустоты). Возвращает true, если удар отменён.
	 */
	public static boolean tryAbsorbWithAegis(ServerPlayer player, DamageSource source, float amount) {
		if (amount <= 0.0F) return false;
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		PlayerData data = player.getAttached(Attachments.PLAYER_DATA);
		if (data == null || data.completion() != CompletionState.MASTER_HALF_HEART) return false;
		long now = worldTick(NineLives.serverOf(player));
		if (now < data.aegisReadyAt()) return false;

		long nextReady = now + AEGIS_COOLDOWN_TICKS;
		player.modifyAttached(Attachments.PLAYER_DATA, d -> d.withAegisReadyAt(nextReady));
		// Краткая неуязвимость на 1 с, чтобы огонь/лава не убили на следующем же тике.
		player.setInvulnerableTime(Math.max(player.getInvulnerableTime(), 20));

		WorldEffects.onAegisAbsorb(player);
		ServerMessages.notifySound(player, SoundEvents.SHIELD_BLOCK.value(), 0.85f, 1.15f);
		ServerMessages.actionbar(player, "ninelives.msg.aegis_absorbed");
		Net.sendIfModded(player, new PayloadTypes.LifeEventPayload(
				PayloadTypes.LifeEventPayload.KIND_AEGIS_BLOCK, Optional.empty(), Component.empty(), 1));
		Net.syncTo(player);
		return true;
	}

	// =====================================================================
	// Смерть и возрождение
	// =====================================================================

	/**
	 * Вызывается при реальной смерти игрока (тотем отменяет смерть раньше).
	 * В OPTED_OUT ничего не делает; в MASTER_HALF_HEART жизни бесконечны.
	 */
	public static void onDeath(ServerPlayer player) {
		PlayerData data = data(player);
		if (data.completion() == CompletionState.OPTED_OUT) {
			return;
		}
		if (data.completion() == CompletionState.MASTER_HALF_HEART) {
			player.modifyAttached(Attachments.PLAYER_DATA, d -> d.withProtectionUntil(0L).withAegisReadyAt(0L));
			Net.syncTo(player);
			return;
		}

		int remaining = Math.max(0, data.lives() - 1);
		player.modifyAttached(Attachments.PLAYER_DATA, d -> d.withLives(remaining).withProtectionUntil(0L));

		if (remaining <= 0) {
			ServerMessages.chat(player, "ninelives.msg.life_lost", 0);
			NineLives.LOGGER.info("[Nine Lives] {} ran out of lives", player.nameAndId().name());
		} else {
			ServerMessages.chat(player, "ninelives.msg.life_lost", remaining);
		}

		WorldEffects.onLifeLost(player, remaining <= 0);
		Net.sendIfModded(player, new PayloadTypes.LifeEventPayload(
				PayloadTypes.LifeEventPayload.KIND_LOST, Optional.empty(), Component.empty(), 1));
		ServerMessages.notifySound(player, SoundEvents.WITHER_HURT, 0.6f, 0.7f);
		Net.syncTo(player);
		ServerMessages.updateTabName(player);
	}

	/** Вызывается после возрождения: защита, спектатор при нуле жизней. */
	public static void onRespawn(ServerPlayer player) {
		HealthEnforcer.enforce(player);
		PlayerData data = data(player);
		if (data.completion() == CompletionState.OPTED_OUT) {
			Net.syncTo(player);
			ServerMessages.updateTabName(player);
			return;
		}
		NLConfig config = NineLives.config();
		if (data.completion() == CompletionState.MASTER_HALF_HEART) {
			long now = worldTick(NineLives.serverOf(player));
			long protectionEnds = config.protectionSeconds > 0
					? now + config.protectionSeconds * 20L : 0L;
			player.modifyAttached(Attachments.PLAYER_DATA, d -> d
					.withEliminatedAndProtection(false, protectionEnds)
					.withAegisReadyAt(0L));
			if (config.protectionSeconds > 0) {
				ServerMessages.chat(player, "ninelives.msg.protection_start", config.protectionSeconds);
			}
			Net.syncTo(player);
			ServerMessages.updateTabName(player);
			return;
		}

		if (data.lives() <= 0) {
			player.modifyAttached(Attachments.PLAYER_DATA, d -> d.withProtectionUntil(0L));
			eliminate(player);
		} else {
			long now = worldTick(NineLives.serverOf(player));
			long protectionEnds = config.protectionSeconds > 0
					? now + config.protectionSeconds * 20L : 0L;
			player.modifyAttached(Attachments.PLAYER_DATA, d -> d.withProtectionUntil(protectionEnds));
			if (config.protectionSeconds > 0) {
				ServerMessages.chat(player, "ninelives.msg.protection_start", config.protectionSeconds);
			}
		}
		Net.syncTo(player);
		ServerMessages.updateTabName(player);
	}

	/** Перевод выбывшего игрока в режим наблюдателя. */
	public static void eliminate(ServerPlayer player) {
		player.modifyAttached(Attachments.PLAYER_DATA, d -> d.withEliminatedAndProtection(true, 0L));
		if (player.gameMode.getGameModeForPlayer() != GameType.SPECTATOR) {
			player.setGameMode(GameType.SPECTATOR);
		}
		ServerMessages.chat(player, "ninelives.msg.eliminated");
		ServerMessages.broadcast("ninelives.msg.eliminated_broadcast", player.nameAndId().name());
		ServerMessages.title(player, "ninelives.observer.title", "ninelives.observer.subtitle");
		ServerMessages.notifySound(player, SoundEvents.BEACON_DEACTIVATE, 0.8f, 0.7f);
		Net.sendIfModded(player, new PayloadTypes.LifeEventPayload(
				PayloadTypes.LifeEventPayload.KIND_ELIMINATED, Optional.empty(), Component.empty(), 0));
		NineLives.LOGGER.info("[Nine Lives] {} eliminated -> spectator", player.nameAndId().name());
	}

	/** Возврат из спектатора в выживание (передали жизнь). */
	public static void revive(ServerPlayer player, boolean message) {
		revive(player, message, 1);
	}

	private static void revive(ServerPlayer player, boolean message, int amount) {
		player.modifyAttached(Attachments.PLAYER_DATA, d -> d.withEliminatedAndProtection(false, 0L));
		if (player.gameMode.getGameModeForPlayer() == GameType.SPECTATOR) {
			player.setGameMode(GameType.SURVIVAL);
		}
		HealthEnforcer.enforce(player);
		if (message) {
			ServerMessages.chat(player, "ninelives.msg.revived");
			WorldEffects.onRevived(player);
			Net.sendIfModded(player, new PayloadTypes.LifeEventPayload(
					PayloadTypes.LifeEventPayload.KIND_REVIVED, Optional.empty(), Component.empty(), amount));
			ServerMessages.notifySound(player, SoundEvents.TOTEM_USE, 0.9f, 1.1f);
		}
		Net.syncTo(player);
		ServerMessages.updateTabName(player);
		NineLives.LOGGER.info("[Nine Lives] {} revived", player.nameAndId().name());
	}

	// =====================================================================
	// Вход игрока
	// =====================================================================

	/**
	 * Надёжность после перезахода: кламп здоровья и защиты (на случай старого
	 * сохранения 1.0.0 или смены конфига), спектатор для выбывшего.
	 */
	public static void onJoin(ServerPlayer player) {
		HealthEnforcer.enforce(player);
		PlayerData data = data(player);
		if (data.completion() == CompletionState.OPTED_OUT) {
			ServerMessages.updateTabName(player);
			Net.syncTo(player);
			return;
		}

		long now = worldTick(NineLives.serverOf(player));
		long maxTicks = Math.max(0L, NineLives.config().protectionSeconds * 20L);

		if (data.protectionUntil() > 0) {
			long clampedUntil;
			boolean deadLives = data.completion() == CompletionState.ACTIVE && (data.eliminated() || data.lives() <= 0);
			if (deadLives || maxTicks <= 0 || data.protectionUntil() <= now) {
				clampedUntil = 0L;
			} else if (data.protectionUntil() - now > maxTicks) {
				clampedUntil = now + maxTicks;
			} else {
				clampedUntil = data.protectionUntil();
			}
			if (clampedUntil != data.protectionUntil()) {
				long target = clampedUntil;
				player.modifyAttached(Attachments.PLAYER_DATA, d -> d.withProtectionUntil(target));
				data = data(player);
			}
		}

		if (data.completion() == CompletionState.ACTIVE) {
			if (data.lives() <= 0) {
				if (!data.eliminated()) {
					eliminate(player);
				} else if (player.gameMode.getGameModeForPlayer() != GameType.SPECTATOR
						&& !ServerMessages.isOperator(player)) {
					player.setGameMode(GameType.SPECTATOR);
				}
			} else if (data.eliminated()) {
				revive(player, true, data.lives());
			}
		}
		NineLivesAdvancements.grantRoot(player);
		ServerMessages.updateTabName(player);
		Net.syncTo(player);
	}

	// =====================================================================
	// Защита после возрождения
	// =====================================================================

	public static boolean isProtected(ServerPlayer player) {
		PlayerData data = player.getAttached(Attachments.PLAYER_DATA);
		if (data == null || data.completion() == CompletionState.OPTED_OUT
				|| data.eliminated() || data.protectionUntil() <= 0) {
			return false;
		}
		return worldTick(NineLives.serverOf(player)) < data.protectionUntil();
	}

	public static void endProtection(ServerPlayer player, boolean message) {
		player.modifyAttached(Attachments.PLAYER_DATA, d -> d.withProtectionUntil(0L));
		if (message) ServerMessages.chat(player, "ninelives.msg.protection_end_attack");
		Net.syncTo(player);
	}

	// =====================================================================
	// Передача жизней
	// =====================================================================

	/**
	 * Передача жизней: у отдающего должна остаться минимум 1 жизнь, оба игрока
	 * должны быть в активном режиме (не OPTED_OUT и не MASTER_HALF_HEART).
	 * Возвращает фактически переданное количество или -1 при неудаче.
	 */
	public static int transfer(ServerPlayer from, ServerPlayer to, int amount) {
		if (from.getUUID().equals(to.getUUID())) {
			ServerMessages.chat(from, "ninelives.msg.give_self");
			return -1;
		}
		PlayerData fromData = data(from);
		PlayerData toData = data(to);
		if (fromData.completion() != CompletionState.ACTIVE || toData.completion() != CompletionState.ACTIVE) {
			ServerMessages.chat(from, "ninelives.msg.give_unavailable_mode");
			return -1;
		}
		int transferable = Math.max(0, Math.min(amount, fromData.lives() - 1));
		if (transferable <= 0) {
			ServerMessages.chat(from, "ninelives.msg.give_not_enough");
			return -1;
		}
		boolean wasEliminated = toData.eliminated();
		setLives(from, fromData.lives() - transferable, false);

		int newToLives = Math.max(0, lives(to) + transferable);
		to.modifyAttached(Attachments.PLAYER_DATA, d -> d.withLivesAndPulse(newToLives, true));

		ServerMessages.chat(from, "ninelives.msg.give_sent", transferable, to.nameAndId().name(), lives(from));
		ServerMessages.chat(to, "ninelives.msg.give_received", from.nameAndId().name(), transferable, lives(to));

		if (wasEliminated) {
			revive(to, true, transferable);
		} else {
			ServerMessages.notifySound(to, SoundEvents.PLAYER_LEVELUP, 0.8f, 1.4f);
			Net.syncTo(to);
			ServerMessages.updateTabName(to);
		}

		// Достижения «Поделиться теплом», «Второе дыхание» и бейдж «Хранитель сердец».
		NineLivesAdvancements.onTransferGiven(from, transferable, wasEliminated);

		// 3D-эффект в мире + компактная HUD-анимация и летящее сердце на клиентах.
		WorldEffects.onTransfer(from, to, transferable);
		String fromName = from.nameAndId().name();
		String toName = to.nameAndId().name();
		Net.sendIfModded(from, new PayloadTypes.TransferFxPayload(fromName, toName, transferable));
		Net.sendIfModded(to, new PayloadTypes.TransferFxPayload(fromName, toName, transferable));
		ServerMessages.notifySound(from, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.7f, 1.2f);
		Net.sendIfModded(from, ScreenData.build(from));
		Net.sendIfModded(to, ScreenData.build(to));
		return transferable;
	}

	/** Поиск игрока по UUID среди онлайн-игроков на указанном сервере. */
	public static ServerPlayer byUuid(MinecraftServer server, UUID uuid) {
		return server != null ? server.getPlayerList().getPlayer(uuid) : null;
	}

	/** Поиск игрока по UUID среди онлайн-игроков. */
	public static ServerPlayer byUuid(UUID uuid) {
		return byUuid(NineLives.server(), uuid);
	}
}
