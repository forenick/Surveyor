package dev.skysurveyor.gametest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.ChatFormatting;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.screen.JournalScreen;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.gametest.ShotKit.*;

final class PickedShots {
	static void run(ClientGameTestContext context) {
		List<String> newest = context.computeOnClient(mc -> JournalStats.sessions(Surveyor.JOURNAL.entries(), Surveyor.JOURNAL.mining(0),
				Surveyor.JOURNAL.breaks()).stream().sorted(Comparator.comparingLong(SessionSummary::start).reversed()).limit(3)
				.map(s -> clock(s.start())).toList());
		for (int scale : SCALES) {
			setScale(context, scale);
			Surveyor.MONEY.refresh();
			context.setScreen(JournalScreen::new);
			context.waitTicks(20);
			drag(context, label(newest.getFirst()), label(newest.getLast()));
			context.waitTicks(10);
			context.takeScreenshot("picked-scale" + scale);
			if (scale == 2) {
				rightClick(context, label(newest.get(1)));
				context.waitTicks(10);
				context.takeScreenshot("picked-cleared-scale2");
				rightClick(context, label(newest.get(1)));
				context.waitTicks(10);
				context.takeScreenshot("picked-one-scale2");
				clickButton(context, "Stats for these");
				context.waitTicks(10);
				context.takeScreenshot("picked-stats-scale2");
				clickButton(context, "Overview");
				context.waitTicks(10);
				drag(context, label(newest.getFirst()), label(newest.getLast()));
				context.waitTicks(10);
				clickButton(context, "Archive 3");
				context.waitTicks(10);
				context.takeScreenshot("archived-undo-scale2");
				click(context, button("Show archived (3)"), "show archived");
				context.waitTicks(10);
				context.takeScreenshot("archived-shown-scale2");
				drag(context, label(newest.getFirst()), label(newest.getLast()));
				context.waitTicks(10);
				context.takeScreenshot("archived-picked-scale2");
				clickButton(context, "Restore 3");
				context.waitTicks(10);
				context.takeScreenshot("restored-scale2");
				double[] a = context.computeOnClient(mc -> center(mc, need(mc, label(newest.getFirst()), "scroll start")));
				double bottom = context.computeOnClient(mc -> (double) mc.getWindow().getHeight() - 4);
				context.getInput().setCursorPos(a[0], a[1]);
				context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
				context.waitTicks(2);
				context.getInput().setCursorPos(a[0], bottom);
				context.waitTicks(25);
				context.takeScreenshot("picked-scrolling-scale2");
				context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
				parkCursor(context);
				context.waitTicks(10);
				context.takeScreenshot("picked-scrolled-scale2");
				context.getInput().holdControl();
				context.getInput().pressKey(InputConstants.KEY_A);
				context.getInput().releaseControl();
				context.waitTicks(10);
				context.takeScreenshot("picked-all-scale2");
				double[] side = context.computeOnClient(mc -> new double[]{mc.getWindow().getWidth() - 100.0, mc.getWindow().getHeight() / 2.0});
				context.getInput().setCursorPos(side[0], side[1]);
				context.getInput().scroll(-20);
				context.waitTicks(10);
				context.takeScreenshot("picked-all-scrolled-scale2");
				parkCursor(context);
				context.getInput().pressKey(InputConstants.KEY_ESCAPE);
				context.waitTicks(5);
			}
		}
		shaftShots(context);
		context.setScreen(() -> null);
	}

	private static void shaftShots(ClientGameTestContext context) {
		List<String> picks = context.computeOnClient(mc -> {
			List<SessionSummary> all = JournalStats.sessions(Surveyor.JOURNAL.entries(), Surveyor.JOURNAL.mining(0), Surveyor.JOURNAL.breaks());
			SessionSummary big = all.stream().max(Comparator.comparingInt(SessionSummary::shafts)).orElseThrow();
			List<String> taken = new ArrayList<>(all.stream().map(s -> clock(s.start())).toList());
			big.entries().forEach(e -> taken.add(Format.duration(e.durationMillis())));
			if (big.averageSearchMillis() != null) taken.add(Format.duration(big.averageSearchMillis()));
			List<String> spawns = big.entries().stream().map(e -> e.searchMillis() == null ? "-" : Format.duration(e.searchMillis())).toList();
			List<String> picks2 = null;
			for (int a = spawns.size() - 6; a >= 0 && picks2 == null; a--) {
				String from = spawns.get(a);
				String to = spawns.get(a + 5);
				if (!from.equals("-") && !to.equals("-") && Collections.frequency(spawns, from) == 1 && Collections.frequency(spawns, to) == 1
						&& !taken.contains(from) && !taken.contains(to)) {
					picks2 = List.of(from, to);
				}
			}
			List<String> names = big.entries().stream().map(e -> e.shaftId() == null ? "?" : ChatFormatting.stripFormatting(ShaftNames.defaults().coloredName(e.shaftId()))).toList();
			List<String> picks4 = null;
			for (int b = names.size() - 1; b > 0 && picks4 == null; b--) {
				for (int a = Math.max(0, b - 5); a < b && picks4 == null; a++) {
					if (Collections.frequency(names, names.get(a)) == 1 && Collections.frequency(names, names.get(b)) == 1) picks4 = List.of(names.get(a), names.get(b));
				}
			}
			if (picks2 == null || picks4 == null) throw new AssertionError("no clean shaft pick");
			return List.of(clock(big.start()), picks2.get(0), picks2.get(1), picks4.get(0), picks4.get(1));
		});
		for (int scale : SCALES) {
			setScale(context, scale);
			context.setScreen(JournalScreen::new);
			context.waitTicks(20);
			context.runOnClient(mc -> {
				List<SessionSummary> all = JournalStats.sessions(Surveyor.JOURNAL.entries(), Surveyor.JOURNAL.mining(0), Surveyor.JOURNAL.breaks());
				((JournalScreen) mc.gui.screen()).openSession(all.stream().max(Comparator.comparingInt(SessionSummary::shafts)).orElseThrow());
			});
			context.waitTicks(10);
			click(context, label("▶ …"), "not mined fold");
			context.waitTicks(5);
			int at = has(context, label(picks.get(1))) && has(context, label(picks.get(2))) ? 1 : 3;
			reveal(context, label(picks.get(at + 1)), "last shaft to pick");
			reveal(context, label(picks.get(at)), "first shaft to pick");
			drag(context, label(picks.get(at)), label(picks.get(at + 1)));
			context.waitTicks(10);
			context.takeScreenshot("shafts-picked-scale" + scale);
			if (scale == 2) {
				click(context, buttonStarting("Exclude "), "exclude picked");
				context.waitTicks(10);
				context.takeScreenshot("shafts-excluded-scale2");
				click(context, buttonStarting("Count "), "count picked");
				context.waitTicks(10);
				context.takeScreenshot("shafts-counted-scale2");
			}
		}
	}
}
