package dev.skysurveyor.tools;

import java.io.IOException;
import java.nio.file.Path;

import dev.skysurveyor.progression.BestTreeSearch;
import dev.skysurveyor.progression.RowsBuild;

public final class BestTree {
	private BestTree() {
	}

	public static void main(String[] args) throws IOException {
		RowsBuild.Snapshot s = ProgressionDump.snapshot(Path.of(args[0]));
		System.out.print(switch (args.length > 1 ? args[1] : "") {
			case "--file" -> BestTreeSearch.file(s, args[2]);
			case "--button" -> BestTreeSearch.button(s);
			default -> BestTreeSearch.report(s);
		});
	}
}
