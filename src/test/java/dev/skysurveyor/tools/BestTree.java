package dev.skysurveyor.tools;

import java.io.IOException;
import java.nio.file.Path;

import dev.skysurveyor.progression.BestTreeSearch;

public final class BestTree {
	private BestTree() {
	}

	public static void main(String[] args) throws IOException {
		System.out.print(BestTreeSearch.report(ProgressionDump.snapshot(Path.of(args[0]))));
	}
}
