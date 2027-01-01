package com.reystin.ninelives.client.ui;

import com.reystin.ninelives.client.hud.Textures;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Стилизованный тост Nine Lives (9-slice бордово-золотая панель, ореол за сердцем,
 * цветной акцент и плавно убывающая полоска оставшегося времени).
 *
 * Исправление 1.1.0: в MC 26.3 {@link #update(ToastManager, long)} получает
 * прошедшее время видимости в мс (а не Unix epoch), поэтому сравнение идёт
 * напрямую с {@code DISPLAY_MS * notificationDisplayTimeMultiplier}.
 */
public class NineLivesToast implements Toast {
	private static final int WIDTH = 166;
	private static final int HEIGHT = 34;
	private static final long DISPLAY_MS = 4000L;

	private final Component title;
	private final Component subtitle;
	private final Kind kind;
	private Visibility wantedVisibility = Visibility.SHOW;
	private double durationMs = DISPLAY_MS;

	public NineLivesToast(Component title, Component subtitle, Kind kind) {
		this.title = title;
		this.subtitle = subtitle;
		this.kind = kind;
	}

	@Override
	public int width() {
		return WIDTH;
	}

	@Override
	public int height() {
		return HEIGHT;
	}

	@Override
	public Visibility getWantedVisibility() {
		return wantedVisibility;
	}

	@Override
	public void update(ToastManager manager, long fullyVisibleForMs) {
		this.durationMs = Math.max(1000.0, DISPLAY_MS * manager.getNotificationDisplayTimeMultiplier());
		this.wantedVisibility = fullyVisibleForMs >= this.durationMs ? Visibility.HIDE : Visibility.SHOW;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, Font font, long fullyVisibleForMs) {
		boolean gold = kind == Kind.GOLD;
		int accent = gold ? 0xFFFFD980 : 0xFFFF4D5A;
		int glowColor = gold ? 0x55FFD980 : 0x55FF3344;

		// Тёмная стеклянная панель 9-slice.
		Textures.nineSlice(graphics, gold ? Textures.PANEL_HIGHLIGHT : Textures.PANEL, 0, 0, WIDTH, HEIGHT);

		// Левый цветовой маркер события.
		graphics.fill(4, 5, 6, HEIGHT - 6, accent);

		// Ореол и сердце.
		int iconCx = 16;
		int iconCy = HEIGHT / 2 - 1;
		Textures.halo(graphics, iconCx, iconCy, 11, glowColor);
		Identifier icon = gold ? Textures.HEART_FULL_GOLD : Textures.HEART_CRACKED;
		Textures.full(graphics, icon, iconCx - 5, iconCy - 5, 10, 10);

		// Заголовок и подпись.
		int textX = 28;
		int maxTextW = WIDTH - textX - 8;
		if (subtitle != null && !subtitle.getString().isEmpty()) {
			var titleLines = font.split(title, maxTextW);
			if (!titleLines.isEmpty()) {
				graphics.text(font, titleLines.get(0), textX, 6, gold ? 0xFFFFE7A8 : 0xFFFFC0C6, true);
			}
			var subLines = font.split(subtitle, maxTextW);
			if (!subLines.isEmpty()) {
				graphics.text(font, subLines.get(0), textX, 18, 0xFFC5B8BE, false);
			}
		} else {
			var titleLines = font.split(title, maxTextW);
			if (!titleLines.isEmpty()) {
				graphics.text(font, titleLines.get(0), textX, (HEIGHT - 10) / 2,
						gold ? 0xFFFFE7A8 : 0xFFFFC0C6, true);
			}
		}

		// Плавная полоска оставшегося времени по нижнему краю панели.
		float remaining = Math.max(0f, Math.min(1f, 1f - (float) (fullyVisibleForMs / this.durationMs)));
		int barTotalW = WIDTH - 10;
		int barW = Math.round(barTotalW * remaining);
		if (barW > 0) {
			graphics.fill(5, HEIGHT - 4, 5 + barW, HEIGHT - 3, (0xAA << 24) | (accent & 0x00FFFFFF));
		}
	}

	/** Кинд тоста: золотой (получение / возврат) или красный (потеря / выбывание). */
	public enum Kind {
		GOLD,
		RED
	}
}
