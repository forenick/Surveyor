package dev.skysurveyor.hud;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.TextAreaComponent;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Whence;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.util.StringUtil;

import dev.skysurveyor.util.TextLimit;

public final class FreeTextArea extends TextAreaComponent {
	private final boolean multiline;

	public FreeTextArea(Sizing horizontal, Sizing vertical, boolean multiline) {
		super(horizontal, vertical);
		this.multiline = multiline;
	}

	public int cursor() {
		return editBox.cursor();
	}

	public int limit() {
		return editBox.characterLimit();
	}

	public void set(String text, int cursor) {
		text(text);
		editBox.setSelecting(false);
		editBox.seekCursor(Whence.ABSOLUTE, cursor);
	}

	void select(int from, int to) {
		editBox.setSelecting(false);
		editBox.seekCursor(Whence.ABSOLUTE, from);
		editBox.setSelecting(true);
		editBox.seekCursor(Whence.ABSOLUTE, to);
		editBox.setSelecting(false);
	}

	@Override
	public boolean keyPressed(KeyEvent input) {
		if (!multiline && (input.key() == InputConstants.KEY_RETURN || input.key() == InputConstants.KEY_NUMPADENTER)) return true;
		if (input.isCycleFocus()) return false;
		// vanilla would keep newlines in a one-line text and can cut a pasted emoji in half at the limit
		if (input.isPaste()) {
			String paste = Minecraft.getInstance().keyboardHandler.getClipboard().replace("\r", "");
			String text = StringUtil.filterText(multiline ? paste : paste.replace('\n', ' '), true);
			editBox.insertText(TextLimit.cut(text, room()));
			return true;
		}
		return super.keyPressed(input);
	}

	// with room for one more char vanilla would type half an emoji
	@Override
	public boolean charTyped(CharacterEvent input) {
		if (room() == 1 && input.codepointAsString().length() > 1) return true;
		return super.charTyped(input);
	}

	private int room() {
		return editBox.hasCharacterLimit() ? editBox.characterLimit() - editBox.value().length() : Integer.MAX_VALUE;
	}

	// vanilla takes the wheel even with nothing to scroll, and then the panel around it stays put
	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
		return maxScrollAmount() > 0 && super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
	}
}
