package dev.skysurveyor.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// read only, where the menu sits for the cooldown cover
@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {
	@Accessor("leftPos")
	int skysurveyor$leftPos();

	@Accessor("topPos")
	int skysurveyor$topPos();
}
