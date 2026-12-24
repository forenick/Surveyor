package dev.skysurveyor.journal;

public final class FirstRunHint {
	public static final String TEXT = "§b[Surveyor] §7Tracking your shafts. §f/sv §7opens the journal, §f/sv hud §7moves the boxes.";
	public static final String RECORDING = "§b[Surveyor] §7Surveyor keeps a week of game logs for bug reports: the game lines it reads, "
			+ "names masked. Nothing leaves your PC unless you send it. §fSettings, Bug reports§7.";

	private boolean shown;
	private boolean logShown;

	public boolean check(boolean inMines, boolean journalLoaded, int shafts) {
		if (shown || !inMines || !journalLoaded || shafts > 0) return false;
		shown = true;
		return true;
	}

	// the game log also runs where there are no shafts, and its notice has to come with it
	public boolean checkLog(boolean inPlace, boolean journalLoaded, int shafts) {
		if (logShown || !inPlace || !journalLoaded || shafts > 0) return false;
		logShown = true;
		return true;
	}
}
