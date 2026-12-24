package dev.skysurveyor.screen;

import java.util.function.Consumer;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;

import static dev.skysurveyor.screen.ScreenParts.label;

public final class QuickMarkScreen extends OwoScreen {
	private static final int WIDTH = 220;
	private static final int BUTTON = 16;

	private final long pressedAt;
	private final int fps;
	private FlowLayout root;
	private TextBoxComponent note;
	private boolean focusNote = true;

	public QuickMarkScreen(long pressedAt, int fps) {
		super(Component.literal("Mark"));
		this.pressedAt = pressedAt;
		this.fps = fps;
	}

	@Override
	protected void build(FlowLayout root) {
		this.root = root;
		root.horizontalAlignment(HorizontalAlignment.CENTER);
		root.verticalAlignment(VerticalAlignment.CENTER);
		FlowLayout panel = UIContainers.verticalFlow(Sizing.fixed(Math.min(WIDTH, width - 16)), Sizing.content());
		panel.surface(Parts.PANEL_ON_HUD);
		panel.padding(Insets.of(7));
		panel.gap(5);
		panel.child(label("§fMark this moment"));
		if (!Surveyor.RECORDER.isRecording()) {
			panel.child(ScreenParts.wrapped("§7No game log running. Use /sv log start or Auto-log in Settings."));
			panel.child(button("Done", b -> onClose()));
			root.child(panel);
			return;
		}
		note = UIComponents.textBox(Sizing.fill(100));
		note.verticalSizing(Sizing.fixed(BUTTON));
		note.setMaxLength(200);
		note.setHint(Component.literal("What happened? (optional)").setStyle(EditBox.SEARCH_HINT_STYLE));
		panel.child(note);
		FlowLayout buttons = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		buttons.gap(4);
		buttons.child(button("Bug", b -> mark("bug")));
		buttons.child(button("Wrong number", b -> mark("wrong number")));
		buttons.child(button("Note", b -> mark("note")));
		panel.child(buttons);
		root.child(panel);
	}

	private static ButtonComponent button(String text, Consumer<ButtonComponent> onPress) {
		return PackButton.sized(text, 16, onPress);
	}

	@Override
	protected void onDraw(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		if (focusNote && note != null) {
			focusNote = false;
			root.focusHandler().focus(note, UIComponent.FocusSource.MOUSE_CLICK);
		}
		super.onDraw(graphics, mouseX, mouseY, delta);
	}

	@Override
	protected boolean onKey(KeyEvent key) {
		if (key.isConfirmation() && note != null) {
			mark("note");
			return true;
		}
		return super.onKey(key);
	}

	// Caxton cancels onValueChange, so owo's onChanged never fires: read the text here
	private void mark(String category) {
		String text = note == null ? "" : note.getValue().strip();
		boolean written = Surveyor.RECORDER.quickMark(category, text, pressedAt, fps);
		onClose();
		if (written && minecraft != null) {
			minecraft.gui.hud.getChat().addClientSystemMessage(Component.literal("§7[Surveyor] Marked: " + category));
		}
	}
}
