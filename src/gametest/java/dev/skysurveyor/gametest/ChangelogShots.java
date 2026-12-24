package dev.skysurveyor.gametest;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.changelog.Changelog;
import dev.skysurveyor.changelog.Release;
import dev.skysurveyor.changelog.Version;
import dev.skysurveyor.screen.SurveyorScreen;

import static dev.skysurveyor.gametest.ShotKit.*;

final class ChangelogShots {
	private static final String NEWER = "0.30.0-beta.7";

	static void perScale(ClientGameTestContext context, int scale) {
		openJournal(context);
		Changelog before = Surveyor.CHANGELOG.current();
		List<Release> known = before.releases().stream().filter(r -> r.page() != null).toList();
		Version yours = Version.parse("0.30.0-beta.5");
		show(context, new Changelog(known.stream().filter(r -> r.version().compareTo(yours) <= 0).toList(), yours, true));
		shot(context, "changelog-button-scale" + scale);
		clickButton(context, "Changelog");
		context.waitTicks(5);
		shot(context, "changelog-scale" + scale);
		clickLabel(context, "0.30.0-beta.4");
		shot(context, "changelog-opened-scale" + scale);
		List<Release> more = new ArrayList<>(known);
		more.addFirst(new Release(Version.parse(NEWER), LocalDate.of(2026, 12, 28),
				List.of(new Release.Line(Release.Kind.HEADING, "Fixes"), new Release.Line(Release.Kind.ITEM, "Fixed an example."))));
		show(context, new Changelog(more, yours, true));
		shot(context, "changelog-behind-scale" + scale);
		clickButton(context, "GitHub");
		context.waitTicks(5);
		context.takeScreenshot("changelog-link-scale" + scale);
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(20);
		shot(context, "changelog-update-scale" + scale);
		show(context, before);
	}

	private static void show(ClientGameTestContext context, Changelog log) {
		context.runOnClient(mc -> {
			try {
				Field current = Surveyor.CHANGELOG.getClass().getDeclaredField("current");
				current.setAccessible(true);
				current.set(Surveyor.CHANGELOG, log);
				Field asked = Surveyor.CHANGELOG.getClass().getDeclaredField("askedAt");
				asked.setAccessible(true);
				asked.set(Surveyor.CHANGELOG, System.currentTimeMillis());
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
			mc.gui.screen().resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
		});
		context.waitTicks(5);
	}
}
