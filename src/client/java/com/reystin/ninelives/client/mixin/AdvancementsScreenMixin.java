package com.reystin.ninelives.client.mixin;

import com.reystin.ninelives.client.ClientState;
import com.reystin.ninelives.client.ui.AdvancementJump;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

/**
 * Автовыбор вкладки ванильного древа достижений при переходе из экрана Nine Lives
 * и мгновенная отдача управления камерой при ручном перетаскивании/прокрутке.
 */
@Mixin(AdvancementsScreen.class)
public abstract class AdvancementsScreenMixin {
	@Shadow
	@Final
	private ClientAdvancements advancements;

	@Shadow
	@Final
	private Map<AdvancementHolder, AdvancementTab> tabs;

	@Shadow
	private AdvancementTab selectedTab;

	@Shadow
	public abstract void onSelectedTabChanged(AdvancementHolder holder);

	@Inject(method = "init", at = @At("TAIL"))
	private void ninelives$selectJumpTabOnInit(CallbackInfo ci) {
		ninelives$trySwitchTab();
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void ninelives$selectJumpTabOnRender(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
			float partialTick, CallbackInfo ci) {
		ninelives$trySwitchTab();
	}

	@Inject(method = "mouseDragged", at = @At("HEAD"))
	private void ninelives$cancelPanOnDrag(MouseButtonEvent event, double dx, double dy,
			CallbackInfoReturnable<Boolean> cir) {
		AdvancementJump.cancelPan();
	}

	@Inject(method = "mouseScrolled", at = @At("HEAD"))
	private void ninelives$cancelPanOnScroll(double mx, double my, double sx, double sy,
			CallbackInfoReturnable<Boolean> cir) {
		AdvancementJump.cancelPan();
	}

	@Unique
	private void ninelives$trySwitchTab() {
		if (ClientState.isModDisabled() || !AdvancementJump.hasPendingTabSwitch()) return;
		Identifier targetId = AdvancementJump.targetId();
		if (targetId == null || this.tabs == null || this.tabs.isEmpty()) return;

		AdvancementHolder targetHolder = this.advancements != null ? this.advancements.get(targetId) : null;
		AdvancementTab foundTab = null;
		AdvancementHolder rootHolder = null;

		if (targetHolder != null) {
			for (Map.Entry<AdvancementHolder, AdvancementTab> e : this.tabs.entrySet()) {
				if (e.getValue().getWidget(targetHolder) != null) {
					rootHolder = e.getKey();
					foundTab = e.getValue();
					break;
				}
			}
		}
		// Если виджет пока не найден по точному holder, пробуем через корень дерева.
		if (foundTab == null && this.advancements != null) {
			var node = this.advancements.tree().get(targetId);
			if (node != null) {
				AdvancementHolder root = node.root().holder();
				AdvancementTab tab = this.tabs.get(root);
				if (tab != null) {
					rootHolder = root;
					foundTab = tab;
				}
			}
		}

		if (foundTab != null && rootHolder != null) {
			this.advancements.setSelectedTab(rootHolder, true);
			this.onSelectedTabChanged(rootHolder);
			this.selectedTab = foundTab;
			AdvancementJump.markTabSwitched();
		}
	}
}
