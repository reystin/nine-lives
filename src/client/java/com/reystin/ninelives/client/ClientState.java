package com.reystin.ninelives.client;

import com.reystin.ninelives.core.BadgeStyle;
import com.reystin.ninelives.core.CompletionState;
import com.reystin.ninelives.net.PayloadTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Клиентское состояние полной версии: последние данные от сервера,
 * таймеры эффектов, компактные всплывающие HUD-анимации, бейджи Tab
 * и кэш хард/супер-челленджей для дерева достижений.
 */
public final class ClientState {
	private ClientState() {
	}

	/** Последний sync от сервера (null — ещё нет данных). */
	public static volatile PayloadTypes.SyncPayload sync;

	/** Последние данные экрана жизней. */
	public static volatile PayloadTypes.ScreenDataPayload screenData;

	/** Активные летящие сердца (анимация передачи). */
	public static final List<FlyingHeart> flyingHearts = new ArrayList<>();

	/** Компактные всплывающие анимации рядом со счётчиком жизней на HUD (замена тостов). */
	public static final List<HudFloat> hudFloats = new ArrayList<>();

	/** Активные бейджи игроков (UUID -> badgeId) для анимированной отрисовки в Tab и 3D. */
	public static final Map<UUID, String> tabBadges = new ConcurrentHashMap<>();

	/** Персональные стили 3D-бейджей игроков (UUID -> BadgeStyle). */
	public static final Map<UUID, BadgeStyle> tabBadgeStyles = new ConcurrentHashMap<>();

	/** Оптимистичный локальный стиль собственного 3D-бейджа до прихода sync с сервера. */
	private static volatile BadgeStyle optimisticOwnStyle;

	/** Состояние завершения игроков (UUID -> CompletionState.wireId). */
	public static final Map<UUID, Integer> tabStates = new ConcurrentHashMap<>();

	/** ID хардовых достижений / супер-челленджей текущего режима (для золотого ♥ на узлах дерева). */
	public static final Set<String> hardAdvancementIds = ConcurrentHashMap.newKeySet();

	/** Диалог загрузки BACAP: текущий этап и процент. */
	public static volatile int downloadStage = -1;
	public static volatile int downloadPercent;

	/** Ждём данные экрана. */
	public static volatile boolean awaitingScreenData;

	/** Колбэк после обновления данных экрана (когда экран ждёт). */
	public static Consumer<PayloadTypes.ScreenDataPayload> screenDataListener;

	// Событийная радиальная виньетка (потеря / получение / возрождение / веха).
	private static int vignetteRgb = 0xFF2233;
	private static long vignetteStartNanos;
	private static long vignetteDurationNanos;
	private static float vignettePeakAlpha;
	private static boolean vignettePulsing;

	// Момент перехода в спектатор (для 3-секундного кинематографичного интро).
	private static long eliminatedAtNanos;

	// Эффекты получения/потери/завершения прогресса/HUD-попа.
	private static long gainAtNanos;
	private static long lossAtNanos;
	private static long progressFlashAtNanos;
	private static long hudPopAtNanos;
	private static int lastLives = -1;
	private static int lastProgress = -1;
	private static boolean lastEliminated;

	private static final long GAIN_DURATION = 950_000_000L;
	private static final long LOSS_DURATION = 1_150_000_000L;
	private static final long PROGRESS_DURATION = 850_000_000L;
	private static final long HUD_POP_DURATION = 420_000_000L;

	/** Игрок полностью отключил мод (100% -> Простой режим): скрываем весь UI и эффекты. */
	public static boolean isModDisabled() {
		PayloadTypes.SyncPayload s = sync;
		return s != null && s.completionState() == CompletionState.OPTED_OUT.wireId;
	}

	/** Игрок выбрал режим «Мастер пол-сердца» (∞ жизней, 1 HP, Эгида). */
	public static boolean isMasterMode() {
		PayloadTypes.SyncPayload s = sync;
		return s != null && s.completionState() == CompletionState.MASTER_HALF_HEART.wireId;
	}

	public static synchronized void onSync(PayloadTypes.SyncPayload payload) {
		long now = System.nanoTime();
		optimisticOwnStyle = null;
		if (payload.completionState() == CompletionState.OPTED_OUT.wireId) {
			// Немедленно убираем все эффекты, чтобы экран мгновенно стал чистой ванилью.
			vignetteStartNanos = 0L;
			vignetteDurationNanos = 0L;
			eliminatedAtNanos = 0L;
			gainAtNanos = 0L;
			lossAtNanos = 0L;
			progressFlashAtNanos = 0L;
			hudPopAtNanos = 0L;
			hudFloats.clear();
			flyingHearts.clear();
			com.reystin.ninelives.client.ui.AdvancementJump.clear();
			lastLives = payload.lives();
			lastProgress = payload.progress();
			lastEliminated = false;
			sync = payload;
			return;
		}
		if (lastLives >= 0) {
			if (payload.lives() > lastLives) {
				gainAtNanos = now;
				hudPopAtNanos = now;
			} else if (payload.lives() < lastLives) {
				lossAtNanos = now;
				hudPopAtNanos = now;
			} else if (payload.progress() < lastProgress) {
				progressFlashAtNanos = now;
			}
			if (payload.eliminated() && !lastEliminated) {
				eliminatedAtNanos = now;
			} else if (!payload.eliminated()) {
				eliminatedAtNanos = 0L;
			}
		} else if (payload.eliminated()) {
			eliminatedAtNanos = now - 5_000_000_000L;
		}
		lastLives = payload.lives();
		lastProgress = payload.progress();
		lastEliminated = payload.eliminated();
		sync = payload;
	}

	public static synchronized void onBadgesSync(PayloadTypes.BadgesSyncPayload payload) {
		tabBadges.clear();
		tabBadges.putAll(payload.playerBadges());
		tabBadgeStyles.clear();
		if (payload.playerBadgeStyles() != null) {
			tabBadgeStyles.putAll(payload.playerBadgeStyles());
		}
		tabStates.clear();
		tabStates.putAll(payload.playerStates());
		hardAdvancementIds.clear();
		hardAdvancementIds.addAll(payload.hardAdvancementIds());
	}

	/** Текущий стиль 3D-бейджа локального игрока (с учётом оптимистичного обновления из UI). */
	public static BadgeStyle ownBadgeStyle() {
		BadgeStyle opt = optimisticOwnStyle;
		if (opt != null) return opt;
		PayloadTypes.SyncPayload s = sync;
		return s != null && s.badgeStyle() != null ? s.badgeStyle() : BadgeStyle.DEFAULT;
	}

	/** Мгновенное локальное обновление стиля своего 3D-бейджа до ответа сервера. */
	public static synchronized void applyOptimisticBadgeStyle(UUID selfUuid, BadgeStyle style) {
		BadgeStyle clean = style == null ? BadgeStyle.DEFAULT : style.sanitized();
		optimisticOwnStyle = clean;
		if (selfUuid != null) {
			tabBadgeStyles.put(selfUuid, clean);
		}
	}

	/** Добавить компактный всплывающий чип прямо над счётчиком жизней HUD. */
	public static synchronized void addHudFloat(Component text, int rgb, Identifier iconTex,
			String badgeId, long durationMs) {
		if (isModDisabled()) return;
		hudFloats.removeIf(HudFloat::done);
		while (hudFloats.size() >= 4) {
			hudFloats.remove(0);
		}
		hudFloats.add(new HudFloat(text, rgb & 0x00FFFFFF, iconTex, badgeId,
				System.nanoTime(), Math.max(800L, durationMs) * 1_000_000L));
	}

	public static synchronized void triggerGain() {
		long now = System.nanoTime();
		gainAtNanos = now;
		hudPopAtNanos = now;
	}

	public static synchronized void triggerLoss() {
		long now = System.nanoTime();
		lossAtNanos = now;
		hudPopAtNanos = now;
	}

	public static synchronized void triggerProgressFlash() {
		progressFlashAtNanos = System.nanoTime();
	}

	public static synchronized void markEliminatedNow() {
		eliminatedAtNanos = System.nanoTime();
		lastEliminated = true;
	}

	public static synchronized void clearEliminated() {
		eliminatedAtNanos = 0L;
		lastEliminated = false;
	}

	/** Сколько секунд прошло с момента выбывания (>= 5.0 если вошли уже выбывшим). */
	public static float eliminatedElapsedSeconds() {
		if (eliminatedAtNanos == 0L) return 5.0f;
		long elapsed = System.nanoTime() - eliminatedAtNanos;
		if (elapsed <= 0L) return 0f;
		return elapsed / 1_000_000_000f;
	}

	/** 1 в момент события, плавно к 0. */
	public static float gainEffect() {
		return decay(gainAtNanos, GAIN_DURATION);
	}

	public static float lossEffect() {
		return decay(lossAtNanos, LOSS_DURATION);
	}

	public static float progressEffect() {
		return decay(progressFlashAtNanos, PROGRESS_DURATION);
	}

	public static float hudPopEffect() {
		return decay(hudPopAtNanos, HUD_POP_DURATION);
	}

	private static float decay(long startNanos, long durationNanos) {
		if (startNanos == 0) return 0f;
		long elapsed = System.nanoTime() - startNanos;
		if (elapsed < 0 || elapsed >= durationNanos) return 0f;
		float t = elapsed / (float) durationNanos;
		return (1f - t) * (1f - t);
	}

	public static synchronized void triggerVignette(int rgb, long durationNanos, float peakAlpha, boolean pulsing) {
		if (isModDisabled()) return;
		vignetteRgb = rgb & 0x00FFFFFF;
		vignetteStartNanos = System.nanoTime();
		vignetteDurationNanos = Math.max(1L, durationNanos);
		vignettePeakAlpha = Math.max(0f, Math.min(1f, peakAlpha));
		vignettePulsing = pulsing;
	}

	/** Текущий ARGB событийной виньетки (или 0 если не активна). */
	public static synchronized int eventVignetteArgb() {
		if (isModDisabled() || vignetteStartNanos == 0L || vignetteDurationNanos <= 0L) return 0;
		long elapsed = System.nanoTime() - vignetteStartNanos;
		if (elapsed < 0L || elapsed >= vignetteDurationNanos) return 0;
		float t = elapsed / (float) vignetteDurationNanos;
		float env = t < 0.12f ? (t / 0.12f) : (1f - (t - 0.12f) / 0.88f);
		env = env * env;
		float mod = 1f;
		if (vignettePulsing) {
			double secs = elapsed / 1_000_000_000.0;
			mod = (float) (0.68 + 0.32 * Math.sin(secs * 11.0));
		}
		int alpha = Math.max(0, Math.min(255, Math.round(vignettePeakAlpha * env * mod * 255f)));
		return alpha == 0 ? 0 : (alpha << 24) | vignetteRgb;
	}

	/** Новый вход/выход: данные предыдущего сервера не должны просачиваться. */
	public static synchronized void reset() {
		sync = null;
		screenData = null;
		lastLives = -1;
		lastProgress = -1;
		lastEliminated = false;
		eliminatedAtNanos = 0L;
		gainAtNanos = 0;
		lossAtNanos = 0;
		progressFlashAtNanos = 0;
		hudPopAtNanos = 0;
		vignetteStartNanos = 0;
		vignetteDurationNanos = 0;
		vignettePeakAlpha = 0;
		flyingHearts.clear();
		hudFloats.clear();
		tabBadges.clear();
		tabBadgeStyles.clear();
		optimisticOwnStyle = null;
		tabStates.clear();
		hardAdvancementIds.clear();
		com.reystin.ninelives.client.ui.AdvancementJump.clear();
		downloadStage = -1;
		downloadPercent = 0;
		awaitingScreenData = false;
		screenDataListener = null;
	}

	/** Компактная всплывающая анимация у счётчика жизней. */
	public static final class HudFloat {
		public final Component text;
		public final int rgb;
		public final Identifier iconTex;
		public final String badgeId;
		public final long startNanos;
		public final long durationNanos;

		public HudFloat(Component text, int rgb, Identifier iconTex, String badgeId,
				long startNanos, long durationNanos) {
			this.text = text;
			this.rgb = rgb;
			this.iconTex = iconTex;
			this.badgeId = badgeId;
			this.startNanos = startNanos;
			this.durationNanos = durationNanos;
		}

		public float progress() {
			return Math.max(0f, Math.min(1f, (System.nanoTime() - startNanos) / (float) durationNanos));
		}

		public boolean done() {
			return progress() >= 1f;
		}

		public float alpha() {
			float p = progress();
			if (p < 0.14f) return p / 0.14f;
			if (p > 0.68f) return Math.max(0f, (1f - p) / 0.32f);
			return 1f;
		}

		public float risePx() {
			float p = progress();
			// Плавный всплывающий сдвиг на 11px вверх (easeOutQuad).
			return (1f - (1f - p) * (1f - p)) * 11f;
		}
	}

	/** Летящее сердце при передаче. */
	public static final class FlyingHeart {
		public final String from;
		public final String to;
		public final int amount;
		public final boolean incoming;
		public final long startNanos;
		public final long durationNanos = 1_650_000_000L;

		public FlyingHeart(String from, String to, int amount, boolean incoming) {
			this.from = from;
			this.to = to;
			this.amount = amount;
			this.incoming = incoming;
			this.startNanos = System.nanoTime();
		}

		public float progress() {
			return Math.min(1f, (System.nanoTime() - startNanos) / (float) durationNanos);
		}

		public boolean done() {
			return progress() >= 1f;
		}
	}
}
