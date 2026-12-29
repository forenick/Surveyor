package dev.skysurveyor.screen;

import dev.skysurveyor.progression.PowderList.PerkRow;
import dev.skysurveyor.progression.ProgressionList.Plain;
import dev.skysurveyor.progression.ProgressionList.Row;
import dev.skysurveyor.progression.ProgressionList.UseRow;
import dev.skysurveyor.progression.ProgressionText;

// what the Upgrades page says about the picked row
final class UpgradeAnswer {
	private static final String AN_HOUR = " / h";

	private UpgradeAnswer() {
	}

	static Answer row(Row r) {
		String where = r.isBundle() ? Character.toUpperCase(r.where().charAt(0)) + r.where().substring(1) : r.name();
		String side = r.isBundle() ? r.name() : r.where();
		String price = r.priced() ? (r.from() ? "§7from " : "") + ProgressionText.priceText(r.valued().price()) : "§7No price";
		Double hours = ProgressionCells.payback(r.valued());
		String pays = hours == null ? "" : "§7pays back in " + ProgressionText.hours(hours);
		String big = ProgressionText.gain(r.valued().gain()) + (r.why() == null ? "" : "?") + AN_HOUR;
		return new Answer("§f" + where, side.isEmpty() ? "" : "§7" + side, big, price, pays).icon(r.icon(), r.iconName());
	}

	static Answer use(UseRow u) {
		String cost = u.cost() == 0 ? ProgressionText.GOLD + "Free" : ProgressionCells.costText(u) + AN_HOUR;
		String side = u.running() ? ProgressionText.GAIN + "Active" : "§7Consumable";
		Answer answer = new Answer("§f" + u.name(), side, ProgressionText.gain(u.net()) + AN_HOUR, cost, "§7lasts " + ProgressionText.hours(u.use().minutes() / 60));
		return answer.strip(cost, "§7" + u.name()).icon(u.icon(), u.iconName());
	}

	static Answer perk(PerkRow p) {
		String powder = p.perk().powder();
		String big = p.empty() ? "" : ProgressionText.gain(p.valued().gain()) + (p.why() == null ? "" : "?") + AN_HOUR;
		String cost = ProgressionText.powder(powder, p.cost()) + " " + ProgressionText.powderName(powder);
		String tree = p.tree() == null ? "" : "§7" + ProgressionText.tree(p.tree());
		String level = p.level() + " to " + p.next();
		return new Answer("§f" + p.perk().name(), tree, big, cost, "§7" + level).strip(cost, "§7" + p.perk().name() + " " + level);
	}

	static Answer plain(Plain p, String state) {
		String side = p.where().isEmpty() ? state : state + ", " + p.where();
		return new Answer("§f" + p.name(), "§7" + side, "", "", "").strip("§f" + p.name(), "§7" + side).icon(p.icon(), p.iconName());
	}

	static Answer owned(String name, Plain first) {
		return new Answer("§f" + name, "§7Owned", "", "", "").strip("§f" + name, "§7Owned").icon(first.icon(), first.iconName());
	}
}
