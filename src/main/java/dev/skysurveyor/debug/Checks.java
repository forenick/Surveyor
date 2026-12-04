package dev.skysurveyor.debug;

import java.util.ArrayList;
import java.util.List;

import dev.skysurveyor.util.Format;

// the mod checks itself (reports-design 6). one entry per check, thresholds are display choices
public final class Checks {
	// display choices
	static final int UNMATCHED_WARN = 10;
	static final int BLOCKS_FOR_SACKS = 100;
	static final long SACKS_WAIT = 2 * 60_000L;
	static final long PRICES_OLD = 2 * 60 * 60_000L;
	static final long PRICES_WAIT = 60_000L;

	private Checks() {
	}

	public enum Status {
		// bad = something on ur side keeps the mod from working, warn = numbers less right, wait = cant tell yet
		BAD, WARN, WAIT, OK;

		public String mark() {
			return switch (this) {
				case BAD -> "!!";
				case WARN -> "! ";
				case WAIT -> "--";
				case OK -> "ok";
			};
		}
	}

	// fix null = nothing to do
	public record Check(String id, Status status, String name, String line, String fix, String help) {
	}

	// all since this game start unless said. ages -1 = never
	public record Input(long sinceStart, boolean skyblockSeen, boolean areaSeen, int shaftsEntered, int shaftsWithCorpses,
			int blocksBroken, long sinceFirstBlock, int sacksMessages, int unmatched, int overrides, long bazaarAge, long binsAge,
			String lastPriceFailure, int unpriced, int skippedLines, String saveError, long errors, int errorKinds, boolean autoRecord,
			String calculatorMissing, boolean calculatorBuilt) {
	}

	public static List<Check> run(Input in) {
		List<Check> checks = new ArrayList<>();
		checks.add(prices(in));
		checks.add(calculator(in));
		checks.add(in.skyblockSeen()
				? check("skyblock", Status.OK, "SkyBlock seen", "The scoreboard says SKYBLOCK", null)
				: check("skyblock", Status.WAIT, "SkyBlock seen", "Not on SkyBlock since the game started", "Join SkyBlock, then look again."));
		checks.add(corpses(in));
		checks.add(area(in));
		checks.add(sacks(in));
		checks.add(gameText(in));
		checks.add(files(in));
		checks.add(errors(in));
		checks.add(in.autoRecord()
				? check("recording", Status.OK, "Recording", "Auto-record is on", null)
				: check("recording", Status.WARN, "Recording", "Auto-record is off",
						"A report about something that wasn't noticed needs a recording. Turn Auto-record on below."));
		return checks;
	}

	// only when the game crashed last time
	public static Check lastGame(CrashPickup.Crash crash) {
		return check("crash", Status.WARN, "Last game", crash.line(), "Make a report, its zip gets the crash report.",
				"Minecraft writes a crash report when the game crashes. Surveyor picks up the newest one from since the last start.");
	}

	// bad 1st, then warn, wait, ok. same order within
	public static List<Check> sorted(List<Check> checks) {
		List<Check> out = new ArrayList<>();
		for (Status status : Status.values()) {
			for (Check check : checks) {
				if (check.status() == status) out.add(check);
			}
		}
		return out;
	}

	// report lines: "!! Prices: ...", "ok SkyBlock seen, ..."
	public static List<String> lines(List<Check> checks) {
		List<String> lines = new ArrayList<>();
		List<String> fine = new ArrayList<>();
		for (Check check : sorted(checks)) {
			if (check.status() == Status.OK) fine.add(check.name());
			else lines.add(check.status().mark() + " " + check.name() + ": " + check.line());
		}
		if (!fine.isEmpty()) lines.add("ok " + String.join(", ", fine));
		return lines;
	}

	// worst one, for the sidebar dot. null = all ok or waiting
	public static Status worst(List<Check> checks) {
		Status worst = null;
		for (Check check : checks) {
			if (check.status() == Status.BAD) return Status.BAD;
			if (check.status() == Status.WARN) worst = Status.WARN;
		}
		return worst;
	}

	private static Check prices(Input in) {
		String help = "Coins are priced from the Bazaar and lowest BINs. When a fetch fails, the mod keeps the last prices it got, so coins "
				+ "can be off until it works again.";
		if (in.bazaarAge() < 0) {
			if (in.sinceStart() < PRICES_WAIT) return check("prices", Status.WAIT, "Prices", "Fetching", null, help);
			return check("prices", Status.BAD, "Prices", "No Bazaar prices yet" + failure(in), "Coins show once a fetch works. It tries again by itself.",
					help);
		}
		if (in.bazaarAge() > PRICES_OLD) {
			return check("prices", Status.BAD, "Prices", "Bazaar not fetched for " + Format.duration(in.bazaarAge()) + failure(in),
					"Coins use the last prices it got. It tries again by itself.", help);
		}
		if (in.unpriced() > 0) {
			return check("prices", Status.WARN, "Prices", in.unpriced() + (in.unpriced() == 1 ? " item" : " items") + " in your newest session have no price",
					"They count as 0 coins. A report says which.", help);
		}
		return check("prices", Status.OK, "Prices", "Bazaar " + Format.duration(in.bazaarAge()) + " old", null, help);
	}

	private static String failure(Input in) {
		return in.lastPriceFailure() == null ? "" : ", " + in.lastPriceFailure();
	}

	private static Check calculator(Input in) {
		String help = "The Calculator tracks your own numbers as you mine. Until it has enough, it uses starting values, shown with their own "
				+ "mark on the Calculator tab.";
		if (!in.calculatorBuilt()) return check("calculator", Status.WAIT, "Calculator", "Not worked out yet", null, help);
		if (in.calculatorMissing() != null) {
			return check("calculator", Status.WARN, "Calculator", in.calculatorMissing(), "The list is a rough guess until those are yours.", help);
		}
		return check("calculator", Status.OK, "Calculator", "Runs on your own numbers", null, help);
	}

	private static Check corpses(Input in) {
		String help = "Corpses are read from the Frozen Corpses lines in the tab list. Without them the mod sees no corpses, so corpse loot "
				+ "and keys aren't counted.";
		if (in.shaftsEntered() == 0) return check("corpses", Status.WAIT, "Corpse list in the tab list", "No shaft since the game started", null, help);
		if (in.shaftsWithCorpses() == 0) {
			return check("corpses", Status.BAD, "Corpse list in the tab list",
					"No Frozen Corpses lines in " + in.shaftsEntered() + (in.shaftsEntered() == 1 ? " shaft" : " shafts"),
					"Make sure Hypixel's tab list shows the Frozen Corpses lines in a shaft.", help);
		}
		return check("corpses", Status.OK, "Corpse list in the tab list", "Seen in " + in.shaftsWithCorpses() + " of " + in.shaftsEntered() + " shafts",
				null, help);
	}

	private static Check area(Input in) {
		String help = "The Area line in the tab list tells the mod you're in the Dwarven Mines or a shaft.";
		if (!in.skyblockSeen()) return check("area", Status.WAIT, "Area in the tab list", "Not on SkyBlock yet", null, help);
		if (!in.areaSeen()) {
			return check("area", Status.BAD, "Area in the tab list", "No Area line in the tab list",
					"Make sure Hypixel's tab list shows the Area line.", help);
		}
		return check("area", Status.OK, "Area in the tab list", "Seen", null, help);
	}

	private static Check sacks(Input in) {
		String help = "What you mine comes from the Sacks messages in chat. Without them, gems and coins stay empty.";
		if (in.blocksBroken() < BLOCKS_FOR_SACKS || in.sinceFirstBlock() < SACKS_WAIT) {
			return check("sacks", in.sacksMessages() > 0 ? Status.OK : Status.WAIT, "Sacks messages",
					in.sacksMessages() > 0 ? in.sacksMessages() + " since the game started" : "Not enough mined yet to tell", null, help);
		}
		if (in.sacksMessages() == 0) {
			return check("sacks", Status.BAD, "Sacks messages", "None after " + in.blocksBroken() + " blocks",
					"Turn the Sacks messages in chat back on in SkyBlock's settings.", help);
		}
		return check("sacks", Status.OK, "Sacks messages", in.sacksMessages() + " since the game started", null, help);
	}

	private static Check gameText(Input in) {
		String help = "Chat lines with words like corpse or shaft that no pattern matched. Many of them means the game text changed or isn't in "
				+ "English.";
		if (in.unmatched() >= UNMATCHED_WARN) {
			return check("text", Status.WARN, "Game text", in.unmatched() + " lines not understood" + overrides(in),
					"Surveyor reads SkyBlock in English. A report shows which lines.", help);
		}
		if (in.overrides() > 0) {
			return check("text", Status.WARN, "Game text", in.overrides() + " pattern overrides in use",
					"From skysurveyor/patterns.txt. Delete it once Surveyor has the fix.", help);
		}
		return check("text", Status.OK, "Game text", in.unmatched() + " lines not understood, no overrides", null, help);
	}

	private static String overrides(Input in) {
		return in.overrides() == 0 ? "" : ", " + in.overrides() + " overrides";
	}

	private static Check files(Input in) {
		String help = "Journal, HUD and settings files. A file that couldn't be read is backed up, never overwritten.";
		if (in.saveError() != null) {
			return check("files", Status.BAD, "Data files", "Settings couldn't be saved: " + in.saveError(),
					"Check skysurveyor/config.json, a hand edit may have broken it.", help);
		}
		if (in.skippedLines() > 0) {
			return check("files", Status.WARN, "Data files", in.skippedLines() + (in.skippedLines() == 1 ? " line" : " lines") + " couldn't be read",
					"They stay in the file. A report helps find out why.", help);
		}
		return check("files", Status.OK, "Data files", "All read", null, help);
	}

	private static Check errors(Input in) {
		String help = "Errors the mod caught and carried on from. Your journal is safe, but something didn't work.";
		if (in.errors() > 0) {
			return check("errors", Status.WARN, "Errors", in.errors() + (in.errors() == 1 ? " error" : " errors") + " of " + in.errorKinds()
					+ (in.errorKinds() == 1 ? " kind" : " kinds") + " this game", "Make a report and send it.", help);
		}
		return check("errors", Status.OK, "Errors", "None this game", null, help);
	}

	private static Check check(String id, Status status, String name, String line, String fix) {
		return check(id, status, name, line, fix, null);
	}

	private static Check check(String id, Status status, String name, String line, String fix, String help) {
		return new Check(id, status, name, line, fix, help);
	}
}
