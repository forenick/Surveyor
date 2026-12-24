package dev.skysurveyor.screen;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.PersonalBests;
import dev.skysurveyor.journal.PersonalBests.Def;
import dev.skysurveyor.journal.PersonalBests.Per;
import dev.skysurveyor.journal.PersonalBests.Stat;

import static dev.skysurveyor.screen.ScreenParts.label;

// the personal best that's being made or changed, until it's saved or dropped
final class PbBuilder {
	private static final class Draft {
		final Def original;
		Stat stat;
		String shaft;
		String best;
		String name;

		Draft(Def original, Def def) {
			this.original = original;
			this.stat = def.type();
			this.shaft = def.shaftOrDefault();
			this.best = def.best();
			this.name = def.name();
		}

		Def def() {
			String typed = name == null || name.isBlank() ? null : name.strip();
			return new Def(stat.id(), shaft, best, typed);
		}
	}

	interface Preview {
		void show(Def def, PersonalBests.Result result, String name);
	}

	static final String VALUE = "value";
	static final String SHAFT = "shaft";
	private static final int NAME_MAX = 40;
	private static final int DROPDOWN_MIN = 90;
	private static final int DROPDOWN_ITEM = 11;
	private static final int DROPDOWN_HEADING = 13;

	private final PageHost host;
	private final PbResults results;
	private Draft draft;
	private TextBoxComponent nameField;
	private Preview preview;
	private String previewName;
	private PersonalBests.Result previewResult;

	PbBuilder(PageHost host, PbResults results) {
		this.host = host;
		this.results = results;
	}

	boolean open() {
		return draft != null;
	}

	boolean isNew() {
		return draft.original == null;
	}

	boolean changes(Def def) {
		return draft != null && def.equals(draft.original);
	}

	void startNew() {
		edit(new Draft(null, new Def(Stat.SHAFT_COINS.id(), null, null, null)));
	}

	void start(Def def) {
		edit(new Draft(def, def));
	}

	// the box still holds the last one's name, a rebuild would give it to this one
	private void edit(Draft next) {
		nameField = null;
		draft = next;
		host.rebuild(true);
	}

	void drop() {
		draft = null;
	}

	void cancel() {
		draft = null;
		host.rebuild(true);
	}

	void save() {
		keepTypedName();
		results.put(draft.original, draft.def());
		cancel();
	}

	void beforeBuild() {
		if (draft != null) keepTypedName();
		nameField = null;
		preview = null;
	}

	void forget() {
		previewResult = null;
	}

	Def def() {
		return draft.def();
	}

	Stat stat() {
		return draft.stat;
	}

	String shaftText() {
		return draft.shaft == null ? "Any" : ShaftNames.defaults().name(draft.shaft);
	}

	boolean nameFocused() {
		return nameField != null && nameField.isFocused();
	}

	TextBoxComponent nameField(Sizing width, int height) {
		Def def = draft.def();
		String typed = nameField == null ? (draft.name == null ? "" : draft.name) : nameField.getValue();
		nameField = UIComponents.textBox(width);
		nameField.verticalSizing(Sizing.fixed(height));
		nameField.setMaxLength(NAME_MAX);
		nameField.text(typed);
		nameField.setHint(Component.literal(PersonalBests.name(new Def(def.stat(), def.shaft(), def.best(), null), ShaftNames.defaults()))
				.setStyle(EditBox.SEARCH_HINT_STYLE));
		return nameField;
	}

	void preview(Preview preview) {
		this.preview = preview;
		previewName = null;
		previewResult = null;
		updatePreview();
	}

	// Caxton cancels onValueChange, so owo's onChanged never fires: poll the text
	void updatePreview() {
		if (preview == null || draft == null) return;
		String typed = nameField == null ? draft.name : nameField.getValue();
		if (typed != null && typed.equals(previewName)) return;
		previewName = typed;
		draft.name = typed;
		Def def = draft.def();
		if (previewResult == null) previewResult = results.of(def);
		preview.show(def, previewResult, PersonalBests.name(def, ShaftNames.defaults()));
	}

	String hint() {
		Def def = draft.def();
		Stat stat = def.type();
		if (stat.per() == Per.STREAK) return "Shafts since your last one, and your longest run without one";
		if (stat == Stat.SESSION_COIN_RATE) {
			return "Sessions with " + JournalStats.MIN_SHAFTS_FOR_RATE_RECORD + "+ shafts that aren't excluded";
		}
		if (stat.isRate()) {
			return "Sessions with " + JournalStats.MIN_SHAFTS_FOR_RATE_RECORD + "+ shafts only";
		}
		if (def.shaft() == null) return stat.per() == Per.SHAFT ? "Every shaft counts" : "Every session counts";
		return "Only " + ShaftNames.defaults().name(def.shaft()) + " shafts count, any variant";
	}

	void stat(Stat stat) {
		if (stat == null) return;
		draft.stat = stat;
		draft.best = null;
		if (stat == Stat.DRYSTREAK && draft.shaft == null) draft.shaft = PersonalBests.DEFAULT_DRY;
		changed();
	}

	void lowest(boolean lowest) {
		draft.best = lowest == draft.stat.lowestByDefault() ? null : lowest ? Def.LOWEST : Def.HIGHEST;
		changed();
	}

	private void shaft(String code) {
		draft.shaft = code;
		changed();
	}

	private void changed() {
		keepTypedName();
		host.dropdown().close();
		host.rebuild(true);
	}

	private void keepTypedName() {
		if (nameField != null) draft.name = nameField.getValue();
	}

	void openList(String which, UIComponent anchor) {
		keepTypedName();
		host.dropdown().toggle(which, anchor, () -> list(which, Dropdown.Anchor.of(anchor)));
	}

	private FlowLayout list(String which, Dropdown.Anchor anchor) {
		ShaftNames names = ShaftNames.defaults();
		FlowLayout items = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		if (which.equals(VALUE)) {
			for (Per per : Per.values()) {
				LabelComponent heading = label("§7" + per.displayName());
				heading.margins(Insets.of(items.children().isEmpty() ? 0 : 3, 1, 1, 0));
				items.child(heading);
				for (Stat stat : PersonalBests.stats(per)) items.child(item(stat.label(), stat == draft.stat, () -> stat(stat)));
			}
		} else {
			if (draft.stat.per() != Per.STREAK) items.child(item("Any", draft.shaft == null, () -> shaft(null)));
			names.codes().stream().sorted(Comparator.comparing(names::name))
					.forEach(code -> items.child(item(names.name(code), code.equals(draft.shaft), () -> shaft(code))));
		}
		List<String> texts = which.equals(VALUE) ? Arrays.stream(Stat.values()).map(Stat::label).toList() : names.codes().stream().map(names::name).toList();
		int listWidth = Math.max(anchor.width(), Dropdown.width(DROPDOWN_MIN, host.screen().getFont(), texts));
		int pad = host.margin();
		// owo can't size a vertical scroll to its content, so add the rows up
		int needed = items.children().stream().mapToInt(c -> c instanceof HoverFlow ? DROPDOWN_ITEM : DROPDOWN_HEADING).sum();
		int below = host.screen().height - pad - (anchor.y() + anchor.height());
		int above = anchor.y() - pad;
		boolean up = needed + 4 > below && above > below;
		int listHeight = Math.max(40, Math.min(needed, (up ? above : below) - 4));
		int top = up ? anchor.y() - listHeight - 4 : anchor.y() + anchor.height();
		int left = Math.min(anchor.x(), host.screen().width - pad - listWidth - 4);
		// not through host.scroll(), a list that comes and goes would cost the Stats columns their place on a rebuild
		KeptScroll scroll = new KeptScroll(Sizing.fixed(listWidth), Sizing.fixed(listHeight), items);
		FlowLayout panel = Dropdown.panel(scroll);
		panel.positioning(Positioning.absolute(left - pad, top - pad));
		return panel;
	}

	private static FlowLayout item(String text, boolean on, Runnable action) {
		return Dropdown.item(Sizing.fill(100), DROPDOWN_ITEM, Dropdown.itemText(text, on, false), action);
	}
}
