package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.FreezeClock;
import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.calc.GuideRun;
import dev.skysurveyor.calc.GuideText;
import dev.skysurveyor.calc.Layouts;
import dev.skysurveyor.calc.Learner;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.settings.CalculatorSettings.AverageSpawn;
import dev.skysurveyor.settings.CalculatorSettings.KeyLoot;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.tip;

final class GuideNumbers {
	private static final int PAD = 5;
	private static final int ROW = 14;
	private static final int GROUP = 17;
	private static final int NAME_SHARE = 25;
	private static final int FROM_GAP = 19;
	private static final int BUTTON_GAP = 5;
	private static final int TIP_WIDTH = 220;
	private static final String GEMS = "gems";
	private static final String SPAWNS = "spawns";
	private static final String UNSURE = "?";

	private final PageHost host;
	private final GuideBoxes boxes;
	private final YourNumbers yours;
	private final Map<NumberId, ButtonComponent> buttons;
	private final int name;
	private final int value = GuideBoxes.slot();
	private final int from;

	GuideNumbers(PageHost host, GuideBoxes boxes, YourNumbers yours, int width) {
		this.host = host;
		this.boxes = boxes;
		this.yours = yours;
		buttons = Map.of(NumberId.SPAWN, spawnButton(), NumberId.SPAWN_GEM, gemButton(yours.spawnGem()));
		int widest = 0;
		for (NumberId id : NumberId.values()) {
			if (onPage(id, yours)) widest = Math.max(widest, font().width(id.displayName()));
		}
		int button = buttons.values().stream().mapToInt(GuideNumbers::width).max().orElse(0);
		int room = width - value - FROM_GAP - PAD;
		name = Math.min(Math.max(width * NAME_SHARE / 100, 2 * PAD + widest), room - button);
		from = room - name;
	}

	FlowLayout heading() {
		FlowLayout titles = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(GuideTable.TITLES));
		titles.child(GuideTable.cell(name, GuideTable.TITLES, true, PAD).child(label("§7Number")));
		FlowLayout title = GuideTable.cell(value, GuideTable.TITLES, false, 0);
		title.child(label("§7Value"));
		tip(title, List.of("§fValue", "§7Click one to type your own"));
		titles.child(title);
		titles.child(GuideTable.cell(FROM_GAP + from, GuideTable.TITLES, true, FROM_GAP).child(label("§7From")));
		return GuideTable.heading(titles);
	}

	void rows(FlowLayout page) {
		for (NumberId.Segment segment : NumberId.Segment.values()) {
			page.child(group(segment.displayName()));
			int index = 0;
			for (NumberId id : NumberId.values()) {
				if (id.segment() == segment && onPage(id, yours)) page.child(row(id, index++));
			}
		}
	}

	private static FlowLayout group(String text) {
		FlowLayout group = UIContainers.verticalFlow(Sizing.fill(100), Sizing.fixed(GROUP));
		group.verticalAlignment(VerticalAlignment.BOTTOM);
		group.gap(2);
		LabelComponent title = label("§7" + text);
		title.margins(Insets.left(PAD));
		group.child(title);
		group.child(GuideTable.rule());
		return group;
	}

	static boolean onPage(NumberId id, YourNumbers yours) {
		return id.onPage(yours.num(id).source() == Source.SET);
	}

	GuideBoxes.Spot spot(NumberId id) {
		return new GuideBoxes.Spot(Fiesta.typedKey(id, yours.fiesta().now()), id::parse, id.hint());
	}

	ButtonComponent button(NumberId id) {
		return buttons.get(id);
	}

	private FlowLayout row(NumberId id, int index) {
		Num num = yours.num(id);
		GuideBoxes.Spot spot = spot(id);
		List<String> tip = tipOf(id, num);
		FlowLayout row = new HoverFlow(Sizing.fill(100), Sizing.fixed(ROW), HoverFlow.ROW);
		row.cursorStyle(CursorStyle.NONE);
		row.verticalAlignment(VerticalAlignment.CENTER);
		if (index % 2 == 1) row.surface(Surface.flat(GuideTable.STRIPE));
		LabelComponent title = label(ScreenParts.clip(font(), id.displayName(), name - PAD));
		title.horizontalSizing(Sizing.fixed(name - PAD));
		title.margins(Insets.left(PAD));
		row.child(title);
		FlowLayout gap = GuideTable.cell(FROM_GAP, ROW, true, 2);
		if (yours.open(id) != null && !boxes.unread(spot)) gap.child(label("§7" + UNSURE));
		row.child(gap);
		ButtonComponent button = buttons.get(id);
		LabelComponent words = label(words(id, num, boxes.unread(spot), from - (button == null ? 0 : width(button) + BUTTON_GAP)));
		row.child(words);
		tip(row, boxes.tip(spot, tip));
		row.child(1, boxes.boxed(spot, id.format(num.value()), num, value, tip));
		if (button != null) {
			words.margins(Insets.left(BUTTON_GAP));
			row.child(3, button);
		}
		boxes.undo(row, spot, num);
		return row;
	}

	String words(NumberId id, Num num, boolean unread, int room) {
		String plain = num.source().mark().label();
		List<String> choices = unread ? List.of("§cCan't read this") : List.of("§7" + GuideText.numberFrom(id, yours), (num.leftOut() ? "§c" : "§7") + plain);
		return choices.stream().filter(text -> font().width(text) <= room).findFirst().orElse("");
	}

	List<String> tipOf(NumberId id, Num num) {
		List<String> tip = rowTip(id, num);
		if (!num.older() && Learner.followsRange(id, num.source(), minedShafts())) tip.add("§8Follows the range at the top");
		if (id != NumberId.SPAWN_GEM) return tip;
		ShaftNames names = ShaftNames.defaults();
		String gem = yours.spawnGem();
		boolean picked = Surveyor.SETTINGS.get().calculator().spawnGem() != null;
		int at = tip.indexOf("");
		if (gem == null) tip.add(at++, "§8No spawn gem mined in this range");
		else if (picked) tip.add(at++, "§7" + id.format(num.value()) + " of your " + names.colorCode(gem) + names.name(gem) + "§7 portals give that gem");
		tip.add(at, picked ? "§eSpawn gem picked by you, pick Tracked to undo" : "§8Click the gem to pick your own");
		return tip;
	}

	private static int width(ButtonComponent button) {
		return button.horizontalSizing().get().value;
	}

	private static int minedShafts() {
		return Surveyor.SETTINGS.get().calculator().minedShafts().count();
	}

	private static AverageSpawn averageSpawn() {
		return Surveyor.SETTINGS.get().calculator().averageSpawn();
	}

	private ButtonComponent spawnButton() {
		return rowButton(SPAWNS, "§f" + averageSpawn().displayName(), this::spawnList);
	}

	private UIComponent spawnList(UIComponent button) {
		AverageSpawn picked = averageSpawn();
		Map<AverageSpawn, String> items = new EnumMap<>(AverageSpawn.class);
		for (AverageSpawn how : AverageSpawn.values()) items.put(how, Dropdown.itemText(how.displayName(), how == picked, how == AverageSpawn.AVERAGE));
		int listWidth = Dropdown.width(button.width(), font(), List.copyOf(items.values()));
		FlowLayout list = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
		items.forEach((how, text) -> list.child(Dropdown.item(Sizing.fixed(listWidth), Dropdown.ITEM, text, () -> {
			host.dropdown().close();
			if (how != picked) Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withAverageSpawn(how)));
			host.rebuild(true);
		})));
		return under(list, items.size(), listWidth, button);
	}

	private UIComponent under(FlowLayout list, int count, int width, UIComponent button) {
		Dropdown.Anchor left = new Dropdown.Anchor(button.x(), button.y(), width + 4, button.height());
		return Dropdown.under(list, count, width, left, host.screen().height, host.margin());
	}

	private ButtonComponent rowButton(String list, String text, Function<UIComponent, UIComponent> open) {
		ButtonComponent button = PackButton.button(Component.literal(text + Dropdown.ARROW), b -> host.dropdown().toggle(list, b, () -> open.apply(b)));
		button.horizontalSizing(Sizing.fixed(Dropdown.buttonWidth(font(), List.of(text), 10)));
		button.verticalSizing(Sizing.fixed(GuideBoxes.HEIGHT));
		return button;
	}

	private ButtonComponent gemButton(String gem) {
		ShaftNames names = ShaftNames.defaults();
		String text = gem == null ? "§fTracked" : names.colorCode(gem) + names.name(gem);
		return rowButton(GEMS, text, this::gemList);
	}

	private UIComponent gemList(UIComponent button) {
		ShaftNames names = ShaftNames.defaults();
		String picked = Surveyor.SETTINGS.get().calculator().spawnGem();
		List<String[]> items = new ArrayList<>();
		items.add(new String[]{null, Dropdown.itemText("Tracked", picked == null, true)});
		List<GameData.Gem> spawn = GameData.defaults().spawnGems();
		for (GameData.Gem g : GameData.defaults().gems()) {
			if (!spawn.contains(g) && !g.code().equals(picked)) continue;
			items.add(new String[]{g.code(), Dropdown.itemText(names.name(g.code()), g.code().equals(picked), false, names.colorCode(g.code()))});
		}
		int listWidth = Dropdown.width(button.width(), font(), items.stream().map(item -> item[1]).toList());
		FlowLayout list = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
		for (String[] item : items) {
			String code = item[0];
			list.child(Dropdown.item(Sizing.fixed(listWidth), Dropdown.ITEM, item[1], () -> {
				host.dropdown().close();
				if (!Objects.equals(code, picked)) Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withSpawnGem(code)));
				host.rebuild(true);
			}));
		}
		return under(list, items.size(), listWidth, button);
	}

	private static List<String> stateLines(NumberId id, YourNumbers.PerState fiesta) {
		List<String> lines = new ArrayList<>();
		Map<Fiesta.State, YourNumbers.StateNum> states = fiesta.of(id);
		if (states.values().stream().allMatch(YourNumbers.StateNum::pool)) {
			Num num = states.get(Fiesta.State.NONE).num();
			lines.add("§fEvery Fiesta state §f" + id.format(num.value()) + " §8tracked " + basis(num, true));
			lines.add("§8Older shafts don't say if the Fiesta was on");
			return lines;
		}
		for (Fiesta.State state : Fiesta.State.values()) {
			YourNumbers.StateNum stateNum = states.get(state);
			Num num = stateNum.num();
			String colour = state == fiesta.now() ? "§f" : "§7";
			String how = switch (num.source()) {
				case SET -> "set by you";
				case TRACKED -> "tracked " + basis(num, stateNum.pool() || num.older());
				case START -> "starting value";
				case CALCULATED -> "scaled from " + stateNum.fromText();
			};
			lines.add(colour + state.displayName() + " " + colour + id.format(num.value()) + " §8" + how);
		}
		return lines;
	}

	private static String ownOnce(NumberId id, Fiesta.State state) {
		String with = switch (state) {
			case NONE -> "without the Fiesta";
			case COLE -> "with the Fiesta on";
			case FLASK -> "with the Fiesta and a flask";
		};
		return (id == NumberId.COINS_PER_SPAWN ? "Your own after " + Learner.MIN_SPAWNS + " spawns " : "Your own once you mine a shaft ") + with;
	}

	private List<String> rowTip(NumberId id, Num num) {
		YourNumbers.PerState fiesta = yours.fiesta();
		List<String> lines = new ArrayList<>();
		lines.add("§f" + id.displayName());
		lines.addAll(wrap("§7", id.description(averageSpawn())));
		if (id == NumberId.FREEZE) {
			lines.add("§7A campfire adds §f" + NumberId.CAMPFIRE.format(yours.num(NumberId.CAMPFIRE).value()) + "§7, a 2nd less:");
			lines.add("§7your Cold builds faster later on");
		}
		lines.add("");
		String value = id.format(num.value());
		if (fiesta.of(id) != null && fiesta.now() != null) {
			lines.addAll(stateLines(id, fiesta));
			YourNumbers.Mixed mix = num.mixed();
			if (mix != null && num.source() != Source.SET) {
				lines.add("§8Yours " + id.format(num.tracked()) + " " + basis(num, num.older()) + ",");
				lines.add("§8" + id.format(mix.start()) + " scaled from " + fiesta.of(id).get(fiesta.now()).fromText() + (num.basis() + mix.counts() == mix.full()
						? " fills the rest until " : " counts as " + mix.counts() + " more until ") + mix.full());
			} else if (num.source() == Source.CALCULATED && num.rejected() == null) {
				lines.add("§8" + ownOnce(id, fiesta.now()));
			}
			YourNumbers.FiestaDrops drops = fiesta.drops(id);
			if (drops != null) lines.add("§8Fiesta drops: your average over " + drops.shafts() + (drops.shafts() == 1 ? " shaft" : " shafts"));
			leftOut(lines, num, id);
			if (num.source() == Source.SET) {
				if (num.tracked() != null) lines.add(sourced(Source.TRACKED, id.format(mix != null ? mix.value(num) : num.tracked()) + " §8" + basis(num, num.older())));
				lines.add(GuideBoxes.UNDO);
			}
			return lines;
		}
		if (fiesta.of(id) != null) lines.add("§8Fiesta unknown, all your shafts together");
		if (id == NumberId.EFFICIENCY && num.source() != Source.START) {
			lines.add("§8Over every layout. Each layout has its own,");
			lines.add("§8click a shaft in the table to see it");
			Num level = yours.level();
			if (level != null && level.source() == Source.TRACKED) {
				lines.add("§8One you mined under " + Layouts.LAST_SHAFTS + " times leans on its route,");
				lines.add("§8scaled to you: " + Format.percent(level.value()) + " of the route's");
			}
		}
		YourNumbers.Mixed mix = num.mixed();
		switch (num.source()) {
			case SET -> {
				lines.add(sourced(Source.SET, value));
				if (num.tracked() != null) lines.add(sourced(Source.TRACKED, id.format(mix != null ? mix.value(num) : num.tracked()) + " §8" + basis(num, num.older())));
				lines.add(GuideBoxes.UNDO);
			}
			case TRACKED -> {
				lines.add(sourced(Source.TRACKED, value + " §8" + basis(num, num.older())));
				YourNumbers.OtherSpawn other = num.otherSpawn();
				if (other != null) lines.add("§7" + other.how().displayName() + " §f" + id.format(other.seconds()));
				if (mix != null && num.tracked() != null) {
					lines.add("§8Yours " + id.format(num.tracked()) + " " + basis(num, false) + ",");
					lines.add("§8the starting value " + id.format(mix.start()) + " fills the rest until " + mix.full());
				}
				if (id.sample() == NumberId.Sample.EVERY_SHAFT) lines.add("§8From every shaft you have, whatever the range");
				FreezeClock.Prior cold = num.cold();
				if (cold != null) {
					lines.add("§8" + (minedShafts() > 0 ? "Your newest" : "Your") + " shafts that got cold enough:");
					lines.add("§8" + cold.mix());
				} else if (num.older() || id.sample() == NumberId.Sample.MINED && minedShafts() > 0) {
					lines.add("§8Your newest mined shafts, whatever the range");
				}
			}
			case START -> {
				lines.add(sourced(Source.START, value));
				if (num.rejected() == null) lines.add("§8" + (id == NumberId.SPAWN_GEM && yours.spawnGem() != null
						? "The last block you mine makes its gem's shaft this likely" : startHint(id)));
			}
			case CALCULATED -> {
				lines.add(sourced(Source.CALCULATED, value));
				YourNumbers.Open open = yours.open(id);
				if (open != null) {
					YourNumbers.Speed speed = yours.speed();
					String low = Format.number(Math.round(speed.low()));
					lines.add("§7" + open.text());
					lines.add("§8Your speed is " + (Double.isInfinite(speed.high()) ? "over " + low : "between " + low + " and "
							+ Format.number(Math.round(speed.high()))));
					lines.add("§8Mine one " + YourNumbers.Open.gems(id) + " shaft to know");
					break;
				}
				KeyLoot keyLoot = Surveyor.SETTINGS.get().calculator().keyLoot();
				lines.add("§8" + switch (id) {
					case CAMPFIRE -> "From your freeze time";
					case KEY_LOOT -> keyLoot == KeyLoot.PRISTINE_ONLY ? "Pristine only (Settings, Journal)"
							: keyLoot == KeyLoot.COMMON ? "The wiki's common drops at your prices" : "The wiki's average at your prices";
					default -> "From your ticks on the gems you mined";
				});
				if (id == NumberId.KEY_LOOT && keyLoot != KeyLoot.PRISTINE_ONLY) {
					lines.addAll(otherKeyLoot(keyLoot == KeyLoot.COMMON));
				}
				if (id == NumberId.KEY_LOOT && num.tracked() != null) {
					lines.add("§aYour own §f" + id.format(num.tracked()) + " §8" + basis(num, false));
				}
			}
		}
		leftOut(lines, num, id);
		return lines;
	}

	private List<String> otherKeyLoot(boolean common) {
		PriceRules rules = Surveyor.MONEY.rules();
		if (rules == null) return List.of();
		String value = NumberId.KEY_LOOT.format(GuideRun.wiki(rules, yours.get(NumberId.EXTRA_ROLL), !common));
		return common ? List.of("§8With rare drops §f" + value) : List.of("§8Most corpses give about §f" + value, "§8Rare drops lift the average");
	}

	private static String startHint(NumberId id) {
		if (id.sample() == NumberId.Sample.TYPED_ONLY) return "Not tracked, type your own";
		return switch (id) {
			case FREEZE -> "Tracked once you freeze or leave a shaft at " + FreezeClock.MIN_EXIT_COLD + "❄ or more";
			case PRISTINE_PER_CORPSE -> "Tracked once you mine with the Pet widget in /tab";
			default -> "Tracked once you have enough shafts";
		};
	}

	static void leftOut(List<String> lines, Num num, NumberId id) {
		if (num.rejected() != null) lines.add("§c" + num.rejected().text(id));
	}

	static String sourced(Source source, String value) {
		return source.mark().line() + " §f" + value;
	}

	static String basis(Num num, boolean older) {
		if (num.basis() == 0) return "";
		return "from " + num.basis() + (older ? " older " : " ") + num.unit();
	}

	private static Font font() {
		return Minecraft.getInstance().font;
	}

	static List<String> wrap(String color, String text) {
		return ScreenParts.wrap(font(), TIP_WIDTH, color, text);
	}
}
