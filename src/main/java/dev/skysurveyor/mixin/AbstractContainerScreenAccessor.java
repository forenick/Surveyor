package dev.skysurveyor.mixin;

import java.util.Set;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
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

	@Accessor("quickCraftSlots")
	Set<Slot> skysurveyor$getQuickCraftSlots();

	@Accessor("isQuickCrafting")
	boolean skysurveyor$isQuickCrafting();
}
