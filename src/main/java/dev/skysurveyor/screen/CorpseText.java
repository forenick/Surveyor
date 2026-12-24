package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.journal.CorpseCounts;
import dev.skysurveyor.journal.JournalStats.CorpseCount;

import static dev.skysurveyor.screen.ScreenParts.label;

// how many corpses of each type were looted. a type nobody looted is grey
final class CorpseText {
	private static final int GAP = 6;

	private CorpseText() {
	}

	// a fold row stands for many shafts, so it names only what was looted
	static Map<String, CorpseCount> looted(Map<String, CorpseCount> counts) {
		Map<String, CorpseCount> looted = new LinkedHashMap<>(counts);
		looted.values().removeIf(count -> count.looted() == 0);
		return looted;
	}

	private static String brief(Map<String, CorpseCount> counts) {
		return JournalText.corpses(CorpseCounts.shortParts(counts)).replace("§8", "§7");
	}

	private static UIComponent name(String type, boolean looted) {
		if (!looted) return label("§7" + type);
		return type.equals(CorpseType.LAPIS.label()) ? Parts.lapis(type) : label(CorpseType.color(type) + type);
	}

	static int width(Font font, Map<String, CorpseCount> counts, boolean names) {
		if (!names) return font.width(brief(counts));
		int width = -GAP;
		for (Map.Entry<String, CorpseCount> e : counts.entrySet()) width += GAP + font.width(count(e.getValue())) + ListTable.PART_GAP + font.width(e.getKey());
		return Math.max(0, width);
	}

	private static String count(CorpseCount count) {
		return (count.looted() > 0 ? "§f" : "§7") + count.looted() + "/" + count.total();
	}

	static UIComponent[] cell(Font font, Map<String, CorpseCount> counts, boolean names) {
		if (counts.isEmpty()) return new UIComponent[] {label("§7-")};
		if (!names) return new UIComponent[] {label(brief(counts))};
		List<UIComponent> parts = new ArrayList<>();
		for (Map.Entry<String, CorpseCount> e : counts.entrySet()) {
			UIComponent count = label(count(e.getValue()));
			if (!parts.isEmpty()) count.margins(Insets.left(GAP - ListTable.PART_GAP));
			parts.add(count);
			parts.add(name(e.getKey(), e.getValue().looted() > 0));
		}
		return parts.toArray(UIComponent[]::new);
	}

	static FlowLayout part(Metrics look, Map<String, CorpseCount> counts) {
		FlowLayout part = Parts.part(Parts.section("Corpses looted"));
		counts.forEach((type, count) -> part.child(Parts.value(look, name(type, count.looted() > 0), "§f" + count.looted() + " §7of " + count.total())));
		return part;
	}
}
