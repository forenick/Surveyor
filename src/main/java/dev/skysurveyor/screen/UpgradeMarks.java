package dev.skysurveyor.screen;



import dev.skysurveyor.Surveyor;
import dev.skysurveyor.progression.Gear;
import dev.skysurveyor.progression.Goal;
import dev.skysurveyor.progression.ProgressionList;
import dev.skysurveyor.progression.ProgressionList.Row;
import dev.skysurveyor.progression.ProgressionList.UpgradeRow;


final class UpgradeMarks {
	static final String DONT_HAVE = "I don't have this";

	private UpgradeMarks() {
	}

	static boolean canBeGoal(Row row) {
		Goal goal = Surveyor.PROGRESSION.goal();
		boolean isGoal = goal != null && goal.id().equals(row.id());
		return !row.isBundle() && !isGoal && row.priced() && row.valued().gain() > 0;
	}

	static boolean markedNot(String id) {
		Gear gear = Surveyor.PROGRESSION.gear();
		Gear.Mark mark = gear == null ? null : gear.mark(id);
		return mark != null && mark.tier() < 0;
	}

	static boolean canSayNot(UpgradeRow up, ProgressionList.Result result) {
		// a lower tier was seen in a menu, marking the upgrade as not owned would lose that one
		return up instanceof Row row && row.unseen() && result.owned().stream().noneMatch(p -> p.id().equals(up.id()));
	}

	static void sayNot(String id, boolean undo) {
		if (undo) Surveyor.PROGRESSION.unmark(id);
		else Surveyor.PROGRESSION.mark(id, -1);
	}

	static String about(UpgradeRow up) {
		return (up.name() + " " + up.where()).strip() + ": ";
	}
}
