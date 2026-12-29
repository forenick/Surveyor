package dev.skysurveyor.gametest.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.fabricmc.fabric.impl.client.gametest.context.ClientGameTestContextImpl;
import org.spongepowered.asm.mixin.Mixin;

import dev.skysurveyor.gametest.GameSpeed;

@Mixin(ClientGameTestContextImpl.class)
public abstract class LongWaitMixin {
	@WrapMethod(method = "waitTicks")
	private void skysurveyorGametest$realTime(int ticks, Operation<Void> original) {
		GameSpeed.waiting(ticks);
		try {
			original.call(ticks);
		} finally {
			GameSpeed.done();
		}
	}
}
