package dev.skysurveyor.progression;

import java.util.List;

import dev.skysurveyor.util.Resources;

// one perk tree of the game: its data is in <id>_*.txt, its patterns start with gear.<id>_
// another tree also needs its own chest layout in HotmTree, a reader in GearText and its own worth an hour
public record TreeKind(String id, String title, String nick, Menu menu, String token, List<String> powders, String codeStart) {
	public static final TreeKind HOTM = new TreeKind("hotm", "Heart of the Mountain", "HOTM", Menu.HOTM, "Token of the Mountain",
			List.of("mithril", "gemstone", "glacite"), "SVHOTM");

	List<String> lines(String what) {
		return Resources.lines(resource(what));
	}

	String resource(String what) {
		return "/skysurveyor/" + id + "_" + what + ".txt";
	}

	String pattern(String what) {
		return "gear." + id + "_" + what;
	}

	String plansFile() {
		return id + "-plans.json";
	}
}
