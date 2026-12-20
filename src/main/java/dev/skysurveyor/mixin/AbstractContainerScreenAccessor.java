package dev.skysurveyor.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
	@Accessor("leftPos")
	int skysurveyor$getLeftPos();

	@Accessor("topPos")
	int skysurveyor$getTopPos();

	@Accessor("imageWidth")
	int skysurveyor$getImageWidth();

	@Accessor("imageHeight")
	int skysurveyor$getImageHeight();
}
