package com.reystin.ninelives.client;

import com.reystin.ninelives.client.hud.Textures;
import com.reystin.ninelives.client.ui.CompletionChoiceScreen;
import com.reystin.ninelives.client.ui.DatapackDialogScreen;
import com.reystin.ninelives.client.ui.ModeSelectScreen;
import com.reystin.ninelives.config.NLClientConfig;
import com.reystin.ninelives.net.PayloadTypes;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * Приёмники S2C и отправка C2S. Регистрируется только на клиентах с модом;
 * сервер не шлёт каналы клиентам без handshake, поэтому здесь безопасно.
 *
 * В 1.2.0 громоздкие угловые тосты полностью заменены на компактные
 * всплывающие HUD-анимации прямо над счётчиком жизней.
 */
public final class ClientNet {
	private static PayloadTypes.ModePromptPayload pendingModePrompt;
	private static PayloadTypes.CompletionPromptPayload pendingCompletionPrompt;
	private static boolean pendingInstallDialog;

	private ClientNet() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(PayloadTypes.SyncPayload.TYPE, (payload, context) ->
				Minecraft.getInstance().execute(() -> {
					ClientState.onSync(payload);
					Minecraft mc = Minecraft.getInstance();
					if (ClientState.isModDisabled()) {
						pendingModePrompt = null;
						if (mc.gui.screen() instanceof com.reystin.ninelives.client.ui.LivesScreen) {
							mc.gui.setScreen(null);
						}
					}
					if (payload.mode() >= 0) {
						pendingModePrompt = null;
						if (mc.gui.screen() instanceof ModeSelectScreen) {
							mc.gui.setScreen(null);
						}
					}
				}));

		ClientPlayNetworking.registerGlobalReceiver(PayloadTypes.ScreenDataPayload.TYPE, (payload, context) ->
				Minecraft.getInstance().execute(() -> {
					ClientState.onSync(payload.self());
					ClientState.screenData = payload;
					ClientState.awaitingScreenData = false;
					var listener = ClientState.screenDataListener;
					if (listener != null) listener.accept(payload);
				}));

		ClientPlayNetworking.registerGlobalReceiver(PayloadTypes.LifeEventPayload.TYPE, (payload, context) ->
				Minecraft.getInstance().execute(() -> onLifeEvent(payload)));

		ClientPlayNetworking.registerGlobalReceiver(PayloadTypes.TransferFxPayload.TYPE, (payload, context) ->
				Minecraft.getInstance().execute(() -> onTransferFx(payload)));

		ClientPlayNetworking.registerGlobalReceiver(PayloadTypes.DownloadProgressPayload.TYPE, (payload, context) ->
				Minecraft.getInstance().execute(() -> {
					ClientState.downloadStage = payload.stage();
					ClientState.downloadPercent = payload.percent();
					if (payload.stage() == PayloadTypes.DownloadProgressPayload.STAGE_ERROR) {
						DatapackDialogScreen.showError(payload.errorKey(), payload.errorDetail());
					} else if (payload.stage() == PayloadTypes.DownloadProgressPayload.STAGE_DONE) {
						DatapackDialogScreen.markDone();
					}
					if (payload.stage() != PayloadTypes.DownloadProgressPayload.STAGE_DONE) {
						queueInstallDialog();
					}
				}));

		ClientPlayNetworking.registerGlobalReceiver(PayloadTypes.ModePromptPayload.TYPE, (payload, context) ->
				Minecraft.getInstance().execute(() -> {
					pendingModePrompt = payload;
					showPendingPrompts();
				}));

		ClientPlayNetworking.registerGlobalReceiver(PayloadTypes.BadgesSyncPayload.TYPE, (payload, context) ->
				Minecraft.getInstance().execute(() -> ClientState.onBadgesSync(payload)));

		ClientPlayNetworking.registerGlobalReceiver(PayloadTypes.CompletionPromptPayload.TYPE, (payload, context) ->
				Minecraft.getInstance().execute(() -> {
					pendingCompletionPrompt = payload;
					showPendingPrompts();
				}));

		// Handshake сразу после входа в мир.
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(() -> {
			ClientState.reset();
			pendingModePrompt = null;
			pendingCompletionPrompt = null;
			pendingInstallDialog = false;
			DatapackDialogScreen.resetState();
			if (ClientPlayNetworking.canSend(PayloadTypes.HelloPayload.TYPE)) {
				ClientPlayNetworking.send(new PayloadTypes.HelloPayload());
			}
		}));

		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			ClientState.reset();
			pendingModePrompt = null;
			pendingCompletionPrompt = null;
			pendingInstallDialog = false;
			DatapackDialogScreen.resetState();
		});

		ClientTickEvents.END_CLIENT_TICK.register(client -> showPendingPrompts());
	}

	/** Показать отложенный запрос/прогресс, когда закрыт текущий экран. */
	private static void showPendingPrompts() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.screen() != null) return;
		if (pendingCompletionPrompt != null) {
			var prompt = pendingCompletionPrompt;
			pendingCompletionPrompt = null;
			mc.gui.setScreen(new CompletionChoiceScreen(prompt.modeDone(), prompt.modeTotal()));
			return;
		}
		if (ClientState.isModDisabled()) return;
		if (pendingModePrompt != null) {
			if (ClientState.sync != null && ClientState.sync.mode() >= 0) {
				pendingModePrompt = null;
			} else {
				var prompt = pendingModePrompt;
				pendingModePrompt = null;
				mc.gui.setScreen(new ModeSelectScreen(prompt.vanillaPerLife(), prompt.bacapPerLife()));
				return;
			}
		}
		if (pendingInstallDialog) {
			openInstallDialog(mc);
		}
	}

	/** Открыть прогресс установки сразу или после закрытия текущего экрана. */
	private static void queueInstallDialog() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.screen() instanceof DatapackDialogScreen) return;
		if (mc.gui.screen() != null) {
			pendingInstallDialog = true;
			return;
		}
		openInstallDialog(mc);
	}

	private static void openInstallDialog(Minecraft mc) {
		pendingInstallDialog = false;
		int stage = ClientState.downloadStage;
		if (stage < 0 || stage == PayloadTypes.DownloadProgressPayload.STAGE_DONE) return;
		if (stage == PayloadTypes.DownloadProgressPayload.STAGE_PROMPT) {
			mc.gui.setScreen(DatapackDialogScreen.confirmScreen(null));
			return;
		}
		mc.gui.setScreen(stage == PayloadTypes.DownloadProgressPayload.STAGE_ERROR
				? DatapackDialogScreen.errorScreen(null)
				: DatapackDialogScreen.progressScreen(null));
	}

	/** Запросить данные экрана жизней у сервера. */
	public static void requestScreenData() {
		if (!ClientPlayNetworking.canSend(PayloadTypes.OpenScreenPayload.TYPE)) return;
		ClientState.awaitingScreenData = true;
		ClientPlayNetworking.send(new PayloadTypes.OpenScreenPayload());
	}

	private static void onTransferFx(PayloadTypes.TransferFxPayload payload) {
		if (ClientState.isModDisabled()) return;
		Minecraft mc = Minecraft.getInstance();
		NLClientConfig config = NLClientConfig.get();
		String selfName = mc.player != null ? mc.player.getGameProfile().name() : "";
		boolean incoming = payload.to().equalsIgnoreCase(selfName);
		if (config.animations) {
			ClientState.flyingHearts.add(new ClientState.FlyingHeart(
					payload.from(), payload.to(), payload.amount(), incoming));
		}
		if (config.sounds) {
			playSound(incoming ? SoundEvents.PLAYER_LEVELUP : SoundEvents.EXPERIENCE_ORB_PICKUP,
					incoming ? 0.8f : 0.7f, incoming ? 1.4f : 1.2f);
		}
		if (incoming) {
			ClientState.triggerGain();
			ClientState.addHudFloat(
					Component.literal("← " + payload.from() + " +" + payload.amount()),
					0xFFE39A, Textures.HEART_FULL_GOLD, null, 2400L);
		} else {
			ClientState.addHudFloat(
					Component.literal("→ " + payload.to() + " −" + payload.amount()),
					0xFF989E, Textures.HEART_FULL, null, 2200L);
		}
	}

	private static void onLifeEvent(PayloadTypes.LifeEventPayload payload) {
		if (ClientState.isModDisabled()) return;
		NLClientConfig config = NLClientConfig.get();
		int amount = Math.max(1, payload.amount());
		switch (payload.kind()) {
			case PayloadTypes.LifeEventPayload.KIND_GAINED -> {
				ClientState.triggerGain();
				ClientState.triggerProgressFlash();
				if (config.sounds) {
					playSound(SoundEvents.PLAYER_LEVELUP, 0.8f, 1.4f);
				}
				if (config.colorVignette) {
					ClientState.triggerVignette(0xFFD980, 1_100_000_000L, 0.34f, false);
				}
				ClientState.addHudFloat(Component.literal("+" + amount),
						0xFFE39A, Textures.HEART_FULL_GOLD, null, 2100L);
			}
			case PayloadTypes.LifeEventPayload.KIND_LOST -> {
				ClientState.triggerLoss();
				if (config.sounds) {
					playSound(SoundEvents.WITHER_HURT, 0.6f, 0.7f);
				}
				if (config.colorVignette) {
					ClientState.triggerVignette(0xFF2233, 2_400_000_000L, 0.56f, true);
				}
				ClientState.addHudFloat(Component.literal("−" + amount),
						0xFF666E, Textures.HEART_CRACKED, null, 2200L);
			}
			case PayloadTypes.LifeEventPayload.KIND_ELIMINATED -> {
				ClientState.triggerLoss();
				ClientState.markEliminatedNow();
				if (config.sounds) {
					playSound(SoundEvents.BEACON_DEACTIVATE, 0.8f, 0.7f);
				}
				if (config.colorVignette) {
					ClientState.triggerVignette(0xAA1022, 2_800_000_000L, 0.62f, false);
				}
				ClientState.addHudFloat(Component.translatable("ninelives.hud.float.eliminated"),
						0xFF5560, Textures.HEART_CRACKED, null, 2500L);
			}
			case PayloadTypes.LifeEventPayload.KIND_REVIVED -> {
				ClientState.triggerGain();
				ClientState.clearEliminated();
				if (config.sounds) {
					playSound(SoundEvents.TOTEM_USE, 0.9f, 1.1f);
				}
				if (config.colorVignette) {
					ClientState.triggerVignette(0xFFD980, 1_800_000_000L, 0.46f, false);
				}
				ClientState.addHudFloat(Component.translatable("ninelives.hud.float.revived"),
						0xFFE39A, Textures.HEART_FULL_GOLD, null, 2500L);
			}
			case PayloadTypes.LifeEventPayload.KIND_FULL_HEART -> {
				ClientState.triggerGain();
				if (config.sounds) {
					playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.85f, 1.1f);
				}
				if (config.colorVignette) {
					ClientState.triggerVignette(0xFFD980, 1_700_000_000L, 0.42f, false);
				}
				ClientState.addHudFloat(Component.translatable("ninelives.hud.float.full_heart"),
						0xFFE39A, Textures.HEART_FULL_GOLD, null, 3000L);
			}
			case PayloadTypes.LifeEventPayload.KIND_AEGIS_BLOCK -> {
				ClientState.triggerGain();
				if (config.sounds) {
					playSound(SoundEvents.SHIELD_BLOCK.value(), 0.85f, 1.15f);
				}
				if (config.colorVignette) {
					ClientState.triggerVignette(0x7FE8FF, 900_000_000L, 0.30f, false);
				}
				ClientState.addHudFloat(Component.translatable("ninelives.hud.float.aegis"),
						0xB8F4FF, Textures.ICON_SHIELD, null, 2100L);
			}
			case PayloadTypes.LifeEventPayload.KIND_BADGE -> {
				if (config.sounds) {
					playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.7f, 1.35f);
				}
				String badgeId = payload.advancement().orElse(null);
				Component label = payload.label().getString().isEmpty()
						? Component.literal("★") : payload.label();
				ClientState.addHudFloat(label, 0xFFE39A, null, badgeId, 2800L);
			}
			default -> {
			}
		}
	}

	/** Заголовок достижения из синхронизированного клиентского дерева. */
	public static Component resolveAdvancementTitle(String id) {
		try {
			Minecraft mc = Minecraft.getInstance();
			if (mc.getConnection() != null) {
				var holder = mc.getConnection().getAdvancements().get(net.minecraft.resources.Identifier.parse(id));
				if (holder != null && holder.value().display().isPresent()) {
					return holder.value().display().get().title();
				}
			}
		} catch (Exception ignored) {
		}
		return Component.literal(id);
	}

	public static void playSound(net.minecraft.sounds.SoundEvent event, float volume, float pitch) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			mc.player.playSound(event, volume, pitch);
		}
	}
}
