package com.reystin.ninelives.client.mixin;

import com.reystin.ninelives.client.render.BadgeRenderData;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Прикрепляет активный бейдж, персональный {@code BadgeStyle} и сдвиг ника
 * к {@link AvatarRenderState} при извлечении состояния игрока.
 */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
	@Inject(
			method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
			at = @At("TAIL")
	)
	private void ninelives$extractBadgeState(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
		BadgeRenderData.extract(avatar, state);
	}
}
