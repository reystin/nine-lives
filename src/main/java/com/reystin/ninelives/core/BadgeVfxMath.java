package com.reystin.ninelives.core;

/**
 * Чистая математика для визуальных эффектов 3D-бейджей (динамический наклон,
 * жизненный цикл всплывающих искр и тонировка billboard-ореола).
 * Без клиентских зависимостей, чтобы код и тесты оставались совместимыми с {@code -Pvariant=server}.
 */
public final class BadgeVfxMath {
	/** Базовая амплитуда наклона по X и Z (градусы), чтобы грани ловили свет под разными углами. */
	public static final float TILT_X_AMP_DEG = 5.5f;
	public static final float TILT_Z_AMP_DEG = 4.5f;
	public static final float STATIC_TILT_X_DEG = 4.0f;
	public static final float STATIC_TILT_Z_DEG = -3.0f;

	/** Умеренная прозрачность мягкого billboard-bloom под RenderTypes.eyes (TRANSLUCENT в 26.3). */
	public static final int DEFAULT_GLOW_ALPHA = 0x64;

	private BadgeVfxMath() {
	}

	/** Динамический наклон 3D-модели по оси X (градусы). */
	public static float tiltXDeg(float timeTicks, boolean animateTilt) {
		if (!animateTilt) return STATIC_TILT_X_DEG;
		return (float) Math.sin(timeTicks * 0.07) * TILT_X_AMP_DEG;
	}

	/** Динамический наклон 3D-модели по оси Z (градусы). */
	public static float tiltZDeg(float timeTicks, boolean animateTilt) {
		if (!animateTilt) return STATIC_TILT_Z_DEG;
		return (float) Math.cos(timeTicks * 0.055) * TILT_Z_AMP_DEG;
	}

	/**
	 * Циклическая фаза жизни всплывающей искры в {@code [0, 1)}.
	 * При {@code !animate || spinSpeed <= 0} искры замирают на равномерно разнесённых видимых фазах.
	 */
	public static float sparklePhase(float timeTicks, int index, int count, boolean animate, float spinSpeed) {
		int safeCount = Math.max(1, count);
		int safeIdx = ((index % safeCount) + safeCount) % safeCount;
		if (!animate || spinSpeed <= 0.0f) {
			return 0.15f + (safeIdx + 0.5f) * (0.70f / safeCount);
		}
		float raw = timeTicks * 0.035f * spinSpeed + safeIdx * (1.0f / safeCount);
		float wrapped = raw % 1.0f;
		if (wrapped < 0.0f) wrapped += 1.0f;
		// Защита от -0.0f и 1.0f при округлении float.
		return wrapped >= 1.0f ? 0.0f : wrapped;
	}

	/** Вертикальное смещение искры в пространстве ModelPart (-Y вверх): плавный подъём снизу вверх. */
	public static float sparkleYOffset(float phase) {
		float p = clamp01(phase);
		return 0.26f + (-0.30f - 0.26f) * p;
	}

	/** Плавная огибающая масштаба искры: 0 снизу -> 1 в середине -> 0 сверху. */
	public static float sparkleScale(float phase) {
		float p = clamp01(phase);
		return (float) Math.sin(p * Math.PI);
	}

	/** Собирает ARGB-цвет для bloom-спрайта из базового цвета палитры и зажатой альфы {@code [0..255]}. */
	public static int glowTintArgb(int primaryArgb, int alpha) {
		int clampedAlpha = Math.max(0, Math.min(255, alpha));
		return (clampedAlpha << 24) | (primaryArgb & 0x00FFFFFF);
	}

	/**
	 * Чередующийся микро-разнос половины высоты (в пикселях модели) для чётных/нечётных сегментов
	 * восьмиугольных колец ({@code haloRing}, {@code crown_halo}), устраняющий компланарный z-fighting на стыках.
	 */
	public static float haloSegmentHalfHeightStagger(int segmentIndex) {
		return (segmentIndex & 1) == 0 ? 0.015f : 0.0f;
	}

	/**
	 * Определяет, рендерится ли бейдж в 3D-мире (нужно вращать billboard по {@code mainCamera().rotation()})
	 * или в GUI-портрете инвентаря ({@code GuiEntityRenderer}, камера уже смотрит строго по -Z).
	 * Учитывает инверсию оси Y для перевёрнутых игроков ({@code Dinnerbone} / {@code Grumm}).
	 */
	public static boolean isWorldBillboard(float poseM11, boolean isUpsideDown) {
		return (poseM11 < 0.0f) ^ isUpsideDown;
	}

	/** Единая проверка активности анимаций бейджа (уважает тумблер анимаций и {@code spinSpeed > 0}). */
	public static boolean shouldAnimate(boolean configAnimations, float spinSpeed) {
		return configAnimations && Float.isFinite(spinSpeed) && spinSpeed > 0.0f;
	}

	/** Пульсация раскалённого ядра пламени ({@code TIER_80}) в диапазоне ~{@code [0.90, 1.12]}. */
	public static float flamePulseScale(float timeTicks, boolean animate) {
		if (!animate) return 1.0f;
		return 1.01f + 0.11f * (float) Math.sin(timeTicks * 0.31);
	}

	/** Вертикальное вытягивание отдельного языка пламени (разные фазы для живого мерцания). */
	public static float flameTongueScaleY(float timeTicks, int tongueIndex, boolean animate) {
		int idx = ((tongueIndex % 4) + 4) % 4;
		if (!animate) {
			return 0.88f + idx * 0.08f;
		}
		double phase = idx * 1.57079632679 + idx * 0.35;
		double speed = 0.34 + idx * 0.045;
		double wave = Math.sin(timeTicks * speed + phase) * 0.72
				+ Math.sin(timeTicks * (speed * 1.85) + phase * 1.7) * 0.28;
		return (float) (0.98 + 0.24 * wave);
	}

	/** Органичное покачивание языка пламени (радианы) для эффекта живого огня. */
	public static float flameTongueSwayRad(float timeTicks, int tongueIndex, boolean animate) {
		int idx = ((tongueIndex % 4) + 4) % 4;
		if (!animate) {
			return (idx % 2 == 0 ? 0.10f : -0.10f);
		}
		double phase = idx * 1.85 + 0.4;
		double speed = 0.28 + idx * 0.035;
		return (float) (Math.sin(timeTicks * speed + phase) * 0.20);
	}

	/** Циклическая фаза взлетающего из пламени уголька в {@code [0, 1)}. */
	public static float flameEmberPhase(float timeTicks, int emberIndex, int count, boolean animate) {
		int safeCount = Math.max(1, count);
		int safeIdx = ((emberIndex % safeCount) + safeCount) % safeCount;
		if (!animate) {
			return 0.25f + (safeIdx + 0.5f) * (0.50f / safeCount);
		}
		float raw = timeTicks * 0.052f + safeIdx * (1.0f / safeCount);
		float wrapped = raw % 1.0f;
		if (wrapped < 0.0f) wrapped += 1.0f;
		return wrapped >= 1.0f ? 0.0f : wrapped;
	}

	private static float clamp01(float value) {
		if (!Float.isFinite(value)) return 0.0f;
		return Math.max(0.0f, Math.min(1.0f, value));
	}
}
