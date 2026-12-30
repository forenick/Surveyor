package dev.skysurveyor.calc;

import java.util.List;

import dev.skysurveyor.mining.Efficiency;

public final class GuideHelp {
	private GuideHelp() {
	}

	public record Block(String title, List<String> lines) {
	}

	public static List<Block> blocks(boolean redSkips) {
		return List.of(
				block("The table", "What mining that shaft makes over leaving it, by how many Lapis corpses you loot in it."),
				block("All corpses", "For when you open every Umber and Tungsten too, also in shafts you skip. A column is all corpses in the shaft, Loot only is leaving after them."),
				block("Colours", "§aGreen§7 mine it. §eYellow§7 a small gain, your call. " + (redSkips ? "§cRed" : "§fGrey") + "§7 skip it. ? rests on few shafts."),
				block("Your numbers", "White is tracked from your shafts, grey is calculated or a starting value, §eyellow§7 is typed by you."),
				block("How long it takes", "Spawns after " + Learner.MIN_SPAWNS + ", mining after your first " + Efficiency.RECORD_MILLIS / 60_000
						+ " minutes in one shaft, corpse odds after " + Learner.MIN_SHAFTS + " shafts."));
	}

	private static Block block(String title, String... lines) {
		return new Block(title, List.of(lines));
	}
}
