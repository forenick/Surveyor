package dev.skysurveyor.screen;

import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.changelog.Changelog;
import dev.skysurveyor.changelog.Release;
import dev.skysurveyor.changelog.Version;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.screen.ScreenParts.label;

final class ChangelogRows {
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH);
	private static final int TITLE = 20;
	private static final int ARROW = 5;
	private static final int INDENT = 14;
	// longer lines are hard to read on a wide screen
	private static final int WIDEST = 560;

	private final Runnable changed;
	private final Set<Version> flipped = new HashSet<>();

	ChangelogRows(Runnable changed) {
		this.changed = changed;
	}

	static Release newer(Changelog log) {
		return log.newer(Surveyor.SETTINGS.get().updates().betas(log.testVersion()));
	}

	static boolean isBehind() {
		return newer(Surveyor.CHANGELOG.current()) != null;
	}

	static String status(Changelog log) {
		Release newer = newer(log);
		if (newer != null) return "§a" + newer.version() + " is out";
		if (log.reached() == null || log.yours() == null) return "";
		return log.reached() ? "§7You're up to date" : "§7GitHub can't be reached";
	}

	FlowLayout build(Changelog log, int width) {
		FlowLayout list = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		list.gap(2);
		if (log.releases().isEmpty()) list.child(label("§7Nothing to show"));
		for (Release release : log.releases()) {
			boolean open = opensByItself(log, release) != flipped.contains(release.version());
			list.child(title(log, release, open));
			if (open) list.child(notes(release, Math.min(width, WIDEST)));
		}
		return list;
	}

	// what you have and what you're missing, the rest is a click away
	private static boolean opensByItself(Changelog log, Release release) {
		return release == log.releases().getFirst() || log.yours() != null && release.version().compareTo(log.yours()) >= 0;
	}

	private FlowLayout title(Changelog log, Release release, boolean open) {
		HoverFlow row = new HoverFlow(Sizing.fill(100), Sizing.fixed(TITLE), HoverFlow.ROW);
		row.gap(6);
		row.padding(Insets.horizontal(3));
		row.verticalAlignment(VerticalAlignment.CENTER);
		LabelComponent arrow = label(open ? "§7▼" : "§7▶");
		arrow.horizontalSizing(Sizing.fixed(ARROW));
		row.child(arrow);
		row.child(label("§f" + release.version()));
		if (release.page() != null) row.child(github(release));
		if (log.isYours(release)) row.child(label((newer(log) == null ? "§a" : "§e") + "Your version"));
		row.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
		if (release.date() != null) row.child(label("§7" + DATE.format(release.date())));
		row.mouseDown().subscribe((event, doubled) -> {
			if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
			Guard.run("changelog version", () -> flip(release.version()));
			return true;
		});
		return row;
	}

	private void flip(Version version) {
		if (!flipped.remove(version)) flipped.add(version);
		changed.run();
	}

	private static ButtonComponent github(Release release) {
		return PackButton.sized("GitHub", 10, 14, b -> Guard.run("changelog link",
				() -> ConfirmLinkScreen.confirmLinkNow(Minecraft.getInstance().gui.screen(), release.page())));
	}

	private static FlowLayout notes(Release release, int width) {
		FlowLayout notes = UIContainers.verticalFlow(Sizing.fixed(width), Sizing.content());
		notes.gap(2);
		notes.padding(Insets.of(1, 8, INDENT, 0));
		List<Release.Line> lines = release.lines();
		for (int i = 0; i < lines.size(); i++) {
			Release.Line line = lines.get(i);
			boolean first = i == 0 || lines.get(i - 1).kind() != Release.Kind.ITEM;
			switch (line.kind()) {
				case HEADING -> notes.child(heading("§e" + line.text(), first));
				case AREA -> notes.child(heading("§f" + line.text(), first));
				case ITEM -> notes.child(item(line.text(), width - INDENT));
			}
		}
		return notes;
	}

	private static LabelComponent heading(String text, boolean first) {
		LabelComponent heading = label(text);
		heading.margins(Insets.of(first ? 0 : 5, 1, 0, 0));
		return heading;
	}

	private static FlowLayout item(String text, int width) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
		int dash = Minecraft.getInstance().font.width("- ");
		LabelComponent bullet = label("§8-");
		bullet.horizontalSizing(Sizing.fixed(dash));
		LabelComponent words = label("§7" + text);
		words.horizontalSizing(Sizing.fixed(width - dash));
		row.child(bullet);
		row.child(words);
		return row;
	}
}
