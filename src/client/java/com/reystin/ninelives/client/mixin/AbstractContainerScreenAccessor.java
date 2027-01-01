package com.reystin.ninelives.client.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Доступ к координатам окна контейнера (инвентаря), чтобы кнопка Nine Lives
 * аккуратно привязывалась к окну и плавно сдвигалась вместе с книгой рецептов.
 */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
	@Accessor("leftPos")
	int ninelives$getLeftPos();

	@Accessor("topPos")
	int ninelives$getTopPos();

	@Accessor("imageWidth")
	int ninelives$getImageWidth();

	@Accessor("imageHeight")
	int ninelives$getImageHeight();
}
