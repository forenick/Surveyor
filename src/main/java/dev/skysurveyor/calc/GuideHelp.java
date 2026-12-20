package dev.skysurveyor.calc;

import java.util.List;

import dev.skysurveyor.mining.Efficiency;

public final class GuideHelp {
	private GuideHelp() {
	}

	public record Block(String title, List<String> lines) {
	}

	public static List<Block> blocks(int minedShafts) {
		long minutes = Efficiency.RECORD_MILLIS / 60_000;
		return List.of(
				block("The list",
						"A cell is what mining that shaft makes over leaving it and spawning the next one, time counted. The columns are how many Lapis corpses you loot in it.",
						"§aGreen§7 mine it. §eYellow§7 a small gain, your call. §cRed§7 skip it."),
				block("Green shafts",
						"What you make per hour mining only the green ones. Your Best loop has the yellow ones too, a cell is measured against that."),
				block("Your numbers",
						"§fWhite§7 is tracked from your own shafts, grey is calculated or a starting value, §eyellow§7 is typed by you."),
				block("When a number looks wrong",
						"Type your own under Your numbers. Past shafts puts what your shafts made next to what the list said."),
				block("How long it takes",
						"Spawn numbers after " + Learner.MIN_SPAWNS + " spawns, mining numbers after the first shaft you mine for " + minutes + " minutes, corpse odds after "
								+ Learner.MIN_SHAFTS + " shafts.",
						minedShafts > 0 ? "New gear shows after about " + (minedShafts / 2 + 1) + " mined shafts."
								: "New gear shows once your newer mined shafts outnumber the older ones in the range."),
				block("In a shaft",
						"The entry title says Mine, Your call or Skip for its Lapis count.",
						"Shaft gain, Campfire gain, Key corpses and Freeze in show it live, add them in Edit HUD."));
	}

	private static Block block(String title, String... lines) {
		return new Block(title, List.of(lines));
	}
}
