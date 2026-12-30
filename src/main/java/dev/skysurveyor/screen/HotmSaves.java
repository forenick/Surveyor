package dev.skysurveyor.screen;

import java.util.Map;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.journal.SessionBook;
import dev.skysurveyor.progression.HotmCode;
import dev.skysurveyor.progression.LiveHotmPlans;

// what a click in Saved trees does. anything that would lose a plan or a tree asks first
final class HotmSaves {
	private static final String PASTE = "paste";

	private final LiveHotmPlans plans;
	private final Runnable changed;
	private final Runnable loaded;
	private TextBoxComponent name;
	private ButtonComponent save;
	private String typed = "";
	private String armed;
	private String armedOn;
	private String said;
	private boolean copied;

	HotmSaves(LiveHotmPlans plans, Runnable changed, Runnable loaded) {
		this.plans = plans;
		this.changed = changed;
		this.loaded = loaded;
	}

	void open() {
		forget();
		typed = "";
		if (!plans.canWrite()) said = "Can't save your trees";
	}

	// the boxes are about to go, what was typed stays for the next ones
	void keepTyped() {
		if (name != null) typed = name.getValue();
	}

	void close() {
		name = null;
	}

	private void forget() {
		armed = null;
		said = null;
		copied = false;
	}

	String said() {
		return said;
	}

	TextBoxComponent nameBox(String hint) {
		name = SessionFields.nameField(typed, hint);
		return name;
	}

	void saveButton(ButtonComponent button) {
		save = button;
		poll();
	}

	String copyText(String text) {
		return copied ? "§aCopied" : text;
	}

	String pasteText(String text) {
		return armed(PASTE) ? "§cReplace?" : text;
	}

	// a tree asks in its own row
	String asks(String tree) {
		if (armed(loading(tree))) return "§cReplace your plan?";
		return armed(deleting(tree)) ? "§cDelete it?" : null;
	}

	private static String loading(String tree) {
		return "load " + tree;
	}

	private static String deleting(String tree) {
		return "delete " + tree;
	}

	void deleteTree(String tree) {
		if (sure(deleting(tree))) plans.deleteTree(tree);
		changed.run();
	}

	void loadTree(String tree, Map<String, Integer> levels) {
		if (plans.unsaved() && !sure(loading(tree))) {
			changed.run();
			return;
		}
		load(levels);
	}

	private void load(Map<String, Integer> levels) {
		forget();
		if (plans.load(levels)) {
			loaded.run();
			return;
		}
		said = "Some perks don't connect";
		changed.run();
	}

	private boolean canSave() {
		return plans.canWrite() && plans.picksAny();
	}

	// the chest slot can switch to the other tree while a question is open, that one's plan wasn't asked about
	private boolean armed(String what) {
		return what.equals(armed) && plans.tree().equals(armedOn);
	}

	private boolean sure(String what) {
		boolean again = armed(what);
		forget();
		if (!again) {
			armed = what;
			armedOn = plans.tree();
		}
		return again;
	}

	void copy() {
		forget();
		Minecraft.getInstance().keyboardHandler.setClipboard(plans.code());
		copied = true;
		changed.run();
	}

	void paste() {
		paste(Minecraft.getInstance().keyboardHandler.getClipboard());
	}

	void paste(String text) {
		HotmCode.Read read = plans.read(text);
		String wrong = switch (read.state()) {
			case READ -> null;
			case NONE -> "No tree code copied";
			case CUT_OFF -> "The code is cut off";
			case NEWER -> "Needs a newer Surveyor";
		};
		if (wrong != null) {
			forget();
			said = wrong;
		} else if (!plans.unsaved() || sure(PASTE)) {
			load(read.levels());
			return;
		}
		changed.run();
	}

	// Caxton cancels onValueChange, so the button follows the text from here
	void poll() {
		if (name == null) return;
		String text = SessionBook.name(name.getValue());
		save.active(text != null && canSave());
		save.setMessage(Component.literal(text != null && plans.saved().containsKey(text) ? "Replace" : "Save"));
	}

	boolean enter() {
		if (name == null || !name.isFocused()) return false;
		save();
		return true;
	}

	void save() {
		String text = SessionBook.name(name.getValue());
		if (text == null || !canSave()) return;
		plans.saveTree(text);
		forget();
		name.text("");
		changed.run();
	}
}
