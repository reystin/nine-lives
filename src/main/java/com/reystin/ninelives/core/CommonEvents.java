package com.reystin.ninelives.core;

import com.reystin.ninelives.NineLives;
import com.reystin.ninelives.advancement.AdvancementCounter;
import com.reystin.ninelives.bacap.BacapInstaller;
import com.reystin.ninelives.net.PayloadTypes;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Хуки в игровые события: смерть, возрождение, вход/выход, урон (защита и
 * Эгида Мастера), тик сервера (кламп здоровья + защита + аура + синхронизация),
 * приём C2S-пакетов.
 */
public final class CommonEvents {
	/** Фаза AFTER_RESPAWN строго ПОСЛЕ fabric-data-attachment-api-v1 (DEFAULT_PHASE). */
	private static final Identifier AFTER_RESPAWN_PHASE =
			Identifier.fromNamespaceAndPath(NineLives.MOD_ID, "after_respawn");

	/** Операторы, которым уже показывали выбор режима за этот запуск сервера. */
	private static final Set<UUID> MODE_PROMPTED = new HashSet<>();
	/** Операторы, которым уже сообщали о невозможности авто-установки BACAP. */
	private static final Set<UUID> BACAP_NOTIFIED = new HashSet<>();
	/** Ожидание handshake от вошедших игроков (20 тиков), чтобы не дублировать ванильный чат модовым клиентам. */
	private static final Map<UUID, Integer> PENDING_VANILLA_PROMPTS = new HashMap<>();
	/** Отложенный промпт выбора на 100% (пока не пришёл HelloPayload или не истекли 20 тиков). */
	private static final Map<UUID, int[]> PENDING_COMPLETION_PROMPTS = new HashMap<>();
	/** Антиспам-лимит на смену стиля 3D-бейджа (UUID -> тик последнего принятого пакета). */
	private static final Map<UUID, Long> LAST_BADGE_STYLE_TICK = new HashMap<>();
	private static final long BADGE_STYLE_COOLDOWN_TICKS = 3L;

	/** Возвращает true и фиксирует тик, если антиспам-кулдаун на SetBadgeStylePayload прошёл. */
	public static boolean tryConsumeBadgeStyleCooldown(UUID playerId, long serverTick) {
		if (playerId == null) return false;
		Long prev = LAST_BADGE_STYLE_TICK.get(playerId);
		if (prev != null && serverTick - prev < BADGE_STYLE_COOLDOWN_TICKS && serverTick >= prev) {
			return false;
		}
		LAST_BADGE_STYLE_TICK.put(playerId, serverTick);
		return true;
	}

	private CommonEvents() {
	}

	/** Поставить промпт 100% в очередь до завершения handshake или отправить сразу, если тип клиента уже известен. */
	public static void queueCompletionPrompt(ServerPlayer player, int done, int total) {
		if (isModded(player)) {
			Net.sendIfModded(player, new PayloadTypes.CompletionPromptPayload(done, total));
		} else if (PENDING_VANILLA_PROMPTS.containsKey(player.getUUID())) {
			PENDING_COMPLETION_PROMPTS.put(player.getUUID(), new int[]{done, total});
		} else {
			ServerMessages.chat(player, "ninelives.msg.completion_prompt");
			player.sendSystemMessage(com.reystin.ninelives.command.Clickables.completionButtons());
		}
	}

	/** Сбросить кэш показанных промптов режима (после /ninelives mode clear). */
	public static void clearModePrompts() {
		MODE_PROMPTED.clear();
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			NineLives.setServer(server);
			MODE_PROMPTED.clear();
			BACAP_NOTIFIED.clear();
			PENDING_VANILLA_PROMPTS.clear();
			PENDING_COMPLETION_PROMPTS.clear();
			LAST_BADGE_STYLE_TICK.clear();
			BacapInstaller.resetSession();
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			MODE_PROMPTED.clear();
			BACAP_NOTIFIED.clear();
			PENDING_VANILLA_PROMPTS.clear();
			PENDING_COMPLETION_PROMPTS.clear();
			LAST_BADGE_STYLE_TICK.clear();
			NineLives.setServer(null);
		});
		// После перезагрузки датапаков (например, после установки BACAP) пересчитать прогресс.
		ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
			if (success) {
				AdvancementCounter.recalculateAll(server);
				Net.broadcastBadges(server);
			}
		});

		// ===== Тик сервера: кламп здоровья, защита, аура, Эгида, синхронизация =====
		ServerTickEvents.END_SERVER_TICK.register(CommonEvents::onEndTick);

		// ===== Урон =====
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(CommonEvents::allowDamage);
		ServerLivingEntityEvents.AFTER_DAMAGE.register(CommonEvents::afterDamage);

		// ===== Смерть и возрождение =====
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer player) {
				LivesManager.onDeath(player);
			}
		});
		// Гарантируем порядок ПОСЛЕ DEFAULT_PHASE (где fabric-data-attachment-api копирует copyOnDeath).
		ServerPlayerEvents.AFTER_RESPAWN.addPhaseOrdering(Event.DEFAULT_PHASE, AFTER_RESPAWN_PHASE);
		ServerPlayerEvents.AFTER_RESPAWN.register(AFTER_RESPAWN_PHASE, (oldPlayer, newPlayer, alive) -> {
			if (!alive) {
				LivesManager.onRespawn(newPlayer);
			} else {
				HealthEnforcer.enforce(newPlayer);
				Net.syncTo(newPlayer);
				ServerMessages.updateTabName(newPlayer);
			}
		});

		// ===== Вход и выход игрока =====
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer player = handler.player;
			// Регистрируем окно handshake ДО importExisting, чтобы 100%-промпт дождался HelloPayload.
			PENDING_VANILLA_PROMPTS.put(player.getUUID(), server.getTickCount() + 20);
			LivesManager.onJoin(player);
			AdvancementCounter.importExisting(player);
			Net.broadcastBadges(server);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			PENDING_VANILLA_PROMPTS.remove(handler.player.getUUID());
			PENDING_COMPLETION_PROMPTS.remove(handler.player.getUUID());
			LAST_BADGE_STYLE_TICK.remove(handler.player.getUUID());
			Net.broadcastBadges(server);
		});

		// ===== C2S пакеты от клиентов с модом =====
		ServerPlayNetworking.registerGlobalReceiver(PayloadTypes.HelloPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			PENDING_VANILLA_PROMPTS.remove(player.getUUID());
			player.setAttached(Attachments.MODDED_CLIENT, Boolean.TRUE);
			Net.syncTo(player);
			ServerMessages.updateTabName(player);
			ServerMessages.refreshAllTabNamesFor(player);
			Net.broadcastBadges(NineLives.serverOf(player));
			promptModeIfNotChosen(player);
			int[] pendingCompletion = PENDING_COMPLETION_PROMPTS.remove(player.getUUID());
			if (pendingCompletion != null) {
				Net.sendIfModded(player, new PayloadTypes.CompletionPromptPayload(
						pendingCompletion[0], pendingCompletion[1]));
			}
			BacapInstaller.ensureInstalled(NineLives.serverOf(player), player, BACAP_NOTIFIED);
		});
		ServerPlayNetworking.registerGlobalReceiver(PayloadTypes.OpenScreenPayload.TYPE, (payload, context) ->
				handleOpenScreen(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(PayloadTypes.GivePayload.TYPE, (payload, context) -> {
			ServerPlayer from = context.player();
			ServerPlayer to = LivesManager.byUuid(NineLives.serverOf(from), payload.target());
			if (to == null) {
				ServerMessages.chat(from, "ninelives.msg.player_offline");
				return;
			}
			LivesManager.transfer(from, to, payload.amount());
		});
		ServerPlayNetworking.registerGlobalReceiver(PayloadTypes.ModeSelectPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			MinecraftServer server = NineLives.serverOf(player);
			if (ServerMessages.isPrompter(player) && !ModeManager.isModeChosen(server)) {
				Mode mode = payload.mode() == 1 ? Mode.BACAP : Mode.VANILLA;
				ModeManager.setMode(server, mode);
				ServerMessages.broadcast("ninelives.msg.mode_selected", ServerMessages.tr(mode.translationKey()));
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(PayloadTypes.SelectBadgePayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (LivesManager.setActiveBadge(player, payload.badgeId())) {
				Net.sendIfModded(player, ScreenData.build(player));
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(PayloadTypes.SetBadgeStylePayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			MinecraftServer srv = NineLives.serverOf(player);
			long tick = srv != null ? srv.getTickCount() : 0L;
			if (!tryConsumeBadgeStyleCooldown(player.getUUID(), tick)) return;
			LivesManager.setBadgeStyle(player, payload.style());
		});
		ServerPlayNetworking.registerGlobalReceiver(PayloadTypes.CompletionChoicePayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (payload.choice() != 0 && payload.choice() != 1) return;
			if (!LivesManager.canSwitchMastery(player) && !ServerMessages.isPrompter(player)) return;
			CompletionState target = payload.choice() == 1
					? CompletionState.MASTER_HALF_HEART
					: CompletionState.OPTED_OUT;
			LivesManager.setCompletionState(player, target);
		});
		ServerPlayNetworking.registerGlobalReceiver(PayloadTypes.DatapackInstallPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			MinecraftServer server = NineLives.serverOf(player);
			if (server != null && ServerMessages.isPrompter(player)) {
				BacapInstaller.startInstall(server, player);
			}
		});
	}

	// =====================================================================
	// Тик
	// =====================================================================

	/** Открытие экрана «гасит» пульс кнопки инвентаря и обновляет данные. */
	public static void handleOpenScreen(ServerPlayer player) {
		if (LivesManager.data(player).newLifePulse()) {
			player.modifyAttached(Attachments.PLAYER_DATA, d -> d.withNewLifePulse(false));
		}
		Net.sendIfModded(player, ScreenData.build(player));
	}

	private static void onEndTick(MinecraftServer server) {
		int tick = server.getTickCount();
		long worldTick = LivesManager.worldTick(server);

		// Ванильные клиенты не присылают HelloPayload — после 20 тиков показываем им чат-промпты.
		if (!PENDING_VANILLA_PROMPTS.isEmpty()) {
			Iterator<Map.Entry<UUID, Integer>> it = PENDING_VANILLA_PROMPTS.entrySet().iterator();
			while (it.hasNext()) {
				Map.Entry<UUID, Integer> entry = it.next();
				if (tick >= entry.getValue()) {
					it.remove();
					ServerPlayer p = server.getPlayerList().getPlayer(entry.getKey());
					int[] pendingCompletion = PENDING_COMPLETION_PROMPTS.remove(entry.getKey());
					if (p != null && !isModded(p)) {
						promptModeIfNotChosen(p);
						if (pendingCompletion != null) {
							ServerMessages.chat(p, "ninelives.msg.completion_prompt");
							p.sendSystemMessage(com.reystin.ninelives.command.Clickables.completionButtons());
						}
						BacapInstaller.ensureInstalled(server, p, BACAP_NOTIFIED);
					}
				}
			}
		}

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			// Жёсткий максимум здоровья (или ванильный возврат при OPTED_OUT).
			HealthEnforcer.enforce(player);

			PlayerData data = player.getAttached(Attachments.PLAYER_DATA);
			if (data != null && data.completion() != CompletionState.OPTED_OUT) {
				// Защита после возрождения: обратный отсчёт + 3D-аура.
				if (data.protectionUntil() > 0) {
					long remainingTicks = data.protectionUntil() - worldTick;
					if (data.eliminated() || remainingTicks <= 0) {
						LivesManager.endProtection(player, false);
					} else {
						WorldEffects.tickProtectionAura(player, tick);
						if (tick % 20 == 0) {
							int seconds = (int) ((remainingTicks + 19) / 20);
							if (isModded(player)) {
								Net.syncTo(player);
							} else {
								ServerMessages.actionbar(player, "ninelives.hud.protection", seconds);
							}
						}
					}
				}

				// Кулдаун Эгиды Мастера: тикаем синхронизацию раз в секунду до восстановления.
				if (data.completion() == CompletionState.MASTER_HALF_HEART && data.aegisReadyAt() > 0) {
					if (worldTick >= data.aegisReadyAt()) {
						player.modifyAttached(Attachments.PLAYER_DATA, d -> d.withAegisReadyAt(0L));
						Net.syncTo(player);
					} else if (tick % 20 == 0 && isModded(player)) {
						Net.syncTo(player);
					}
				}
			}

			// Tab-имена обновляем периодически как страховку (дёшево, раз в 5 секунд).
			if (tick % 100 == (player.getId() % 100)) {
				ServerMessages.updateTabName(player);
			}
		}
	}

	private static boolean isModded(ServerPlayer player) {
		return Net.isModded(player);
	}

	// =====================================================================
	// Урон
	// =====================================================================

	/** Защита после возрождения и Эгида Мастера (кроме /kill и пустоты). */
	private static boolean allowDamage(net.minecraft.world.entity.LivingEntity entity, DamageSource source, float amount) {
		if (entity instanceof ServerPlayer player) {
			if (LivesManager.isProtected(player)) {
				return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
			}
			if (LivesManager.tryAbsorbWithAegis(player, source, amount)) {
				return false;
			}
		}
		return true;
	}

	/** Защита снимается досрочно, если защищённый игрок сам атакует другую сущность. */
	private static void afterDamage(net.minecraft.world.entity.LivingEntity entity, DamageSource source, float amount, float absorbed, boolean blocked) {
		if (source.getEntity() instanceof ServerPlayer attacker
				&& entity != attacker
				&& (amount > 0.0F || blocked)
				&& LivesManager.isProtected(attacker)) {
			LivesManager.endProtection(attacker, true);
		}
	}

	// =====================================================================
	// Диалоги для операторов
	// =====================================================================

	private static void promptModeIfNotChosen(ServerPlayer player) {
		if (ModeManager.isModeChosen(NineLives.serverOf(player)) || !ServerMessages.isPrompter(player)) {
			return;
		}
		if (isModded(player)) {
			Net.sendIfModded(player, new PayloadTypes.ModePromptPayload(
					NineLives.config().advancementsPerLifeVanilla, NineLives.config().advancementsPerLifeBacap));
		} else if (MODE_PROMPTED.add(player.getUUID())) {
			ServerMessages.chat(player, "ninelives.msg.mode_prompt");
			player.sendSystemMessage(com.reystin.ninelives.command.Clickables.modeButtons());
		}
	}
}
