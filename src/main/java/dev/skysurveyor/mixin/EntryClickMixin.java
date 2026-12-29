package dev.skysurveyor.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.util.Guard;

// the only click the mod may hold back: Enter Mineshaft while the shaft cooldown runs, off by default
// on any error it goes through
@Mixin(AbstractContainerScreen.class)
public abstract class EntryClickMixin {
	@Inject(method = "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V", require = 0, cancellable = true, at = @At("HEAD"))
	private void skysurveyor$entryClick(Slot slot, int slotId, int button, ContainerInput input, CallbackInfo ci) {
		AbstractContainerScreen<?> self = (AbstractContainerScreen<?>) (Object) this;
		if (Guard.get("entry click", () -> Surveyor.ENTRY_COOLDOWN.onSlotClick(self, slot), () -> false)) ci.cancel();
	}
}
