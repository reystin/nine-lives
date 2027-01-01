package com.reystin.ninelives.client.mixin;

import com.reystin.ninelives.client.ClientState;
import com.reystin.ninelives.client.ui.AdvancementJump;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/**
 * Плавный ease-out пан камеры к целевому достижению, золотая подсветка узла
 * и мини-значок ♥ на хардовых достижениях и супер-челленджах в ванильном древе.
 */
@Mixin(AdvancementTab.class)
public abstract class AdvancementTabMixin {
	@Shadow
	@Final
	private Map<AdvancementHolder, AdvancementWidget> widgets;

	@Shadow
	private double scrollX;

	@Shadow
	private double scrollY;

	@Shadow
	private int minX;

	@Shadow
	private int maxX;

	@Shadow
	private int minY;

	@Shadow
	private int maxY;

	@Shadow
	private boolean centered;

	@Shadow
	public abstract boolean canScrollHorizontally();

	@Shadow
	public abstract boolean canScrollVertically();

	@Inject(method = "extractContents", at = @At("HEAD"))
	private void ninelives$smoothPanToTarget(GuiGraphicsExtractor graphics, int insideLeft, int insideTop,
			CallbackInfo ci) {
		if (ClientState.isModDisabled() || !AdvancementJump.isPanning()) return;
		Identifier targetId = AdvancementJump.targetId();
		if (targetId == null || this.widgets == null) return;

		AdvancementWidget target = null;
		for (Map.Entry<AdvancementHolder, AdvancementWidget> entry : this.widgets.entrySet()) {
			if (entry.getKey().id().equals(targetId)) {
				target = entry.getValue();
				break;
			}
		}
		if (target == null) return;

		if (!this.centered) {
			this.scrollX = 117 - (this.maxX + this.minX) / 2;
			this.scrollY = 56 - (this.maxY + this.minY) / 2;
			this.centered = true;
		}

		double defaultX = 117.0 - (this.maxX + this.minX) / 2.0;
		double defaultY = 56.0 - (this.maxY + this.minY) / 2.0;
		double desiredX = 117.0 - (target.getX() + 16.0);
		double desiredY = 56.0 - (target.getY() + 13.0);
		double targetX = this.canScrollHorizontally()
				? Mth.clamp(desiredX, -(this.maxX - 234), 0.0) : defaultX;
		double targetY = this.canScrollVertically()
				? Mth.clamp(desiredY, -(this.maxY - 113), 0.0) : defaultY;

		AdvancementJump.initPanIfNeeded(this.scrollX, this.scrollY);
		double ease = AdvancementJump.panEase();
		this.scrollX = AdvancementJump.panStartX() + (targetX - AdvancementJump.panStartX()) * ease;
		this.scrollY = AdvancementJump.panStartY() + (targetY - AdvancementJump.panStartY()) * ease;
	}

	@Inject(method = "extractContents", at = @At("TAIL"))
	private void ninelives$drawNodeOverlays(GuiGraphicsExtractor graphics, int insideLeft, int insideTop,
			CallbackInfo ci) {
		if (ClientState.isModDisabled() || this.widgets == null || this.widgets.isEmpty()) return;

		int sx = insideLeft + Mth.floor(this.scrollX);
		int sy = insideTop + Mth.floor(this.scrollY);
		int right = insideLeft + 234;
		int bottom = insideTop + 113;

		graphics.enableScissor(insideLeft, insideTop, right, bottom);
		var mc = net.minecraft.client.Minecraft.getInstance();
		var progressMap = mc.player != null && mc.player.connection != null
				? mc.player.connection.getAdvancements().progress() : null;
		for (Map.Entry<AdvancementHolder, AdvancementWidget> entry : this.widgets.entrySet()) {
			AdvancementHolder holder = entry.getKey();
			AdvancementWidget widget = entry.getValue();
			String id = holder.id().toString();
			boolean isHard = ClientState.hardAdvancementIds.contains(id);
			boolean isHighlight = AdvancementJump.isHighlighting(id);
			if (!isHard && !isHighlight) continue;

			// Скрытые невыполненные достижения (например, «Невозможное возможно!») не рисуются в древе —
			// не показываем над пустым фоном «призрачное» сердечко.
			if (widget.getDisplay() != null && widget.getDisplay().hidden()) {
				var p = progressMap != null ? progressMap.get(holder) : null;
				if (p == null || !p.isDone()) continue;
			}

			int bx = sx + widget.getX() + 3;
			int by = sy + widget.getY();
			if (bx + 30 < insideLeft || bx - 4 > right || by + 30 < insideTop || by - 4 > bottom) {
				continue;
			}
			if (isHard) {
				AdvancementJump.drawHardBadge(graphics, bx, by, 26);
			}
			if (isHighlight) {
				AdvancementJump.drawHighlight(graphics, bx, by, 26);
			}
		}
		graphics.disableScissor();
	}
}
