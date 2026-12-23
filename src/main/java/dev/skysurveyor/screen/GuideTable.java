package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.GuideText;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.ShaftModel;
import dev.skysurveyor.calc.Unsure;
import dev.skysurveyor.calc.Verdict;
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.money.CoinBreakdown;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.ScreenParts.clickable;
import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.tip;

final class GuideTable {
	static final int HEADING = 29;
	static final int ROW_MIN = 13;
	static final int ROW_MAX = 22;
	static final int OLD_ROW = 14;
	private static final int GROUP = 13;
	static final int TITLES = 15;
	static final int PAD = 5;
	static final int STRIPE = 0x08FFFFFF;
	private static final int PAD_END = 8;
	private static final int MINE = 0x991C5A28;
	private static final int CALL = 0x4D5E5214;
	private static final int MINE_SWATCH = 0xFF1F6B30;
	private static final int CALL_SWATCH = 0xFF6D5F17;
	private static final int RED = 0xD65454;
	private static final int LIT = 0x16FFFFFF;
	private static final int LINE = 0x0AFFFFFF;
	private static final int RULE = 0x24FFFFFF;
	private static final int OUTLINE = 0xFFFFFFFF;
	private static final int SWATCH = 7;
	private static final int LEGEND_GAP = 11;
	private static final int OLD_MINE = 0x601D7A2A;
	private static final int OLD_CALL = 0x606A5D13;
	private static final int OLD_SKIP = 0x605E1C1C;
	private static final int OLD_INSET = 2;
	private static final String UNSURE = "?";
	private static final String GROUP_LAPIS = "Gain over leaving, by Lapis corpses looted";
	private static final String GROUP_LAPIS_SHORT = "Lapis corpses looted";
	private static final String GROUP_KEYS = "Key corpses";
	static final List<String> GAIN_TIP = List.of("§fGain over leaving", "§7What mining a shaft makes over leaving it", "§7and spawning the next one");
	static final List<String> FROM_TIP = List.of("§fMine from", "§7Mine it from this many Lapis looted:", "§7the first green cell", "§cSkip §7never green");
	static final List<String> CAMPFIRE_TIP = List.of("§fCampfire", "§7Place one from this many Lapis looted:", "§7the first green count", "§7Never never green");

	private enum Kind {
		NAME(85), FROM(70), CAMPFIRE(70), LAPIS(0), GAP(10), KEY(62);

		final int wide;

		Kind(int wide) {
			this.wide = wide;
		}

		boolean left() {
			return this == NAME || this == FROM || this == CAMPFIRE;
		}
	}

	private record Col(Kind kind, int lapis, String key, String title, int width, List<String> tip) {
		Col sized(int to) {
			return new Col(kind, lapis, key, title, to, tip);
		}
	}

	private final ShaftModel.Guide worth;
	private final boolean grey;
	private final boolean legacy = Surveyor.SETTINGS.get().calculator().legacy();
	private final GuideChecks checks;
	private final Font font = Minecraft.getInstance().font;
	private final int end = Math.max(PAD_END, font.width(UNSURE) + 2);
	private final List<Col> cols;

	GuideTable(ShaftModel.Guide worth, boolean grey, GuideChecks checks, int width) {
		this.worth = worth;
		this.grey = grey;
		this.checks = checks;
		cols = fit(columns(), width);
	}

	boolean legacy() {
		return legacy && !grey;
	}

	boolean keys() {
		return cols.stream().anyMatch(col -> col.kind() == Kind.KEY);
	}

	boolean campfire() {
		return cols.stream().anyMatch(col -> col.kind() == Kind.CAMPFIRE);
	}

	private static int lapisWidth(List<Col> cols, int width) {
		int fixed = cols.stream().filter(col -> col.kind() != Kind.LAPIS).mapToInt(Col::width).sum();
		return (width - fixed) / (ShaftModel.MAX_LAPIS + 1);
	}

	private static boolean fits(List<Col> cols, int width) {
		int least = cols.stream().filter(col -> col.kind() == Kind.LAPIS).mapToInt(Col::width).max().orElse(0);
		return lapisWidth(cols, width) >= least;
	}

	private static List<Col> fit(List<Col> natural, int width) {
		List<Col> cols = new ArrayList<>(natural.stream().map(col -> col.sized(Math.max(col.width(), col.kind().wide))).toList());
		if (!fits(cols, width)) cols = new ArrayList<>(natural);
		if (!fits(cols, width)) cols.removeIf(col -> col.kind() == Kind.CAMPFIRE);
		if (!fits(cols, width)) cols.removeIf(col -> col.kind() == Kind.KEY || col.kind() == Kind.GAP);
		int lapis = lapisWidth(cols, width);
		int rest = width - cols.stream().mapToInt(col -> col.kind() == Kind.LAPIS ? lapis : col.width()).sum();
		List<Col> out = new ArrayList<>();
		for (Col col : cols) out.add(col.kind() == Kind.LAPIS ? col.sized(lapis) : col.kind() == Kind.NAME ? col.sized(col.width() + rest) : col);
		return out;
	}

	private List<Col> columns() {
		int name = font.width("Shaft");
		int cell = font.width("+12.1M");
		int keyCell = font.width("-12.1M");
		for (ShaftModel.Row row : worth.rows()) {
			name = Math.max(name, font.width(row.gem().name()));
			if (row.perFine() == null) continue;
			for (ShaftModel.Shaft shaft : row.lapis()) cell = Math.max(cell, font.width(Coins.signed(shaft.gain())));
			for (CorpseType type : CorpseType.KEY_LOOT) {
				Double gain = worth.keyGain(row, 0, type.label());
				if (gain != null) keyCell = Math.max(keyCell, font.width(Coins.signed(gain)));
			}
		}
		int answer = Math.max(font.width(GuideText.lapis(ShaftModel.MAX_LAPIS)), font.width("no price"));
		List<Col> cols = new ArrayList<>();
		cols.add(new Col(Kind.NAME, 0, "", "Shaft", PAD + name + PAD, List.of()));
		cols.add(new Col(Kind.FROM, 0, "", "Mine from", Math.max(font.width("Mine from"), answer) + 2 * PAD, FROM_TIP));
		if (sameCampfire(worth) == null) {
			cols.add(new Col(Kind.CAMPFIRE, 0, "", "Campfire", Math.max(font.width("Campfire"), answer) + 2 * PAD, CAMPFIRE_TIP));
		}
		for (int k = 0; k <= ShaftModel.MAX_LAPIS; k++) {
			cols.add(new Col(Kind.LAPIS, k, "", String.valueOf(k), 2 + cell + end, lapisTip(worth, k, "§cred")));
		}
		cols.add(new Col(Kind.GAP, 0, "", "", Kind.GAP.wide, List.of()));
		for (CorpseType key : CorpseType.KEY_LOOT) {
			String type = key.label();
			cols.add(new Col(Kind.KEY, 0, type, type, Math.max(font.width(type), keyCell) + PAD + end, keyColumnTip(worth, type)));
		}
		return cols;
	}

	static List<String> lapisTip(ShaftModel.Guide worth, int k, String skip) {
		return List.of("§f" + GuideText.lapis(k), "§7Mining it over leaving, with " + k + " Lapis looted", "§aGreen §7mine, §eyellow §7a small gain, " + skip + " §7skip",
				"§8Yellow from 0 up to " + GuideText.yellowUpTo(worth), "§8" + Format.percent(worth.lapisChance()[k]) + " of shafts have " + k + " Lapis");
	}

	static List<String> keyColumnTip(ShaftModel.Guide worth, String type) {
		return List.of("§f" + type + " key", "§7Looting it first: its loot and the Pristine", "§7it adds, minus the key", "§8Yellow from 0 up to " + Coins.format(worth.keyBand()));
	}

	FlowLayout heading() {
		FlowLayout groups = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(GROUP));
		int before = 0;
		int lapis = 0;
		int keys = 0;
		for (Col col : cols) {
			switch (col.kind()) {
				case LAPIS -> lapis += col.width();
				case KEY -> keys += col.width();
				case GAP -> {
				}
				default -> before += col.width();
			}
		}
		groups.child(UIContainers.horizontalFlow(Sizing.fixed(before), Sizing.fixed(1)));
		groups.child(group(font.width(GROUP_LAPIS) <= lapis ? GROUP_LAPIS : GROUP_LAPIS_SHORT, lapis, GAIN_TIP));
		if (keys > 0) {
			groups.child(UIContainers.horizontalFlow(Sizing.fixed(Kind.GAP.wide), Sizing.fixed(1)));
			groups.child(group(GROUP_KEYS, keys, List.of("§f" + GROUP_KEYS, "§7What looting one first makes after its key")));
		}
		FlowLayout titles = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(TITLES));
		for (Col col : cols) {
			FlowLayout box = box(col, TITLES);
			box.child(label("§7" + col.title()));
			if (!col.tip().isEmpty()) tip(box, col.tip());
			titles.child(box);
		}
		return heading(groups, titles);
	}

	static FlowLayout heading(FlowLayout... lines) {
		FlowLayout heading = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		heading.padding(Insets.right(KeptScroll.GUTTER));
		for (FlowLayout line : lines) heading.child(line);
		heading.child(rule());
		return heading;
	}

	static FlowLayout cell(int width, int height, boolean left, int pad) {
		FlowLayout cell = UIContainers.horizontalFlow(Sizing.fixed(width), Sizing.fixed(height));
		cell.verticalAlignment(VerticalAlignment.CENTER);
		cell.horizontalAlignment(left ? HorizontalAlignment.LEFT : HorizontalAlignment.RIGHT);
		cell.padding(left ? Insets.left(pad) : Insets.right(pad));
		return cell;
	}

	private static FlowLayout group(String text, int width, List<String> tip) {
		FlowLayout group = UIContainers.verticalFlow(Sizing.fixed(width), Sizing.fixed(GROUP));
		group.horizontalAlignment(HorizontalAlignment.CENTER);
		group.verticalAlignment(VerticalAlignment.BOTTOM);
		group.gap(2);
		group.child(label("§7" + text));
		group.child(rule());
		tip(group, tip);
		return group;
	}

	static UIComponent rule() {
		return UIComponents.box(Sizing.fill(100), Sizing.fixed(1)).color(Color.ofArgb(RULE)).fill(true);
	}

	private FlowLayout box(Col col, int height) {
		return cell(col.width(), height, col.kind().left(), col.kind().left() ? PAD : end);
	}

	static final class Row extends HoverFlow {
		record Edge(UIComponent cell, boolean right, boolean bottom) {
		}

		final List<Edge> edges = new ArrayList<>();
		private final boolean lined;

		Row(int height, boolean clicks, boolean lined) {
			super(Sizing.fill(100), Sizing.fixed(height), ROW);
			this.lined = lined;
			if (!clicks) cursorStyle(CursorStyle.NONE);
		}

		@Override
		public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
			super.draw(graphics, mouseX, mouseY, partialTicks, delta);
			if (lined) graphics.fill(x, y + height - 1, x + width, y + height, LINE);
			for (Edge edge : edges) {
				UIComponent c = edge.cell();
				int right = c.x() + c.width();
				int bottom = c.y() + c.height();
				graphics.fill(c.x(), c.y(), right, c.y() + 1, OUTLINE);
				graphics.fill(c.x(), c.y() + 1, c.x() + 1, bottom, OUTLINE);
				if (edge.right()) graphics.fill(right - 1, c.y() + 1, right, bottom, OUTLINE);
				if (edge.bottom()) graphics.fill(c.x() + 1, bottom - 1, edge.right() ? right - 1 : right, bottom, OUTLINE);
			}
		}
	}

	void rows(FlowLayout into, int height, String litCode, int pickedLapis, BiConsumer<String, Integer> pick) {
		ShaftNames names = ShaftNames.defaults();
		boolean preview = checks.previewing();
		Unsure unsure = grey || preview ? Unsure.NONE : Surveyor.GUIDE.unsure();
		for (int r = 0; r < worth.rows().size(); r++) {
			ShaftModel.Row row = worth.rows().get(r);
			String next = r + 1 < worth.rows().size() ? worth.rows().get(r + 1).gem().code() : null;
			String code = row.gem().code();
			boolean priced = row.perFine() != null;
			boolean lit = code.equals(litCode);
			Row line = new Row(height, !preview, !legacy());
			if (legacy() && r % 2 == 1) line.surface(Surface.flat(STRIPE));
			for (Col col : cols) {
				FlowLayout box = box(col, height);
				Integer fill = null;
				int lapis = col.kind() == Kind.LAPIS ? col.lapis() : pickedLapis;
				switch (col.kind()) {
					case NAME -> {
						box.child(label(names.colorCode(code) + row.gem().name()));
						tip(box, gemTip(row));
					}
					case FROM -> box.child(label(!priced ? "§8no price" : grey ? GuidePanel.DASH : GuideText.mineFrom(row)));
					case CAMPFIRE -> {
						box.child(label(!priced || grey && worth.campfireCost() != null ? GuidePanel.DASH : worth.campfireCost() == null ? "§8no price"
								: GuideText.campfire(row, worth::band)));
						if (priced && worth.campfireCost() != null) tip(box, campfireTip(row));
					}
					case KEY -> {
						Double gain = keyGain(worth, row, col.key());
						if (gain == null) {
							box.child(label(GuidePanel.DASH));
						} else {
							box.child(grey ? label(GuidePanel.DASH) : legacy ? oldGain(gain, worth.keyBand()) : gain(gain, worth.keyBand(), false));
							if (legacy && !grey) box.surface(tile(Verdict.State.of(gain, worth.keyBand()), false));
							tip(box, keyTip(worth, row, col.key(), grey));
						}
					}
					case LAPIS -> {
						if (!priced) {
							box.child(label(GuidePanel.DASH));
							break;
						}
						ShaftModel.Shaft shaft = row.lapis().get(lapis);
						double band = worth.band(shaft);
						boolean tiles = legacy && !grey;
						fill = grey || legacy ? null : fill(Verdict.State.of(shaft.gain(), band));
						box.child(tiles ? oldGain(shaft.gain(), band) : gain(shaft.gain(), band, grey));
						if (tiles) box.surface(tile(Verdict.State.of(shaft.gain(), band), checks.outlined(code, lapis) || lit && lapis == pickedLapis));
						Unsure.Why why = unsure.of(code, lapis);
						if (why != null) {
							box.padding(Insets.none());
							FlowLayout mark = UIContainers.horizontalFlow(Sizing.fixed(end), Sizing.content());
							mark.padding(Insets.left(1));
							mark.child(label("§7" + UNSURE));
							box.child(mark);
							tip(box, unsureTip(row, lapis, why));
						}
						if (!tiles && checks.outlined(code, lapis)) {
							line.edges.add(new Row.Edge(box, lapis == ShaftModel.MAX_LAPIS || !checks.outlined(code, lapis + 1),
									next == null || !checks.outlined(next, lapis)));
						}
						if (!tiles && lit && lapis == pickedLapis) line.edges.add(new Row.Edge(box, true, true));
					}
					case GAP -> {
					}
				}
				boolean tiled = legacy && !grey
						&& (col.kind() == Kind.LAPIS && priced || col.kind() == Kind.KEY && keyGain(worth, row, col.key()) != null || col.kind() == Kind.GAP);
				if (fill != null) box.surface(Surface.flat(fill));
				else if (lit && !tiled) box.surface(Surface.flat(LIT));
				if (!preview) clickable(box, "guide pick", () -> pick.accept(code, lapis));
				line.child(box);
			}
			into.child(line);
		}
	}

	static List<String> unsureTip(ShaftModel.Row row, int lapis, Unsure.Why why) {
		return List.of("§f" + row.gem().name() + ", " + GuideText.lapis(lapis), "§7" + why.text(System.currentTimeMillis()));
	}

	private static LabelComponent gain(double gain, double band, boolean grey) {
		String text = Coins.signed(gain);
		Verdict.State state = Verdict.State.of(gain, band);
		if (grey) return label(GuideText.GREY + text);
		return state == Verdict.State.SKIP ? new SafeLabel(Component.literal(text).withColor(RED)) : label(state.colour() + text);
	}

	private static LabelComponent oldGain(double gain, double band) {
		return label(GuideText.colour(gain, band) + Coins.signed(gain));
	}

	static Surface tile(Verdict.State state, boolean edged) {
		int colour = legacyColour(state);
		return (graphics, c) -> {
			int left = c.x() + OLD_INSET;
			int right = c.x() + c.width() - OLD_INSET;
			int bottom = c.y() + c.height() - 1;
			graphics.fill(left, c.y(), right, bottom, colour);
			if (edged) graphics.drawRectOutline(left - 1, c.y() - 1, right - left + 2, bottom - c.y() + 2, OUTLINE);
		};
	}

	static int legacyColour(Verdict.State state) {
		return switch (state) {
			case MINE -> OLD_MINE;
			case CLOSE -> OLD_CALL;
			case SKIP -> OLD_SKIP;
		};
	}

	private static Integer fill(Verdict.State state) {
		return switch (state) {
			case MINE -> MINE;
			case CLOSE -> CALL;
			case SKIP -> null;
		};
	}

	FlowLayout legend() {
		FlowLayout legend = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
		legend.gap(LEGEND_GAP);
		legend.verticalAlignment(VerticalAlignment.CENTER);
		legend.child(swatch(MINE_SWATCH, "Mine", stateTip(worth, Verdict.State.MINE)));
		legend.child(swatch(CALL_SWATCH, "Your call", stateTip(worth, Verdict.State.CLOSE)));
		LabelComponent skip = label("§cSkip");
		tip(skip, stateTip(worth, Verdict.State.SKIP));
		legend.child(skip);
		return legend;
	}

	static List<String> stateTip(ShaftModel.Guide worth, Verdict.State state) {
		String band = GuideText.yellowUpTo(worth);
		String keyBand = Coins.format(worth.keyBand());
		return switch (state) {
			case MINE -> List.of("§aMine", "§7Makes " + band + " or more over leaving", "§8Key corpses from " + keyBand);
			case CLOSE -> List.of("§eYour call", "§7Makes 0 up to " + band + " over leaving", "§8Key corpses up to " + keyBand, "§8Change it in Settings, Journal");
			case SKIP -> List.of("§cSkip", "§7Makes less than leaving");
		};
	}

	int legendWidth() {
		return 2 * (SWATCH + 4) + 2 * LEGEND_GAP + font.width("Mine") + font.width("Your call") + font.width("Skip");
	}

	private static FlowLayout swatch(int colour, String text, List<String> tip) {
		FlowLayout item = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
		item.gap(4);
		item.verticalAlignment(VerticalAlignment.CENTER);
		FlowLayout square = UIContainers.horizontalFlow(Sizing.fixed(SWATCH), Sizing.fixed(SWATCH));
		square.surface(Surface.flat(colour));
		item.child(square);
		item.child(label("§7" + text));
		tip(item, tip);
		return item;
	}

	// null = the rows differ or there's no price, one answer for all goes in the side panel
	static String sameCampfire(ShaftModel.Guide worth) {
		if (worth.campfireCost() == null) return null;
		String same = null;
		for (ShaftModel.Row row : worth.rows()) {
			if (row.perFine() == null) continue;
			String text = GuideText.campfire(row, worth::band);
			if (same != null && !same.equals(text)) return null;
			same = text;
		}
		return same;
	}

	static Double keyGain(ShaftModel.Guide worth, ShaftModel.Row row, String type) {
		return row.mineFrom() == null ? worth.keyGainSkipped(type) : worth.keyGain(row, 0, type);
	}

	static List<String> gemTip(ShaftModel.Row row) {
		List<String> lines = new ArrayList<>();
		lines.add("§f" + row.gem().name());
		if (row.perFine() == null) {
			lines.add("§8No price for its gems yet");
			return lines;
		}
		lines.add("§7Fine at §6" + Coins.format(row.perFine()) + " §7(" + CoinBreakdown.sellName(Surveyor.MONEY.settings()) + ")");
		lines.add("§7Inside §f" + Coins.format(row.insidePerHour()) + " / h §7with no Lapis looted");
		lines.add("§8Gems and other drops, setup time counted");
		return lines;
	}

	static List<String> keyTip(ShaftModel.Guide worth, ShaftModel.Row row, String type, boolean grey) {
		List<String> lines = new ArrayList<>();
		lines.add("§f" + type + " corpse in " + row.gem().name());
		lines.add("§7Loot §6+" + Coins.format(worth.keyLoot()));
		Double gain = worth.keyGain(row, 0, type);
		if (gain != null) lines.add("§7Pristine it adds §6+" + Coins.format(row.lapis().getFirst().pristine()));
		lines.add("§7Key §c-" + Coins.format(worth.keyCosts().get(type)));
		lines.add("");
		double skipped = worth.keyGainSkipped(type);
		if (gain != null) lines.add("§fGain " + GuideSide.gain(gain, worth.keyBand(), grey) + " §7if you mine the shaft");
		lines.add("§7Skipping it, no Pristine " + GuideSide.gain(skipped, worth.keyBand(), grey));
		lines.add("§8Same at any Lapis count");
		lines.add("§8Worth less the later you loot it");
		return lines;
	}

	private List<String> campfireTip(ShaftModel.Row row) {
		return campfireTip(worth, row, grey);
	}

	static List<String> campfireTip(ShaftModel.Guide worth, ShaftModel.Row row, boolean grey) {
		List<String> lines = new ArrayList<>();
		lines.add("§fA campfire in " + row.gem().name());
		lines.add("§7Adds §f" + NumberId.CAMPFIRE.format(worth.campfire()) + " §7of mining, costs §c" + Coins.format(worth.campfireCost()));
		lines.add("§7Gain over leaving:");
		for (int k = 0; k <= ShaftModel.MAX_LAPIS; k++) {
			ShaftModel.Shaft shaft = row.lapis().get(k);
			lines.add("§7" + GuideText.lapis(k) + " " + GuideSide.gain(shaft.campfire(), worth.band(shaft), grey));
		}
		return lines;
	}
}
