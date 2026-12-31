package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.List;

import dev.skysurveyor.hud.HudLayout.Align;
import dev.skysurveyor.hud.HudLayout.Anchor;
import dev.skysurveyor.hud.HudLayout.Background;
import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.hud.HudLayout.Line;
import dev.skysurveyor.hud.HudLayout.Preset;
import dev.skysurveyor.hud.HudValue.Range;

public final class HudDefaults {
	private HudDefaults() {
	}

	public static HudLayout layout() {
		HudLayout layout = new HudLayout();
		Box session = sessionBox();
		Box spawn = spawnBox();
		Box money = moneyBox();
		Box pity = pityBox();
		stick(session, money, HudPlace.Side.BELOW, 76);
		stick(spawn, money, HudPlace.Side.ABOVE, -84);
		stick(pity, spawn, HudPlace.Side.ABOVE, -133);
		layout.boxes.add(session);
		layout.boxes.add(spawn);
		layout.boxes.add(shaftBox());
		layout.boxes.add(money);
		layout.boxes.add(pity);
		layout.boxes.add(defaultConsumables());
		return layout;
	}

	public static HudLayout firstStart() {
		HudLayout layout = layout();
		for (Box box : layout.boxes) box.hint = true;
		return layout;
	}

	private static void stick(Box box, Box parent, HudPlace.Side side, int offsetY) {
		box.anchorX = Anchor.START;
		box.offsetX = 0;
		box.anchorY = Anchor.MIDDLE;
		box.offsetY = offsetY;
		box.stickTo = parent.id;
		box.stickSide = side;
		box.freeAnchor = Anchor.START;
		box.freeOffset = 0;
	}

	private static Box defaultConsumables() {
		Box box = consumablesBox();
		box.anchorX = Anchor.END;
		box.anchorY = Anchor.END;
		return box;
	}

	public static Box toast() {
		Box box = new Box();
		box.id = HudLayout.TOAST_ID;
		box.anchorX = Anchor.MIDDLE;
		box.anchorY = Anchor.START;
		box.offsetY = 26;
		return box;
	}

	public static List<Preset> presets() {
		return List.of(
				new Preset("Spawn", "Spawn timer, average spawn and efficiency", HudDefaults::spawnBox),
				new Preset("Session", "Shafts and shafts per hour", HudDefaults::sessionBox),
				new Preset("Current shaft", "Time inside, freeze timer, shaft gain, campfire gain, key corpses, coins and efficiency",
						HudDefaults::shaftBox),
				new Preset("All-time", "Shafts, powder and corpse Fine, all-time", HudDefaults::allTimeBox),
				new Preset("Session profit", "Coins this session, its time, per hour and drops", HudDefaults::moneyBox),
				new Preset("Performance", "FPS, ping and TPS", HudDefaults::performanceBox),
				new Preset("Consumables", "Time left on the Pristine Potato, Filet O' Fortune, Cold Resistance potion, Fiesta Flask and "
						+ "your Will-o'-wisp or lantern. A line only shows while it's on", HudDefaults::consumablesBox),
				new Preset("Coleweight", "Your total and place, this session, per hour and the next places", HudDefaults::coleweightBox),
				new Preset("Pity", "Shaft pity from the tab list, with a bar", HudDefaults::pityBox),
				new Preset("RNG meter", "How full your corpse RNG meter is and what fills the rest", HudDefaults::meterBox));
	}

	private static Box sessionBox() {
		Box session = box("session", "Session", true, true, Background.DARK, Align.LEFT, Anchor.START, 0, Anchor.START, 0);
		session.lines.add(new Line(HudValue.SESSION_SHAFTS, null, true, 0));
		session.lines.add(new Line(HudValue.SHAFTS_PER_HOUR, null, true, 0));
		return session;
	}

	private static Box spawnBox() {
		Box spawn = box("spawn", "Spawn", false, true, Background.DARK, Align.LEFT, Anchor.START, 0, Anchor.START, 54);
		spawn.showInShaft = false;
		spawn.lines.add(new Line(HudValue.SPAWN_TIMER, null, true, 0));
		spawn.lines.add(new Line(HudValue.AVERAGE_SPAWN, "Avg: ", true, 0));
		spawn.lines.add(graphLine(HudValue.EFFICIENCY));
		return spawn;
	}

	private static Box pityBox() {
		Box pity = box("pity", "Pity", false, true, Background.DARK, Align.LEFT, Anchor.START, 0, Anchor.START, 0);
		pity.showInShaft = false;
		Line line = graphLine(HudValue.PITY);
		line.valueColor = "b";
		pity.lines.add(line);
		return pity;
	}

	private static Box meterBox() {
		Box box = box("rng_meter", "RNG meter", false, true, Background.DARK, Align.LEFT, Anchor.START, 0, Anchor.MIDDLE, 0);
		box.lines.add(new Line(HudValue.RNG_METER));
		return box;
	}

	private static Box shaftBox() {
		Box shaft = box("shaft", "{shaft_name}", true, false, Background.FRAME, Align.LEFT, Anchor.END, 0, Anchor.START, 0);
		shaft.titleColor = HudLayout.SHAFT_COLOR;
		shaft.scale = 1.1f;
		shaft.lines.add(new Line(HudValue.SHAFT_TIME, null, true, 0));
		shaft.lines.add(new Line(HudValue.FREEZE_IN, null, true, 0));
		shaft.lines.add(ruledLine(HudValue.SHAFT_GAIN, "Shaft gain: "));
		shaft.lines.add(ruledLine(HudValue.CAMPFIRE_GAIN, "Campfire: "));
		Line keys = ruledLine(HudValue.KEY_CORPSES, "Keys: ");
		keys.colorRules = new ArrayList<>();
		shaft.lines.add(keys);
		shaft.lines.add(new Line(HudValue.GAP));
		shaft.lines.add(rangeLine(HudValue.COINS, "Coins: ", Range.SHAFT));
		shaft.lines.add(graphLine(HudValue.EFFICIENCY));
		return shaft;
	}

	private static Line graphLine(HudValue value) {
		Line line = new Line(value, null, true, 0);
		line.showAs = "both";
		return line;
	}

	private static Line ruledLine(HudValue value, String prefix) {
		Line line = new Line(value, prefix, true, 0);
		line.advanced = true;
		line.text = prefix + "&v{" + value.tag() + "}";
		line.colorRules = new ArrayList<>(HudRules.gainRules(value));
		return line;
	}

	private static Box allTimeBox() {
		Box box = box("all_time", "All-time", true, true, Background.DARK, Align.LEFT, Anchor.START, 0, Anchor.MIDDLE, 0);
		for (HudValue value : List.of(HudValue.SESSION_SHAFTS, HudValue.SESSION_POWDER, HudValue.SESSION_CORPSE_FINE)) {
			box.lines.add(rangeLine(value, value.defaultPrefix(), Range.ALL_TIME));
		}
		return box;
	}

	private static Box moneyBox() {
		Box box = box("money", "Session profit", true, true, Background.DARK, Align.LEFT, Anchor.START, 0, Anchor.START, 148);
		box.lines.add(rangeLine(HudValue.COINS, "Total: ", Range.SESSION));
		box.lines.add(new Line(HudValue.SESSION_TIME, "Time: ", true, 0));
		box.lines.add(rangeLine(HudValue.COINS, "Per hour: ", Range.PER_HOUR));
		Line withMeter = new Line(HudValue.COINS_WITH_METER);
		withMeter.valueColor = "6";
		box.lines.add(withMeter);
		box.lines.add(rangeLine(HudValue.DROPS, "", Range.SESSION));
		return box;
	}

	private static Box coleweightBox() {
		Box box = box("coleweight", "Coleweight", true, true, Background.DARK, Align.LEFT, Anchor.START, 0, Anchor.MIDDLE, 0);
		box.lines.add(textLine(HudValue.COLEWEIGHT_TOTAL, "Total: &v{coleweight_total} &7#{coleweight_place}"));
		box.lines.add(gainLine("Session: ", Range.SESSION));
		box.lines.add(gainLine("Per hour: ", Range.PER_HOUR));
		box.lines.add(textLine(HudValue.COLEWEIGHT_NEXT, "To #{coleweight_place - 1}: &v{coleweight_next} &7{coleweight_time}"));
		box.lines.add(textLine(HudValue.COLEWEIGHT_GOAL, "To top {coleweight_goal_place}: &v{coleweight_goal} &7{coleweight_goal_time}"));
		return box;
	}

	private static Line gainLine(String prefix, Range range) {
		Line line = rangeLine(HudValue.COLEWEIGHT, prefix, range);
		line.valueColor = "a";
		return line;
	}

	private static Line textLine(HudValue value, String text) {
		Line line = new Line(value, null, true, 0);
		line.advanced = true;
		line.text = text;
		return line;
	}

	private static Line rangeLine(HudValue value, String prefix, Range range) {
		Line line = new Line(value, prefix, true, 0);
		line.range = range;
		return line;
	}

	private static Box consumablesBox() {
		Box box = box("consumables", "Consumables", false, true, Background.DARK, Align.LEFT, Anchor.START, 0, Anchor.MIDDLE, 0);
		for (HudValue value : List.of(HudValue.PRISTINE_POTATO, HudValue.FILET_O_FORTUNE, HudValue.COLD_RESISTANCE, HudValue.FIESTA_FLASK,
				HudValue.DEPLOYABLE)) {
			box.lines.add(new Line(value));
		}
		return box;
	}

	private static Box performanceBox() {
		Box box = box("performance", "Performance", false, true, Background.DARK, Align.LEFT, Anchor.END, 0, Anchor.END, 0);
		box.showElsewhere = true;
		box.lines.add(new Line(HudValue.FPS));
		box.lines.add(new Line(HudValue.PING));
		box.lines.add(new Line(HudValue.TPS));
		return box;
	}

	private static Box box(String id, String title, boolean showTitle, boolean inMines, Background background,
			Align align, Anchor anchorX, int offsetX, Anchor anchorY, int offsetY) {
		Box box = new Box();
		box.id = id;
		box.title = title;
		box.showTitle = showTitle;
		box.showInMines = inMines;
		box.background = background;
		box.align = align;
		box.anchorX = anchorX;
		box.offsetX = offsetX;
		box.anchorY = anchorY;
		box.offsetY = offsetY;
		return box;
	}
}
