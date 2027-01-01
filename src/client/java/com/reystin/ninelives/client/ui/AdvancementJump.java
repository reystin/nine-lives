package com.reystin.ninelives.client.ui;

import com.reystin.ninelives.client.ClientState;
import com.reystin.ninelives.client.compat.BetterAdvancementsCompat;
import com.reystin.ninelives.client.hud.Textures;
import com.reystin.ninelives.config.NLClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.resources.Identifier;

/**
 * Плавный переход из экрана Nine Lives к конкретному узлу в древе достижений
 * (ванильном или Better Advancements): выбор вкладки, плавный ease-out пан камеры
 * и золотая пульсирующая подсветка узла на 2.6 секунды.
 */
public final class AdvancementJump {
	private static final long PAN_DURATION_NANOS = 440_000_000L;
	private static final long HIGHLIGHT_DURATION_NANOS = 2_600_000_000L;

	private static Identifier targetId;
	private static Screen returnScreen;
	private static boolean tabSwitched;
	private static boolean panInitialized;
	private static boolean panCancelled;
	private static double panStartX;
	private static double panStartY;
	private static long panStartNanos;
	private static long highlightStartNanos;

	private AdvancementJump() {
	}

	/** Открыть древо достижений (Better Advancements при наличии, иначе ванильное) и сфокусироваться на узле. */
	public static boolean jumpTo(String rawId, Screen returnTo) {
		if (rawId == null || rawId.isEmpty() || ClientState.isModDisabled()) return false;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.player.connection == null) return false;
		Identifier id = Identifier.tryParse(rawId);
		if (id == null) return false;

		long now = System.nanoTime();
		targetId = id;
		returnScreen = returnTo instanceof LivesScreen ? returnTo : null;
		tabSwitched = false;
		panInitialized = false;
		panCancelled = false;
		panStartNanos = now;
		highlightStartNanos = now;

		Screen tree = BetterAdvancementsCompat.createScreen(mc, returnTo);
		if (tree == null) {
			tree = new AdvancementsScreen(mc.player.connection.getAdvancements(), returnTo);
		}
		mc.gui.setScreen(tree);
		return true;
	}

	/** Вернуть сохранённый экран LivesScreen (если переход был из него) и очистить состояние прыжка. */
	public static Screen takeReturnScreen() {
		Screen s = returnScreen;
		clear();
		return s;
	}

	public static Identifier targetId() {
		return targetId;
	}

	public static boolean hasPendingTabSwitch() {
		return targetId != null && !tabSwitched;
	}

	public static void markTabSwitched() {
		tabSwitched = true;
	}

	public static boolean isPanning() {
		if (targetId == null || panCancelled) return false;
		if (!panInitialized) return true;
		if (!NLClientConfig.get().animations) return false;
		return (System.nanoTime() - panStartNanos) < PAN_DURATION_NANOS;
	}

	/** Инициализировать старт камеры для плавного пана; возвращает true, если это первый кадр. */
	public static boolean initPanIfNeeded(double currentX, double currentY) {
		if (panInitialized) return false;
		panInitialized = true;
		panStartX = currentX;
		panStartY = currentY;
		panStartNanos = System.nanoTime();
		return true;
	}

	public static double panStartX() {
		return panStartX;
	}

	public static double panStartY() {
		return panStartY;
	}

	/** Коэффициент плавности easeOutCubic [0..1] для текущего кадра пана. */
	public static double panEase() {
		if (!NLClientConfig.get().animations) return 1.0;
		double t = Math.max(0.0, Math.min(1.0, (System.nanoTime() - panStartNanos) / (double) PAN_DURATION_NANOS));
		double inv = 1.0 - t;
		return 1.0 - inv * inv * inv;
	}

	/** Пользователь сам двигает древо — немедленно отдаём управление камерой. */
	public static void cancelPan() {
		panCancelled = true;
	}

	public static void clear() {
		targetId = null;
		returnScreen = null;
		tabSwitched = false;
		panInitialized = false;
		panCancelled = false;
	}

	/** Активна ли сейчас 2.6-секундная золотая подсветка указанного узла. */
	public static boolean isHighlighting(String advancementId) {
		if (targetId == null || advancementId == null) return false;
		if (!targetId.toString().equals(advancementId)) return false;
		long elapsed = System.nanoTime() - highlightStartNanos;
		if (elapsed < 0L || elapsed >= HIGHLIGHT_DURATION_NANOS) {
			return false;
		}
		return true;
	}

	/** Коэффициент прозрачности [0..1] золотой подсветки. */
	public static float highlightAlpha() {
		if (targetId == null) return 0f;
		long elapsed = System.nanoTime() - highlightStartNanos;
		if (elapsed < 0L || elapsed >= HIGHLIGHT_DURATION_NANOS) return 0f;
		float t = elapsed / (float) HIGHLIGHT_DURATION_NANOS;
		float fade = t < 0.1f ? (t / 0.1f) : (t > 0.65f ? Math.max(0f, (1f - t) / 0.35f) : 1f);
		float pulse = NLClientConfig.get().animations
				? (float) (0.72 + 0.28 * Math.sin(elapsed / 110_000_000.0)) : 1f;
		return fade * pulse;
	}

	/** Золотое пульсирующее кольцо и мягкий ореол вокруг выбранного узла (26×26). */
	public static void drawHighlight(GuiGraphicsExtractor g, int boxX, int boxY, int boxSize) {
		float alphaF = highlightAlpha();
		if (alphaF <= 0.02f) return;

		int cx = boxX + boxSize / 2;
		int cy = boxY + boxSize / 2;
		int haloAlpha = Math.max(0, Math.min(255, Math.round(alphaF * 145f)));
		Textures.halo(g, cx, cy, Math.round(boxSize * 0.92f), (haloAlpha << 24) | 0x00FFD980);

		int pad = NLClientConfig.get().animations
				? (Math.sin(System.nanoTime() / 120_000_000.0) > 0 ? 3 : 2) : 2;
		int x0 = boxX - pad;
		int y0 = boxY - pad;
		int x1 = boxX + boxSize + pad;
		int y1 = boxY + boxSize + pad;
		int ringAlpha = Math.max(0, Math.min(255, Math.round(alphaF * 245f)));
		int dark = (Math.round(ringAlpha * 0.85f) << 24) | 0x0026070F;
		int gold = (ringAlpha << 24) | 0x00FFD95A;
		int inner = (Math.round(ringAlpha * 0.78f) << 24) | 0x00FFF8DC;

		// Тёмная контрастная обводка 1px снаружи (чтобы золото читалось даже на светлом Энде).
		g.fill(x0 - 1, y0 - 1, x1 + 1, y0, dark);
		g.fill(x0 - 1, y1, x1 + 1, y1 + 1, dark);
		g.fill(x0 - 1, y0, x0, y1, dark);
		g.fill(x1, y0, x1 + 1, y1, dark);
		// Внешняя золотая рамка 2px.
		g.fill(x0, y0, x1, y0 + 2, gold);
		g.fill(x0, y1 - 2, x1, y1, gold);
		g.fill(x0, y0 + 2, x0 + 2, y1 - 2, gold);
		g.fill(x1 - 2, y0 + 2, x1, y1 - 2, gold);
		// Тонкий светлый внутренний блик.
		g.fill(x0 + 2, y0 + 2, x1 - 2, y0 + 3, inner);
		g.fill(x0 + 2, y1 - 3, x1 - 2, y1 - 2, inner);
	}

	/** Компактное золотое ♥ в правом верхнем углу узла хард/супер-челленджа. */
	public static void drawHardBadge(GuiGraphicsExtractor g, int boxX, int boxY, int boxSize) {
		int sz = 7;
		int hx = boxX + boxSize - sz + 2;
		int hy = boxY - 2;
		g.fill(hx - 1, hy - 1, hx + sz + 1, hy + sz + 1, 0xAA1A060B);
		Textures.full(g, Textures.HEART_FULL_GOLD, hx, hy, sz, sz);
	}
}
