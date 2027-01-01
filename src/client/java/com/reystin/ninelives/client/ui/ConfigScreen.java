package com.reystin.ninelives.client.ui;

import com.reystin.ninelives.client.ClientNet;
import com.reystin.ninelives.client.ClientState;
import com.reystin.ninelives.client.hud.Textures;
import com.reystin.ninelives.config.NLClientConfig;
import com.reystin.ninelives.core.BadgeStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import java.util.Locale;

/**
 * Экран настроек полной версии в фирменном бордово-золотом стиле Nine Lives:
 * - Вкладка «Общие»: HUD, анимации, частицы, цветная виньетка, звуки, масштаб интерфейса;
 * - Вкладка «3D-бейдж»: локальный тумблер 3D-бейджей + синхронизируемые настройки
 *   положения, эффекта окружения, свечения, высоты, размера и скорости вращения.
 */
public class ConfigScreen extends Screen {
	public enum Tab {
		GENERAL("ninelives.config.tab.general"),
		BADGE_3D("ninelives.config.tab.badge_3d");

		public final String key;

		Tab(String key) {
			this.key = key;
		}
	}

	/** Dev-showcase: принудительная вкладка. В обычной работе null. */
	public static Tab debugTab;

	private static final int PANEL_W = 284;
	private static final int PANEL_H = 256;
	private static final int TAB_W = 124;
	private static final int TAB_H = 19;
	private static final int TAB_GAP = 6;
	private static final int GENERAL_ROW_H = 20;
	private static final int BADGE_ROW_H = 18;

	private static final int DRAG_NONE = 0;
	private static final int DRAG_UI_SCALE = 1;
	private static final int DRAG_HEIGHT = 2;
	private static final int DRAG_SCALE = 3;
	private static final int DRAG_SPIN = 4;

	private final Screen parent;
	private Tab tab;
	private float scaleValue;
	private int dragging = DRAG_NONE;
	/** Локальный черновик стиля во время перетаскивания слайдера (защита от сброса при входящем SyncPayload). */
	private BadgeStyle dragPreviewStyle;

	private int panelX;
	private int panelY;
	private int closeX;
	private int closeY;
	private int tabsStartX;
	private int tabsY;

	// Вкладка «Общие»
	private int uiSliderX;
	private int uiSliderY;
	private int uiSliderW;

	// Вкладка «3D-бейдж»
	private int heightSliderY;
	private int scaleSliderY;
	private int spinSliderY;
	private int badgeSliderX;
	private int badgeSliderW;

	// Нижние кнопки
	private int resetX;
	private int resetY;
	private int resetW;
	private int doneX;
	private int doneY;
	private int doneW;

	public ConfigScreen(Screen parent) {
		this(parent, Tab.GENERAL);
	}

	public ConfigScreen(Screen parent, Tab initialTab) {
		super(Component.translatable("ninelives.modmenu.title"));
		this.parent = parent;
		this.tab = debugTab != null ? debugTab : (initialTab != null ? initialTab : Tab.GENERAL);
		this.scaleValue = Mth.clamp(NLClientConfig.get().uiScale, 0.5f, 2.0f);
	}

	private boolean canEditProfile() {
		return this.minecraft != null
				&& this.minecraft.player != null
				&& ClientState.sync != null
				&& !ClientState.isModDisabled();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);

		int w = this.width;
		int h = this.height;
		this.panelX = (w - PANEL_W) / 2;
		this.panelY = (h - PANEL_H) / 2;

		graphics.fill(0, 0, w, h, 0x82000000);
		LivesScreen.drawPanel(graphics, panelX, panelY, PANEL_W, PANEL_H);

		// Заголовок + крестик закрытия.
		Textures.full(graphics, Textures.ICON_GEAR, panelX + 12, panelY + 10, 10, 10);
		graphics.text(this.font, this.title, panelX + 26, panelY + 11, 0xFFFFD980, true);
		this.closeX = panelX + PANEL_W - 22;
		this.closeY = panelY + 8;
		boolean closeHover = inside(mouseX, mouseY, closeX, closeY, 14, 14);
		graphics.fill(closeX, closeY, closeX + 14, closeY + 14, closeHover ? 0x66A03048 : 0x331A0A10);
		graphics.centeredText(this.font, Component.literal("×"), closeX + 7, closeY + 3,
				closeHover ? 0xFFFFFFFF : 0xFFC9BFC4);

		// Две вкладки: «Общие» и «3D-бейдж».
		int totalTabsW = TAB_W * 2 + TAB_GAP;
		this.tabsStartX = panelX + (PANEL_W - totalTabsW) / 2;
		this.tabsY = panelY + 26;
		int tx = tabsStartX;
		for (Tab value : Tab.values()) {
			boolean active = value == tab;
			boolean hovered = inside(mouseX, mouseY, tx, tabsY, TAB_W, TAB_H);
			Textures.tab(graphics, active, tx, tabsY, TAB_W, TAB_H);
			int color = active ? 0xFFFFD980 : hovered ? 0xFFFFFFFF : 0xFFC9BFC4;
			graphics.centeredText(this.font, Component.translatable(value.key), tx + TAB_W / 2, tabsY + 6, color);
			tx += TAB_W + TAB_GAP;
		}
		graphics.fill(panelX + 12, panelY + 49, panelX + PANEL_W - 12, panelY + 50, 0x33D9A441);

		if (tab == Tab.GENERAL) {
			drawGeneralTab(graphics, mouseX, mouseY);
		} else {
			drawBadge3DTab(graphics, mouseX, mouseY);
		}
	}

	private void drawGeneralTab(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		NLClientConfig config = NLClientConfig.get();
		int y = panelY + 55;
		drawToggleRow(graphics, y, GENERAL_ROW_H, Component.translatable("ninelives.config.hud"), config.hudEnabled, mouseX, mouseY);
		y += GENERAL_ROW_H + 3;
		drawToggleRow(graphics, y, GENERAL_ROW_H, Component.translatable("ninelives.config.animations"), config.animations, mouseX, mouseY);
		y += GENERAL_ROW_H + 3;
		drawToggleRow(graphics, y, GENERAL_ROW_H, Component.translatable("ninelives.config.particles"), config.particles, mouseX, mouseY);
		y += GENERAL_ROW_H + 3;
		drawToggleRow(graphics, y, GENERAL_ROW_H, Component.translatable("ninelives.config.vignette"), config.colorVignette, mouseX, mouseY);
		y += GENERAL_ROW_H + 3;
		drawToggleRow(graphics, y, GENERAL_ROW_H, Component.translatable("ninelives.config.sounds"), config.sounds, mouseX, mouseY);
		y += GENERAL_ROW_H + 7;

		Component scaleLabel = Component.translatable("ninelives.config.scale")
				.append(Component.literal(": " + String.format(Locale.ROOT, "%.2f×", scaleValue)));
		this.uiSliderX = panelX + 16;
		this.uiSliderW = PANEL_W - 32;
		this.uiSliderY = y + 11;
		drawSlider(graphics, uiSliderX, y, uiSliderW, Textures.PROGRESS_H, scaleLabel,
				(scaleValue - 0.5f) / 1.5f, dragging == DRAG_UI_SCALE, mouseX, mouseY);

		// Кнопка «Готово» по центру.
		this.resetW = 0;
		this.doneW = 112;
		this.doneX = panelX + (PANEL_W - doneW) / 2;
		this.doneY = panelY + PANEL_H - 27;
		drawFooterButton(graphics, doneX, doneY, doneW, CommonComponents.GUI_DONE, false, mouseX, mouseY);
	}

	private void drawBadge3DTab(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		NLClientConfig config = NLClientConfig.get();
		int y = panelY + 54;
		drawToggleRow(graphics, y, 19, Component.translatable("ninelives.config.overhead_badges"),
				config.overheadBadges, mouseX, mouseY);

		graphics.fill(panelX + 14, panelY + 77, panelX + PANEL_W - 14, panelY + 78, 0x33D9A441);
		graphics.text(this.font, Component.translatable("ninelives.config.badge_profile_header"),
				panelX + 16, panelY + 81, 0xFFB89E78, false);

		boolean editable = canEditProfile();
		if (!editable) {
			graphics.centeredText(this.font, Component.translatable("ninelives.config.badge_offline_hint"),
					panelX + PANEL_W / 2, panelY + 140, 0xFF9E8E94);
			this.resetW = 0;
			this.doneW = 112;
			this.doneX = panelX + (PANEL_W - doneW) / 2;
			this.doneY = panelY + PANEL_H - 27;
			drawFooterButton(graphics, doneX, doneY, doneW, CommonComponents.GUI_DONE, false, mouseX, mouseY);
			return;
		}

		BadgeStyle style = dragPreviewStyle != null ? dragPreviewStyle : ClientState.ownBadgeStyle();
		y = panelY + 93;
		drawCycleRow(graphics, y, BADGE_ROW_H, Component.translatable("ninelives.config.badge_position"),
				Component.translatable(style.position().translationKey()), mouseX, mouseY);
		y += BADGE_ROW_H + 2;
		drawCycleRow(graphics, y, BADGE_ROW_H, Component.translatable("ninelives.config.badge_effect"),
				Component.translatable(style.effect().translationKey()), mouseX, mouseY);
		y += BADGE_ROW_H + 2;
		drawToggleRow(graphics, y, BADGE_ROW_H, Component.translatable("ninelives.config.badge_glow"),
				style.glow(), mouseX, mouseY);

		this.badgeSliderX = panelX + 16;
		this.badgeSliderW = PANEL_W - 32;

		// Высота (-0.30 .. +0.60)
		int hLabelY = panelY + 155;
		this.heightSliderY = hLabelY + 10;
		String hVal = String.format(Locale.ROOT, "%+.2f", style.heightOffset()).replace('-', '−');
		drawSlider(graphics, badgeSliderX, hLabelY, badgeSliderW, 9,
				Component.translatable("ninelives.config.badge_height").append(Component.literal(": " + hVal)),
				(style.heightOffset() - BadgeStyle.MIN_HEIGHT) / (BadgeStyle.MAX_HEIGHT - BadgeStyle.MIN_HEIGHT),
				dragging == DRAG_HEIGHT, mouseX, mouseY);

		// Размер (0.60× .. 1.50×)
		int sLabelY = panelY + 178;
		this.scaleSliderY = sLabelY + 10;
		String sVal = String.format(Locale.ROOT, "%.2f×", style.scale());
		drawSlider(graphics, badgeSliderX, sLabelY, badgeSliderW, 9,
				Component.translatable("ninelives.config.badge_scale").append(Component.literal(": " + sVal)),
				(style.scale() - BadgeStyle.MIN_SCALE) / (BadgeStyle.MAX_SCALE - BadgeStyle.MIN_SCALE),
				dragging == DRAG_SCALE, mouseX, mouseY);

		// Скорость вращения (0.00× .. 2.50×)
		int spLabelY = panelY + 201;
		this.spinSliderY = spLabelY + 10;
		String spVal = String.format(Locale.ROOT, "%.2f×", style.spinSpeed());
		drawSlider(graphics, badgeSliderX, spLabelY, badgeSliderW, 9,
				Component.translatable("ninelives.config.badge_spin").append(Component.literal(": " + spVal)),
				(style.spinSpeed() - BadgeStyle.MIN_SPIN) / (BadgeStyle.MAX_SPIN - BadgeStyle.MIN_SPIN),
				dragging == DRAG_SPIN, mouseX, mouseY);

		// Кнопки «Сбросить» и «Готово».
		this.resetW = 92;
		this.doneW = 112;
		int gap = 10;
		int totalBtnW = resetW + gap + doneW;
		this.resetX = panelX + (PANEL_W - totalBtnW) / 2;
		this.resetY = panelY + PANEL_H - 27;
		this.doneX = resetX + resetW + gap;
		this.doneY = resetY;
		drawFooterButton(graphics, resetX, resetY, resetW, Component.translatable("ninelives.config.reset"), true, mouseX, mouseY);
		drawFooterButton(graphics, doneX, doneY, doneW, CommonComponents.GUI_DONE, false, mouseX, mouseY);
	}

	private void drawToggleRow(GuiGraphicsExtractor graphics, int y, int rowH, Component label,
			boolean value, int mouseX, int mouseY) {
		int x = panelX + 14;
		int w = PANEL_W - 28;
		boolean hovered = inside(mouseX, mouseY, x, y, w, rowH);
		graphics.fill(x, y, x + w, y + rowH, hovered ? 0x26FFD980 : 0x16FFFFFF);
		graphics.fill(x, y, x + w, y + 1, hovered ? 0x55FFD980 : 0x28D9A441);

		graphics.text(this.font, label, x + 8, y + (rowH - 8) / 2, hovered ? 0xFFFFFFFF : 0xFFE0D6DA, true);

		int pillW = 48;
		int pillH = Math.min(16, rowH - 3);
		int pillX = x + w - pillW - 4;
		int pillY = y + (rowH - pillH) / 2;
		Textures.hudPill(graphics, value || hovered, pillX, pillY, pillW, pillH);
		Component state = Component.translatable(value ? "ninelives.config.on" : "ninelives.config.off");
		graphics.centeredText(this.font, state, pillX + pillW / 2, pillY + (pillH - 8) / 2,
				value ? 0xFFFFD980 : 0xFF9E8E94);
	}

	private void drawCycleRow(GuiGraphicsExtractor graphics, int y, int rowH, Component label,
			Component valueLabel, int mouseX, int mouseY) {
		int x = panelX + 14;
		int w = PANEL_W - 28;
		boolean hovered = inside(mouseX, mouseY, x, y, w, rowH);
		graphics.fill(x, y, x + w, y + rowH, hovered ? 0x26FFD980 : 0x16FFFFFF);
		graphics.fill(x, y, x + w, y + 1, hovered ? 0x55FFD980 : 0x28D9A441);

		graphics.text(this.font, label, x + 8, y + (rowH - 8) / 2, hovered ? 0xFFFFFFFF : 0xFFE0D6DA, true);

		int pillW = 104;
		int pillH = Math.min(15, rowH - 3);
		int pillX = x + w - pillW - 4;
		int pillY = y + (rowH - pillH) / 2;
		Textures.hudPill(graphics, hovered, pillX, pillY, pillW, pillH);
		graphics.centeredText(this.font, valueLabel, pillX + pillW / 2, pillY + (pillH - 8) / 2,
				hovered ? 0xFFFFFFFF : 0xFFFFD980);
	}

	private void drawSlider(GuiGraphicsExtractor graphics, int sx, int labelY, int sw, int barH,
			Component label, float normRaw, boolean activeDrag, int mouseX, int mouseY) {
		float norm = Mth.clamp(normRaw, 0.0f, 1.0f);
		graphics.text(this.font, label, sx, labelY, 0xFFE4DADE, true);
		int barY = labelY + (barH == Textures.PROGRESS_H ? 11 : 10);
		Textures.hStretch(graphics, Textures.PROGRESS_FRAME, sx, barY, sw, barH,
				Textures.PROGRESS_W, Textures.PROGRESS_H, Textures.PROGRESS_CAP);
		int fillW = Math.round((sw - 2) * norm);
		if (fillW > 0) {
			Textures.progressFill(graphics, sx + 1, barY + 1, fillW, Math.max(4, barH - 2), false);
		}
		int knobX = sx + Math.round((sw - 8) * norm);
		boolean hover = activeDrag || inside(mouseX, mouseY, sx - 2, barY - 3, sw + 4, barH + 6);
		graphics.fill(knobX - 1, barY - 2, knobX + 9, barY + barH + 2, 0xFF1A0509);
		graphics.fill(knobX, barY - 1, knobX + 8, barY + barH + 1, hover ? 0xFFFFF0BC : 0xFFFFD980);
	}

	private void drawFooterButton(GuiGraphicsExtractor graphics, int x, int y, int w,
			Component label, boolean muted, int mouseX, int mouseY) {
		boolean hover = inside(mouseX, mouseY, x, y, w, 19);
		Textures.button(graphics, hover, x, y, w, 19);
		int color = hover ? 0xFFFFFFFF : (muted ? 0xFFD2C4C8 : 0xFFE0D6DA);
		graphics.centeredText(this.font, label, x + w / 2, y + 6, color);
	}

	private void updateUiScaleFromMouse(double mouseX) {
		float norm = (float) Mth.clamp((mouseX - uiSliderX) / Math.max(1.0, uiSliderW), 0.0, 1.0);
		float raw = 0.5f + norm * 1.5f;
		this.scaleValue = Mth.clamp(Math.round(raw * 20f) / 20f, 0.5f, 2.0f);
		NLClientConfig.get().uiScale = this.scaleValue;
	}

	private void updateBadgeSliderFromMouse(int kind, double mouseX, boolean sendNetwork) {
		if (!canEditProfile()) return;
		float norm = (float) Mth.clamp((mouseX - badgeSliderX) / Math.max(1.0, badgeSliderW), 0.0, 1.0);
		BadgeStyle cur = dragPreviewStyle != null ? dragPreviewStyle : ClientState.ownBadgeStyle();
		BadgeStyle next = switch (kind) {
			case DRAG_HEIGHT -> {
				float raw = BadgeStyle.MIN_HEIGHT + norm * (BadgeStyle.MAX_HEIGHT - BadgeStyle.MIN_HEIGHT);
				float stepped = Math.round(raw * 20f) / 20f;
				if (stepped == 0f) stepped = 0f;
				yield new BadgeStyle(cur.position(), cur.effect(), stepped, cur.scale(), cur.spinSpeed(), cur.glow());
			}
			case DRAG_SCALE -> {
				float raw = BadgeStyle.MIN_SCALE + norm * (BadgeStyle.MAX_SCALE - BadgeStyle.MIN_SCALE);
				float stepped = Math.round(raw * 20f) / 20f;
				yield new BadgeStyle(cur.position(), cur.effect(), cur.heightOffset(), stepped, cur.spinSpeed(), cur.glow());
			}
			case DRAG_SPIN -> {
				float raw = BadgeStyle.MIN_SPIN + norm * (BadgeStyle.MAX_SPIN - BadgeStyle.MIN_SPIN);
				float stepped = Math.round(raw * 4f) / 4f;
				yield new BadgeStyle(cur.position(), cur.effect(), cur.heightOffset(), cur.scale(), stepped, cur.glow());
			}
			default -> cur;
		};
		next = next.sanitized();
		if (sendNetwork) {
			dragPreviewStyle = null;
			ClientPlayBridge.setBadgeStyle(next);
		} else {
			dragPreviewStyle = next;
			ClientState.applyOptimisticBadgeStyle(
					this.minecraft != null && this.minecraft.player != null ? this.minecraft.player.getUUID() : null,
					next);
		}
	}

	private void playClick() {
		if (NLClientConfig.get().sounds) {
			ClientNet.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.55f, 1.1f);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		double mx = event.x();
		double my = event.y();

		if (inside(mx, my, closeX, closeY, 14, 14) || inside(mx, my, doneX, doneY, doneW, 19)) {
			this.onClose();
			return true;
		}

		// Переключение вкладок.
		int tx = tabsStartX;
		for (Tab value : Tab.values()) {
			if (inside(mx, my, tx, tabsY, TAB_W, TAB_H)) {
				if (tab != value) {
					tab = value;
					dragging = DRAG_NONE;
					dragPreviewStyle = null;
					playClick();
				}
				return true;
			}
			tx += TAB_W + TAB_GAP;
		}

		NLClientConfig config = NLClientConfig.get();
		int x = panelX + 14;
		int w = PANEL_W - 28;

		if (tab == Tab.GENERAL) {
			int y = panelY + 55;
			for (int i = 0; i < 5; i++) {
				if (inside(mx, my, x, y, w, GENERAL_ROW_H)) {
					switch (i) {
						case 0 -> config.hudEnabled = !config.hudEnabled;
						case 1 -> config.animations = !config.animations;
						case 2 -> config.particles = !config.particles;
						case 3 -> config.colorVignette = !config.colorVignette;
						case 4 -> config.sounds = !config.sounds;
					}
					playClick();
					return true;
				}
				y += GENERAL_ROW_H + 3;
			}
			if (inside(mx, my, uiSliderX - 4, uiSliderY - 4, uiSliderW + 8, Textures.PROGRESS_H + 8)) {
				dragging = DRAG_UI_SCALE;
				updateUiScaleFromMouse(mx);
				return true;
			}
		} else {
			// Вкладка «3D-бейдж»: строка 1 — локальный тумблер.
			if (inside(mx, my, x, panelY + 54, w, 19)) {
				config.overheadBadges = !config.overheadBadges;
				playClick();
				return true;
			}
			if (canEditProfile()) {
				BadgeStyle cur = ClientState.ownBadgeStyle();
				if (inside(mx, my, x, panelY + 93, w, BADGE_ROW_H)) {
					ClientPlayBridge.setBadgeStyle(new BadgeStyle(
							cur.position().next(), cur.effect(), cur.heightOffset(), cur.scale(), cur.spinSpeed(), cur.glow()));
					playClick();
					return true;
				}
				if (inside(mx, my, x, panelY + 113, w, BADGE_ROW_H)) {
					ClientPlayBridge.setBadgeStyle(new BadgeStyle(
							cur.position(), cur.effect().next(), cur.heightOffset(), cur.scale(), cur.spinSpeed(), cur.glow()));
					playClick();
					return true;
				}
				if (inside(mx, my, x, panelY + 133, w, BADGE_ROW_H)) {
					ClientPlayBridge.setBadgeStyle(new BadgeStyle(
							cur.position(), cur.effect(), cur.heightOffset(), cur.scale(), cur.spinSpeed(), !cur.glow()));
					playClick();
					return true;
				}
				if (inside(mx, my, badgeSliderX - 4, heightSliderY - 4, badgeSliderW + 8, 17)) {
					dragging = DRAG_HEIGHT;
					updateBadgeSliderFromMouse(DRAG_HEIGHT, mx, false);
					return true;
				}
				if (inside(mx, my, badgeSliderX - 4, scaleSliderY - 4, badgeSliderW + 8, 17)) {
					dragging = DRAG_SCALE;
					updateBadgeSliderFromMouse(DRAG_SCALE, mx, false);
					return true;
				}
				if (inside(mx, my, badgeSliderX - 4, spinSliderY - 4, badgeSliderW + 8, 17)) {
					dragging = DRAG_SPIN;
					updateBadgeSliderFromMouse(DRAG_SPIN, mx, false);
					return true;
				}
				if (resetW > 0 && inside(mx, my, resetX, resetY, resetW, 19)) {
					dragPreviewStyle = null;
					if (!BadgeStyle.DEFAULT.equals(cur)) {
						ClientPlayBridge.setBadgeStyle(BadgeStyle.DEFAULT);
					}
					playClick();
					return true;
				}
			}
		}

		return super.mouseClicked(event, doubled);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (dragging == DRAG_UI_SCALE) {
			updateUiScaleFromMouse(event.x());
			return true;
		}
		if (dragging == DRAG_HEIGHT || dragging == DRAG_SCALE || dragging == DRAG_SPIN) {
			updateBadgeSliderFromMouse(dragging, event.x(), false);
			return true;
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragging != DRAG_NONE) {
			int prev = dragging;
			dragging = DRAG_NONE;
			if (prev == DRAG_HEIGHT || prev == DRAG_SCALE || prev == DRAG_SPIN) {
				updateBadgeSliderFromMouse(prev, event.x(), true);
			}
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		float dir = (float) Math.signum(scrollY);
		if (dir == 0f) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);

		if (tab == Tab.GENERAL
				&& inside(mouseX, mouseY, uiSliderX - 4, uiSliderY - 14, uiSliderW + 8, Textures.PROGRESS_H + 22)) {
			scaleValue = Mth.clamp(Math.round((scaleValue + dir * 0.05f) * 20f) / 20f, 0.5f, 2.0f);
			NLClientConfig.get().uiScale = scaleValue;
			return true;
		}
		if (tab == Tab.BADGE_3D && canEditProfile()) {
			BadgeStyle cur = dragPreviewStyle != null ? dragPreviewStyle : ClientState.ownBadgeStyle();
			if (inside(mouseX, mouseY, badgeSliderX - 4, heightSliderY - 11, badgeSliderW + 8, 22)) {
				float nextH = Math.round((cur.heightOffset() + dir * 0.05f) * 20f) / 20f;
				if (nextH == 0f) nextH = 0f;
				BadgeStyle next = new BadgeStyle(
						cur.position(), cur.effect(), nextH, cur.scale(), cur.spinSpeed(), cur.glow()).sanitized();
				if (!next.equals(cur)) ClientPlayBridge.setBadgeStyle(next);
				return true;
			}
			if (inside(mouseX, mouseY, badgeSliderX - 4, scaleSliderY - 11, badgeSliderW + 8, 22)) {
				float nextS = Math.round((cur.scale() + dir * 0.05f) * 20f) / 20f;
				BadgeStyle next = new BadgeStyle(
						cur.position(), cur.effect(), cur.heightOffset(), nextS, cur.spinSpeed(), cur.glow()).sanitized();
				if (!next.equals(cur)) ClientPlayBridge.setBadgeStyle(next);
				return true;
			}
			if (inside(mouseX, mouseY, badgeSliderX - 4, spinSliderY - 11, badgeSliderW + 8, 22)) {
				float nextSp = Math.round((cur.spinSpeed() + dir * 0.25f) * 4f) / 4f;
				BadgeStyle next = new BadgeStyle(
						cur.position(), cur.effect(), cur.heightOffset(), cur.scale(), nextSp, cur.glow()).sanitized();
				if (!next.equals(cur)) ClientPlayBridge.setBadgeStyle(next);
				return true;
			}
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
