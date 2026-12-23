package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.debug.Checks;
import dev.skysurveyor.debug.Checks.Check;
import dev.skysurveyor.debug.Checks.Status;

import static dev.skysurveyor.screen.ScreenParts.clip;
import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.wrapped;

// what Surveyor checks about itself, a line each on the Bug reports page
final class SettingChecks {
	private static final int DOT = 4;
	private static final int GAP = 6;

	private final Font font = Minecraft.getInstance().font;
	private List<Check> checks = List.of();
	private boolean all;
	private String picked;

	void run() {
		checks = Checks.sorted(Surveyor.CHECKS.run());
	}

	// true when a check says something else than on the page
	boolean stale() {
		return !statuses(checks).equals(statuses(Checks.sorted(Surveyor.CHECKS.run())));
	}

	private static List<String> statuses(List<Check> checks) {
		return checks.stream().map(c -> c.id() + " " + c.status()).toList();
	}

	Status worst() {
		return Checks.worst(checks);
	}

	Check picked() {
		return checks.stream().filter(c -> c.id().equals(picked)).findFirst().orElse(null);
	}

	void pick(Check check) {
		picked = check == null ? null : check.id();
	}

	private static boolean calm(Check check) {
		return check.status() == Status.OK || check.status() == Status.WAIT;
	}

	String title() {
		long open = checks.stream().filter(check -> !calm(check)).count();
		return "Checks" + (open > 0 ? ", " + open + " to look at" : "");
	}

	// the ones to look at first, the rest behind one line
	List<UIComponent> rows(Metrics look, int width, Consumer<Check> pick, Consumer<UIComponent> pickedRow, Runnable fold) {
		List<UIComponent> rows = new ArrayList<>();
		for (Check check : checks) {
			if (calm(check) && !all) continue;
			PickRow row = new PickRow(width, look, "check", () -> pick.accept(check));
			row.gap(GAP);
			row.child(dot(check.status()));
			row.child(label("§f" + check.name()));
			int room = width - 2 * look.cellPad() - DOT - 2 * GAP - font.width(check.name());
			row.child(label("§7" + clip(font, check.line(), room)));
			rows.add(row);
			if (!check.id().equals(picked)) continue;
			row.picked(true);
			pickedRow.accept(row);
		}
		List<Check> calm = checks.stream().filter(SettingChecks::calm).toList();
		if (calm.isEmpty()) return rows;
		PickRow more = new PickRow(width, look, "more checks", () -> {
			all = !all;
			if (!all && picked() != null && calm(picked())) picked = null;
			fold.run();
		});
		more.child(label("§7" + (all ? "Show less" : Checks.count(calm))));
		rows.add(more);
		return rows;
	}

	static FlowLayout dot(Status status) {
		FlowLayout dot = UIContainers.horizontalFlow(Sizing.fixed(DOT), Sizing.fixed(DOT));
		dot.surface(Surface.flat(status.dot()));
		return dot;
	}

	static FlowLayout about(Check check) {
		FlowLayout part = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		part.child(text("§7" + check.line()));
		if (check.help() != null) part.child(text("§7" + check.help()));
		if (check.fix() == null) return part;
		part.child(Parts.section("What to do"));
		part.child(wrapped("§f" + check.fix()));
		return part;
	}

	private static UIComponent text(String text) {
		LabelComponent line = wrapped(text);
		line.margins(Insets.top(GAP));
		return line;
	}
}
