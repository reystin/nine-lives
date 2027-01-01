package com.reystin.ninelives.client.ui;

import com.reystin.ninelives.client.hud.Textures;
import com.reystin.ninelives.config.NLClientConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.Locale;

/**
 * Экран настроек полной версии в фирменном бордово-золотом стиле Nine Lives:
 * HUD, анимации, частицы, цветная виньетка, звуки, масштаб интерфейса.
 * Открывается через кнопку ⚙ в заголовке LivesScreen или через Mod Menu.
 */
public class ConfigScreen extends Screen {
	private static final int PANEL_W = 264;
	private static final int PANEL_H = 228;
	private static final int ROW_H = 22;

	private final Screen parent;
	private float scaleValue;
	private boolean draggingSlider;

	private int panelX;
	private int panelY;
	private int sliderX;
	private int sliderY;
	private int sliderW;
	private int doneX;
	private int doneY;
	private int doneW;
	private int closeX;
	private int closeY;

	public ConfigScreen(Screen parent) {
		super(Component.translatable("ninelives.modmenu.title"));
		this.parent = parent;
		this.scaleValue = Mth.clamp(NLClientConfig.get().uiScale, 0.5f, 2.0f);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);

		NLClientConfig config = NLClientConfig.get();
		int w = this.width;
		int h = this.height;
		this.panelX = (w - PANEL_W) / 2;
		this.panelY = (h - PANEL_H) / 2;

		graphics.fill(0, 0, w, h, 0x82000000);
		LivesScreen.drawPanel(graphics, panelX, panelY, PANEL_W, PANEL_H);

		// Заголовок с иконкой шестерёнки и крестиком.
		Textures.full(graphics, Textures.ICON_GEAR, panelX + 12, panelY + 11, 10, 10);
		graphics.text(this.font, this.title, panelX + 26, panelY + 12, 0xFFFFD980, true);
		this.closeX = panelX + PANEL_W - 24;
		this.closeY = panelY + 8;
		boolean closeHover = inside(mouseX, mouseY, closeX, closeY, 14, 14);
		graphics.fill(closeX, closeY, closeX + 14, closeY + 14, closeHover ? 0x66A03048 : 0x331A0A10);
		graphics.centeredText(this.font, Component.literal("×"), closeX + 7, closeY + 3,
				closeHover ? 0xFFFFFFFF : 0xFFC9BFC4);

		// Тонкая разделительная линия.
		graphics.fill(panelX + 12, panelY + 28, panelX + PANEL_W - 12, panelY + 29, 0x33D9A441);

		int y = panelY + 36;
		drawToggleRow(graphics, y, Component.translatable("ninelives.config.hud"), config.hudEnabled, mouseX, mouseY);
		y += ROW_H + 3;
		drawToggleRow(graphics, y, Component.translatable("ninelives.config.animations"), config.animations, mouseX, mouseY);
		y += ROW_H + 3;
		drawToggleRow(graphics, y, Component.translatable("ninelives.config.particles"), config.particles, mouseX, mouseY);
		y += ROW_H + 3;
		drawToggleRow(graphics, y, Component.translatable("ninelives.config.vignette"), config.colorVignette, mouseX, mouseY);
		y += ROW_H + 3;
		drawToggleRow(graphics, y, Component.translatable("ninelives.config.sounds"), config.sounds, mouseX, mouseY);
		y += ROW_H + 8;

		// Слайдер масштаба интерфейса.
		Component scaleLabel = Component.translatable("ninelives.config.scale")
				.append(Component.literal(": " + String.format(Locale.ROOT, "%.2f×", scaleValue)));
		graphics.text(this.font, scaleLabel, panelX + 16, y, 0xFFE4DADE, true);
		y += 12;

		this.sliderX = panelX + 16;
		this.sliderY = y;
		this.sliderW = PANEL_W - 32;
		Textures.hStretch(graphics, Textures.PROGRESS_FRAME, sliderX, sliderY, sliderW, Textures.PROGRESS_H,
				Textures.PROGRESS_W, Textures.PROGRESS_H, Textures.PROGRESS_CAP);
		float norm = (scaleValue - 0.5f) / 1.5f;
		int fillW = Math.round((sliderW - 2) * norm);
		if (fillW > 0) {
			Textures.progressFill(graphics, sliderX + 1, sliderY + 1, fillW, Textures.PROGRESS_INNER_H, false);
		}
		int knobX = sliderX + Math.round((sliderW - 8) * norm);
		boolean sliderHover = draggingSlider || inside(mouseX, mouseY, sliderX - 2, sliderY - 3, sliderW + 4, Textures.PROGRESS_H + 6);
		graphics.fill(knobX - 1, sliderY - 2, knobX + 9, sliderY + Textures.PROGRESS_H + 2, 0xFF1A0509);
		graphics.fill(knobX, sliderY - 1, knobX + 8, sliderY + Textures.PROGRESS_H + 1,
				sliderHover ? 0xFFFFF0BC : 0xFFFFD980);

		// Кнопка «Готово».
		this.doneW = 112;
		this.doneX = panelX + (PANEL_W - doneW) / 2;
		this.doneY = panelY + PANEL_H - 29;
		boolean doneHover = inside(mouseX, mouseY, doneX, doneY, doneW, 20);
		Textures.button(graphics, doneHover, doneX, doneY, doneW, 20);
		graphics.centeredText(this.font, CommonComponents.GUI_DONE, doneX + doneW / 2, doneY + 6,
				doneHover ? 0xFFFFFFFF : 0xFFE0D6DA);
	}

	private void drawToggleRow(GuiGraphicsExtractor graphics, int y, Component label,
			boolean value, int mouseX, int mouseY) {
		int x = panelX + 14;
		int w = PANEL_W - 28;
		boolean hovered = inside(mouseX, mouseY, x, y, w, ROW_H);
		graphics.fill(x, y, x + w, y + ROW_H, hovered ? 0x26FFD980 : 0x16FFFFFF);
		graphics.fill(x, y, x + w, y + 1, hovered ? 0x55FFD980 : 0x28D9A441);

		graphics.text(this.font, label, x + 8, y + 7, hovered ? 0xFFFFFFFF : 0xFFE0D6DA, true);

		int pillW = 48;
		int pillH = 16;
		int pillX = x + w - pillW - 4;
		int pillY = y + (ROW_H - pillH) / 2;
		Textures.hudPill(graphics, value || hovered, pillX, pillY, pillW, pillH);
		Component state = Component.translatable(value ? "ninelives.config.on" : "ninelives.config.off");
		graphics.centeredText(this.font, state, pillX + pillW / 2, pillY + 4,
				value ? 0xFFFFD980 : 0xFF9E8E94);
	}

	private void updateScaleFromMouse(double mouseX) {
		float norm = (float) Mth.clamp((mouseX - sliderX) / Math.max(1.0, sliderW), 0.0, 1.0);
		float raw = 0.5f + norm * 1.5f;
		this.scaleValue = Mth.clamp(Math.round(raw * 20f) / 20f, 0.5f, 2.0f);
		NLClientConfig.get().uiScale = this.scaleValue;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		double mx = event.x();
		double my = event.y();

		if (inside(mx, my, closeX, closeY, 14, 14) || inside(mx, my, doneX, doneY, doneW, 20)) {
			this.onClose();
			return true;
		}

		// Переключатели (5 строк).
		NLClientConfig config = NLClientConfig.get();
		int x = panelX + 14;
		int w = PANEL_W - 28;
		int y = panelY + 36;
		for (int i = 0; i < 5; i++) {
			if (inside(mx, my, x, y, w, ROW_H)) {
				switch (i) {
					case 0 -> config.hudEnabled = !config.hudEnabled;
					case 1 -> config.animations = !config.animations;
					case 2 -> config.particles = !config.particles;
					case 3 -> config.colorVignette = !config.colorVignette;
					case 4 -> config.sounds = !config.sounds;
				}
				return true;
			}
			y += ROW_H + 3;
		}

		// Слайдер масштаба.
		if (inside(mx, my, sliderX - 4, sliderY - 4, sliderW + 8, Textures.PROGRESS_H + 8)) {
			draggingSlider = true;
			updateScaleFromMouse(mx);
			return true;
		}

		return super.mouseClicked(event, doubled);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (draggingSlider) {
			updateScaleFromMouse(event.x());
			return true;
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (draggingSlider) {
			draggingSlider = false;
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (inside(mouseX, mouseY, sliderX - 4, sliderY - 14, sliderW + 8, Textures.PROGRESS_H + 22)) {
			scaleValue = Mth.clamp(Math.round((scaleValue + (float) scrollY * 0.05f) * 20f) / 20f, 0.5f, 2.0f);
			NLClientConfig.get().uiScale = scaleValue;
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public void onClose() {
		NLClientConfig config = NLClientConfig.get();
		config.uiScale = scaleValue;
		config.sanitize();
		config.save();
		this.minecraft.gui.setScreen(parent);
	}

	private static boolean inside(double mouseX, double mouseY, int x, int y, int w, int h) {
		return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
	}
}
