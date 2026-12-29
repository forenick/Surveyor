package dev.skysurveyor.screen;

import io.wispforest.owo.ui.component.LabelComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

// owo can return a null hover style, which crashes the game
public final class SafeLabel extends LabelComponent {
	public SafeLabel(Component text) {
		super(Parts.readable(text));
		shadow(true);
	}

	@Override
	public LabelComponent text(Component text) {
		return super.text(Parts.readable(text));
	}

	@Override
	protected Style styleAt(int mouseX, int mouseY) {
		Style style = super.styleAt(mouseX, mouseY);
		return style == null ? Style.EMPTY : style;
	}
}
