package com.reystin.ninelives.client.ui;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import com.reystin.ninelives.client.ClientNet;
import com.reystin.ninelives.client.ClientState;
import com.reystin.ninelives.client.NineLivesClient;
import com.reystin.ninelives.client.hud.Textures;
import com.reystin.ninelives.config.NLClientConfig;
import com.reystin.ninelives.core.Badge;
import com.reystin.ninelives.core.CompletionState;
import com.reystin.ninelives.net.PayloadTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.component.ResolvableProfile;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Экран жизней — центральный интерфейс мода Nine Lives 1.2.0:
 * - Обзор: большое сердце (или золотое ∞ Мастера), прогресс до следующей жизни,
 *   общий % режима и веха 50% (1❤), интерактивная панель выбора анимированного бейджа Tab;
 * - Достижения: строка поиска в реальном времени, ЛКМ — плавный переход в древо достижений
 *   (ванильное или Better Advancements), ПКМ — карточка с описанием и кнопкой «В древе»;
 * - Игроки: карточки с головами, анимированными бейджами, статусами Мастера / Выкл и передачей жизней.
 */
public class LivesScreen extends Screen {
	public static final int PANEL_W = 304;
	public static final int PANEL_H = 234;

	private static final int CONTENT_TOP = 54;
	private static final int CONTENT_BOTTOM = PANEL_H - 17;
	private static final int ROW_H = 18;
	private static final int ROW_GAP = 2;
	private static final int PLAYER_ROW_H = 38;

	private Tab tab = Tab.OVERVIEW;

	/** Dev-showcase: принудительная вкладка (0/1/2). Не используется в обычной работе. */
	public static int debugTab = -1;

	// Анимация числа жизней.
	private int shownLives = -1;
	private int rollFrom;
	private int rollTo;
	private long rollStartNanos;

	// Прогресс-бар и эффекты.
	private float progressDisplay = -1;
	private long lastFrameNanos;
	private float lastGainEffect;
	private float lastLossEffect;
	private long lastEmberSpawnNanos;

	private final List<GuiParticle> particles = new ArrayList<>();
	private final List<AmbientEmber> embers = new ArrayList<>();

	// Прокрутка и поиск на вкладке достижений.
	private int advScroll;
	private int advMaxScroll;
	private int playerScroll;
	private int playerMaxScroll;
	private String searchQuery = "";
	private boolean searchFocused;

	// Выбранное достижение (модальная карточка).
	private PayloadTypes.ScreenDataPayload.AdvEntry selectedAdv;

	// Диалог передачи.
	private TransferDialog transferDialog;

	// Хиты последнего кадра (в координатах с учётом масштаба).
	private final List<AdvRowHit> advHits = new ArrayList<>();
	private final List<PlayerHit> playerHits = new ArrayList<>();
	private final List<BadgeHit> badgeHits = new ArrayList<>();
	private final Map<UUID, PlayerFaceWidget> faceCache = new HashMap<>();
	private int closeX, closeY;
	private int gearX, gearY;
	private int searchX, searchY, searchW, searchH;
	private int searchClearX, searchClearY;
	private int detailTreeBtnX, detailTreeBtnY, detailTreeBtnW;
	private int detailCloseBtnX, detailCloseBtnY, detailCloseBtnW;
	private int completionBtnX, completionBtnY, completionBtnW, completionBtnH;
	private int badge3dBtnX, badge3dBtnY, badge3dBtnW, badge3dBtnH;
	private int viewportTop;
	private int viewportBottom;

	public LivesScreen() {
		super(Component.translatable("ninelives.screen.title"));
	}

	@Override
	protected void init() {
		shownLives = currentLives();
		rollFrom = shownLives;
		rollTo = shownLives;
		rollStartNanos = 0;
		progressDisplay = -1;
		lastFrameNanos = 0;
		lastEmberSpawnNanos = 0;
		selectedAdv = null;
		transferDialog = null;
		particles.clear();
		embers.clear();
		// Сохраняем tab, advScroll, playerScroll и searchQuery при ресайзе окна,
		// возврате из ConfigScreen и кнопке возврата из древа достижений.
		if (debugTab >= 0) {
			tab = Tab.values()[Math.min(debugTab, Tab.values().length - 1)];
		}
	}

	private int currentLives() {
		PayloadTypes.SyncPayload sync = ClientState.sync;
		return sync != null ? sync.lives() : 0;
	}

	private float uiScale() {
		return Math.max(0.5f, Math.min(2f, NLClientConfig.get().uiScale));
	}

	// =====================================================================
	// Отрисовка
	// =====================================================================

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);

		float scale = uiScale();
		graphics.pose().pushMatrix();
		graphics.pose().scale(scale, scale);

		int w = Math.round(this.width / scale);
		int h = Math.round(this.height / scale);
		float mx = mouseX / scale;
		float my = mouseY / scale;
		int panelX = (w - PANEL_W) / 2;
		int panelY = (h - PANEL_H) / 2;

		graphics.fill(0, 0, w, h, 0x7A000000);

		advHits.clear();
		playerHits.clear();
		badgeHits.clear();

		drawPanel(graphics, panelX, panelY, PANEL_W, PANEL_H);
		drawHeader(graphics, panelX, panelY, mx, my, mouseX, mouseY);
		drawTabs(graphics, panelX, panelY, mx, my);

		switch (tab) {
			case OVERVIEW -> drawOverview(graphics, panelX, panelY, mx, my, mouseX, mouseY);
			case ADVANCEMENTS -> drawAdvancements(graphics, panelX, panelY, mx, my, mouseX, mouseY);
			case PLAYERS -> drawPlayers(graphics, panelX, panelY, mx, my, mouseX, mouseY);
		}

		if (selectedAdv != null) {
			drawAdvDetail(graphics, panelX, panelY, mx, my);
		}
		if (transferDialog != null) {
			transferDialog.draw(graphics, panelX, panelY, PANEL_W, PANEL_H, mx, my);
		}

		graphics.pose().popMatrix();
	}

	/** Тёмная стеклянная панель: 9-slice + тень. */
	public static void drawPanel(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
		graphics.fill(x + 3, y + 4, x + width + 3, y + height + 5, 0x66000000);
		Textures.nineSlice(graphics, Textures.PANEL, x, y, width, height);
	}

	private void drawHeader(GuiGraphicsExtractor graphics, int panelX, int panelY,
			float mouseX, float mouseY, int rawMouseX, int rawMouseY) {
		this.closeX = panelX + PANEL_W - 24;
		this.closeY = panelY + 8;
		this.gearX = this.closeX - 18;
		this.gearY = panelY + 8;

		Textures.full(graphics,
				ClientState.isMasterMode() ? Textures.HEART_FULL_GOLD : Textures.HEART_FULL,
				panelX + 12, panelY + 11, 9, 9);
		graphics.text(this.font, Component.translatable("ninelives.screen.title"),
				panelX + 25, panelY + 11, 0xFFFFD980, true);

		boolean gearHover = selectedAdv == null && transferDialog == null
				&& inside(mouseX, mouseY, gearX, gearY, 14, 14);
		graphics.fill(gearX, gearY, gearX + 14, gearY + 14, gearHover ? 0x666E2438 : 0x331A0A10);
		Textures.full(graphics, Textures.ICON_GEAR, gearX + 2, gearY + 2, 10, 10);
		if (gearHover) {
			graphics.setTooltipForNextFrame(
					Component.translatable("ninelives.screen.settings_tooltip"), rawMouseX, rawMouseY);
		}

		boolean closeHover = selectedAdv == null && transferDialog == null
				&& inside(mouseX, mouseY, closeX, closeY, 14, 14);
		graphics.fill(closeX, closeY, closeX + 14, closeY + 14, closeHover ? 0x66A03048 : 0x331A0A10);
		graphics.centeredText(this.font, Component.literal("×"), closeX + 7, closeY + 3,
				closeHover ? 0xFFFFFFFF : 0xFFC9BFC4);
	}

	private void drawTabs(GuiGraphicsExtractor graphics, int panelX, int panelY, float mouseX, float mouseY) {
		int x = panelX + 16;
		int y = panelY + 28;
		boolean interactive = selectedAdv == null && transferDialog == null;
		for (Tab value : Tab.values()) {
			boolean active = value == tab;
			boolean hovered = interactive && inside(mouseX, mouseY, x, y, Textures.TAB_W, Textures.TAB_H);
			Textures.tab(graphics, active, x, y, Textures.TAB_W, Textures.TAB_H);
			int color = active ? 0xFFFFD980 : hovered ? 0xFFFFFFFF : 0xFFC9BFC4;
			graphics.centeredText(this.font, value.title(), x + Textures.TAB_W / 2, y + 6, color);
			x += Textures.TAB_W + 4;
		}
	}

	// =====================================================================
	// Вкладка «Обзор»
	// =====================================================================

	private void drawOverview(GuiGraphicsExtractor graphics, int panelX, int panelY,
			float mouseX, float mouseY, int rawMouseX, int rawMouseY) {
		Minecraft mc = this.minecraft;
		PayloadTypes.SyncPayload sync = ClientState.sync;
		NLClientConfig config = NLClientConfig.get();
		int cx = panelX + PANEL_W / 2;

		if (sync == null) {
			graphics.centeredText(mc.font, Component.translatable("ninelives.screen.waiting"),
					cx, panelY + 108, 0xFFAAAAAA);
			return;
		}

		boolean master = sync.completionState() == CompletionState.MASTER_HALF_HEART.wireId;
		long now = System.nanoTime();
		float dt = lastFrameNanos == 0 ? 0f : Math.min(0.1f, (now - lastFrameNanos) / 1_000_000_000f);
		lastFrameNanos = now;
		updateRoll(sync.lives(), now, config.animations);
		updateProgress(sync.progress(), sync.perLife(), dt, config.animations);

		float gain = config.animations ? ClientState.gainEffect() : 0f;
		float loss = config.animations ? ClientState.lossEffect() : 0f;
		float progressFlash = config.animations ? ClientState.progressEffect() : 0f;
		int heartCy = panelY + 80;
		spawnParticles(cx, heartCy, gain, loss);
		updateAmbientEmbers(graphics, cx, heartCy, now, sync, config);

		// Мягкий радиальный ореол за большим сердцем.
		if (config.particles) {
			int haloRgb;
			float haloAlpha;
			if (master) {
				haloRgb = 0xFFD980;
				haloAlpha = 0.34f;
			} else if (gain > 0.05f) {
				haloRgb = 0xFFD980;
				haloAlpha = 0.25f + 0.45f * gain;
			} else if (loss > 0.05f) {
				haloRgb = 0xFF2233;
				haloAlpha = 0.25f + 0.45f * loss;
			} else if (sync.protectionSeconds() > 0) {
				haloRgb = 0x7FE8FF;
				haloAlpha = 0.30f;
			} else if (sync.lives() <= 1 && !sync.eliminated()) {
				float beat = config.animations
						? (float) (0.5 + 0.5 * Math.sin(now / 180_000_000.0)) : 0.7f;
				haloRgb = 0xE01E34;
				haloAlpha = 0.22f + 0.24f * beat;
			} else {
				haloRgb = 0xC83850;
				haloAlpha = 0.22f;
			}
			int haloRadius = Math.round(44 + gain * 12f);
			Textures.halo(graphics, cx, heartCy, haloRadius,
					(Math.round(haloAlpha * 255f) << 24) | haloRgb);
		}

		// Большое сердце.
		float baseScale = 1.95f;
		boolean lowLives = !master && sync.lives() <= 2;
		float pulseSpeed = lowLives ? 1.6f : (!master && sync.lives() <= 5) ? 1.15f : 0.85f;
		float t = (now % 1_600_000_000L) / 1_600_000_000f;
		float pulse = config.animations
				? 1f + 0.05f * (float) Math.sin(t * Math.PI * 2 * pulseSpeed) : 1f;
		float scale = baseScale * pulse + gain * 0.4f;
		int heartSize = Math.round(Textures.HEART_BIG_SIZE * scale);
		int shakeX = (loss > 0.15f && config.animations)
				? Math.round((float) Math.sin(now / 28_000_000.0) * 3.5f * loss) : 0;

		Identifier heartTex = master ? Textures.HEART_BIG_GOLD
				: (loss > 0.15f || sync.eliminated()) ? Textures.HEART_BIG_CRACKED
				: gain > 0.1f ? Textures.HEART_BIG_GOLD : Textures.HEART_BIG_FULL;
		Textures.full(graphics, heartTex,
				cx - heartSize / 2 + shakeX, heartCy - heartSize / 2, heartSize, heartSize);

		if (master) {
			graphics.pose().pushMatrix();
			graphics.pose().translate(cx, panelY + 71);
			graphics.pose().scale(2f, 2f);
			graphics.centeredText(this.font, Component.literal("∞"), 0, 0, 0xFFFFF4C8);
			graphics.pose().popMatrix();
			graphics.centeredText(mc.font, Component.translatable("ninelives.screen.master_active"),
					cx, panelY + 114, 0xFFFFD980);
		} else {
			drawRollingNumber(graphics, cx + shakeX, panelY + 70);
			graphics.centeredText(mc.font, Component.translatable("ninelives.screen.lives"),
					cx, panelY + 114, 0xFFB9AAB0);
		}

		// Полоса прогресса до следующей жизни (или статус Эгиды для Мастера).
		int barW = PANEL_W - 84;
		int barX = panelX + 42;
		int barY = panelY + 127;
		if (master) {
			Component aegisText = sync.aegisCooldownSeconds() > 0
					? Component.translatable("ninelives.hud.aegis_cooldown", sync.aegisCooldownSeconds())
					: Component.translatable("ninelives.hud.aegis_ready");
			int tw = 12 + mc.font.width(aegisText);
			Textures.full(graphics, Textures.ICON_SHIELD, cx - tw / 2, barY + 1, 9, 9);
			graphics.text(mc.font, aegisText, cx - tw / 2 + 12, barY + 2,
					sync.aegisCooldownSeconds() > 0 ? 0xFFFFD980 : 0xFF8BEFFF, true);
		} else if (sync.perLife() > 0) {
			Textures.hStretch(graphics, Textures.PROGRESS_FRAME, barX, barY, barW, Textures.PROGRESS_H,
					Textures.PROGRESS_W, Textures.PROGRESS_H, Textures.PROGRESS_CAP);
			float fill = Math.max(0f, Math.min(1f, progressDisplay / sync.perLife()));
			int innerW = barW - 2;
			int fillW = Math.round(innerW * fill);
			if (progressFlash > 0.02f) {
				graphics.fill(barX - 1, barY - 1, barX + barW + 1, barY + Textures.PROGRESS_H + 1,
						((int) (115 * progressFlash) << 24) | 0x00FFD980);
			}
			if (fillW > 0) {
				Textures.progressFill(graphics, barX + 1, barY + 1, fillW,
						Textures.PROGRESS_INNER_H, config.animations);
			}
			graphics.centeredText(mc.font, Component.translatable("ninelives.screen.progress_next",
					sync.progress(), sync.perLife()), cx, barY + 13, 0xFFC9BFC4);
		}

		// Общий прогресс режима и веха 50% (1 целое сердце).
		String modeKey = sync.mode() == 1 ? "ninelives.mode.bc"
				: sync.mode() == 0 ? "ninelives.mode.vanilla" : "ninelives.screen.mode_unset";
		Component modeLine = Component.translatable(modeKey)
				.append(Component.literal("  ·  "))
				.append(Component.translatable("ninelives.screen.mode_progress",
						sync.modePercent(), sync.modeDone(), sync.modeTotal()));
		graphics.centeredText(mc.font, clipText(modeLine, PANEL_W - 28), cx, panelY + 154, 0xFFB9AAB0);

		// Вторая статусная строка: защита / наблюдатель / кнопка выбора на 100% / прогресс до 1❤.
		int statusY = panelY + 166;
		this.completionBtnW = 0;
		if (sync.protectionSeconds() > 0) {
			Component protText = Component.translatable("ninelives.screen.protection", sync.protectionSeconds());
			int totalW = 12 + mc.font.width(protText);
			int startX = cx - totalW / 2;
			Textures.full(graphics, Textures.ICON_SHIELD, startX, statusY - 1, 9, 9);
			graphics.text(mc.font, protText, startX + 12, statusY, 0xFF8BEFFF, true);
		} else if (sync.eliminated()) {
			graphics.centeredText(mc.font, Component.translatable("ninelives.screen.eliminated_note"),
					cx, statusY, 0xFFFF6068);
		} else if (master || (sync.modeTotal() > 0 && sync.modeDone() >= sync.modeTotal())) {
			// 100% достижений выполнено (или активен режим Мастера) — кнопка открытия финального выбора.
			Component btnLabel = Component.translatable("ninelives.screen.open_completion_choice");
			this.completionBtnW = Math.min(PANEL_W - 44, Math.max(118, mc.font.width(btnLabel) + 20));
			this.completionBtnH = 15;
			this.completionBtnX = cx - completionBtnW / 2;
			this.completionBtnY = statusY - 3;
			boolean hover = selectedAdv == null && transferDialog == null
					&& inside(mouseX, mouseY, completionBtnX, completionBtnY, completionBtnW, completionBtnH);
			Textures.button(graphics, true, completionBtnX, completionBtnY, completionBtnW, completionBtnH);
			if (hover) {
				graphics.fill(completionBtnX + 2, completionBtnY + 2,
						completionBtnX + completionBtnW - 2, completionBtnY + completionBtnH - 2, 0x26FFF0BC);
			}
			graphics.centeredText(mc.font, btnLabel, cx, completionBtnY + 4,
					hover ? 0xFFFFFFFF : 0xFFFFE39A);
		} else if (!master) {
			if (sync.fullHeartUnlocked()) {
				graphics.centeredText(mc.font, Component.translatable("ninelives.screen.full_heart_active"),
						cx, statusY, 0xFFFFD980);
			} else if (sync.modeTotal() > 0) {
				int halfTarget = (sync.modeTotal() + 1) / 2;
				int remaining = Math.max(0, halfTarget - sync.modeDone());
				graphics.centeredText(mc.font, Component.translatable("ninelives.screen.to_full_heart", remaining),
						cx, statusY, 0xFFD9C096);
			}
		}

		// Интерактивный выбор анимированного бейджа для Tab.
		drawBadgePicker(graphics, panelX, panelY + 181, sync, config.animations,
				mouseX, mouseY, rawMouseX, rawMouseY);

		updateParticles(graphics);
	}

	private void drawBadgePicker(GuiGraphicsExtractor graphics, int panelX, int topY,
			PayloadTypes.SyncPayload sync, boolean animate,
			float mouseX, float mouseY, int rawMouseX, int rawMouseY) {
		int trayX = panelX + 14;
		int trayW = PANEL_W - 28;
		int trayH = 40;
		graphics.fill(trayX, topY, trayX + trayW, topY + trayH, 0x2612080C);
		graphics.fill(trayX, topY, trayX + trayW, topY + 1, 0x44D9A441);
		graphics.fill(trayX, topY + trayH - 1, trayX + trayW, topY + trayH, 0x33D9A441);

		Component sectionLabel = Component.translatable("ninelives.screen.badge_section");
		graphics.text(this.font, sectionLabel, trayX + 8, topY + 4, 0xFFB89E78, false);

		// Компактная кнопка «3D» справа в заголовке панели бейджей -> открывает вкладку «3D-бейдж».
		boolean interactive = selectedAdv == null && transferDialog == null;
		Component btn3dLabel = Component.translatable("ninelives.screen.badge_3d_btn");
		this.badge3dBtnW = Math.max(22, this.font.width(btn3dLabel) + 8);
		this.badge3dBtnH = 11;
		this.badge3dBtnX = trayX + trayW - badge3dBtnW - 6;
		this.badge3dBtnY = topY + 2;
		boolean btn3dHover = interactive && inside(mouseX, mouseY, badge3dBtnX, badge3dBtnY, badge3dBtnW, badge3dBtnH);
		int bBg = btn3dHover ? 0x66782B3E : 0x443B1622;
		int bBorder = btn3dHover ? 0xFFFFE39A : 0xAAAD8138;
		graphics.fill(badge3dBtnX, badge3dBtnY, badge3dBtnX + badge3dBtnW, badge3dBtnY + badge3dBtnH, bBg);
		graphics.fill(badge3dBtnX, badge3dBtnY, badge3dBtnX + badge3dBtnW, badge3dBtnY + 1, bBorder);
		graphics.fill(badge3dBtnX, badge3dBtnY + badge3dBtnH - 1, badge3dBtnX + badge3dBtnW, badge3dBtnY + badge3dBtnH, bBorder);
		graphics.fill(badge3dBtnX, badge3dBtnY, badge3dBtnX + 1, badge3dBtnY + badge3dBtnH, bBorder);
		graphics.fill(badge3dBtnX + badge3dBtnW - 1, badge3dBtnY, badge3dBtnX + badge3dBtnW, badge3dBtnY + badge3dBtnH, bBorder);
		graphics.centeredText(this.font, btn3dLabel, badge3dBtnX + badge3dBtnW / 2, badge3dBtnY + 2,
				btn3dHover ? 0xFFFFFFFF : 0xFFFFD980);
		if (btn3dHover) {
			graphics.setTooltipForNextFrame(
					Component.translatable("ninelives.screen.badge_3d_tooltip"), rawMouseX, rawMouseY);
		}

		String activeId = sync.activeBadge() == null ? "" : sync.activeBadge();
		Badge activeBadge = Badge.byId(activeId);
		Component activeLabel = activeBadge != null
				? Component.translatable(activeBadge.titleKey())
				: Component.translatable("ninelives.badge.none");
		int leftUsed = 8 + this.font.width(sectionLabel) + 8;
		int maxLabelW = Math.max(24, (badge3dBtnX - 6) - (trayX + leftUsed));
		Component clippedActive = clipText(activeLabel, maxLabelW);
		int activeW = this.font.width(clippedActive);
		graphics.text(this.font, clippedActive, badge3dBtnX - 6 - activeW, topY + 4,
				activeBadge != null ? 0xFFFFD980 : 0xFF8C7E84, false);

		Set<String> unlocked = new HashSet<>(sync.unlockedBadges());
		int slots = 1 + Badge.ALL.size(); // [none] + 8 badges
		int slotSize = 18;
		int gap = 5;
		int rowW = slots * slotSize + (slots - 1) * gap;
		int startX = trayX + (trayW - rowW) / 2;
		int slotY = topY + 16;

		// Слот 0: снять бейдж («—»).
		boolean noneSelected = activeId.isEmpty();
		boolean noneHover = interactive && inside(mouseX, mouseY, startX, slotY, slotSize, slotSize);
		drawBadgeSlotFrame(graphics, startX, slotY, slotSize, noneSelected, true, noneHover);
		graphics.centeredText(this.font, Component.literal("—"), startX + slotSize / 2, slotY + 5,
				noneSelected ? 0xFFFFD980 : 0xFFB0A2A8);
		badgeHits.add(new BadgeHit("", true, startX, slotY, slotSize));
		if (noneHover) {
			graphics.setTooltipForNextFrame(Component.translatable("ninelives.badge.none"), rawMouseX, rawMouseY);
		}

		// Слоты 1..8: все анимированные бейджи (открытые — анимированы, закрытые — приглушены).
		int sx = startX + slotSize + gap;
		for (Badge b : Badge.ALL) {
			boolean isUnlocked = unlocked.contains(b.id);
			boolean isSelected = b.id.equals(activeId);
			boolean hovered = interactive && inside(mouseX, mouseY, sx, slotY, slotSize, slotSize);
			drawBadgeSlotFrame(graphics, sx, slotY, slotSize, isSelected, isUnlocked, hovered);

			if (isUnlocked) {
				Textures.drawAnimatedBadge(graphics, b.id, sx + 3, slotY + 3, 12, animate);
			} else {
				Textures.drawAnimatedBadgeTinted(graphics, b.id, sx + 3, slotY + 3, 12, false, 0x557A7078);
			}
			badgeHits.add(new BadgeHit(b.id, isUnlocked, sx, slotY, slotSize));

			if (hovered) {
				Component tip = isUnlocked
						? (isSelected
								? Component.translatable(b.titleKey()).append(Component.literal(" · "))
										.append(Component.translatable("ninelives.screen.badge_equipped"))
								: Component.translatable(b.titleKey()).append(Component.literal(" — "))
										.append(Component.translatable(b.descKey())))
						: Component.translatable(b.titleKey()).append(Component.literal(" ("))
								.append(Component.translatable("ninelives.screen.badge_locked_hint",
										Component.translatable(b.descKey())))
								.append(Component.literal(")"));
				graphics.setTooltipForNextFrame(tip, rawMouseX, rawMouseY);
			}
			sx += slotSize + gap;
		}
	}

	private void drawBadgeSlotFrame(GuiGraphicsExtractor g, int x, int y, int size,
			boolean selected, boolean unlocked, boolean hovered) {
		int bg = selected ? 0x555E2232 : hovered ? 0x3A3D1C26 : unlocked ? 0x2A24141A : 0x1A100A0D;
		int border = selected ? 0xFFFFD980 : hovered ? 0xCCE8B85C : unlocked ? 0x66A87E3C : 0x334C3E44;
		g.fill(x, y, x + size, y + size, bg);
		g.fill(x, y, x + size, y + 1, border);
		g.fill(x, y + size - 1, x + size, y + size, border);
		g.fill(x, y, x + 1, y + size, border);
		g.fill(x + size - 1, y, x + size, y + size, border);
	}

	private void drawRollingNumber(GuiGraphicsExtractor graphics, int cx, int y) {
		float roll = 1f;
		int dir = 1;
		if (rollStartNanos != 0) {
			float t = Math.min(1f, (System.nanoTime() - rollStartNanos) / 280_000_000f);
			roll = easeOutCubic(t);
			dir = rollTo >= rollFrom ? 1 : -1;
			if (t >= 1f) {
				shownLives = rollTo;
				rollStartNanos = 0;
			}
		}
		graphics.pose().pushMatrix();
		graphics.pose().translate(cx, y);
		graphics.pose().scale(2f, 2f);
		if (rollStartNanos != 0) {
			int oldOffset = Math.round(-dir * 9 * roll);
			int newOffset = Math.round(dir * 9 * (1f - roll));
			int oldAlpha = Math.max(4, (int) (0x88 * (1f - roll))) << 24;
			int newAlpha = Math.max(4, (int) (0xFF * roll)) << 24;
			graphics.centeredText(this.font, Component.literal(String.valueOf(rollFrom)), 0, oldOffset,
					oldAlpha | 0x00FFFFFF);
			graphics.centeredText(this.font, Component.literal(String.valueOf(rollTo)), 0, newOffset,
					newAlpha | 0x00FFFFFF);
		} else {
			graphics.centeredText(this.font, Component.literal(String.valueOf(shownLives)), 0, 0, 0xFFFFFFFF);
		}
		graphics.pose().popMatrix();
	}

	private void updateRoll(int target, long now, boolean animations) {
		if (shownLives < 0 || !animations) {
			shownLives = target;
			rollFrom = target;
			rollTo = target;
			rollStartNanos = 0;
			return;
		}
		if (target != rollTo) {
			rollFrom = shownLives;
			rollTo = target;
			rollStartNanos = now;
		}
	}

	private void updateProgress(int progress, int perLife, float dt, boolean animations) {
		float target = perLife > 0 ? Math.min(perLife, progress) : 0;
		if (progressDisplay < 0 || !animations) {
			progressDisplay = target;
			return;
		}
		progressDisplay += (target - progressDisplay) * Math.min(1f, dt * 14f);
		if (Math.abs(target - progressDisplay) < 0.01f) progressDisplay = target;
	}

	// =====================================================================
	// Частицы и спокойные золотые искорки внутри GUI
	// =====================================================================

	private void updateAmbientEmbers(GuiGraphicsExtractor graphics, int cx, int cy, long now,
			PayloadTypes.SyncPayload sync, NLClientConfig config) {
		if (!config.particles || !config.animations) {
			embers.clear();
			return;
		}
		if (embers.size() < 9 && now - lastEmberSpawnNanos > 260_000_000L) {
			lastEmberSpawnNanos = now;
			float ox = (float) ((Math.random() - 0.5) * 86.0);
			float oy = (float) (14.0 + Math.random() * 20.0);
			float vx = (float) ((Math.random() - 0.5) * 10.0);
			float vy = (float) (-16.0 - Math.random() * 14.0);
			int rgb = sync.eliminated() ? 0xAA6A74
					: sync.protectionSeconds() > 0 ? 0x7FE8FF
					: (sync.completionState() != CompletionState.MASTER_HALF_HEART.wireId && sync.lives() <= 1)
							? 0xFF5566 : 0xFFD980;
			long life = (long) ((1.6 + Math.random() * 1.1) * 1_000_000_000L);
			embers.add(new AmbientEmber(cx + ox, cy + oy, vx, vy, rgb, life, now));
		}
		Iterator<AmbientEmber> it = embers.iterator();
		while (it.hasNext()) {
			AmbientEmber e = it.next();
			float t = (now - e.startNanos) / (float) e.lifeNanos;
			if (t >= 1f) {
				it.remove();
				continue;
			}
			float x = e.x + e.vx * t + (float) Math.sin(t * 5.0) * 3f;
			float y = e.y + e.vy * t;
			float alphaF = t < 0.2f ? (t / 0.2f) : (1f - (t - 0.2f) / 0.8f);
			int alpha = Math.max(0, Math.min(180, Math.round(alphaF * 155f)));
			if (alpha > 4) {
				int ix = Math.round(x);
				int iy = Math.round(y);
				graphics.fill(ix, iy, ix + 2, iy + 2, (alpha << 24) | e.rgb);
			}
		}
	}

	private void spawnParticles(int cx, int cy, float gain, float loss) {
		if (!NLClientConfig.get().particles) {
			lastGainEffect = gain;
			lastLossEffect = loss;
			return;
		}
		if (gain > 0.9f && lastGainEffect <= 0.9f) {
			for (int i = 0; i < 16; i++) {
				double angle = Math.random() * Math.PI * 2;
				particles.add(new GuiParticle(cx, cy, (float) Math.cos(angle) * 38f,
						(float) Math.sin(angle) * 38f - 12f, 750, 0xFFFFD980, 2));
			}
		}
		if (loss > 0.9f && lastLossEffect <= 0.9f) {
			for (int i = 0; i < 18; i++) {
				double angle = -Math.PI / 2 + (Math.random() - 0.5) * Math.PI * 1.4;
				particles.add(new GuiParticle(cx, cy, (float) Math.cos(angle) * 42f,
						(float) Math.sin(angle) * 42f, 900, 0xFFFF4444, 2));
			}
		}
		lastGainEffect = gain;
		lastLossEffect = loss;
	}

	private void updateParticles(GuiGraphicsExtractor graphics) {
		if (particles.isEmpty()) return;
		Iterator<GuiParticle> it = particles.iterator();
		long now = System.nanoTime();
		while (it.hasNext()) {
			GuiParticle p = it.next();
			float t = (now - p.startNanos) / (float) p.lifeNanos;
			if (t >= 1f) {
				it.remove();
				continue;
			}
			float x = p.x + p.vx * t;
			float y = p.y + p.vy * t + 24f * t * t;
			int alpha = (int) (255 * (1f - t));
			int color = (alpha << 24) | (p.color & 0x00FFFFFF);
			graphics.fill(Math.round(x), Math.round(y), Math.round(x) + p.size, Math.round(y) + p.size, color);
		}
	}

	private record AmbientEmber(float x, float y, float vx, float vy, int rgb, long lifeNanos, long startNanos) {
	}

	private record GuiParticle(float x, float y, float vx, float vy, long lifeNanos,
			int color, int size, long startNanos) {
		GuiParticle(float x, float y, float vx, float vy, long lifeNanos, int color, int size) {
			this(x, y, vx, vy, lifeNanos * 1_000_000L, color, size, System.nanoTime());
		}
	}

	// =====================================================================
	// Вкладка «Достижения» (поиск + ЛКМ переход в древо + ПКМ описание)
	// =====================================================================

	private void drawAdvancements(GuiGraphicsExtractor graphics, int panelX, int panelY,
			float mouseX, float mouseY, int rawMouseX, int rawMouseY) {
		PayloadTypes.ScreenDataPayload data = ClientState.screenData;
		int x = panelX + 12;
		int width = PANEL_W - 26;
		int cx = panelX + PANEL_W / 2;

		// Компактная бордово-золотая строка поиска сверху вкладки.
		this.searchX = x;
		this.searchY = panelY + CONTENT_TOP;
		this.searchW = width;
		this.searchH = 16;
		boolean searchHover = selectedAdv == null && transferDialog == null
				&& inside(mouseX, mouseY, searchX, searchY, searchW, searchH);
		int sBorder = searchFocused ? 0xEEFFD980 : searchHover ? 0x99D9A441 : 0x55A87E3C;
		graphics.fill(searchX, searchY, searchX + searchW, searchY + searchH, 0x6612080D);
		graphics.fill(searchX, searchY, searchX + searchW, searchY + 1, sBorder);
		graphics.fill(searchX, searchY + searchH - 1, searchX + searchW, searchY + searchH, sBorder);
		graphics.fill(searchX, searchY, searchX + 1, searchY + searchH, sBorder);
		graphics.fill(searchX + searchW - 1, searchY, searchX + searchW, searchY + searchH, sBorder);

		int textMaxW = searchW - (searchQuery.isEmpty() ? 14 : 26);
		if (searchQuery.isEmpty()) {
			Component hint = Component.translatable("ninelives.screen.search_hint");
			graphics.text(this.font, clipText(hint, textMaxW), searchX + 6, searchY + 4, 0xFF7D6E74, false);
		} else {
			String shown = clipPlain(searchQuery, textMaxW);
			graphics.text(this.font, shown, searchX + 6, searchY + 4, 0xFFF5ECEF, false);
		}
		if (searchFocused && ((System.nanoTime() / 450_000_000L) & 1L) == 0L) {
			int curX = searchX + 6 + this.font.width(clipPlain(searchQuery, textMaxW));
			graphics.fill(curX, searchY + 3, curX + 1, searchY + searchH - 3, 0xFFFFD980);
		}
		if (!searchQuery.isEmpty()) {
			this.searchClearX = searchX + searchW - 14;
			this.searchClearY = searchY + 2;
			boolean clrHover = inside(mouseX, mouseY, searchClearX, searchClearY, 12, 12);
			graphics.centeredText(this.font, Component.literal("×"), searchClearX + 6, searchClearY + 2,
					clrHover ? 0xFFFFFFFF : 0xFFB8AAB0);
		} else {
			this.searchClearX = -1000;
			this.searchClearY = -1000;
		}

		int top = searchY + searchH + 4;
		int bottom = panelY + CONTENT_BOTTOM;
		int viewport = bottom - top;
		this.viewportTop = top;
		this.viewportBottom = bottom;

		if (data == null) {
			graphics.centeredText(this.font, Component.translatable("ninelives.screen.waiting"),
					cx, panelY + 112, 0xFFAAAAAA);
			return;
		}

		if (data.hard().isEmpty() && data.nearest().isEmpty()) {
			advMaxScroll = 0;
			advScroll = 0;
			graphics.centeredText(this.font, Component.translatable("ninelives.screen.no_advancements"),
					cx, panelY + 108, 0xFFAAAAAA);
			if (ClientState.sync != null && ClientState.sync.mode() == 1) {
				graphics.centeredText(this.font, Component.translatable("ninelives.screen.bacap_missing"),
						cx, panelY + 122, 0xFF7A7076);
			}
			return;
		}

		List<PayloadTypes.ScreenDataPayload.AdvEntry> hardFiltered = filterAdvancements(data.hard());
		List<PayloadTypes.ScreenDataPayload.AdvEntry> nearestFiltered = filterAdvancements(data.nearest());

		if (!searchQuery.isEmpty() && hardFiltered.isEmpty() && nearestFiltered.isEmpty()) {
			advMaxScroll = 0;
			advScroll = 0;
			graphics.centeredText(this.font, Component.translatable("ninelives.screen.no_matches"),
					cx, panelY + 116, 0xFF9E8E94);
			graphics.centeredText(this.font, clipText(Component.translatable("ninelives.screen.hint"), PANEL_W - 24),
					cx, panelY + PANEL_H - 12, 0xFF7D7076);
			return;
		}

		int hardRows = Math.max(1, hardFiltered.size());
		int nearestRows = Math.max(1, nearestFiltered.size());
		int contentHeight = 15 + hardRows * (ROW_H + ROW_GAP)
				+ 11 + 15 + nearestRows * (ROW_H + ROW_GAP);
		advMaxScroll = Math.max(0, contentHeight - viewport);
		advScroll = Math.max(0, Math.min(advScroll, advMaxScroll));

		int hardDone = 0;
		for (var e : hardFiltered) {
			if (e.done()) hardDone++;
		}
		String hardCountLabel = hardFiltered.isEmpty() ? "" : (hardDone + " / " + hardFiltered.size());
		String nearestCountLabel = nearestFiltered.isEmpty() ? "" : String.valueOf(nearestFiltered.size());

		graphics.enableScissor(panelX + 10, top, panelX + PANEL_W - 10, bottom);
		int y = top - advScroll;
		y = drawSection(graphics, Component.translatable(
				ClientState.sync != null && ClientState.sync.mode() == 1
						? "ninelives.screen.super_list" : "ninelives.screen.hard_list"),
				hardCountLabel, hardFiltered, x, y, width, mouseX, mouseY, rawMouseX, rawMouseY, top, bottom);

		y += 4;
		graphics.fill(x + 2, y, x + width - 2, y + 1, 0x33D9A441);
		y += 6;

		drawSection(graphics, Component.translatable("ninelives.screen.nearest"),
				nearestCountLabel, nearestFiltered, x, y, width, mouseX, mouseY, rawMouseX, rawMouseY, top, bottom);
		graphics.disableScissor();

		if (advScroll > 0) {
			graphics.fillGradient(panelX + 10, top, panelX + PANEL_W - 10, top + 10, 0xCC1C1016, 0x001C1016);
		}
		if (advScroll < advMaxScroll) {
			graphics.fillGradient(panelX + 10, bottom - 12, panelX + PANEL_W - 10, bottom, 0x00150C11, 0xDD150C11);
		}

		drawScrollbar(graphics, panelX + PANEL_W - 8, top, viewport,
				contentHeight, advScroll, advMaxScroll);

		graphics.centeredText(this.font, clipText(Component.translatable("ninelives.screen.hint"), PANEL_W - 24),
				cx, panelY + PANEL_H - 12, 0xFF7D7076);
	}

	private List<PayloadTypes.ScreenDataPayload.AdvEntry> filterAdvancements(
			List<PayloadTypes.ScreenDataPayload.AdvEntry> list) {
		if (searchQuery.isEmpty()) return list;
		String needle = searchQuery.toLowerCase(Locale.ROOT);
		List<PayloadTypes.ScreenDataPayload.AdvEntry> out = new ArrayList<>();
		for (var e : list) {
			if (e.title().getString().toLowerCase(Locale.ROOT).contains(needle)
					|| e.description().getString().toLowerCase(Locale.ROOT).contains(needle)
					|| e.id().toLowerCase(Locale.ROOT).contains(needle)) {
				out.add(e);
			}
		}
		return out;
	}

	private int drawSection(GuiGraphicsExtractor graphics, Component title, String countBadge,
			List<PayloadTypes.ScreenDataPayload.AdvEntry> entries,
			int x, int y, int width, float mouseX, float mouseY,
			int rawMouseX, int rawMouseY, int hitTop, int hitBottom) {
		graphics.text(this.font, title, x + 2, y + 1, 0xFFB89E78, false);
		if (!countBadge.isEmpty()) {
			int bw = this.font.width(countBadge);
			graphics.text(this.font, countBadge, x + width - bw - 3, y + 1, 0xFF8E8086, false);
		}
		y += 15;
		if (entries.isEmpty()) {
			graphics.text(this.font, Component.translatable("ninelives.screen.no_advancements"),
					x + 4, y + 4, 0xFF7A7076, false);
			return y + ROW_H + ROW_GAP;
		}
		boolean interactive = selectedAdv == null && transferDialog == null;
		for (PayloadTypes.ScreenDataPayload.AdvEntry entry : entries) {
			boolean visible = y + ROW_H > hitTop && y < hitBottom;
			boolean hovered = interactive && visible
					&& inside(mouseX, mouseY, x, y, width, ROW_H)
					&& mouseY >= hitTop && mouseY < hitBottom;
			if (hovered) {
				graphics.fill(x, y, x + width, y + ROW_H, 0x2AFFD980);
			} else if (entry.done()) {
				graphics.fill(x, y, x + width, y + ROW_H, 0x10FFD980);
			}
			Identifier icon = entry.done() ? Textures.HEART_FULL_GOLD : Textures.HEART_CRACKED;
			Textures.full(graphics, icon, x + 3, y + 4, 9, 9);

			boolean showPartial = !entry.done() && entry.percent() > 0;
			int rightReserve = showPartial ? 62 : 10;
			int color = entry.done() ? 0xFFFFD980 : 0xFFE4DADE;
			graphics.text(this.font, clipText(plain(entry.title()), width - 16 - rightReserve),
					x + 16, y + 5, color, true);

			if (showPartial) {
				String percent = entry.percent() + "%";
				int pctW = this.font.width(percent);
				int barW = 28;
				int barX = x + width - pctW - barW - 8;
				int barY = y + 8;
				graphics.fill(barX, barY, barX + barW, barY + 3, 0x55000000);
				int fillW = Math.max(2, Math.round(barW * Math.min(100, entry.percent()) / 100f));
				graphics.fill(barX, barY, barX + fillW, barY + 3, 0xFFD9A441);
				graphics.text(this.font, percent, x + width - pctW - 3, y + 5, 0xFFC5B49A, false);
			}

			if (visible) {
				advHits.add(new AdvRowHit(entry, x, y, width, ROW_H));
			}
			if (hovered) {
				Component status = Component.translatable(entry.done()
						? "ninelives.screen.done" : "ninelives.screen.not_done");
				graphics.setTooltipForNextFrame(
						Component.empty().append(plain(entry.title())).append(Component.literal(" — ")).append(status),
						rawMouseX, rawMouseY);
			}
			y += ROW_H + ROW_GAP;
		}
		return y;
	}

	/**
	 * Очищает описание достижения от кастомных bitmap-глифов ресурспаков (Unicode PUA,
	 * например, 24px иконки котов/мобов, не влезающие в компактную карточку) и схлопывает
	 * пустые строки-распорки. Обычный текст на любых языках остаётся нетронутым.
	 */
	public static Component cleanDescription(Component raw) {
		if (raw == null) return Component.empty();
		String text = raw.getString();
		if (text.isEmpty()) return Component.empty();
		StringBuilder sb = new StringBuilder(text.length());
		boolean strippedAny = false;
		for (int i = 0; i < text.length(); ) {
			int cp = text.codePointAt(i);
			i += Character.charCount(cp);
			int type = Character.getType(cp);
			if (type == Character.PRIVATE_USE || cp == 0x200B || cp == 0xFEFF) {
				strippedAny = true;
				continue;
			}
			sb.appendCodePoint(cp);
		}
		if (!strippedAny) return raw;
		// Схлопываем пустые строки и лишние пробелы, оставшиеся после вырезанных иконок.
		String[] rawLines = sb.toString().split("\\R");
		StringBuilder out = new StringBuilder();
		for (String line : rawLines) {
			String trimmed = line.replaceAll("[ \\t]{2,}", " ").trim();
			if (trimmed.isEmpty()) continue;
			if (!out.isEmpty()) out.append('\n');
			out.append(trimmed);
		}
		return out.isEmpty() ? raw : Component.literal(out.toString());
	}

	private static Component plain(Component component) {
		return Component.literal(component.getString());
	}

	private void drawScrollbar(GuiGraphicsExtractor graphics, int x, int y, int viewport,
			int contentHeight, int scroll, int maxScroll) {
		if (maxScroll <= 0) return;
		graphics.fill(x, y, x + 3, y + viewport, 0x26FFFFFF);
		int thumbH = Math.max(18, viewport * viewport / contentHeight);
		int thumbY = y + (viewport - thumbH) * scroll / maxScroll;
		graphics.fill(x, thumbY, x + 3, thumbY + thumbH, 0xCCFFD980);
	}

	private void drawAdvDetail(GuiGraphicsExtractor graphics, int panelX, int panelY, float mouseX, float mouseY) {
		int w = 256;
		int h = 132;
		int x = panelX + (PANEL_W - w) / 2;
		int y = panelY + (PANEL_H - h) / 2;
		graphics.fill(panelX, panelY, panelX + PANEL_W, panelY + PANEL_H, 0x88000000);
		drawPanel(graphics, x, y, w, h);

		Identifier icon = selectedAdv.done() ? Textures.HEART_FULL_GOLD : Textures.HEART_CRACKED;
		Textures.full(graphics, icon, x + 12, y + 12, 9, 9);
		graphics.text(this.font, clipText(plain(selectedAdv.title()), w - 36), x + 25, y + 12, 0xFFFFD980, true);

		Component cleanedDesc = cleanDescription(selectedAdv.description());
		var lines = this.font.split(cleanedDesc, w - 28);
		int descTop = y + 28;
		int descBottom = y + h - 46;
		graphics.enableScissor(x + 12, descTop, x + w - 12, descBottom);
		int lineY = y + 30;
		int maxLines = 5;
		for (int i = 0; i < lines.size() && i < maxLines; i++) {
			graphics.text(this.font, lines.get(i), x + 14, lineY, 0xFFB9AAB0, false);
			lineY += 10;
		}
		if (lines.size() > maxLines) {
			graphics.text(this.font, Component.literal("…"), x + 14, lineY, 0xFF7A7076, false);
		}
		graphics.disableScissor();

		Component status = Component.translatable(selectedAdv.done()
				? "ninelives.screen.done" : "ninelives.screen.not_done");
		Component line = Component.translatable("ninelives.screen.detail_status", status)
				.append(Component.literal("  ·  "))
				.append(Component.translatable("ninelives.screen.detail_progress", selectedAdv.percent()));
		graphics.text(this.font, line, x + 14, y + h - 41, 0xFFE0D6DA, false);

		// Две кнопки: «В древе достижений» и «Закрыть».
		int btnY = y + h - 25;
		this.detailTreeBtnW = 132;
		this.detailCloseBtnW = 84;
		int totalW = detailTreeBtnW + 8 + detailCloseBtnW;
		this.detailTreeBtnX = x + (w - totalW) / 2;
		this.detailTreeBtnY = btnY;
		this.detailCloseBtnX = detailTreeBtnX + detailTreeBtnW + 8;
		this.detailCloseBtnY = btnY;

		boolean treeHover = inside(mouseX, mouseY, detailTreeBtnX, detailTreeBtnY, detailTreeBtnW, 17);
		Textures.button(graphics, treeHover, detailTreeBtnX, detailTreeBtnY, detailTreeBtnW, 17);
		graphics.centeredText(this.font, Component.translatable("ninelives.screen.show_in_tree"),
				detailTreeBtnX + detailTreeBtnW / 2, detailTreeBtnY + 5,
				treeHover ? 0xFFFFFFFF : 0xFFFFE39A);

		boolean closeHover = inside(mouseX, mouseY, detailCloseBtnX, detailCloseBtnY, detailCloseBtnW, 17);
		Textures.button(graphics, closeHover, detailCloseBtnX, detailCloseBtnY, detailCloseBtnW, 17);
		graphics.centeredText(this.font, Component.translatable("ninelives.screen.close"),
				detailCloseBtnX + detailCloseBtnW / 2, detailCloseBtnY + 5,
				closeHover ? 0xFFFFFFFF : 0xFFE0D6DA);
	}

	// =====================================================================
	// Вкладка «Игроки»
	// =====================================================================

	private void drawPlayers(GuiGraphicsExtractor graphics, int panelX, int panelY,
			float mouseX, float mouseY, int rawMouseX, int rawMouseY) {
		PayloadTypes.ScreenDataPayload data = ClientState.screenData;
		int x = panelX + 12;
		int width = PANEL_W - 26;
		int top = panelY + CONTENT_TOP + 2;
		int bottom = panelY + PANEL_H - 10;
		int viewport = bottom - top;
		this.viewportTop = top;
		this.viewportBottom = bottom;

		if (data == null) {
			graphics.centeredText(this.font, Component.translatable("ninelives.screen.waiting"),
					panelX + PANEL_W / 2, panelY + 112, 0xFFAAAAAA);
			return;
		}
		int rowStep = PLAYER_ROW_H + 5;
		int contentHeight = data.players().size() * rowStep;
		playerMaxScroll = Math.max(0, contentHeight - viewport);
		playerScroll = Math.max(0, Math.min(playerScroll, playerMaxScroll));

		UUID selfId = this.minecraft.player != null ? this.minecraft.player.getUUID() : null;
		boolean selfActive = ClientState.sync == null
				|| ClientState.sync.completionState() == CompletionState.ACTIVE.wireId;
		boolean interactive = selectedAdv == null && transferDialog == null;
		boolean animate = NLClientConfig.get().animations;

		graphics.enableScissor(panelX + 10, top, panelX + PANEL_W - 10, bottom);
		int y = top - playerScroll;
		for (PayloadTypes.ScreenDataPayload.PlayerEntry entry : data.players()) {
			boolean visible = y + PLAYER_ROW_H > top && y < bottom;
			boolean hovered = interactive && visible
					&& inside(mouseX, mouseY, x, y, width, PLAYER_ROW_H)
					&& mouseY >= top && mouseY < bottom;
			boolean master = entry.completionState() == CompletionState.MASTER_HALF_HEART.wireId;
			boolean optedOut = entry.completionState() == CompletionState.OPTED_OUT.wireId;
			boolean spec = entry.spectator() && !master && !optedOut;

			int bg = spec ? (hovered ? 0x33341A22 : 0x241E1217)
					: master ? (hovered ? 0x36442A1E : 0x24301E16)
					: (hovered ? 0x2EFFD980 : 0x1EFFFFFF);
			int border = spec ? 0x66A04452 : master ? 0x99FFD980 : (hovered ? 0x88FFD980 : 0x44D9A441);
			graphics.fill(x, y, x + width, y + PLAYER_ROW_H, bg);
			graphics.fill(x, y, x + width, y + 1, border);
			graphics.fill(x, y + PLAYER_ROW_H - 1, x + width, y + PLAYER_ROW_H, 0x33000000);
			graphics.fill(x, y, x + 1, y + PLAYER_ROW_H, border);
			graphics.fill(x + width - 1, y, x + width, y + PLAYER_ROW_H, border);

			try {
				PlayerFaceWidget face = faceCache.computeIfAbsent(entry.uuid(), uuid -> {
					var profile = ResolvableProfile.createResolved(new GameProfile(uuid, entry.name()));
					return new PlayerFaceWidget(26, profile);
				});
				face.setX(x + 6);
				face.setY(y + 6);
				face.setWidth(26);
				face.setHeight(26);
				face.extractRenderState(graphics, (int) mouseX, (int) mouseY, 1f);
			} catch (Exception e) {
				graphics.fill(x + 6, y + 6, x + 32, y + 32, 0xFF3A2A30);
			}

			int nameColor = spec ? 0xFFB89AA2 : optedOut ? 0xFF9E9498 : 0xFFFFFFFF;
			graphics.text(this.font, entry.name(), x + 38, y + 7, nameColor, true);

			// Анимированный бейдж 9×9 рядом с именем (кроме OPTED_OUT).
			if (!optedOut && entry.activeBadge() != null && !entry.activeBadge().isEmpty()) {
				int bx = x + 38 + this.font.width(entry.name()) + 4;
				int by = y + 6;
				Textures.drawAnimatedBadge(graphics, entry.activeBadge(), bx, by, 9, animate);
				if (interactive && visible && inside(mouseX, mouseY, bx - 1, by - 1, 11, 11)) {
					Badge b = Badge.byId(entry.activeBadge());
					if (b != null) {
						graphics.setTooltipForNextFrame(Component.translatable(b.titleKey()), rawMouseX, rawMouseY);
					}
				}
			}

			// Нижняя строка: сердце + жизни (или ∞ / Выкл) + звезда достижений.
			if (optedOut) {
				graphics.text(this.font, Component.translatable("ninelives.screen.opted_out_badge"),
						x + 38, y + 21, 0xFF8E8086, false);
			} else if (master) {
				Textures.full(graphics, Textures.HEART_FULL_GOLD, x + 38, y + 20, 9, 9);
				graphics.text(this.font, "∞", x + 50, y + 21, 0xFFFFD980, true);
				int starX = x + 64;
				graphics.text(this.font, "★" + entry.advCount(), starX, y + 21, 0xFFFFD980, true);
			} else {
				Identifier heartIcon = spec ? Textures.HEART_CRACKED
						: entry.lives() >= 15 ? Textures.HEART_FULL_GOLD : Textures.HEART_FULL;
				Textures.full(graphics, heartIcon, x + 38, y + 20, 9, 9);
				String livesStr = String.valueOf(entry.lives());
				int livesColor = spec ? 0xFF9E8A90
						: entry.lives() <= 2 ? 0xFFFF6060 : entry.lives() >= 15 ? 0xFFFFD980 : 0xFFE8DFE2;
				graphics.text(this.font, livesStr, x + 50, y + 21, livesColor, true);

				int starX = x + 58 + this.font.width(livesStr);
				graphics.text(this.font, "★" + entry.advCount(), starX, y + 21,
						spec ? 0xFF8C7E84 : 0xFFE5C470, true);

				if (spec) {
					Component specTag = Component.translatable("ninelives.screen.spectator");
					int tagX = starX + this.font.width("★" + entry.advCount()) + 8;
					if (tagX + this.font.width(specTag) < x + width - 86) {
						graphics.text(this.font, specTag, tagX, y + 21, 0xFFCC6874, false);
					}
				}
			}

			// Правая часть карточки: статус или кнопка передачи.
			if (selfId != null && selfId.equals(entry.uuid())) {
				Component you = Component.translatable("ninelives.screen.you");
				graphics.text(this.font, you, x + width - 8 - this.font.width(you), y + 14,
						0xFF9E9398, false);
			} else if (master) {
				Component tag = Component.translatable("ninelives.screen.master_badge");
				graphics.text(this.font, tag, x + width - 8 - this.font.width(tag), y + 14,
						0xFFFFD980, true);
			} else if (optedOut) {
				Component tag = Component.translatable("ninelives.screen.opted_out_badge");
				graphics.text(this.font, tag, x + width - 8 - this.font.width(tag), y + 14,
						0xFF8C7E84, false);
			} else if (selfActive) {
				Component giveLabel = Component.translatable(spec ? "ninelives.screen.revive" : "ninelives.screen.give");
				int btnW = Math.min(width - 60, Math.max(76, this.font.width(giveLabel) + 18));
				int btnH = 18;
				int btnX = x + width - btnW - 6;
				int btnY = y + (PLAYER_ROW_H - btnH) / 2;
				boolean btnHovered = interactive && visible
						&& inside(mouseX, mouseY, btnX, btnY, btnW, btnH)
						&& mouseY >= top && mouseY < bottom;
				Textures.button(graphics, btnHovered || spec, btnX, btnY, btnW, btnH);
				int btnTextColor = spec
						? (btnHovered ? 0xFFFFFFFF : 0xFFFFE39A)
						: (btnHovered ? 0xFFFFFFFF : 0xFFE0D6DA);
				graphics.centeredText(this.font, giveLabel, btnX + btnW / 2, btnY + 5, btnTextColor);

				if (visible) {
					playerHits.add(new PlayerHit(entry, btnX, btnY, btnW, btnH));
				}
			}
			y += rowStep;
		}
		graphics.disableScissor();

		if (playerScroll > 0) {
			graphics.fillGradient(panelX + 10, top, panelX + PANEL_W - 10, top + 10, 0xCC1C1016, 0x001C1016);
		}
		if (playerScroll < playerMaxScroll) {
			graphics.fillGradient(panelX + 10, bottom - 12, panelX + PANEL_W - 10, bottom, 0x00150C11, 0xDD150C11);
		}

		drawScrollbar(graphics, panelX + PANEL_W - 8, top, viewport,
				contentHeight, playerScroll, playerMaxScroll);
	}

	// =====================================================================
	// Ввод (клавиатура, поиск, ЛКМ/ПКМ)
	// =====================================================================

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (tab == Tab.ADVANCEMENTS && selectedAdv == null && transferDialog == null) {
			if (event.isAllowedChatCharacter() && searchQuery.length() < 48) {
				searchFocused = true;
				searchQuery += event.codepointAsString();
				advScroll = 0;
				return true;
			}
		}
		return super.charTyped(event);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (transferDialog != null) {
			if (event.isEscape()) {
				transferDialog.cancel();
				transferDialog = null;
				return true;
			}
			if (event.isConfirmation()) {
				transferDialog.confirmIfPossible();
				if (transferDialog.shouldClose()) {
					if (transferDialog.confirmed() && transferDialog.amount() > 0) {
						ClientPlayBridge.give(transferDialog.target().uuid(), transferDialog.amount());
					}
					transferDialog = null;
				}
				return true;
			}
			return true;
		}
		if (selectedAdv != null) {
			if (event.isEscape()) {
				selectedAdv = null;
				return true;
			}
			return true;
		}
		if (tab == Tab.ADVANCEMENTS && searchFocused) {
			if (event.key() == InputConstants.KEY_BACKSPACE && !searchQuery.isEmpty()) {
				// Ctrl+Backspace удаляет слово целиком; обычный Backspace — 1 символ.
				if ((event.modifiers() & 2) != 0) {
					String trimmed = searchQuery.stripTrailing();
					int lastSpace = trimmed.lastIndexOf(' ');
					searchQuery = lastSpace >= 0 ? trimmed.substring(0, lastSpace + 1) : "";
				} else {
					searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
				}
				advScroll = 0;
				return true;
			}
			if (event.isEscape()) {
				if (!searchQuery.isEmpty()) {
					searchQuery = "";
					advScroll = 0;
				}
				searchFocused = false;
				return true;
			}
			// Пока фокус в поиске, клавиша O печатает букву «o», а не закрывает экран.
			return true;
		}
		if (NineLivesClient.openScreenKey != null && NineLivesClient.openScreenKey.matches(event)) {
			this.onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		float scale = uiScale();
		float mx = (float) (event.x() / scale);
		float my = (float) (event.y() / scale);
		int w = Math.round(this.width / scale);
		int h = Math.round(this.height / scale);
		int panelX = (w - PANEL_W) / 2;
		int panelY = (h - PANEL_H) / 2;

		if (transferDialog != null) {
			if (transferDialog.mouseClicked(mx, my, panelX, panelY)) {
				if (transferDialog.shouldClose()) {
					if (transferDialog.confirmed() && transferDialog.amount() > 0) {
						ClientPlayBridge.give(transferDialog.target().uuid(), transferDialog.amount());
					}
					transferDialog = null;
				}
				return true;
			}
			return true;
		}

		if (selectedAdv != null) {
			int dw = 256;
			int dh = 132;
			int dx = panelX + (PANEL_W - dw) / 2;
			int dy = panelY + (PANEL_H - dh) / 2;
			if (inside(mx, my, detailTreeBtnX, detailTreeBtnY, detailTreeBtnW, 17)) {
				String id = selectedAdv.id();
				selectedAdv = null;
				AdvancementJump.jumpTo(id, this);
				return true;
			}
			if (inside(mx, my, detailCloseBtnX, detailCloseBtnY, detailCloseBtnW, 17)
					|| !inside(mx, my, dx, dy, dw, dh)) {
				selectedAdv = null;
			}
			return true;
		}

		if (inside(mx, my, gearX, gearY, 14, 14)) {
			this.minecraft.gui.setScreen(new ConfigScreen(this));
			return true;
		}

		if (inside(mx, my, closeX, closeY, 14, 14)) {
			this.onClose();
			return true;
		}

		int tabX = panelX + 16;
		int tabY = panelY + 28;
		for (Tab value : Tab.values()) {
			if (inside(mx, my, tabX, tabY, Textures.TAB_W, Textures.TAB_H)) {
				if (tab != value) {
					tab = value;
					advScroll = 0;
					playerScroll = 0;
					searchFocused = false;
					ClientNet.requestScreenData();
				}
				return true;
			}
			tabX += Textures.TAB_W + 4;
		}

		// Клики по кнопке выбора на 100%, кнопке «3D» и слотам выбора бейджа на вкладке «Обзор».
		if (tab == Tab.OVERVIEW) {
			if (completionBtnW > 0 && inside(mx, my, completionBtnX, completionBtnY, completionBtnW, completionBtnH)) {
				PayloadTypes.SyncPayload sync = ClientState.sync;
				if (sync != null) {
					this.minecraft.gui.setScreen(new CompletionChoiceScreen(sync.modeDone(), sync.modeTotal(), this));
				}
				return true;
			}
			if (badge3dBtnW > 0 && inside(mx, my, badge3dBtnX, badge3dBtnY, badge3dBtnW, badge3dBtnH)) {
				this.minecraft.gui.setScreen(new ConfigScreen(this, ConfigScreen.Tab.BADGE_3D));
				return true;
			}
			for (BadgeHit hit : badgeHits) {
				if (inside(mx, my, hit.x(), hit.y(), hit.size(), hit.size())) {
					if (hit.unlocked()) {
						ClientPlayBridge.selectBadge(hit.badgeId());
						if (NLClientConfig.get().sounds) {
							ClientNet.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.6f, 1.15f);
						}
					}
					return true;
				}
			}
		}

		// Поиск и строки на вкладке «Достижения».
		if (tab == Tab.ADVANCEMENTS) {
			if (!searchQuery.isEmpty() && inside(mx, my, searchClearX, searchClearY, 12, 12)) {
				searchQuery = "";
				advScroll = 0;
				searchFocused = true;
				return true;
			}
			if (inside(mx, my, searchX, searchY, searchW, searchH)) {
				searchFocused = true;
				return true;
			}
			searchFocused = false;

			if (my >= viewportTop && my < viewportBottom) {
				for (AdvRowHit hit : advHits) {
					if (inside(mx, my, hit.x(), hit.y(), hit.width(), hit.height())) {
						if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
							// ПКМ — карточка с описанием и прогрессом.
							selectedAdv = hit.entry();
						} else if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
							// ЛКМ — плавный переход в древо достижений (ванильное / Better Advancements).
							AdvancementJump.jumpTo(hit.entry().id(), this);
						}
						return true;
					}
				}
			}
		}

		if (tab == Tab.PLAYERS && my >= viewportTop && my < viewportBottom) {
			UUID selfId = this.minecraft.player != null ? this.minecraft.player.getUUID() : null;
			for (PlayerHit hit : playerHits) {
				if (selfId != null && selfId.equals(hit.entry().uuid())) continue;
				if (inside(mx, my, hit.x(), hit.y(), hit.width(), hit.height())) {
					int max = Math.max(0, currentLives() - 1);
					transferDialog = new TransferDialog(hit.entry(), max);
					return true;
				}
			}
		}

		return super.mouseClicked(event, doubled);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		float scale = uiScale();
		float mx = (float) (mouseX / scale);
		float my = (float) (mouseY / scale);
		int w = Math.round(this.width / scale);
		int h = Math.round(this.height / scale);
		int panelX = (w - PANEL_W) / 2;
		int panelY = (h - PANEL_H) / 2;
		if (transferDialog != null) {
			transferDialog.mouseScrolled(scrollY);
			return true;
		}
		if (selectedAdv != null) return true;
		if (!inside(mx, my, panelX + 10, panelY + CONTENT_TOP, PANEL_W - 20, PANEL_H - CONTENT_TOP - 10)) {
			return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
		}
		int delta = (int) Math.round(scrollY * 20);
		if (tab == Tab.ADVANCEMENTS) {
			advScroll = Math.max(0, Math.min(advMaxScroll, advScroll - delta));
			return true;
		}
		if (tab == Tab.PLAYERS) {
			playerScroll = Math.max(0, Math.min(playerMaxScroll, playerScroll - delta));
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	private static boolean inside(float mouseX, float mouseY, int x, int y, int w, int h) {
		return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
	}

	private Component clipText(Component text, int maxWidth) {
		if (this.font.width(text) <= maxWidth) return text;
		String plain = text.getString();
		while (!plain.isEmpty() && this.font.width(plain + "…") > maxWidth) {
			plain = plain.substring(0, plain.length() - 1);
		}
		return Component.literal(plain + "…");
	}

	private String clipPlain(String text, int maxWidth) {
		if (this.font.width(text) <= maxWidth) return text;
		String s = text;
		while (!s.isEmpty() && this.font.width("…" + s) > maxWidth) {
			s = s.substring(1);
		}
		return "…" + s;
	}

	private static float easeOutCubic(float t) {
		return 1f - (1f - t) * (1f - t) * (1f - t);
	}

	private record AdvRowHit(PayloadTypes.ScreenDataPayload.AdvEntry entry, int x, int y, int width, int height) {
	}

	private record PlayerHit(PayloadTypes.ScreenDataPayload.PlayerEntry entry, int x, int y, int width, int height) {
	}

	private record BadgeHit(String badgeId, boolean unlocked, int x, int y, int size) {
	}

	// =====================================================================

	/** Вкладки экрана. */
	private enum Tab {
		OVERVIEW("ninelives.screen.tab.overview"),
		ADVANCEMENTS("ninelives.screen.tab.advancements"),
		PLAYERS("ninelives.screen.tab.players");

		private final String key;

		Tab(String key) {
			this.key = key;
		}

		public Component title() {
			return Component.translatable(key);
		}
	}
}
