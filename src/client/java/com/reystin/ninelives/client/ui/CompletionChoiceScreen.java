package com.reystin.ninelives.client.ui;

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
 * - Левая карточка: «Простой режим» — мод ПОЛНОСТЬЮ отключается (20 HP, без HUD/оверлеев/бонусов);
 * - Правая карточка: «Мастер пол-сердца» — без системы жизней (∞), чистые 0.5❤, Эгида Мастера,
 *   +12% скорости бега и копания и анимированная Корона Мастера.
 *
 * Автоматически масштабируется под размер окна и uiScale, чтобы кнопки никогда не обрезались.
 */
public class CompletionChoiceScreen extends Screen {
	private static final int PANEL_W = 388;
	private static final int PANEL_H = 234;
	private static final int CARD_W = 174;
	private static final int CARD_H = 138;

	private final int modeDone;
	private final int modeTotal;

	private int simpleBtnX, simpleBtnY, simpleBtnW, simpleBtnH;
	private int masterBtnX, masterBtnY, masterBtnW, masterBtnH;
	private int closeX, closeY;

	public CompletionChoiceScreen(int modeDone, int modeTotal) {
		super(Component.translatable("ninelives.completion.title"));
		this.modeDone = modeDone;
		this.modeTotal = modeTotal;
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

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);

		float scale = effectiveScale();
		graphics.pose().pushMatrix();
		graphics.pose().scale(scale, scale);

		int w = Math.round(this.width / scale);
		int h = Math.round(this.height / scale);
		float mx = mouseX / scale;
		float my = mouseY / scale;
		int panelX = (w - PANEL_W) / 2;
		int panelY = (h - PANEL_H) / 2;
		int cx = panelX + PANEL_W / 2;
		boolean animate = NLClientConfig.get().animations;

		graphics.fill(0, 0, w, h, 0x8C000000);
		LivesScreen.drawPanel(graphics, panelX, panelY, PANEL_W, PANEL_H);

		// Заголовок с анимированной Короной Мастера и крестиком.
		Textures.halo(graphics, cx, panelY + 22, 26, 0x48FFD980);
		Textures.drawAnimatedBadge(graphics, "tier_100", cx - 7, panelY + 11, 14, animate);

		this.closeX = panelX + PANEL_W - 24;
		this.closeY = panelY + 8;
		boolean closeHover = inside(mx, my, closeX, closeY, 14, 14);
		graphics.fill(closeX, closeY, closeX + 14, closeY + 14, closeHover ? 0x66A03048 : 0x331A0A10);
		graphics.centeredText(this.font, Component.literal("×"), closeX + 7, closeY + 3,
				closeHover ? 0xFFFFFFFF : 0xFFC9BFC4);

		graphics.centeredText(this.font, this.title, cx, panelY + 29, 0xFFFFD980);
		Component subtitle = Component.translatable("ninelives.completion.subtitle", modeDone, modeTotal);
		graphics.centeredText(this.font, subtitle, cx, panelY + 42, 0xFFC9BFC4);
		graphics.fill(panelX + 16, panelY + 55, panelX + PANEL_W - 16, panelY + 56, 0x44D9A441);

		int cardsY = panelY + 64;
		int leftX = panelX + 14;
		int rightX = panelX + PANEL_W - 14 - CARD_W;

		// Левая карточка: Простой режим (полное отключение мода).
		boolean leftCardHover = inside(mx, my, leftX, cardsY, CARD_W, CARD_H);
		drawCardFrame(graphics, leftX, cardsY, CARD_W, CARD_H, false, leftCardHover);
		Textures.full(graphics, Textures.HEART_CRACKED, leftX + CARD_W / 2 - 6, cardsY + 10, 12, 12);
		graphics.centeredText(this.font, Component.translatable("ninelives.completion.simple.title"),
				leftX + CARD_W / 2, cardsY + 26, 0xFFE6DCE0);

		int ly = cardsY + 41;
		ly = drawBullet(graphics, leftX + 10, ly, CARD_W - 20,
				Component.translatable("ninelives.completion.simple.line1"), 0xFFB8AAB0);
		ly = drawBullet(graphics, leftX + 10, ly + 3, CARD_W - 20,
				Component.translatable("ninelives.completion.simple.line2"), 0xFFB8AAB0);
		drawBullet(graphics, leftX + 10, ly + 3, CARD_W - 20,
				Component.translatable("ninelives.completion.simple.line3"), 0xFF9E8E94);

		this.simpleBtnW = CARD_W - 24;
		this.simpleBtnH = 20;
		this.simpleBtnX = leftX + 12;
		this.simpleBtnY = cardsY + CARD_H - 28;
		boolean simpleHover = inside(mx, my, simpleBtnX, simpleBtnY, simpleBtnW, simpleBtnH);
		Textures.button(graphics, simpleHover, simpleBtnX, simpleBtnY, simpleBtnW, simpleBtnH);
		graphics.centeredText(this.font, Component.translatable("ninelives.completion.simple.button"),
				simpleBtnX + simpleBtnW / 2, simpleBtnY + 6, simpleHover ? 0xFFFFFFFF : 0xFFE0D6DA);

		// Правая карточка: Мастер пол-сердца (золотой акцент).
		boolean rightCardHover = inside(mx, my, rightX, cardsY, CARD_W, CARD_H);
		drawCardFrame(graphics, rightX, cardsY, CARD_W, CARD_H, true, rightCardHover);
		Textures.halo(graphics, rightX + CARD_W / 2, cardsY + 16, 16, 0x55FFD980);
		Textures.full(graphics, Textures.HEART_FULL_GOLD, rightX + CARD_W / 2 - 6, cardsY + 10, 12, 12);
		graphics.centeredText(this.font, Component.translatable("ninelives.completion.master.title"),
				rightX + CARD_W / 2, cardsY + 26, 0xFFFFD980);

		int ry = cardsY + 41;
		ry = drawBullet(graphics, rightX + 10, ry, CARD_W - 20,
				Component.translatable("ninelives.completion.master.line1"), 0xFFF2E6D0);
		ry = drawBullet(graphics, rightX + 10, ry + 3, CARD_W - 20,
				Component.translatable("ninelives.completion.master.line2"), 0xFFB8F4FF);
		drawBullet(graphics, rightX + 10, ry + 3, CARD_W - 20,
				Component.translatable("ninelives.completion.master.line3"), 0xFFFFDF8A);

		this.masterBtnW = CARD_W - 24;
		this.masterBtnH = 20;
		this.masterBtnX = rightX + 12;
		this.masterBtnY = cardsY + CARD_H - 28;
		boolean masterHover = inside(mx, my, masterBtnX, masterBtnY, masterBtnW, masterBtnH);
		Textures.button(graphics, true, masterBtnX, masterBtnY, masterBtnW, masterBtnH);
		if (masterHover) {
			graphics.fill(masterBtnX + 2, masterBtnY + 2, masterBtnX + masterBtnW - 2, masterBtnY + masterBtnH - 2, 0x26FFF0BC);
		}
		graphics.centeredText(this.font, Component.translatable("ninelives.completion.master.button"),
				masterBtnX + masterBtnW / 2, masterBtnY + 6, masterHover ? 0xFFFFFFFF : 0xFFFFE8A8);

		graphics.centeredText(this.font, Component.translatable("ninelives.completion.footer"),
				cx, panelY + PANEL_H - 17, 0xFF8C7E84);

		graphics.pose().popMatrix();
	}

	private void drawCardFrame(GuiGraphicsExtractor g, int x, int y, int w, int h,
			boolean highlighted, boolean hovered) {
		int bg = highlighted ? (hovered ? 0x443E242E : 0x36301A22) : (hovered ? 0x32261820 : 0x241A1016);
		int border = highlighted ? (hovered ? 0xEEFFE49A : 0xCCD9A441) : (hovered ? 0x99A08892 : 0x55745864);
		g.fill(x, y, x + w, y + h, bg);
		g.fill(x, y, x + w, y + 1, border);
		g.fill(x, y + h - 1, x + w, y + h, border);
		g.fill(x, y, x + 1, y + h, border);
		g.fill(x + w - 1, y, x + w, y + h, border);
	}

	private int drawBullet(GuiGraphicsExtractor g, int x, int y, int maxW, Component text, int color) {
		var lines = this.font.split(Component.literal("• ").append(text), maxW);
		for (int i = 0; i < lines.size() && i < 2; i++) {
			g.text(this.font, lines.get(i), x, y, color, false);
			y += 10;
		}
		return y;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		if (event.button() != 0) return super.mouseClicked(event, doubled);
		float scale = effectiveScale();
		float mx = (float) (event.x() / scale);
		float my = (float) (event.y() / scale);
		if (inside(mx, my, closeX, closeY, 14, 14)) {
			this.onClose();
			return true;
		}
		if (inside(mx, my, simpleBtnX, simpleBtnY, simpleBtnW, simpleBtnH)) {
			if (NLClientConfig.get().sounds) {
				ClientNet.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.7f, 1.0f);
			}
			ClientPlayBridge.chooseCompletion(0);
			this.onClose();
			return true;
		}
		if (inside(mx, my, masterBtnX, masterBtnY, masterBtnW, masterBtnH)) {
			if (NLClientConfig.get().sounds) {
				ClientNet.playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.85f, 1.05f);
			}
			ClientPlayBridge.chooseCompletion(1);
			this.onClose();
			return true;
		}
		return super.mouseClicked(event, doubled);
	}

	private static boolean inside(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}
}
