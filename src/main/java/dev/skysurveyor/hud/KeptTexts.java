package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import org.joml.Matrix3x2f;

import dev.skysurveyor.mixin.GuiGraphicsExtractorAccessor;

// the game works out every glyph of a text again each frame, the HUD's texts only change when it refreshes
final class KeptTexts implements HudTexts {
	private static final String OBFUSCATED = "§k";

	private final List<GuiTextRenderState> kept = new ArrayList<>();
	private Matrix3x2f pose;
	private boolean keep;
	private int next;

	// keep is false while fonts can reload, a kept text would draw with a glyph texture that is closed
	void frame(GuiGraphicsExtractor graphics, boolean keep) {
		Matrix3x2f now = new Matrix3x2f(graphics.pose());
		// another mod can move the whole HUD
		if (!keep || !now.equals(pose)) clear();
		pose = now;
		this.keep = keep;
		next = 0;
	}

	void clear() {
		kept.clear();
	}

	@Override
	public void draw(GuiGraphicsExtractor graphics, Font font, String text, int x, int y) {
		if (!keep || text.contains(OBFUSCATED)) {
			PLAIN.draw(graphics, font, text, x, y);
			return;
		}
		if (next == kept.size()) {
			kept.add(new GuiTextRenderState(font, Language.getInstance().getVisualOrder(FormattedText.of(text)), new Matrix3x2f(graphics.pose()), x, y,
					0xFFFFFFFF, 0, true, false, null));
		}
		((GuiGraphicsExtractorAccessor) graphics).skysurveyor$getGuiRenderState().addText(kept.get(next++));
	}
}
