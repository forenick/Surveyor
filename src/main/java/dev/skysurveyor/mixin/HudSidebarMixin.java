package dev.skysurveyor.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.util.FrameTimes;
import dev.skysurveyor.util.Guard;

// replaces only the sidebar's two background fills, never its lines or text, on an error vanilla's are drawn
@Mixin(Hud.class)
public abstract class HudSidebarMixin {
	@WrapOperation(method = "displayScoreboardSidebar", require = 0, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V", ordinal = 0))
	private void skysurveyor$header(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color, Operation<Void> original) {
		if (!Guard.get("board look", () -> Surveyor.LOOKS.boardHeader(x0, y0, x1, y1, color), () -> false)) {
			original.call(graphics, x0, y0, x1, y1, color);
		}
	}

	@WrapOperation(method = "displayScoreboardSidebar", require = 0, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V", ordinal = 1))
	private void skysurveyor$lines(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color, Operation<Void> original) {
		if (Surveyor.FRAMES.get(FrameTimes.Part.SIDEBAR, () -> Guard.get("board look", () -> Surveyor.LOOKS.boardLines(graphics, y0, x1, y1), () -> false))) return;
		Guard.run("board look", () -> Surveyor.LOOKS.headerFallback(graphics));
		original.call(graphics, x0, y0, x1, y1, color);
	}
}
