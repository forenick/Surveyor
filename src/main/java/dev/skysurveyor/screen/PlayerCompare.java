package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.coleweight.PlayerNumbers;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.ScreenParts.label;

// a looked up player's numbers, with yours next to them when you looked yourself up too
final class PlayerCompare {
	private static final int GAP = 8;

	private record Line(String name, String them, String you) {
	}

	private PlayerCompare() {
	}

	// you = null for one column
	static FlowLayout weight(Metrics look, PlayerNumbers them, PlayerNumbers you, boolean total) {
		if (them.weight() == null) return Parts.part(Parts.section("Coleweight from"), label("§7Hidden, API is off"));
		boolean both = you != null && you.weight() != null;
		List<Line> lines = new ArrayList<>();
		for (PlayersText.Part part : PlayersText.parts(them, you)) lines.add(new Line(part.name(), whole(part.them()), part.you() == null ? "" : whole(part.you())));
		if (total) lines.add(new Line("Total", whole(them.weight()), both ? whole(you.weight()) : ""));
		return part(look, "Coleweight from", lines, both);
	}

	// null when Hypixel says nothing about it
	static FlowLayout shafting(Metrics look, PlayerNumbers them, PlayerNumbers you) {
		List<Line> lines = new ArrayList<>();
		add(lines, "Mineshafts", them, you, PlayerNumbers::mineshafts);
		add(lines, "Corpses", them, you, PlayerNumbers::corpses);
		add(lines, "Vanguard corpses", them, you, PlayerNumbers::vanguards);
		add(lines, "HOTM", them, you, PlayerNumbers::hotm);
		return lines.isEmpty() ? null : part(look, "Shafting", lines, you != null);
	}

	private static void add(List<Line> lines, String name, PlayerNumbers them, PlayerNumbers you, Function<PlayerNumbers, Long> number) {
		Long value = number.apply(them);
		Long own = you == null ? null : number.apply(you);
		if (value != null) lines.add(new Line(name, Format.number(value), own == null ? "" : Format.number(own)));
	}

	private static String whole(double weight) {
		return Format.number(Math.round(weight));
	}

	private static FlowLayout part(Metrics look, String title, List<Line> lines, boolean both) {
		Font font = Minecraft.getInstance().font;
		int them = Math.max(both ? font.width("Them") : 0, lines.stream().mapToInt(line -> font.width(line.them())).max().orElse(0));
		int you = both ? Math.max(font.width("You"), lines.stream().mapToInt(line -> font.width(line.you())).max().orElse(0)) : 0;
		FlowLayout part = Parts.part(Parts.section(title));
		if (both) part.child(row(look, "", "§7Them", them, "§7You", you));
		for (Line line : lines) part.child(row(look, "§7" + line.name(), "§f" + line.them(), them, "§f" + line.you(), you));
		return part;
	}

	private static FlowLayout row(Metrics look, String name, String them, int themWidth, String you, int youWidth) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(look.line()));
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.child(label(name)).child(Parts.space()).child(cell(them, themWidth));
		if (youWidth > 0) row.child(cell(you, youWidth + GAP));
		return row;
	}

	private static FlowLayout cell(String text, int width) {
		FlowLayout cell = UIContainers.horizontalFlow(Sizing.fixed(width), Sizing.content());
		cell.horizontalAlignment(HorizontalAlignment.RIGHT);
		cell.child(label(text));
		return cell;
	}
}
