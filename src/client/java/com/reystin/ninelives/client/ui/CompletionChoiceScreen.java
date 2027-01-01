package com.reystin.ninelives.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import com.reystin.ninelives.NineLives;
import com.reystin.ninelives.client.ClientNet;
import com.reystin.ninelives.client.hud.Textures;
import com.reystin.ninelives.config.NLClientConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * Экран выбора при выполнении 100% достижений активного режима:
 * - Пользователь кликает мышкой по нужной карточке («Простой режим» слева или
 *   «Мастер пол-сердца» справа), чтобы выбрать её;
 * - Затем подтверждает выбор нажатием кнопки «Применить» внизу окна.
 *
 * Единый расчёт геометрии {@link #computeLayout()} используется и при отрисовке,
 * и при обработке кликов — никаких рассинхронизаций при любом uiScale или ресайзе.
 */
public class CompletionChoiceScreen extends Screen {
	private static final int PANEL_W = 396;
	private static final int PANEL_H = 236;
	private static final int CARD_W = 178;
	private static final int CARD_H = 128;
	private static final int APPLY_W = 156;
	private static final int APPLY_H = 22;

	private final int modeDone;
	private final int modeTotal;
	private final Screen parent;

	/** -1 = ничего не выбрано, 0 = Простой режим (отключить мод), 1 = Мастер пол-сердца. */
	private int selectedChoice = -1;
	/** Краткая подсветка карточек, если нажали «Применить» до выбора карточки. */
	private long nudgeStartNanos;

	public CompletionChoiceScreen(int modeDone, int modeTotal) {
		this(modeDone, modeTotal, null, -1);
	}

	public CompletionChoiceScreen(int modeDone, int modeTotal, Screen parent) {
		this(modeDone, modeTotal, parent, -1);
	}

	public CompletionChoiceScreen(int modeDone, int modeTotal, Screen parent, int initialSelection) {
		super(Component.translatable("ninelives.completion.title"));
		this.modeDone = modeDone;
		this.modeTotal = modeTotal;
		this.parent = parent;
		this.selectedChoice = (initialSelection == 0 || initialSelection == 1) ? initialSelection : -1;
	}

	public int selectedChoice() {
		return selectedChoice;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** Безопасный масштаб: уважает uiScale, но гарантирует полное попадание окна в экран. */
	private float effectiveScale() {
		float desired = Math.max(0.5f, Math.min(2.0f, NLClientConfig.get().uiScale));
		float fitW = Math.max(0.45f, (this.width - 12f) / PANEL_W);
		float fitH = Math.max(0.45f, (this.height - 12f) / PANEL_H);
		return Math.min(desired, Math.min(fitW, fitH));
	}

	private record Layout(
			float scale, int w, int h,
			int panelX, int panelY, int cx,
			int closeX, int closeY,
			int leftX, int rightX, int cardsY,
			int applyX, int applyY
	) {
	}

	private Layout computeLayout() {
		float scale = effectiveScale();
		int w = Math.round(this.width / scale);
		int h = Math.round(this.height / scale);
		int panelX = (w - PANEL_W) / 2;
		int panelY = (h - PANEL_H) / 2;
		int cx = panelX + PANEL_W / 2;
		int closeX = panelX + PANEL_W - 24;
		int closeY = panelY + 8;
		int cardsY = panelY + 62;
		int leftX = panelX + 14;
		int rightX = panelX + PANEL_W - 14 - CARD_W;
		int applyX = cx - APPLY_W / 2;
		int applyY = panelY + PANEL_H - 32;
		return new Layout(scale, w, h, panelX, panelY, cx, closeX, closeY, leftX, rightX, cardsY, applyX, applyY);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);

		Layout l = computeLayout();
		graphics.pose().pushMatrix();
		graphics.pose().scale(l.scale, l.scale);

		float mx = mouseX / l.scale;
		float my = mouseY / l.scale;
		boolean animate = NLClientConfig.get().animations;

		float nudge = 0f;
		if (nudgeStartNanos != 0L) {
			long elapsed = System.nanoTime() - nudgeStartNanos;
			if (elapsed >= 0L && elapsed < 520_000_000L) {
				float t = elapsed / 520_000_000f;
				nudge = (float) Math.sin(t * Math.PI * 2.0) * (1f - t);
				nudge = Math.abs(nudge);
			} else {
				nudgeStartNanos = 0L;
			}
		}

		graphics.fill(0, 0, l.w, l.h, 0x8C000000);
		LivesScreen.drawPanel(graphics, l.panelX, l.panelY, PANEL_W, PANEL_H);

		// Заголовок с анимированной Короной Мастера и крестиком.
		Textures.halo(graphics, l.cx, l.panelY + 21, 26, 0x48FFD980);
		Textures.drawAnimatedBadge(graphics, "tier_100", l.cx - 7, l.panelY + 10, 14, animate);

		boolean closeHover = inside(mx, my, l.closeX, l.closeY, 14, 14);
		graphics.fill(l.closeX, l.closeY, l.closeX + 14, l.closeY + 14, closeHover ? 0x66A03048 : 0x331A0A10);
		graphics.centeredText(this.font, Component.literal("×"), l.closeX + 7, l.closeY + 3,
				closeHover ? 0xFFFFFFFF : 0xFFC9BFC4);

		graphics.centeredText(this.font, this.title, l.cx, l.panelY + 28, 0xFFFFD980);
		Component subtitle = Component.translatable("ninelives.completion.subtitle", modeDone, modeTotal);
		graphics.centeredText(this.font, subtitle, l.cx, l.panelY + 41, 0xFFC9BFC4);
		graphics.fill(l.panelX + 16, l.panelY + 54, l.panelX + PANEL_W - 16, l.panelY + 55, 0x44D9A441);

		// Левая карточка: Простой режим (полное отключение мода).
		boolean leftHover = inside(mx, my, l.leftX, l.cardsY, CARD_W, CARD_H);
		boolean leftSelected = selectedChoice == 0;
		drawSelectableCard(graphics, l.leftX, l.cardsY, CARD_W, CARD_H, false, leftSelected, leftHover, nudge);

		if (leftSelected) {
			Textures.halo(graphics, l.leftX + CARD_W / 2, l.cardsY + 16, 16, 0x44E6A8B8);
		}
		Textures.full(graphics, Textures.HEART_CRACKED, l.leftX + CARD_W / 2 - 6, l.cardsY + 10, 12, 12);
		graphics.centeredText(this.font, Component.translatable("ninelives.completion.simple.title"),
				l.leftX + CARD_W / 2, l.cardsY + 26, leftSelected ? 0xFFFFFFFF : 0xFFE6DCE0);

		int ly = l.cardsY + 40;
		ly = drawBullet(graphics, l.leftX + 10, ly, CARD_W - 20,
				Component.translatable("ninelives.completion.simple.line1"), 0xFFC4B6BC);
		ly = drawBullet(graphics, l.leftX + 10, ly + 3, CARD_W - 20,
				Component.translatable("ninelives.completion.simple.line2"), 0xFFC4B6BC);
		drawBullet(graphics, l.leftX + 10, ly + 3, CARD_W - 20,
				Component.translatable("ninelives.completion.simple.line3"), 0xFFA6969C);

		drawCardFooterBadge(graphics, l.leftX, l.cardsY, CARD_W, CARD_H, false, leftSelected, leftHover);

		// Правая карточка: Мастер пол-сердца (золотой акцент).
		boolean rightHover = inside(mx, my, l.rightX, l.cardsY, CARD_W, CARD_H);
		boolean rightSelected = selectedChoice == 1;
		drawSelectableCard(graphics, l.rightX, l.cardsY, CARD_W, CARD_H, true, rightSelected, rightHover, nudge);

		Textures.halo(graphics, l.rightX + CARD_W / 2, l.cardsY + 16, rightSelected ? 20 : 16,
				rightSelected ? 0x72FFD980 : 0x4DFFD980);
		Textures.full(graphics, Textures.HEART_FULL_GOLD, l.rightX + CARD_W / 2 - 6, l.cardsY + 10, 12, 12);
		graphics.centeredText(this.font, Component.translatable("ninelives.completion.master.title"),
				l.rightX + CARD_W / 2, l.cardsY + 26, rightSelected ? 0xFFFFF0BC : 0xFFFFD980);

		int ry = l.cardsY + 40;
		ry = drawBullet(graphics, l.rightX + 10, ry, CARD_W - 20,
				Component.translatable("ninelives.completion.master.line1"), 0xFFF2E6D0);
		ry = drawBullet(graphics, l.rightX + 10, ry + 3, CARD_W - 20,
				Component.translatable("ninelives.completion.master.line2"), 0xFFB8F4FF);
		drawBullet(graphics, l.rightX + 10, ry + 3, CARD_W - 20,
				Component.translatable("ninelives.completion.master.line3"), 0xFFFFDF8A);

		drawCardFooterBadge(graphics, l.rightX, l.cardsY, CARD_W, CARD_H, true, rightSelected, rightHover);

		// Нижняя кнопка «Применить» (активна только после выбора карточки).
		boolean canApply = selectedChoice == 0 || selectedChoice == 1;
		boolean applyHover = canApply && inside(mx, my, l.applyX, l.applyY, APPLY_W, APPLY_H);
		if (canApply) {
			Textures.button(graphics, true, l.applyX, l.applyY, APPLY_W, APPLY_H);
			if (applyHover) {
				graphics.fill(l.applyX + 2, l.applyY + 2, l.applyX + APPLY_W - 2, l.applyY + APPLY_H - 2, 0x2CFFF0BC);
			}
			graphics.centeredText(this.font, Component.translatable("ninelives.completion.apply"),
					l.applyX + APPLY_W / 2, l.applyY + 7, applyHover ? 0xFFFFFFFF : 0xFFFFE8A8);
		} else {
			graphics.fill(l.applyX, l.applyY, l.applyX + APPLY_W, l.applyY + APPLY_H, 0x3A160D11);
			int mutedBorder = 0x555E4E56;
			graphics.fill(l.applyX, l.applyY, l.applyX + APPLY_W, l.applyY + 1, mutedBorder);
			graphics.fill(l.applyX, l.applyY + APPLY_H - 1, l.applyX + APPLY_W, l.applyY + APPLY_H, mutedBorder);
			graphics.fill(l.applyX, l.applyY, l.applyX + 1, l.applyY + APPLY_H, mutedBorder);
			graphics.fill(l.applyX + APPLY_W - 1, l.applyY, l.applyX + APPLY_W, l.applyY + APPLY_H, mutedBorder);
			graphics.centeredText(this.font, Component.translatable("ninelives.completion.apply"),
					l.applyX + APPLY_W / 2, l.applyY + 7, 0xFF7B6E74);
		}

		graphics.pose().popMatrix();
	}

	private void drawSelectableCard(GuiGraphicsExtractor g, int x, int y, int w, int h,
			boolean goldenAccent, boolean selected, boolean hovered, float nudge) {
		int bg;
		int border;
		if (selected) {
			bg = goldenAccent ? 0x5C48281E : 0x523B202C;
			border = goldenAccent ? 0xFFFFE38A : 0xFFE8B4C4;
		} else if (hovered) {
			bg = goldenAccent ? 0x423A2226 : 0x362A1B22;
			border = goldenAccent ? 0xDDE8B85C : 0xBBA88E9A;
		} else {
			bg = goldenAccent ? 0x2E2A181E : 0x241A1016;
			border = goldenAccent ? 0x88B88B38 : 0x55745864;
		}

		g.fill(x, y, x + w, y + h, bg);
		if (nudge > 0.05f && !selected) {
			int na = Math.max(0, Math.min(255, Math.round(nudge * 110f)));
			g.fill(x + 1, y + 1, x + w - 1, y + h - 1, (na << 24) | 0x00FFD980);
		}

		int thick = selected ? 2 : 1;
		g.fill(x, y, x + w, y + thick, border);
		g.fill(x, y + h - thick, x + w, y + h, border);
		g.fill(x, y, x + thick, y + h, border);
		g.fill(x + w - thick, y, x + w, y + h, border);

		// Пиксельный чекбокс в стиле Minecraft в правом верхнем углу карточки (13×13, окно 9×9).
		int box = 13;
		int bx = x + w - box - 7;
		int by = y + 7;
		int outer = selected || hovered ? 0xFF1A0509 : 0xAA12060A;
		int frame = selected
				? (goldenAccent ? 0xFFFFE38A : 0xFFE8B4C4)
				: hovered ? (goldenAccent ? 0xCCD9A441 : 0xBBA88E9A) : 0x6688747E;
		int well = selected
				? (goldenAccent ? 0xFF2C1B14 : 0xFF26121A)
				: hovered ? 0xCC1E1016 : 0x99140A0E;
		g.fill(bx, by, bx + box, by + box, outer);
		g.fill(bx + 1, by + 1, bx + box - 1, by + box - 1, frame);
		g.fill(bx + 2, by + 2, bx + box - 2, by + box - 2, well);
		// Тонкая внутренняя тень сверху и слева — объём утопленного пиксельного чекбокса.
		g.fill(bx + 2, by + 2, bx + box - 2, by + 3, 0x55000000);
		g.fill(bx + 2, by + 2, bx + 3, by + box - 2, 0x44000000);
		if (selected) {
			int checkTint = goldenAccent ? 0xFFFFE89A : 0xFFFFF4F6;
			Textures.fullTinted(g, Textures.ICON_CHECK, bx + 2, by + 2, 9, 9, 9, 9, checkTint);
		}
	}

	private void drawCardFooterBadge(GuiGraphicsExtractor g, int x, int y, int w, int h,
			boolean goldenAccent, boolean selected, boolean hovered) {
		int stripY = y + h - 19;
		if (selected) {
			int pillBg = goldenAccent ? 0x44FFD980 : 0x40E8A4B8;
			g.fill(x + 10, stripY, x + w - 10, stripY + 13, pillBg);
			Component label = Component.translatable("ninelives.completion.selected");
			int iconSize = 9;
			int gap = 3;
			int totalW = iconSize + gap + this.font.width(label);
			int startX = x + (w - totalW) / 2;
			int checkTint = goldenAccent ? 0xFFFFE89A : 0xFFFFF4F6;
			Textures.fullTinted(g, Textures.ICON_CHECK, startX, stripY + 2, iconSize, iconSize, 9, 9, checkTint);
			g.text(this.font, label, startX + iconSize + gap, stripY + 3,
					goldenAccent ? 0xFFFFF0BC : 0xFFFFFFFF, false);
		} else {
			int color = hovered ? (goldenAccent ? 0xFFE8C87A : 0xFFD8C6CE) : 0xFF7D6E75;
			g.centeredText(this.font, Component.translatable("ninelives.completion.click_to_select"),
					x + w / 2, stripY + 3, color);
		}
	}

	private int drawBullet(GuiGraphicsExtractor g, int x, int y, int maxW, Component text, int color) {
		var lines = this.font.split(Component.literal("• ").append(text), maxW);
		for (int i = 0; i < lines.size() && i < 2; i++) {
			g.text(this.font, lines.get(i), x, y, color, false);
			y += 10;
		}
		return y;
	}

	private void applySelection() {
		if (selectedChoice != 0 && selectedChoice != 1) {
			nudgeStartNanos = System.nanoTime();
			return;
		}
		if (NLClientConfig.get().sounds) {
			if (selectedChoice == 1) {
				ClientNet.playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.85f, 1.05f);
			} else {
				ClientNet.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.75f, 1.0f);
			}
		}
		boolean sent = ClientPlayBridge.chooseCompletion(selectedChoice);
		NineLives.LOGGER.debug("[Nine Lives] completion choice applied: choice={}, sent={}", selectedChoice, sent);
		if (this.minecraft != null) {
			this.minecraft.gui.setScreen(null);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubled);
		Layout l = computeLayout();
		float mx = (float) (event.x() / l.scale);
		float my = (float) (event.y() / l.scale);

		if (inside(mx, my, l.closeX, l.closeY, 14, 14)) {
			this.onClose();
			return true;
		}
		if (inside(mx, my, l.leftX, l.cardsY, CARD_W, CARD_H)) {
			selectedChoice = 0;
			if (NLClientConfig.get().sounds) {
				ClientNet.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.55f, 1.1f);
			}
			return true;
		}
		if (inside(mx, my, l.rightX, l.cardsY, CARD_W, CARD_H)) {
			selectedChoice = 1;
			if (NLClientConfig.get().sounds) {
				ClientNet.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.55f, 1.2f);
			}
			return true;
		}
		if (inside(mx, my, l.applyX, l.applyY, APPLY_W, APPLY_H)) {
			applySelection();
			return true;
		}
		return super.mouseClicked(event, doubled);
	}

	@Override
	public void onClose() {
		if (this.minecraft != null) {
			this.minecraft.gui.setScreen(parent);
		}
	}

	private static boolean inside(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}
}
