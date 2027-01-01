package com.reystin.ninelives.client.mixin;

import com.reystin.ninelives.client.ClientState;
import com.reystin.ninelives.client.hud.Textures;
import com.reystin.ninelives.config.NLClientConfig;
import com.reystin.ninelives.core.CompletionState;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/**
 * Отрисовка анимированного 9×9 пиксельного бейджа Nine Lives в списке Tab
 * слева от иконки пинга. Полностью отключается, если локальный игрок в OPTED_OUT.
 */
@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin {
	@Inject(method = "extractPingIcon", at = @At("HEAD"))
	private void ninelives$drawTabBadge(GuiGraphicsExtractor graphics, int slotWidth,
			int slotX, int slotY, PlayerInfo info, CallbackInfo ci) {
		if (ClientState.isModDisabled() || info == null) return;
		UUID uuid = info.getProfile().id();
		Integer state = ClientState.tabStates.get(uuid);
		if (state != null && state == CompletionState.OPTED_OUT.wireId) return;

		String badgeId = ClientState.tabBadges.get(uuid);
		if (badgeId == null || badgeId.isEmpty()) return;

		Textures.drawAnimatedBadge(graphics, badgeId,
				slotX + slotWidth - 22, slotY, 9, NLClientConfig.get().animations);
	}
}
