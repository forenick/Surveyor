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

	// for the new screen, where the list has its own titles and a skip is grey
	public static List<Block> brief(boolean redSkips) {
		return List.of(
				block("The table", "What mining that shaft makes over leaving it, by how many Lapis corpses you loot in it."),
				block("Colours", "§aGreen§7 mine it. §eYellow§7 a small gain, your call. " + (redSkips ? "§cRed" : "§fGrey") + "§7 skip it. ? rests on few shafts."),
				block("Your numbers", "White is tracked from your shafts, grey is calculated or a starting value, §eyellow§7 is typed by you."),
				block("How long it takes", "Spawns after " + Learner.MIN_SPAWNS + ", mining after your first " + Efficiency.RECORD_MILLIS / 60_000
						+ " minutes in one shaft, corpse odds after " + Learner.MIN_SHAFTS + " shafts."));
	}

	private static Block block(String title, String... lines) {
		return new Block(title, List.of(lines));
	}
}
