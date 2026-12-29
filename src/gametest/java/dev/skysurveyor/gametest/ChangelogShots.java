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
import dev.skysurveyor.settings.UpdateSettings;

import static dev.skysurveyor.gametest.ShotKit.*;
import static dev.skysurveyor.gametest.UpgradeShots.must;

final class ChangelogShots {
	private static final String NEWER = "9.0.0";

	static void perScale(ClientGameTestContext context, int scale) {
		openJournal(context);
		Changelog before = Surveyor.CHANGELOG.current();
		List<Release> known = before.releases().stream().filter(r -> r.page() != null).toList();
		Version yours = known.getFirst().version();
		show(context, new Changelog(known, yours, true));
		shot(context, "changelog-button-scale" + scale);
		clickButton(context, "Changelog");
		context.waitTicks(5);
		shot(context, "changelog-scale" + scale);
		clickLabel(context, known.get(1).version().toString());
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
		notice(context, known, yours);
		show(context, before);
	}

	private static void notice(ClientGameTestContext context, List<Release> known, Version yours) {
		List<Release> beta = new ArrayList<>(known);
		beta.addFirst(new Release(Version.parse(NEWER + "-beta.1"), LocalDate.of(2026, 12, 28), List.of()));
		show(context, new Changelog(beta, yours, true));
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withUpdates(s.updates().withNotice(UpdateSettings.Notice.BETA))));
		openSettings(context, "New versions");
		must(context, button("Update"), "No Update while a newer beta is out");
		clickLabel(context, "Full versions");
		context.waitTicks(5);
		must(context, button("Changelog"), "Update stayed after picking full versions only");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withUpdates(s.updates().withNotice(UpdateSettings.Notice.AUTO))));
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
		});
		context.waitTicks(5);
	}
}
