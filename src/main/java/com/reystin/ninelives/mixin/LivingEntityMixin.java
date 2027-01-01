package com.reystin.ninelives.mixin;

import com.reystin.ninelives.advancement.NineLivesAdvancements;
import com.reystin.ninelives.core.CompletionState;
import com.reystin.ninelives.core.LivesManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Хук спасения тотемом бессмертия: выдаёт достижение «На волоске» и бейдж cheated_death.
 */
@Mixin(LivingEntity.class)
public class LivingEntityMixin {
	@Inject(method = "checkTotemDeathProtection", at = @At("RETURN"))
	private void ninelives$onTotemSave(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValueZ()) return;
		if ((Object) this instanceof ServerPlayer player) {
			if (LivesManager.data(player).completion() != CompletionState.OPTED_OUT) {
				NineLivesAdvancements.onTotemSave(player);
			}
		}
	}
}
