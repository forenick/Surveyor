package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;

// the lists of a screen, so a rebuild leaves them where they were
final class KeptScrolls {
	private final List<KeptScroll> shown = new ArrayList<>();

	KeptScroll add(Sizing horizontal, Sizing vertical, FlowLayout child) {
		KeptScroll scroll = new KeptScroll(horizontal, vertical, child);
		shown.add(scroll);
		return scroll;
	}

	void drop(String tag) {
		shown.removeIf(scroll -> tag.equals(scroll.tag()));
	}

	void rebuild(boolean keep, Runnable build) {
		List<KeptScroll> before = keep ? List.copyOf(shown) : List.of();
		List<Double> offsets = before.stream().map(KeptScroll::offset).toList();
		shown.clear();
		build.run();
		if (before.isEmpty()) return;
		List<String> tags = shown.stream().map(KeptScroll::tag).toList();
		if (before.stream().map(KeptScroll::tag).toList().equals(tags)) {
			for (int i = 0; i < offsets.size(); i++) shown.get(i).offset(offsets.get(i));
			return;
		}
		// a side list that came or went shifts the others, so match them by tag
		for (int i = 0; i < before.size(); i++) {
			String tag = before.get(i).tag();
			if (tag == null || tags.indexOf(tag) != tags.lastIndexOf(tag)) continue;
			int now = tags.indexOf(tag);
			if (now >= 0) shown.get(now).offset(offsets.get(i));
		}
	}
}
