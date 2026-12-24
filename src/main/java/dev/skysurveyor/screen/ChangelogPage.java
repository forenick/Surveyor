package dev.skysurveyor.screen;

import java.util.List;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.changelog.Changelog;

import static dev.skysurveyor.screen.ScreenParts.label;

final class ChangelogPage implements Page {
	private final PageHost host;
	private final ChangelogRows rows;
	private Changelog shown;

	ChangelogPage(PageHost host) {
		this.host = host;
		rows = new ChangelogRows(() -> host.rebuild(true));
	}

	@Override
	public void beforeBuild() {
		Surveyor.CHANGELOG.refresh();
		shown = Surveyor.CHANGELOG.current();
	}

	@Override
	public Answer answer() {
		return null;
	}

	@Override
	public void bar(ViewBar bar) {
		bar.left(label("§f" + NavPage.CHANGELOG.label));
		bar.right(label(ChangelogRows.status(shown)));
	}

	@Override
	public UIComponent list(Metrics look, int width, int height) {
		KeptScroll scroll = host.scroll(Sizing.fill(100), Sizing.fixed(height), rows.build(shown, width - KeptScroll.GUTTER));
		scroll.tag("changelog");
		scroll.paddedWithBar(0);
		return scroll;
	}

	@Override
	public List<FlowLayout> details(Metrics look, int width) {
		return List.of();
	}

	@Override
	public List<Help> help() {
		return List.of();
	}
}
