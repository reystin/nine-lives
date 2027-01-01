package com.reystin.ninelives.client.ui;

import com.reystin.ninelives.client.ClientState;
import com.reystin.ninelives.client.hud.Textures;
import com.reystin.ninelives.client.mixin.AbstractContainerScreenAccessor;
import com.reystin.ninelives.config.NLClientConfig;
import com.reystin.ninelives.net.PayloadTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

/**
 * Кнопка «Nine Lives» в инвентаре: аккуратная бордово-золотая капсула
 * с сердцем и числом жизней рядом (ничего не перекрывает), привязанная
 * к верхнему правому краю окна инвентаря — динамически двигается вместе
 * с окном при открытии книги рецептов и не мешает эффектам зелий справа.
 */
public class InventoryButton extends AbstractWidget {
	private static final int PILL_H = 18;
	private final InventoryScreen parent;
	private final Minecraft minecraft;
	private float hoverGrow = 1f;
	private long lastFrameNanos;

	private InventoryButton(InventoryScreen parent, Minecraft minecraft, int x, int y) {
		super(x, y, 36, PILL_H, Component.translatable("ninelives.screen.title"));
		this.parent = parent;
		this.minecraft = minecraft;
	}

	/** Добавить кнопку, привязанную к окну инвентаря. */
	public static void addTo(InventoryScreen screen, Minecraft minecraft) {
		InventoryButton btn = new InventoryButton(screen, minecraft, 0, 0);
		btn.syncBounds(ClientState.sync);
		net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(screen).add(btn);
	}

	private void syncBounds(PayloadTypes.SyncPayload sync) {
		String text = sync != null ? String.valueOf(sync.lives()) : "9";
		int textW = this.minecraft.font.width(text);
		int pillW = Math.max(32, 6 + 9 + 4 + textW + 6);
		this.setWidth(pillW);
		this.setHeight(PILL_H);

		AbstractContainerScreenAccessor acc = (AbstractContainerScreenAccessor) this.parent;
		int invLeft = acc.ninelives$getLeftPos();
		int invTop = acc.ninelives$getTopPos();
		int invW = acc.ninelives$getImageWidth();

		int bx = invLeft + invW - pillW;
		int by = invTop - PILL_H - 3;
		if (by < 4) {
			// Если окно инвентаря упирается в верхний край экрана — прижимаем справа у верхнего угла.
			bx = Math.min(this.parent.width - pillW - 4, invLeft + invW + 4);
			by = Math.max(4, invTop);
		}
		this.setX(Math.max(4, Math.min(this.parent.width - pillW - 4, bx)));
		this.setY(by);
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		PayloadTypes.SyncPayload sync = ClientState.sync;
		if (sync == null) return;
		syncBounds(sync);

		NLClientConfig config = NLClientConfig.get();
		boolean hovered = this.isHovered;
		long now = System.nanoTime();
		float dt = lastFrameNanos == 0 ? 0.016f : Math.min(0.1f, (now - lastFrameNanos) / 1_000_000_000f);
		lastFrameNanos = now;

		if (config.animations) {
			float target = hovered ? 1.18f : 1f;
			hoverGrow += (target - hoverGrow) * Math.min(1f, dt * 14f);
		} else {
			hoverGrow = 1f;
		}

		float pulseScale = 1f;
		if (sync.newLifePulse() && config.animations) {
			float t = (now % 950_000_000L) / 950_000_000f;
			pulseScale = 1f + 0.16f * (float) Math.sin(t * Math.PI * 2);
		}

		// Бордово-золотая капсула.
		Textures.hudPill(graphics, hovered || sync.newLifePulse(), this.getX(), this.getY(), this.width, this.height);

		// Золотое свечение за сердцем, когда есть непросмотренная новая жизнь.
		int heartCenterX = this.getX() + 10;
		int heartCenterY = this.getY() + this.height / 2;
		if (sync.newLifePulse() && config.particles) {
			float glowPulse = config.animations
					? (float) (0.55 + 0.45 * Math.sin(now / 180_000_000.0)) : 0.7f;
			Textures.halo(graphics, heartCenterX, heartCenterY, 11,
					(Math.round(135 * glowPulse) << 24) | 0x00FFD980);
		}

		int size = Math.max(8, Math.round(9 * hoverGrow * pulseScale));
		int hx = heartCenterX - size / 2;
		int hy = heartCenterY - size / 2;
		Textures.full(graphics,
				sync.newLifePulse() ? Textures.HEART_FULL_GOLD
						: sync.eliminated() ? Textures.HEART_CRACKED : Textures.HEART_FULL,
				hx, hy, size, size);

		// Число жизней справа от сердца (никогда не перекрывает иконку).
		String count = String.valueOf(sync.lives());
		int color = sync.lives() <= 2 ? 0xFFFF6060
				: sync.newLifePulse() || sync.lives() >= 15 ? 0xFFFFD980 : 0xFFF5ECEF;
		graphics.text(this.minecraft.font, count, this.getX() + 19, this.getY() + 5, color, true);

		if (hovered) {
			graphics.setTooltipForNextFrame(
					Component.translatable("ninelives.inventory_button.tooltip", sync.lives()), mouseX, mouseY);
		}
	}

	@Override
	public void onClick(net.minecraft.client.input.MouseButtonEvent event, boolean doubled) {
		com.reystin.ninelives.client.NineLivesClient.openLivesScreen();
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
	}
}
