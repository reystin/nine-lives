package com.reystin.ninelives.client.hud;

import com.reystin.ninelives.NineLives;
import com.reystin.ninelives.client.ClientState;
import com.reystin.ninelives.config.NLClientConfig;
import com.reystin.ninelives.net.PayloadTypes;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;

/**
 * HUD-элементы полной версии:
 * - бордово-золотая мини-плашка жизней (или золотая плашка Мастера «∞» + Эгида);
 * - компактные всплывающие HUD-анимации прямо над плашкой (вместо угловых тостов);
 * - плашка защиты после возрождения с иконкой щита и шкалой времени;
 * - плавные радиальные виньетки (управляются отдельной настройкой colorVignette);
 * - кинематографичный переход наблюдателя в компактный верхний баннер;
 * - летящее золотое сердце со шлейфом искр при передаче жизней.
 *
 * В простом режиме (OPTED_OUT) ВСЕ элементы HUD полностью отключены.
 */
public final class HudElements {
	private static final Identifier LIVES_ID = Identifier.fromNamespaceAndPath(NineLives.MOD_ID, "lives_indicator");
	private static final Identifier PROTECTION_ID = Identifier.fromNamespaceAndPath(NineLives.MOD_ID, "protection");
	private static final Identifier OVERLAYS_ID = Identifier.fromNamespaceAndPath(NineLives.MOD_ID, "overlays");

	private HudElements() {
	}

	public static void register() {
		HudElementRegistry.attachElementAfter(VanillaHudElements.HEALTH_BAR, LIVES_ID, HudElements::livesIndicator);
		HudElementRegistry.attachElementAfter(LIVES_ID, PROTECTION_ID, HudElements::protectionIndicator);
		HudElementRegistry.addLast(OVERLAYS_ID, HudElements::overlays);
	}

	/** Базовый X справа от хотбара, сдвигающийся за слот второй руки у левшей. */
	private static int hudBaseX(Minecraft mc, int screenW) {
		int x = screenW / 2 + 91 + 5;
		if (mc.player != null
				&& mc.options.mainHand().get() == HumanoidArm.LEFT
				&& !mc.player.getOffhandItem().isEmpty()) {
			x += 29;
		}
		return x;
	}

	// =====================================================================
	// Бордово-золотая мини-плашка жизней / Мастера + компактные всплывашки
	// =====================================================================

	private static void livesIndicator(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		if (ClientState.isModDisabled()) return;
		NLClientConfig config = NLClientConfig.get();
		if (!config.hudEnabled) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gui.hud.isHidden()) return;
		PayloadTypes.SyncPayload sync = ClientState.sync;
		if (sync == null || sync.eliminated()) return;

		boolean master = ClientState.isMasterMode();
		String livesText = master ? "∞" : ("×" + sync.lives());
		int textW = mc.font.width(livesText);
		// В режиме Мастера с готовой Эгидой добавляем мини-щит справа от «∞».
		boolean showReadyAegisPip = master && sync.aegisCooldownSeconds() <= 0;
		int pillW = Math.max(38, 10 + 9 + 4 + textW + (showReadyAegisPip ? 13 : 6));
		int pillH = 20;

		int x = hudBaseX(mc, graphics.guiWidth());
		int y = graphics.guiHeight() - 21;
		if (x + pillW > graphics.guiWidth() - 4) {
			x = graphics.guiWidth() - 4 - pillW;
		}

		float gain = config.animations ? ClientState.gainEffect() : 0f;
		float loss = config.animations ? ClientState.lossEffect() : 0f;
		float pop = config.animations ? ClientState.hudPopEffect() : 0f;

		Textures.hudPill(graphics, master || gain > 0.15f, x, y, pillW, pillH);
		if (gain > 0.05f) {
			Textures.halo(graphics, x + 10, y + pillH / 2, 12,
					((int) (110 * gain) << 24) | 0x00FFD980);
		} else if (loss > 0.05f) {
			Textures.halo(graphics, x + 10, y + pillH / 2, 12,
					((int) (125 * loss) << 24) | 0x00FF2233);
		} else if (master) {
			Textures.halo(graphics, x + 10, y + pillH / 2, 11, 0x38FFD980);
		}

		float scale = 1f;
		if (config.animations) {
			if (!master && sync.lives() <= 2) {
				float speed = sync.lives() == 1 ? 1.55f : 1.0f;
				float t = (System.nanoTime() % 1_200_000_000L) / 1_200_000_000f;
				scale = 1f + 0.14f * (float) Math.sin(t * Math.PI * 2 * speed);
			}
			scale += pop * 0.28f;
		}
		int size = Math.max(7, Math.round(9 * scale));
		int iconX = x + 6 + (9 - size) / 2;
		int iconY = y + 4 + (9 - size) / 2;
		Identifier heartTex = master ? Textures.HEART_FULL_GOLD
				: loss > 0.2f ? Textures.HEART_CRACKED
				: gain > 0.15f ? Textures.HEART_FULL_GOLD : Textures.HEART_FULL;
		Textures.full(graphics, heartTex, iconX, iconY, size, size);

		int textColor = master ? 0xFFFFD980
				: loss > 0.2f ? 0xFFFF6666
				: gain > 0.15f ? 0xFFFFE79A
				: sync.lives() <= 2 ? 0xFFFF6060
				: sync.lives() >= 15 ? 0xFFFFD980 : 0xFFF5ECEF;
		int textX = x + 19;
		int textY = y + 5 - Math.round(pop * 1.5f);
		graphics.text(mc.font, livesText, textX, textY, textColor, true);

		if (showReadyAegisPip) {
			Textures.full(graphics, Textures.ICON_SHIELD, textX + textW + 4, y + 5, 9, 9);
		}

		// Микро-полоска прогресса до следующей жизни (или золотая полоска для Мастера).
		if (!master && sync.perLife() > 0 && sync.progress() > 0) {
			int trackW = pillW - 12;
			int fillW = Math.max(2, Math.round(trackW * Math.min(1f, sync.progress() / (float) sync.perLife())));
			int barY = y + pillH - 5;
			graphics.fill(x + 6, barY, x + 6 + trackW, barY + 1, 0x55000000);
			graphics.fill(x + 6, barY, x + 6 + fillW, barY + 1, 0xFFFFD980);
		}

		// Компактные всплывающие анимации над счётчиком (ровный стек с шагом 15px, без разрывов).
		boolean hasSecondaryPill = sync.protectionSeconds() > 0 || (master && sync.aegisCooldownSeconds() > 0);
		int floatBaseY = hasSecondaryPill ? (y - 38) : (y - 18);
		drawHudFloats(graphics, mc, x, floatBaseY, config.animations);
	}

	private static void drawHudFloats(GuiGraphicsExtractor graphics, Minecraft mc,
			int anchorX, int baseY, boolean animations) {
		synchronized (ClientState.class) {
			ClientState.hudFloats.removeIf(ClientState.HudFloat::done);
			if (ClientState.hudFloats.isEmpty()) return;

			int screenW = graphics.guiWidth();
			int count = ClientState.hudFloats.size();
			// Самое свежее событие — внизу у счётчика; более старые плавно уходят выше.
			for (int i = 0; i < count; i++) {
				ClientState.HudFloat f = ClientState.hudFloats.get(count - 1 - i);
				float alphaF = f.alpha();
				int alpha = Math.max(0, Math.min(255, Math.round(alphaF * 255f)));
				if (alpha <= 6) continue;

				float rise = animations ? f.risePx() : 0f;
				int fy = baseY - i * 15 - Math.round(rise);
				if (fy < 4) continue;

				boolean hasIcon = f.iconTex != null || (f.badgeId != null && !f.badgeId.isEmpty());
				int textW = mc.font.width(f.text);
				int chipW = 6 + (hasIcon ? 12 : 0) + textW + 6;
				int chipH = 13;
				int fx = Math.max(4, Math.min(screenW - chipW - 4, anchorX));

				int bgA = Math.round(alpha * 0.68f);
				int borderA = Math.round(alpha * 0.72f);
				graphics.fill(fx, fy, fx + chipW, fy + chipH, (bgA << 24) | 0x00160B10);
				graphics.fill(fx, fy, fx + chipW, fy + 1, (borderA << 24) | f.rgb);
				graphics.fill(fx, fy + chipH - 1, fx + chipW, fy + chipH, (Math.round(borderA * 0.55f) << 24) | f.rgb);

				int tx = fx + 5;
				if (f.badgeId != null && !f.badgeId.isEmpty()) {
					Textures.drawAnimatedBadgeTinted(graphics, f.badgeId, tx, fy + 2, 9, animations,
							(alpha << 24) | 0x00FFFFFF);
					tx += 12;
				} else if (f.iconTex != null) {
					Textures.fullTinted(graphics, f.iconTex, tx, fy + 2, 9, 9, 9, 9,
							(alpha << 24) | 0x00FFFFFF);
					tx += 12;
				}
				graphics.text(mc.font, f.text, tx, fy + 3, (alpha << 24) | f.rgb, true);
			}
		}
	}

	// =====================================================================
	// Плашка защиты после возрождения / кулдаун Эгиды Мастера
	// =====================================================================

	private static void protectionIndicator(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		if (ClientState.isModDisabled()) return;
		NLClientConfig config = NLClientConfig.get();
		if (!config.hudEnabled) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gui.hud.isHidden()) return;
		PayloadTypes.SyncPayload sync = ClientState.sync;
		if (sync == null || sync.eliminated()) return;

		boolean showProtection = sync.protectionSeconds() > 0;
		boolean showAegisCd = !showProtection && ClientState.isMasterMode() && sync.aegisCooldownSeconds() > 0;
		if (!showProtection && !showAegisCd) return;

		Component secText = showProtection
				? Component.translatable("ninelives.hud.protection_short", sync.protectionSeconds())
				: Component.translatable("ninelives.hud.aegis_cooldown", sync.aegisCooldownSeconds());
		int textW = mc.font.width(secText);
		int pillW = Math.max(36, 6 + 9 + 4 + textW + 6);
		int pillH = 16;

		int x = hudBaseX(mc, graphics.guiWidth());
		int y = graphics.guiHeight() - 42;
		if (x + pillW > graphics.guiWidth() - 4) {
			x = graphics.guiWidth() - 4 - pillW;
		}

		int topCol = showProtection ? 0xCC7FE8FF : 0xCCFFD980;
		int bottomCol = showProtection ? 0x993E96B8 : 0x999C7228;
		int sideCol = showProtection ? 0xAA5CC4E6 : 0xAAD9A441;
		int barCol = showProtection ? 0xEE7FE8FF : 0xEEFFD980;
		int textCol = showProtection ? 0xFFB8F4FF : 0xFFFFE7A4;

		graphics.fill(x, y, x + pillW, y + pillH, 0xCC0D1822);
		graphics.fill(x, y, x + pillW, y + 1, topCol);
		graphics.fill(x, y + pillH - 1, x + pillW, y + pillH, bottomCol);
		graphics.fill(x, y, x + 1, y + pillH, sideCol);
		graphics.fill(x + pillW - 1, y, x + pillW, y + pillH, sideCol);

		Textures.full(graphics, Textures.ICON_SHIELD, x + 5, y + 3, 9, 9);
		graphics.text(mc.font, secText, x + 17, y + 4, textCol, true);

		int maxSec = showProtection
				? Math.max(1, sync.protectionMaxSeconds() > 0 ? sync.protectionMaxSeconds() : 15)
				: 60;
		int curSec = showProtection ? sync.protectionSeconds() : (60 - sync.aegisCooldownSeconds());
		float ratio = Math.max(0f, Math.min(1f, curSec / (float) maxSec));
		int trackW = pillW - 4;
		int fillW = Math.round(trackW * ratio);
		if (fillW > 0) {
			graphics.fill(x + 2, y + pillH - 2, x + 2 + fillW, y + pillH - 1, barCol);
		}
	}

	// =====================================================================
	// Оверлеи: плавные радиальные виньетки, наблюдатель, летящие сердца
	// =====================================================================

	private static void overlays(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		if (ClientState.isModDisabled()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gui.hud.isHidden()) return;

		NLClientConfig config = NLClientConfig.get();
		PayloadTypes.SyncPayload sync = ClientState.sync;
		int w = graphics.guiWidth();
		int h = graphics.guiHeight();

		// 1. Плавная радиальная виньетка состояния (независимо управляется colorVignette).
		if (config.colorVignette && sync != null && !sync.eliminated()) {
			if (sync.protectionSeconds() > 0) {
				float breath = config.animations
						? (float) (0.11 + 0.04 * Math.sin(System.nanoTime() / 420_000_000.0)) : 0.12f;
				int alpha = Math.round(breath * 255f);
				Textures.vignette(graphics, w, h, (alpha << 24) | 0x0066D8F5);
			} else if (!ClientState.isMasterMode() && sync.lives() == 1) {
				float beat = 0.09f;
				if (config.animations) {
					float phase = (System.nanoTime() % 1_450_000_000L) / 1_450_000_000f;
					float lub = (float) Math.exp(-Math.pow((phase - 0.14f) / 0.06f, 2));
					float dub = 0.72f * (float) Math.exp(-Math.pow((phase - 0.30f) / 0.07f, 2));
					beat = 0.055f + 0.115f * Math.max(lub, dub);
				}
				int alpha = Math.round(beat * 255f);
				Textures.vignette(graphics, w, h, (alpha << 24) | 0x00C81628);
			}
		}

		// 2. Событийная радиальная виньетка (потеря / получение / возрождение / Эгида).
		if (config.colorVignette) {
			int eventArgb = ClientState.eventVignetteArgb();
			if (eventArgb != 0) {
				Textures.vignette(graphics, w, h, eventArgb);
			}
		}

		// 3. Кинематографичный оверлей наблюдателя.
		if (sync != null && sync.eliminated() && mc.player.isSpectator()) {
			drawSpectatorOverlay(graphics, mc, w, h, config.animations, config.colorVignette);
		}

		// 4. Летящее золотое сердце со шлейфом искр и подписью при передаче жизней.
		if (config.animations && !ClientState.flyingHearts.isEmpty()) {
			drawFlyingHearts(graphics, mc, w, h, config.particles);
		}
	}

	private static void drawSpectatorOverlay(GuiGraphicsExtractor graphics, Minecraft mc,
			int w, int h, boolean animations, boolean vignette) {
		float elapsed = animations ? ClientState.eliminatedElapsedSeconds() : 5.0f;

		if (vignette) {
			Textures.vignette(graphics, w, h, 0x48100408);
		}

		if (elapsed < 3.2f) {
			float introAlpha;
			if (elapsed < 0.35f) {
				introAlpha = elapsed / 0.35f;
			} else if (elapsed < 2.2f) {
				introAlpha = 1f;
			} else {
				introAlpha = Math.max(0f, 1f - (elapsed - 2.2f) / 1.0f);
			}
			int bgAlpha = Math.round(0x74 * introAlpha);
			if (bgAlpha > 0) {
				graphics.fill(0, 0, w, h, bgAlpha << 24);
			}
			int textAlpha = Math.max(6, Math.round(255 * introAlpha));
			Component title = Component.translatable("ninelives.observer.title");
			Component subtitle = Component.translatable("ninelives.observer.subtitle");
			Textures.halo(graphics, w / 2, h / 2 - 22, 34, ((Math.round(80 * introAlpha)) << 24) | 0x00CC2238);
			Textures.full(graphics, Textures.HEART_BIG_CRACKED, w / 2 - 14, h / 2 - 42, 28, 28);
			graphics.centeredText(mc.font, title, w / 2, h / 2 - 6, (textAlpha << 24) | 0x00FF6068);
			graphics.centeredText(mc.font, subtitle, w / 2, h / 2 + 10, (textAlpha << 24) | 0x00D8CED2);
		}

		if (elapsed >= 2.4f) {
			float bannerFade = Math.min(1f, (elapsed - 2.4f) / 0.6f);
			String playerName = mc.player != null ? mc.player.getGameProfile().name() : "<player>";
			Component banner = Component.translatable("ninelives.observer.banner", playerName);
			int textW = mc.font.width(banner);
			int bw = Math.min(w - 20, textW + 30);
			int bh = 20;
			int bx = (w - bw) / 2;
			int by = Math.round(8 - (1f - bannerFade) * 14f);

			Textures.hudPill(graphics, false, bx, by, bw, bh);
			Textures.full(graphics, Textures.HEART_CRACKED, bx + 7, by + 5, 9, 9);
			Component clippedBanner = clipText(mc, banner, Math.max(24, bw - 26));
			int col = (Math.max(8, Math.round(255 * bannerFade)) << 24) | 0x00E6DADE;
			graphics.text(mc.font, clippedBanner, bx + 20, by + 6, col, true);
		}
	}

	private static Component clipText(Minecraft mc, Component text, int maxWidth) {
		if (mc.font.width(text) <= maxWidth) return text;
		String plain = text.getString();
		while (!plain.isEmpty() && mc.font.width(plain + "…") > maxWidth) {
			plain = plain.substring(0, plain.length() - 1);
		}
		return Component.literal(plain + "…");
	}

	private static void drawFlyingHearts(GuiGraphicsExtractor graphics, Minecraft mc,
			int w, int h, boolean particles) {
		var it = ClientState.flyingHearts.iterator();
		while (it.hasNext()) {
			ClientState.FlyingHeart heart = it.next();
			if (heart.done()) {
				it.remove();
				continue;
			}
			float p = heart.progress();
			float sx = heart.incoming ? w * 0.18f : w * 0.56f;
			float sy = heart.incoming ? h * 0.42f : h * 0.80f;
			float ex = heart.incoming ? w * 0.64f : w * 0.82f;
			float ey = heart.incoming ? h * 0.82f : h * 0.34f;
			float cx = (sx + ex) * 0.5f;
			float cy = Math.min(sy, ey) - 56f;

			float t = 1f - (1f - p) * (1f - p) * (1f - p);

			if (particles) {
				for (int i = 1; i <= 7; i++) {
					float tp = Math.max(0f, t - i * 0.042f);
					if (tp <= 0f) continue;
					float tx = quadBezier(sx, cx, ex, tp);
					float ty = quadBezier(sy, cy, ey, tp);
					float fade = (1f - i / 8f) * (1f - p * 0.6f);
					int alpha = Math.max(0, Math.min(255, Math.round(fade * 210f)));
					int sz = i <= 3 ? 3 : 2;
					graphics.fill(Math.round(tx), Math.round(ty),
							Math.round(tx) + sz, Math.round(ty) + sz,
							(alpha << 24) | 0x00FFD980);
				}
			}

			float hx = quadBezier(sx, cx, ex, t);
			float hy = quadBezier(sy, cy, ey, t);
			float bounce = 1f + 0.32f * (float) Math.sin(p * Math.PI);
			int size = Math.round(16 * bounce);
			int ix = Math.round(hx) - size / 2;
			int iy = Math.round(hy) - size / 2;

			int haloAlpha = Math.round((1f - p * 0.4f) * 140f);
			Textures.halo(graphics, Math.round(hx), Math.round(hy), size, (haloAlpha << 24) | 0x00FFD980);
			Textures.full(graphics, Textures.HEART_FULL_GOLD, ix, iy, size, size);

			String label = heart.from + " → +" + heart.amount + " → " + heart.to;
			int lw = mc.font.width(label);
			int lx = Math.max(6, Math.min(w - lw - 10, Math.round(hx) - lw / 2));
			int ly = Math.max(8, iy - 15);
			int fadeAlpha = Math.max(10, Math.min(255, Math.round(Math.min(1f, (1f - p) * 3.5f) * 255f)));
			int bgAlpha = Math.round(fadeAlpha * 0.62f);
			graphics.fill(lx - 4, ly - 2, lx + lw + 4, ly + 10, bgAlpha << 24);
			graphics.text(mc.font, label, lx, ly, (fadeAlpha << 24) | 0x00FFE39A, true);
		}
	}

	private static float quadBezier(float a, float b, float c, float t) {
		float u = 1f - t;
		return u * u * a + 2f * u * t * b + t * t * c;
	}
}
