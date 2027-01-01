package com.reystin.ninelives.client.compat;

import com.reystin.ninelives.NineLives;
import com.reystin.ninelives.client.ClientState;
import com.reystin.ninelives.client.NineLivesClient;
import com.reystin.ninelives.client.hud.Textures;
import com.reystin.ninelives.client.ui.AdvancementJump;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Map;

/**
 * Опциональная интеграция с Better Advancements (без жёсткой зависимости
 * при компиляции) и кнопка возврата «Nine Lives» на обоих экранах древа
 * достижений (ванильном и Better Advancements).
 *
 * Константы отступов (SIDE, TOP, BOTTOM, PADDING) и internalWidth/internalHeight
 * читаются напрямую из BetterAdvancementsScreen через кэшированную рефлексию,
 * чтобы оверлеи совпадали с узлами пиксель-в-пиксель при любом uiScaling и zoom
 * как на Better Advancements 26.3 (SIDE=30), так и на 26.4+ (SIDE=40).
 */
public final class BetterAdvancementsCompat {
	private static final String BA_MOD_ID = "betteradvancements";
	private static final String BA_SCREEN_CLASS = "betteradvancements.common.gui.BetterAdvancementsScreen";

	// Запасные значения для MC 26.3 (way2muchnoise/BetterAdvancements@6a9d36f).
	private static final int DEFAULT_SIDE = 30;
	private static final int DEFAULT_TOP = 40;
	private static final int DEFAULT_BOTTOM = 30;
	private static final int DEFAULT_PADDING = 9;

	private static boolean reflectionChecked;
	private static boolean reflectionReady;
	private static boolean zoomWarned;
	private static Class<?> baScreenClass;
	private static Field fClientAdvancements;
	private static Field fTabs;
	private static Field fSelectedTab;
	private static Field fInternalWidth;
	private static Field fInternalHeight;
	private static Field fZoom;
	private static Field fSide;
	private static Field fTop;
	private static Field fBottom;
	private static Field fPadding;
	private static Method mOnSelectedTabChanged;

	private static Field fTabWidgets;
	private static Field fTabScrollX;
	private static Field fTabScrollY;
	private static Field fTabExactScrollX;
	private static Field fTabExactScrollY;
	private static Field fTabMinX;
	private static Field fTabMaxX;
	private static Field fTabMinY;
	private static Field fTabMaxY;
	private static Field fTabCentered;
	private static Field fTabFade;

	private static Field fWidgetX;
	private static Field fWidgetY;
	private static Field fWidgetNode;
	private static Field fWidgetDisplay;
	private static Field fWidgetProgress;

	private BetterAdvancementsCompat() {
	}

	public static boolean isLoaded() {
		return FabricLoader.getInstance().isModLoaded(BA_MOD_ID);
	}

	public static boolean isBetterAdvancementsScreen(Screen screen) {
		return screen != null && BA_SCREEN_CLASS.equals(screen.getClass().getName());
	}

	/** Создать BetterAdvancementsScreen через рефлексию, если мод установлен; иначе null (fallback на ванилу). */
	public static Screen createScreen(Minecraft mc, Screen returnTo) {
		if (!isLoaded() || mc.player == null || mc.player.connection == null) return null;
		ensureReflection();
		if (baScreenClass == null) return null;
		ClientAdvancements adv = mc.player.connection.getAdvancements();
		try {
			for (Constructor<?> ctor : baScreenClass.getConstructors()) {
				Class<?>[] params = ctor.getParameterTypes();
				if (params.length == 2
						&& params[0].isAssignableFrom(ClientAdvancements.class)
						&& params[1].isAssignableFrom(Screen.class)) {
					return (Screen) ctor.newInstance(adv, returnTo);
				}
			}
			for (Constructor<?> ctor : baScreenClass.getConstructors()) {
				Class<?>[] params = ctor.getParameterTypes();
				if (params.length == 1 && params[0].isAssignableFrom(ClientAdvancements.class)) {
					return (Screen) ctor.newInstance(adv);
				}
			}
		} catch (Throwable t) {
			NineLives.LOGGER.debug("[Nine Lives] BetterAdvancementsScreen ctor fallback: {}", t.toString());
		}
		return null;
	}

	/** Регистрация обработчиков экранов (ванильное древо + Better Advancements). */
	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			if (ClientState.isModDisabled()) return;

			boolean isVanilla = screen instanceof AdvancementsScreen;
			boolean isBetter = isBetterAdvancementsScreen(screen);
			if (!isVanilla && !isBetter) return;

			TreeReturnButton btn = new TreeReturnButton(client, scaledWidth);
			Screens.getWidgets(screen).add(btn);

			// При закрытии древа сбрасываем незавершённый прыжок, чтобы не уводить камеру при следующем открытии.
			ScreenEvents.remove(screen).register(s -> AdvancementJump.clear());

			if (isBetter) {
				ensureReflection();
				if (reflectionReady) {
					trySwitchBetterTab(screen);
					ScreenEvents.beforeExtract(screen).register((s, graphics, mouseX, mouseY, tickDelta) ->
							onBetterBeforeExtract(s));
					ScreenEvents.afterExtract(screen).register((s, graphics, mouseX, mouseY, tickDelta) ->
							onBetterAfterExtract(s, graphics));
					ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, sx, sy) -> {
						AdvancementJump.cancelPan();
						return true;
					});
					ScreenMouseEvents.beforeMouseClick(screen).register((s, event) -> AdvancementJump.cancelPan());
				}
			}
		});
	}

	private static void ensureReflection() {
		if (reflectionChecked) return;
		reflectionChecked = true;
		try {
			baScreenClass = Class.forName(BA_SCREEN_CLASS);
			fClientAdvancements = findField(baScreenClass, "clientAdvancements", "advancements");
			fTabs = findField(baScreenClass, "tabs");
			fSelectedTab = findField(baScreenClass, "selectedTab");
			fInternalWidth = findField(baScreenClass, "internalWidth");
			fInternalHeight = findField(baScreenClass, "internalHeight");
			fZoom = findField(baScreenClass, "zoom");
			fSide = findField(baScreenClass, "SIDE");
			fTop = findField(baScreenClass, "TOP");
			fBottom = findField(baScreenClass, "BOTTOM");
			fPadding = findField(baScreenClass, "PADDING");
			mOnSelectedTabChanged = findMethod(baScreenClass, "onSelectedTabChanged", AdvancementHolder.class);

			Class<?> tabClass = Class.forName("betteradvancements.common.gui.BetterAdvancementTab");
			fTabWidgets = findField(tabClass, "widgets");
			fTabScrollX = findField(tabClass, "scrollX");
			fTabScrollY = findField(tabClass, "scrollY");
			fTabExactScrollX = findField(tabClass, "exactScrollX");
			fTabExactScrollY = findField(tabClass, "exactScrollY");
			fTabMinX = findField(tabClass, "minX");
			fTabMaxX = findField(tabClass, "maxX");
			fTabMinY = findField(tabClass, "minY");
			fTabMaxY = findField(tabClass, "maxY");
			fTabCentered = findField(tabClass, "centered");
			fTabFade = findField(tabClass, "fade");

			Class<?> widgetClass = Class.forName("betteradvancements.common.gui.BetterAdvancementWidget");
			fWidgetX = findField(widgetClass, "x");
			fWidgetY = findField(widgetClass, "y");
			fWidgetNode = findField(widgetClass, "advancementNode");
			fWidgetDisplay = findField(widgetClass, "displayInfo", "display");
			fWidgetProgress = findField(widgetClass, "advancementProgress", "progress");

			reflectionReady = fTabs != null && fSelectedTab != null && fTabWidgets != null
					&& fWidgetX != null && fWidgetY != null;
		} catch (Throwable t) {
			NineLives.LOGGER.debug("[Nine Lives] BetterAdvancements reflection disabled: {}", t.toString());
			reflectionReady = false;
		}
	}

	/** Точный прямоугольник области отрисовки древа (boxLeft, boxTop, boxW, boxH) из BetterAdvancementsScreen. */
	private record ContentBox(int left, int top, int width, int height) {
	}

	private static ContentBox readContentBox(Screen screen) throws IllegalAccessException {
		int side = readIntField(fSide, screen, DEFAULT_SIDE);
		int topMargin = readIntField(fTop, screen, DEFAULT_TOP);
		int bottomMargin = readIntField(fBottom, screen, DEFAULT_BOTTOM);
		int pad = readIntField(fPadding, screen, DEFAULT_PADDING);
		int iw = fInternalWidth != null ? fInternalWidth.getInt(screen) : screen.width;
		int ih = fInternalHeight != null ? fInternalHeight.getInt(screen) : screen.height;

		int left = side + (screen.width - iw) / 2;
		int top = topMargin + (screen.height - ih) / 2;
		int right = iw - side + (screen.width - iw) / 2;
		int bottom = ih - bottomMargin + (screen.height - ih) / 2;

		int boxLeft = left + pad;
		int boxTop = top + 2 * pad;
		int boxW = Math.max(60, (right - pad) - boxLeft);
		int boxH = Math.max(40, (bottom - pad) - boxTop);
		return new ContentBox(boxLeft, boxTop, boxW, boxH);
	}

	private static int readIntField(Field field, Screen screen, int fallback) {
		if (field == null) return fallback;
		try {
			Object target = Modifier.isStatic(field.getModifiers()) ? null : screen;
			return field.getInt(target);
		} catch (Throwable ignored) {
			return fallback;
		}
	}

	@SuppressWarnings("unchecked")
	private static void trySwitchBetterTab(Screen screen) {
		if (!reflectionReady || !AdvancementJump.hasPendingTabSwitch()) return;
		Identifier targetId = AdvancementJump.targetId();
		if (targetId == null) return;
		try {
			Map<AdvancementHolder, Object> tabs = (Map<AdvancementHolder, Object>) fTabs.get(screen);
			if (tabs == null || tabs.isEmpty()) return;

			AdvancementHolder rootHolder = null;
			Object foundTab = null;
			for (Map.Entry<AdvancementHolder, Object> entry : tabs.entrySet()) {
				Map<AdvancementHolder, Object> widgets = (Map<AdvancementHolder, Object>) fTabWidgets.get(entry.getValue());
				if (widgets == null) continue;
				for (AdvancementHolder h : widgets.keySet()) {
					if (h.id().equals(targetId)) {
						rootHolder = entry.getKey();
						foundTab = entry.getValue();
						break;
					}
				}
				if (foundTab != null) break;
			}
			if (foundTab != null && rootHolder != null) {
				if (fClientAdvancements != null) {
					Object ca = fClientAdvancements.get(screen);
					if (ca instanceof ClientAdvancements adv) {
						adv.setSelectedTab(rootHolder, true);
					}
				}
				if (mOnSelectedTabChanged != null) {
					mOnSelectedTabChanged.invoke(screen, rootHolder);
				}
				fSelectedTab.set(screen, foundTab);
				AdvancementJump.markTabSwitched();
			}
		} catch (Throwable ignored) {
		}
	}

	@SuppressWarnings("unchecked")
	private static void onBetterBeforeExtract(Screen screen) {
		if (ClientState.isModDisabled() || !reflectionReady) return;
		try {
			if (AdvancementJump.hasPendingTabSwitch()) {
				trySwitchBetterTab(screen);
			}
			if (!AdvancementJump.isPanning() || AdvancementJump.targetId() == null) return;
			Object tab = fSelectedTab.get(screen);
			if (tab == null) return;
			Map<AdvancementHolder, Object> widgets = (Map<AdvancementHolder, Object>) fTabWidgets.get(tab);
			if (widgets == null || widgets.isEmpty()) return;

			ContentBox box = readContentBox(screen);
			float zoom = readZoom(screen);

			Identifier targetId = AdvancementJump.targetId();
			Object targetWidget = null;
			for (Map.Entry<AdvancementHolder, Object> entry : widgets.entrySet()) {
				if (entry.getKey().id().equals(targetId)) {
					targetWidget = entry.getValue();
					break;
				}
			}
			if (targetWidget == null || fTabScrollX == null || fTabScrollY == null) return;

			int wx = fWidgetX.getInt(targetWidget);
			int wy = fWidgetY.getInt(targetWidget);
			double viewW = box.width() / zoom;
			double viewH = box.height() / zoom;
			boolean hasBoundsX = fTabMaxX != null && fTabMinX != null;
			boolean hasBoundsY = fTabMaxY != null && fTabMinY != null;
			int minX = hasBoundsX ? fTabMinX.getInt(tab) : 0;
			int maxX = hasBoundsX ? fTabMaxX.getInt(tab) : 0;
			int minY = hasBoundsY ? fTabMinY.getInt(tab) : 0;
			int maxY = hasBoundsY ? fTabMaxY.getInt(tab) : 0;
			double defaultX = hasBoundsX ? (viewW * 0.5 - (maxX + minX) * 0.5) : 0.0;
			double defaultY = hasBoundsY ? (viewH * 0.5 - (maxY + minY) * 0.5) : 0.0;

			boolean wasCentered = fTabCentered == null || fTabCentered.getBoolean(tab);
			double curX;
			double curY;
			if (!wasCentered) {
				curX = defaultX;
				curY = defaultY;
				if (fTabCentered != null) fTabCentered.setBoolean(tab, true);
			} else {
				curX = fTabExactScrollX != null ? fTabExactScrollX.getDouble(tab) : fTabScrollX.getInt(tab);
				curY = fTabExactScrollY != null ? fTabExactScrollY.getDouble(tab) : fTabScrollY.getInt(tab);
			}

			double targetX = viewW * 0.5 - (wx + 16.0);
			double targetY = viewH * 0.5 - (wy + 13.0);
			if (hasBoundsX) {
				targetX = (maxX - minX > viewW) ? Mth.clamp(targetX, -(maxX - viewW), -minX) : defaultX;
			}
			if (hasBoundsY) {
				targetY = (maxY - minY > viewH) ? Mth.clamp(targetY, -(maxY - viewH), -minY) : defaultY;
			}
			AdvancementJump.initPanIfNeeded(curX, curY);
			double ease = AdvancementJump.panEase();
			double nx = AdvancementJump.panStartX() + (targetX - AdvancementJump.panStartX()) * ease;
			double ny = AdvancementJump.panStartY() + (targetY - AdvancementJump.panStartY()) * ease;
			if (fTabExactScrollX != null) fTabExactScrollX.setDouble(tab, nx);
			if (fTabExactScrollY != null) fTabExactScrollY.setDouble(tab, ny);
			fTabScrollX.setInt(tab, (int) Math.round(nx));
			fTabScrollY.setInt(tab, (int) Math.round(ny));
		} catch (Throwable ignored) {
		}
	}

	private static float readZoom(Screen screen) {
		if (fZoom == null) return 1.0f;
		try {
			Object target = Modifier.isStatic(fZoom.getModifiers()) ? null : screen;
			Class<?> type = fZoom.getType();
			float val;
			if (type == float.class) {
				val = fZoom.getFloat(target);
			} else if (type == double.class) {
				val = (float) fZoom.getDouble(target);
			} else {
				Object raw = fZoom.get(target);
				val = raw instanceof Number n ? n.floatValue() : 1.0f;
			}
			return Math.max(0.25f, val);
		} catch (Throwable t) {
			if (!zoomWarned) {
				zoomWarned = true;
				NineLives.LOGGER.debug("[Nine Lives] BetterAdvancements zoom read fallback: {}", t.toString());
			}
			return 1.0f;
		}
	}

	/** Проверяет, видим ли узел в древе (скрытые невыполненные узлы Better Advancements не рисует). */
	private static boolean isWidgetVisible(AdvancementHolder holder, Object widget) {
		try {
			DisplayInfo display = null;
			if (fWidgetDisplay != null && fWidgetDisplay.get(widget) instanceof DisplayInfo d) {
				display = d;
			} else if (fWidgetNode != null && fWidgetNode.get(widget) instanceof AdvancementNode node) {
				display = node.advancement().display().orElse(null);
			} else {
				display = holder.value().display().orElse(null);
			}
			if (display == null) return false;
			if (!display.hidden()) return true;

			if (fWidgetProgress != null && fWidgetProgress.get(widget) instanceof AdvancementProgress p) {
				return p.isDone();
			}
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null && mc.player.connection != null) {
				AdvancementProgress p = mc.player.connection.getAdvancements().progress().get(holder);
				return p != null && p.isDone();
			}
			return false;
		} catch (Throwable ignored) {
			return true;
		}
	}

	@SuppressWarnings("unchecked")
	private static void onBetterAfterExtract(Screen screen, GuiGraphicsExtractor graphics) {
		if (ClientState.isModDisabled() || !reflectionReady) return;
		try {
			Object tab = fSelectedTab.get(screen);
			if (tab == null) return;
			// Если открыт ховер-тултип Better Advancements (fade > 0.05), не рисуем оверлей поверх тултипа.
			if (fTabFade != null && fTabFade.getFloat(tab) > 0.05f) return;

			Map<AdvancementHolder, Object> widgets = (Map<AdvancementHolder, Object>) fTabWidgets.get(tab);
			if (widgets == null || widgets.isEmpty()) return;

			ContentBox box = readContentBox(screen);
			float zoom = readZoom(screen);
			int scrollX = fTabScrollX != null ? fTabScrollX.getInt(tab) : 0;
			int scrollY = fTabScrollY != null ? fTabScrollY.getInt(tab) : 0;

			graphics.enableScissor(box.left(), box.top(), box.left() + box.width(), box.top() + box.height());
			graphics.pose().pushMatrix();
			graphics.pose().translate(box.left(), box.top());
			graphics.pose().scale(zoom, zoom);

			for (Map.Entry<AdvancementHolder, Object> entry : widgets.entrySet()) {
				AdvancementHolder holder = entry.getKey();
				String id = holder.id().toString();
				boolean isHard = ClientState.hardAdvancementIds.contains(id);
				boolean isHighlight = AdvancementJump.isHighlighting(id);
				if (!isHard && !isHighlight) continue;

				Object widget = entry.getValue();
				if (!isWidgetVisible(holder, widget)) continue;

				int bx = scrollX + fWidgetX.getInt(widget) + 3;
				int by = scrollY + fWidgetY.getInt(widget);
				if (isHard) {
					AdvancementJump.drawHardBadge(graphics, bx, by, 26);
				}
				if (isHighlight) {
					AdvancementJump.drawHighlight(graphics, bx, by, 26);
				}
			}

			graphics.pose().popMatrix();
			graphics.disableScissor();
		} catch (Throwable ignored) {
		}
	}

	private static Field findField(Class<?> cls, String... names) {
		for (String name : names) {
			Class<?> cur = cls;
			while (cur != null && cur != Object.class) {
				try {
					Field f = cur.getDeclaredField(name);
					f.setAccessible(true);
					return f;
				} catch (NoSuchFieldException ignored) {
					cur = cur.getSuperclass();
				}
			}
		}
		return null;
	}

	private static Method findMethod(Class<?> cls, String name, Class<?>... params) {
		Class<?> cur = cls;
		while (cur != null && cur != Object.class) {
			try {
				Method m = cur.getDeclaredMethod(name, params);
				m.setAccessible(true);
				return m;
			} catch (NoSuchMethodException ignored) {
				cur = cur.getSuperclass();
			}
		}
		return null;
	}

	/** Компактная бордово-золотая кнопка «Nine Lives» для быстрого возврата из древа достижений. */
	private static final class TreeReturnButton extends AbstractWidget {
		private final Minecraft mc;
		private final Component label;

		TreeReturnButton(Minecraft mc, int screenW) {
			super(0, 8, 80, 18, Component.translatable("ninelives.screen.tree_return"));
			this.mc = mc;
			this.label = Component.translatable("ninelives.screen.tree_return");
			int pillW = Math.max(66, 6 + 9 + 4 + mc.font.width(label) + 7);
			this.setWidth(pillW);
			this.setX(Math.max(4, screenW - pillW - 8));
		}

		@Override
		protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
			if (ClientState.isModDisabled()) {
				this.visible = false;
				this.active = false;
				return;
			}
			boolean hovered = this.isHovered;
			Textures.hudPill(graphics, hovered, this.getX(), this.getY(), this.width, this.height);
			Textures.full(graphics,
					ClientState.isMasterMode() ? Textures.HEART_FULL_GOLD : Textures.HEART_FULL,
					this.getX() + 6, this.getY() + 4, 9, 9);
			graphics.text(mc.font, label, this.getX() + 18, this.getY() + 5,
					hovered ? 0xFFFFF0BC : 0xFFFFD980, true);
		}

		@Override
		public void onClick(MouseButtonEvent event, boolean doubled) {
			if (ClientState.isModDisabled()) return;
			Screen saved = AdvancementJump.takeReturnScreen();
			if (saved != null) {
				com.reystin.ninelives.client.ClientNet.requestScreenData();
				mc.gui.setScreen(saved);
			} else {
				NineLivesClient.openLivesScreen();
			}
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
		}
	}
}
