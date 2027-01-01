package com.reystin.ninelives.client.hud;

import com.reystin.ninelives.NineLives;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * Текстуры (пиксель-арт мода) и хелперы отрисовки.
 * В 26.3 blit принимает нормализованные UV — все координаты текстур здесь
 * задаются в пикселях и нормализуются в {@link #region}.
 */
public final class Textures {
	private static final String GUI = "textures/gui/";

	/** Сердца для HUD и строк (9×9). */
	public static final Identifier HEART_FULL = tex("heart_full.png");
	public static final Identifier HEART_HALF = tex("heart_half.png");
	public static final Identifier HEART_CRACKED = tex("heart_cracked.png");
	public static final Identifier HEART_FULL_GOLD = tex("heart_full_gold.png");
	/** Крупные сердца для экрана жизней (32×32). */
	public static final Identifier HEART_BIG_FULL = tex("heart_big_full.png");
	public static final Identifier HEART_BIG_CRACKED = tex("heart_big_cracked.png");
	public static final Identifier HEART_BIG_GOLD = tex("heart_big_gold.png");

	/** Панель 24×24, рамка 8 px (9-slice). */
	public static final Identifier PANEL = tex("panel.png");
	public static final Identifier PANEL_HIGHLIGHT = tex("panel_highlight.png");
	public static final Identifier BUTTON = tex("button.png");
	public static final Identifier BUTTON_HOVER = tex("button_hover.png");
	public static final Identifier TAB = tex("tab.png");
	public static final Identifier TAB_ACTIVE = tex("tab_active.png");
	public static final Identifier PROGRESS_FRAME = tex("progress_frame.png");
	public static final Identifier PROGRESS_FILL = tex("progress_fill.png");
	public static final Identifier BADGE = tex("badge.png");
	/** Тёмно-стеклянная бордово-золотая капсула (48×18, 9-slice border 5). */
	public static final Identifier HUD_PILL = tex("hud_pill.png");
	public static final Identifier HUD_PILL_HOVER = tex("hud_pill_hover.png");
	/** Радиальная виньетка (256×256) и мягкий ореол (64×64) для GPU-тонирования. */
	public static final Identifier VIGNETTE = tex("vignette.png");
	public static final Identifier HALO = tex("halo.png");
	/** Пиксельные иконки настроек (10×10), щита защиты (9×9) и галочки (9×9). */
	public static final Identifier ICON_GEAR = tex("icon_gear.png");
	public static final Identifier ICON_SHIELD = tex("icon_shield.png");
	public static final Identifier ICON_CHECK = tex("icon_check.png");

	/** 8 анимированных пиксельных бейджей для Tab (9×36, 4 кадра 9×9 по вертикали). */
	public static final Identifier BADGE_TIER_20 = tex("badge_tier_20.png");
	public static final Identifier BADGE_TIER_40 = tex("badge_tier_40.png");
	public static final Identifier BADGE_TIER_60 = tex("badge_tier_60.png");
	public static final Identifier BADGE_TIER_80 = tex("badge_tier_80.png");
	public static final Identifier BADGE_TIER_100 = tex("badge_tier_100.png");
	public static final Identifier BADGE_HEARTKEEPER = tex("badge_heartkeeper.png");
	public static final Identifier BADGE_DRAGON_SLAYER = tex("badge_dragon_slayer.png");
	public static final Identifier BADGE_CHEATED_DEATH = tex("badge_cheated_death.png");

	public static final int BADGE_ICON_SIZE = 9;
	public static final int BADGE_FRAMES = 4;
	public static final int BADGE_SHEET_H = BADGE_ICON_SIZE * BADGE_FRAMES;

	private static final java.util.Map<String, Identifier> BADGE_TEXTURES = java.util.Map.of(
			"tier_20", BADGE_TIER_20,
			"tier_40", BADGE_TIER_40,
			"tier_60", BADGE_TIER_60,
			"tier_80", BADGE_TIER_80,
			"tier_100", BADGE_TIER_100,
			"heartkeeper", BADGE_HEARTKEEPER,
			"dragon_slayer", BADGE_DRAGON_SLAYER,
			"cheated_death", BADGE_CHEATED_DEATH
	);

	public static Identifier badgeTexture(String badgeId) {
		if (badgeId == null || badgeId.isEmpty()) return null;
		return BADGE_TEXTURES.get(badgeId);
	}

	/** Отрисовка 4-кадрового анимированного бейджа 9×9 в указанный квадрат size×size. */
	public static void drawAnimatedBadge(GuiGraphicsExtractor g, String badgeId,
			int x, int y, int size, boolean animate) {
		Identifier tex = badgeTexture(badgeId);
		if (tex == null) return;
		int frame = animate ? (int) ((System.nanoTime() / 220_000_000L) % BADGE_FRAMES) : 0;
		int v0 = frame * BADGE_ICON_SIZE;
		region(g, tex, x, y, x + size, y + size, 0, v0, BADGE_ICON_SIZE, v0 + BADGE_ICON_SIZE,
				BADGE_ICON_SIZE, BADGE_SHEET_H);
	}

	/** Отрисовка 4-кадрового бейджа с ARGB-тонированием (например, затемнение для закрытого бейджа). */
	public static void drawAnimatedBadgeTinted(GuiGraphicsExtractor g, String badgeId,
			int x, int y, int size, boolean animate, int argb) {
		Identifier tex = badgeTexture(badgeId);
		if (tex == null || ((argb >>> 24) & 0xFF) == 0) return;
		int frame = animate ? (int) ((System.nanoTime() / 220_000_000L) % BADGE_FRAMES) : 0;
		g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0f, frame * (float) BADGE_ICON_SIZE,
				size, size, BADGE_ICON_SIZE, BADGE_ICON_SIZE, BADGE_ICON_SIZE, BADGE_SHEET_H, argb);
	}

	public static final int PANEL_TEX_SIZE = 24;
	public static final int PANEL_BORDER = 8;
	public static final int BUTTON_W = 96;
	public static final int BUTTON_H = 20;
	public static final int BUTTON_BORDER = 4;
	public static final int TAB_W = 88;
	public static final int TAB_H = 20;
	public static final int TAB_BORDER = 4;
	public static final int HUD_PILL_W = 48;
	public static final int HUD_PILL_H = 18;
	public static final int HUD_PILL_BORDER = 5;
	public static final int PROGRESS_W = 120;
	public static final int PROGRESS_H = 10;
	public static final int PROGRESS_INNER_W = 118;
	public static final int PROGRESS_INNER_H = 8;
	public static final int PROGRESS_CAP = 4;
	public static final int HEART_BIG_SIZE = 32;
	public static final int BADGE_SIZE = 16;
	public static final int VIGNETTE_SIZE = 256;
	public static final int HALO_SIZE = 64;

	/**
	 * Отрисовка участка текстуры. Координаты UV — в пикселях текстуры
	 * (texW × texH), нормализуются внутри.
	 */
	public static void region(GuiGraphicsExtractor g, Identifier tex,
			int x0, int y0, int x1, int y1,
			float u0, float v0, float u1, float v1, int texW, int texH) {
		g.blit(tex, x0, y0, x1, y1, u0 / texW, u1 / texW, v0 / texH, v1 / texH);
	}

	/** Отрисовка всей текстуры в прямоугольник произвольного размера. */
	public static void full(GuiGraphicsExtractor g, Identifier tex, int x, int y, int w, int h) {
		g.blit(tex, x, y, x + w, y + h, 0f, 1f, 0f, 1f);
	}

	/** Отрисовка текстуры с ARGB-тонированием (используется для виньетки и ореола). */
	public static void fullTinted(GuiGraphicsExtractor g, Identifier tex,
			int x, int y, int w, int h, int texW, int texH, int argb) {
		if (((argb >>> 24) & 0xFF) == 0 || w <= 0 || h <= 0) return;
		g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0f, 0f, w, h, texW, texH, texW, texH, argb);
	}

	/** Плавная полноэкранная радиальная виньетка указанного ARGB-цвета. */
	public static void vignette(GuiGraphicsExtractor g, int screenW, int screenH, int argb) {
		fullTinted(g, VIGNETTE, 0, 0, screenW, screenH, VIGNETTE_SIZE, VIGNETTE_SIZE, argb);
	}

	/** Мягкое круглое свечение вокруг точки (cx, cy). */
	public static void halo(GuiGraphicsExtractor g, int cx, int cy, int radius, int argb) {
		fullTinted(g, HALO, cx - radius, cy - radius, radius * 2, radius * 2, HALO_SIZE, HALO_SIZE, argb);
	}

	/** 9-slice: углы 8 px, края и центр растягиваются. */
	public static void nineSlice(GuiGraphicsExtractor g, Identifier tex, int x, int y, int width, int height) {
		nineSlice(g, tex, x, y, width, height, PANEL_TEX_SIZE, PANEL_TEX_SIZE, PANEL_BORDER);
	}

	/** 9-slice для неквадратных текстур (кнопки, вкладки, капсулы). */
	public static void nineSlice(GuiGraphicsExtractor g, Identifier tex, int x, int y, int width, int height,
			int texW, int texH, int border) {
		int r = border;
		if (width < r * 2 || height < r * 2) {
			full(g, tex, x, y, width, height);
			return;
		}
		region(g, tex, x + r, y + r, x + width - r, y + height - r, r, r, texW - r, texH - r, texW, texH);
		region(g, tex, x + r, y, x + width - r, y + r, r, 0, texW - r, r, texW, texH);
		region(g, tex, x + r, y + height - r, x + width - r, y + height, r, texH - r, texW - r, texH, texW, texH);
		region(g, tex, x, y + r, x + r, y + height - r, 0, r, r, texH - r, texW, texH);
		region(g, tex, x + width - r, y + r, x + width, y + height - r, texW - r, r, texW, texH - r, texW, texH);
		region(g, tex, x, y, x + r, y + r, 0, 0, r, r, texW, texH);
		region(g, tex, x + width - r, y, x + width, y + r, texW - r, 0, texW, r, texW, texH);
		region(g, tex, x, y + height - r, x + r, y + height, 0, texH - r, r, texH, texW, texH);
		region(g, tex, x + width - r, y + height - r, x + width, y + height, texW - r, texH - r, texW, texH, texW, texH);
	}

	/** Кнопка: 9-slice из button.png / button_hover.png. */
	public static void button(GuiGraphicsExtractor g, boolean hovered, int x, int y, int width, int height) {
		nineSlice(g, hovered ? BUTTON_HOVER : BUTTON, x, y, width, height, BUTTON_W, BUTTON_H, BUTTON_BORDER);
	}

	/** Вкладка: 9-slice из tab.png / tab_active.png. */
	public static void tab(GuiGraphicsExtractor g, boolean active, int x, int y, int width, int height) {
		nineSlice(g, active ? TAB_ACTIVE : TAB, x, y, width, height, TAB_W, TAB_H, TAB_BORDER);
	}

	/** Бордово-золотая капсула HUD / кнопки инвентаря. */
	public static void hudPill(GuiGraphicsExtractor g, boolean hovered, int x, int y, int width, int height) {
		nineSlice(g, hovered ? HUD_PILL_HOVER : HUD_PILL, x, y, width, height,
				HUD_PILL_W, HUD_PILL_H, HUD_PILL_BORDER);
	}

	/** Горизонтальное растяжение с фиксированными торцами (полосы прогресса). */
	public static void hStretch(GuiGraphicsExtractor g, Identifier tex, int x, int y, int width, int height,
			int texW, int texH, int cap) {
		if (width <= 0) return;
		if (width <= cap * 2) {
			int left = width / 2;
			int right = width - left;
			if (left > 0) region(g, tex, x, y, x + left, y + height, 0, 0, left, texH, texW, texH);
			if (right > 0) region(g, tex, x + left, y, x + width, y + height, texW - right, 0, texW, texH, texW, texH);
			return;
		}
		region(g, tex, x, y, x + cap, y + height, 0, 0, cap, texH, texW, texH);
		region(g, tex, x + cap, y, x + width - cap, y + height, cap, 0, texW - cap, texH, texW, texH);
		region(g, tex, x + width - cap, y, x + width, y + height, texW - cap, 0, texW, texH, texW, texH);
	}

	/**
	 * Скруглённая золотая заливка полосы прогресса с мягким переливом.
	 * Торцы соответствуют скруглению {@link #PROGRESS_FRAME}.
	 */
	public static void progressFill(GuiGraphicsExtractor g, int x, int y, int fillW, int h, boolean shimmer) {
		if (fillW <= 0) return;
		hStretch(g, PROGRESS_FILL, x, y, fillW, h, PROGRESS_INNER_W, PROGRESS_INNER_H, 3);
		if (shimmer && fillW >= 12) {
			float phase = (System.nanoTime() % 2_600_000_000L) / 2_600_000_000f;
			int bandW = Math.min(26, Math.max(10, fillW / 3));
			int travel = fillW + bandW;
			int bx = x - bandW + Math.round(phase * travel);
			int cx0 = Math.max(x + 2, bx);
			int cx1 = Math.min(x + fillW - 2, bx + bandW);
			if (cx1 > cx0) {
				g.fill(cx0, y + 1, cx1, y + h - 1, 0x3CFFF6D6);
			}
		}
	}

	private static Identifier tex(String name) {
		return Identifier.fromNamespaceAndPath(NineLives.MOD_ID, GUI + name);
	}

	private Textures() {
	}
}
