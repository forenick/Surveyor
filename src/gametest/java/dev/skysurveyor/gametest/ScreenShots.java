package dev.skysurveyor.gametest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.UnaryOperator;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import io.wispforest.owo.ui.base.BaseOwoScreen;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.ItemComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.OwoUIAdapter;
import io.wispforest.owo.ui.core.ParentUIComponent;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.TeamColor;
import org.lwjgl.glfw.GLFW;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.badges.BadgeList;
import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.calc.Learner;
import dev.skysurveyor.calc.LiveGuide;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.Unsure;
import dev.skysurveyor.card.ShareCard;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.debug.CrashPickup;
import dev.skysurveyor.deployable.DeployableAlert;
import dev.skysurveyor.effects.Consumable;
import dev.skysurveyor.hud.EditHudScreen;
import dev.skysurveyor.hud.EntryTemplate;
import dev.skysurveyor.hud.HudLayout;
import dev.skysurveyor.hud.HudRenderer;
import dev.skysurveyor.hud.HudValue;
import dev.skysurveyor.hud.ShaftToast;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalRun;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.SessionBook;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.journal.ToastText;
import dev.skysurveyor.leap.LeapPath;
import dev.skysurveyor.looks.LiveLooks;
import dev.skysurveyor.mixin.AbstractContainerScreenAccessor;
import dev.skysurveyor.money.ItemRules;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.progression.Gear;
import dev.skysurveyor.progression.Menu;
import dev.skysurveyor.progression.ProgressionList;
import dev.skysurveyor.progression.ProgressionRows;
import dev.skysurveyor.progression.ProgressionText;
import dev.skysurveyor.recorder.MarkKey;
import dev.skysurveyor.screen.CardScreen;
import dev.skysurveyor.screen.EntryTitleScreen;
import dev.skysurveyor.screen.HoverFlow;
import dev.skysurveyor.screen.JournalScreen;
import dev.skysurveyor.screen.MenuGuideOverlay;
import dev.skysurveyor.screen.PerItemScreen;
import dev.skysurveyor.screen.PortalScreen;
import dev.skysurveyor.screen.QuickCalcScreen;
import dev.skysurveyor.screen.SettingsScreen;
import dev.skysurveyor.screen.Switch;
import dev.skysurveyor.settings.BadgeSettings;
import dev.skysurveyor.settings.BadgeSettings.Placement;
import dev.skysurveyor.settings.CalculatorSettings;
import dev.skysurveyor.settings.EntryTitleSettings;
import dev.skysurveyor.settings.JournalLayout;
import dev.skysurveyor.settings.LooksSettings;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.settings.PortalSettings;
import dev.skysurveyor.settings.SummarySettings;
import dev.skysurveyor.settings.WaypointSettings;
import dev.skysurveyor.util.Format;
import dev.skysurveyor.util.Guard;

public class ScreenShots implements FabricClientGameTest {
	private static final List<String> GROUPS = List.of("journal", "stats", "guide", "settings", "hud", "overlays", "badges", "report", "controls",
			"looks", "portal", "progression", "cooldown", "xp", "gemprice", "leap", "card", "sell");
	private static final Set<String> SHOTS = groups();
	private static final int[] SCALES = scales();
	private static final String STARTING = "Starting values until…";
	private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);
	private static final LocalDate CHRISTMAS = LocalDate.of(2026, 12, 24);
	private static final LocalDate NOT_DECEMBER = LocalDate.of(2026, 11, 20);
	private static final List<String> SKIPPED = new ArrayList<>();
	private static final Map<Integer, List<Integer>> BARS = new HashMap<>();

	@FunctionalInterface
	private interface Finder {
		UIComponent find(UIComponent root);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		LiveLooks.today = () -> NOT_DECEMBER;
		context.getInput().resizeWindow(1920, 1080);
		if (wants("portal") && !Boolean.getBoolean("skysurveyor.fresh")) portalFlatShots(context);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			parkCursor(context);
			if (Boolean.getBoolean("skysurveyor.badges")) {
				badgeShots(context);
				logSkipped();
				return;
			}
			if (Boolean.getBoolean("skysurveyor.pity")) {
				pityShots(context);
				logSkipped();
				return;
			}
			if (Boolean.getBoolean("skysurveyor.picked")) {
				pickedShots(context);
				logSkipped();
				return;
			}
			if (Boolean.getBoolean("skysurveyor.sessions")) {
				sessionShots(context);
				logSkipped();
				return;
			}
			if (Boolean.getBoolean("skysurveyor.howto")) {
				howtoShots(context);
				logSkipped();
				return;
			}
			if (Boolean.getBoolean("skysurveyor.calc")) {
				calcShots(context);
				logSkipped();
				return;
			}
			if (System.getProperty("skysurveyor.report") != null) {
				reportShots(context);
				logSkipped();
				return;
			}
			if (Boolean.getBoolean("skysurveyor.fresh")) {
				freshShots(context);
				controlsShot(context, "controls-scale2");
				context.setScreen(() -> null);
				logSkipped();
				return;
			}
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withTyped("spawn", 92.0).withTyped("setup", 30.0))));
			String biggest = null;
			for (int scale : SCALES) {
				setScale(context, scale);
				Surveyor.MONEY.refresh();
				if (wants("journal")) {
					context.setScreen(JournalScreen::new);
					context.waitTicks(20);
					context.takeScreenshot("journal-scale" + scale);
					pageBar(context, "overview", scale);
					helpShot(context, "journal-help-scale" + scale);
					clickButton(context, "By session");
					context.waitTicks(5);
					parkCursor(context);
					context.takeScreenshot("journal-by-session-scale" + scale);
					clickButton(context, "By day");
					context.waitTicks(5);
					parkCursor(context);
					flaskShot(context, scale);

					if (biggest == null) biggest = clock(biggestSession(context).start());
					overviewShots(context, scale, biggest);
					click(context, label(biggest), "session " + biggest);
					context.waitTicks(10);
					context.takeScreenshot("session-scale" + scale);
					helpShot(context, "session-help-scale" + scale);
					foldShots(context, scale);
					click(context, label(lastShaftName(context)), "last shaft row");
					context.waitTicks(5);
					parkCursor(context);
					context.takeScreenshot("session-shaft-scale" + scale);
					layoutShots(context, scale);
					cardShots(context, scale);
				}

				if (wants("card")) shareCardShots(context, scale);
				if (wants("stats")) statsShots(context, scale);
				if (wants("guide")) guideShots(context, scale);
				if (wants("progression")) progressionShots(context, scale);
				if (wants("settings")) settingsShots(context, scale);
				if (wants("hud")) hudShots(context, scale);
				if (wants("looks")) looksShots(context, world, scale);
			}
			if (Arrays.stream(SCALES).anyMatch(scale -> scale == 2)) {
				setScale(context, 2);
				if (wants("journal")) {
					overviewExtras(context, biggest);
					sessionExtras(context, biggest);
					rareDropShot(context);
				}
				if (wants("stats")) statsExtras(context);
				if (wants("settings")) {
					settingsExtras(context);
					entryTitleShots(context);
				}
				if (wants("hud")) editorExtras(context);
				if (wants("cooldown")) cooldownShots(context);
				if (wants("xp")) xpShots(context);
				if (wants("gemprice")) gemPriceShots(context);
				if (wants("overlays")) overlays(context);
				if (wants("badges")) badgeShots(context);
			}
			if (wants("sell")) SellShots.shots(context, SCALES);
			if (wants("portal")) portalShots(context, world);
			if (wants("leap")) leapShots(context, world);
			if (wants("report")) {
				reportText(context);
				crashShots(context);
			}
			if (wants("controls")) controlsShot(context, "controls-scale2");
			context.setScreen(() -> null);
			logSkipped();
		}
	}

	private static Set<String> groups() {
		String list = System.getProperty("skysurveyor.shots", "");
		Set<String> out = new LinkedHashSet<>();
		for (String group : list.split(",")) {
			if (group.isBlank()) continue;
			if (!GROUPS.contains(group.trim())) throw new AssertionError("Unknown -Pshots group " + group + ", pick from " + GROUPS);
			out.add(group.trim());
		}
		return out;
	}

	private static int[] scales() {
		String list = System.getProperty("skysurveyor.scales", "");
		int[] out = Arrays.stream(list.split(",")).filter(s -> !s.isBlank()).mapToInt(s -> Integer.parseInt(s.trim())).toArray();
		return out.length == 0 ? new int[] {2, 3, 4} : out;
	}

	private static boolean wants(String group) {
		return SHOTS.isEmpty() || SHOTS.contains(group);
	}

	private static void openJournal(ClientGameTestContext context) {
		if (context.computeOnClient(mc -> mc.gui.screen() instanceof JournalScreen)) return;
		context.setScreen(JournalScreen::new);
		context.waitTicks(20);
	}

	private static void helpShot(ClientGameTestContext context, String name) {
		int parts = context.computeOnClient(mc -> ((ParentUIComponent) root(mc)).children().size());
		clickButton(context, "?");
		parkCursor(context);
		context.waitTicks(5);
		if (context.computeOnClient(mc -> ((ParentUIComponent) root(mc)).children().size()) == parts) throw new AssertionError("No help card for " + name);
		context.takeScreenshot(name);
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(5);
		if (context.computeOnClient(mc -> ((ParentUIComponent) root(mc)).children().size()) != parts) throw new AssertionError("Esc kept the help card of " + name);
	}

	private static void pageBar(ClientGameTestContext context, String tab, int scale) {
		List<Integer> at = context.computeOnClient(mc -> {
			UIComponent row = need(mc, button("?"), "? button").parent().parent();
			UIComponent bar = row.parent();
			UIComponent first = firstOf(bar, ButtonComponent.class);
			return List.of(bar.x(), bar.y(), bar.width(), bar.height(), first.x(), first.height());
		});
		System.out.println("[shots] page bar " + tab + " scale " + scale + ": x, y, width, height, first button x and height " + at);
		List<Integer> other = BARS.putIfAbsent(scale, at);
		if (other == null) return;
		int same = scale == 2 ? at.size() : 4;
		if (!other.subList(0, same).equals(at.subList(0, same))) throw new AssertionError("The page bar moved on " + tab + " at scale " + scale + ": " + at + ", was " + other);
	}

	private static Finder menuBar() {
		return r -> {
			List<UIComponent> all = new ArrayList<>();
			allOf(r, ButtonComponent.class, all);
			return all.stream().filter(b -> b.height() == 16 && buttonText((ButtonComponent) b).contains("Pets")).findFirst().orElse(null);
		};
	}

	private static void statsShots(ClientGameTestContext context, int scale) {
		openJournal(context);
		clickButton(context, "Stats");
		context.waitTicks(10);
		context.takeScreenshot("stats-scale" + scale);
		pageBar(context, "stats", scale);
		helpShot(context, "stats-help-scale" + scale);
		if (has(context, label("Vanguard drystreak"))) {
			reveal(context, label("Vanguard drystreak"), "last pb row");
			parkCursor(context);
			context.waitTicks(5);
			context.takeScreenshot("stats-pb-list-scale" + scale);
		} else {
			skip("stats-pb-list-scale" + scale);
		}
		click(context, button("Edit"), "Edit");
		context.waitTicks(10);
		context.takeScreenshot("stats-pb-edit-scale" + scale);
		click(context, button("+ Add PB"), "+ Add PB");
		context.waitTicks(10);
		context.takeScreenshot("stats-pb-new-scale" + scale);
		clickButton(context, "Cancel");
		context.waitTicks(5);
		click(context, button("Done"), "Done");
		context.waitTicks(10);
	}

	private static void progressionShots(ClientGameTestContext context, int scale) {
		openJournal(context);
		clickButton(context, "Progression");
		for (int i = 0; i < 60 && !context.computeOnClient(mc -> Surveyor.PROGRESSION_ROWS.state() == ProgressionRows.State.READY); i++) {
			context.waitTicks(5);
		}
		context.waitTicks(10);
		if (has(context, button("What to buy"))) click(context, button("What to buy"), "buy order chip");
		context.waitTicks(5);
		parkCursor(context);
		context.takeScreenshot("progression-scale" + scale);
		if (!has(context, label("Coins / h by setup cost"))) throw new AssertionError("Setup cost chart missing at scale " + scale);
		if (scale < 4) {
			hover(context, withId("setup-point-now"), "you now point");
			context.waitTicks(3);
			context.takeScreenshot("progression-setup-now-scale" + scale);
			click(context, withId("setup-point-now"), "you now dot");
			context.waitTicks(3);
			parkCursor(context);
			context.takeScreenshot("progression-setup-worth-scale" + scale);
			hover(context, withId("setup-point-now"), "you now point");
			zoom(context, 2);
			context.takeScreenshot("progression-setup-half-scale" + scale);
			zoom(context, 2);
			hover(context, ScreenShots::setupPoint, "a point near you");
			context.waitTicks(3);
			context.takeScreenshot("progression-setup-hover-scale" + scale);
			zoom(context, -4);
			parkCursor(context);
		}
		pageBar(context, "progression", scale);
		helpShot(context, "progression-help-scale" + scale);
		click(context, button("All upgrades"), "all chip");
		context.waitTicks(5);
		parkCursor(context);
		context.takeScreenshot("progression-all-scale" + scale);
		click(context, label("Price"), "price header");
		context.waitTicks(5);
		context.takeScreenshot("progression-sort-price-scale" + scale);
		click(context, label("Price ▲"), "price header again");
		context.waitTicks(5);
		context.takeScreenshot("progression-sort-price-down-scale" + scale);
		click(context, label("Pays back"), "pays back header");
		context.waitTicks(5);
		if (!has(context, label("Pays back ▲"))) throw new AssertionError("Pays back sort not back at scale " + scale);
		bundleShots(context, scale);
		if (has(context, label("Blue Cheese Goblin Omelette…"))) {
			click(context, label("Blue Cheese Goblin Omelette…"), "forged row");
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-forged-scale" + scale);
			if (scale == 4) {
				context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
				context.waitTicks(5);
			}
		} else {
			skip("progression-forged-scale" + scale);
		}
		if (has(context, label("Hephaestus Relic…"))) {
			click(context, label("Hephaestus Relic…"), "sold row");
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-sold-scale" + scale);
			if (scale == 4) {
				context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
				context.waitTicks(5);
			}
		} else {
			skip("progression-sold-scale" + scale);
		}
		if (has(context, button("Pristine"))) {
			click(context, button("Pristine"), "pristine chip");
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-stat-scale" + scale);
			click(context, button("All upgrades"), "all chip");
			context.waitTicks(5);
		} else {
			skip("progression-stat-scale" + scale);
		}
		for (String[] page : new String[][] {{"Not seen yet", "notseen"}, {"Owned", "owned"}}) {
			if (!has(context, buttonStarting(page[0]))) {
				skip("progression-" + page[1] + "-scale" + scale);
				continue;
			}
			click(context, buttonStarting(page[0]), page[0] + " view");
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-" + page[1] + "-scale" + scale);
		}
		click(context, buttonStarting("Upgrades"), "upgrades view");
		context.waitTicks(3);
		consumableShots(context, scale);
		powderShots(context, scale);
		goalShots(context, scale);
		menuShots(context, scale);
		unseenShots(context, scale);
		firstDrillShots(context, scale);
		if (scale == 2) blockedShot(context);
	}

	private static void unseenShots(ClientGameTestContext context, int scale) {
		Map<String, Gear.Mark> was = new HashMap<>();
		Map<String, Gear.Seen> slots = new HashMap<>();
		context.runOnClient(mc -> {
			Gear gear = Surveyor.PROGRESSION.gear();
			long now = System.currentTimeMillis();
			Gear.Mark mark = gear.mark("wisp");
			if (mark != null) was.put("wisp", mark);
			gear.unmark("wisp");
			for (String key : List.copyOf(gear.toJson().getAsJsonObject("slots").keySet())) {
				if (!key.startsWith(Gear.DEPLOYABLE)) continue;
				slots.put(key, gear.slot(key, now));
				gear.slot(key, null, now);
			}
			Surveyor.PROGRESSION.upgradesChanged();
		});
		openJournal(context);
		clickButton(context, "Progression");
		rowsBuilt(context);
		if (has(context, button("All upgrades"))) click(context, button("All upgrades"), "all chip");
		context.waitTicks(5);
		Finder row = context.computeOnClient(mc -> Surveyor.PROGRESSION_ROWS.result().list().stream().filter(r -> r.unseen() && !r.isBundle())
				.findFirst().map(r -> label(r.name() + "…")).orElse(null));
		if (row == null || !has(context, row)) {
			skip("progression-unseen-scale" + scale);
		} else {
			reveal(context, row, "unseen row");
			click(context, row, "unseen row");
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-unseen-scale" + scale);
			click(context, button("Report"), "report button");
			context.waitTicks(20);
			context.takeScreenshot("progression-report-scale" + scale);
			context.setScreen(() -> null);
		}
		context.runOnClient(mc -> {
			Gear gear = Surveyor.PROGRESSION.gear();
			slots.forEach((key, seen) -> gear.slot(key, seen.item(), System.currentTimeMillis()));
			was.forEach((id, mark) -> gear.mark(id, mark.tier(), mark.at()));
			Surveyor.PROGRESSION.upgradesChanged();
		});
	}

	private static void blockedShot(ClientGameTestContext context) {
		Map<String, Gear.Seen> was = onlyDrill(context, "SOME_OTHER_DRILL", "Jasper Drill X");
		openJournal(context);
		clickButton(context, "Progression");
		rowsBuilt(context);
		if (has(context, button("All upgrades"))) click(context, button("All upgrades"), "all chip");
		context.waitTicks(5);
		Finder heading = label("Can't be valued…");
		if (has(context, heading)) {
			reveal(context, heading, "can't be valued heading");
			Finder row = label("Jasper Drill X");
			if (has(context, row)) click(context, row, "blocked row");
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-blocked-scale2");
		} else {
			skip("progression-blocked-scale2 (no blocked row)");
		}
		drillsBack(context, was);
	}

	private static void firstDrillShots(ClientGameTestContext context, int scale) {
		List<String> power = List.of("relic_of_power", "relic_jade", "relic_amber", "relic_topaz", "relic_recomb");
		Map<String, Gear.Seen> was = onlyDrill(context, "TITANIUM_DRILL_1", "Titanium Drill DR-X355");
		Map<String, Gear.Mark> marks = new HashMap<>();
		context.runOnClient(mc -> power.forEach(id -> {
			Gear.Mark mark = Surveyor.PROGRESSION.gear().mark(id);
			if (mark != null) marks.put(id, mark);
			Surveyor.PROGRESSION.gear().mark(id, -1, 4_200_000_000_000L);
			Surveyor.PROGRESSION.upgradesChanged();
		}));
		context.runOnClient(mc -> Surveyor.PROGRESSION.gear().hotm(4, 5, System.currentTimeMillis()));
		openJournal(context);
		clickButton(context, "Progression");
		rowsBuilt(context);
		if (has(context, button("What to buy"))) click(context, button("What to buy"), "buy order chip");
		context.waitTicks(5);
		if (has(context, label("Efficiency V…"))) click(context, label("Efficiency V…"), "free row");
		context.waitTicks(5);
		parkCursor(context);
		context.takeScreenshot("progression-free-scale" + scale);
		if (scale == 4) {
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitTicks(5);
		}
		click(context, button("All upgrades"), "all chip");
		context.waitTicks(5);
		String name = context.computeOnClient(mc -> {
			ProgressionList.Row r = Surveyor.PROGRESSION_ROWS.result().row("relic_of_power");
			return r == null ? null : r.name();
		});
		Finder drill = label("Titanium Drill DR-X455…");
		if (has(context, drill)) {
			reveal(context, drill, "hotm row");
			click(context, drill, "hotm row");
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-hotm-scale" + scale);
			if (scale == 4) {
				context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
				context.waitTicks(5);
			}
		} else {
			skip("progression-hotm-scale" + scale);
		}
		Finder row = name == null ? r -> null : label(name + "…");
		if (has(context, row)) {
			reveal(context, row, "power row");
			click(context, row, "power row");
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-power-scale" + scale);
		} else {
			skip("progression-power-scale" + scale);
		}
		context.runOnClient(mc -> power.forEach(id -> {
			Surveyor.PROGRESSION.gear().unmark(id);
			if (marks.containsKey(id)) Surveyor.PROGRESSION.gear().mark(id, marks.get(id).tier(), marks.get(id).at());
		}));
		context.runOnClient(mc -> Surveyor.PROGRESSION.gear().hotm(10, 0, System.currentTimeMillis()));
		drillsBack(context, was);
	}

	private static Map<String, Gear.Seen> onlyDrill(ClientGameTestContext context, String id, String name) {
		Map<String, Gear.Seen> was = new HashMap<>();
		context.runOnClient(mc -> {
			Gear gear = Surveyor.PROGRESSION.gear();
			long now = System.currentTimeMillis();
			com.google.gson.JsonObject data = new com.google.gson.JsonObject();
			data.addProperty("id", id);
			for (String key : List.copyOf(gear.toJson().getAsJsonObject("slots").keySet())) {
				boolean held = key.endsWith(".drill");
				if (!held && !key.startsWith(Gear.DRILL + ".")) continue;
				was.put(key, gear.slot(key, now));
				gear.slot(key, held ? new Gear.Item(name, data) : null, now);
			}
			Surveyor.PROGRESSION.upgradesChanged();
		});
		return was;
	}

	private static void drillsBack(ClientGameTestContext context, Map<String, Gear.Seen> was) {
		context.runOnClient(mc -> {
			was.forEach((key, seen) -> {
				if (seen != null) Surveyor.PROGRESSION.gear().slot(key, seen.item(), seen.at());
			});
			Surveyor.PROGRESSION.upgradesChanged();
		});
		rowsBuilt(context);
	}

	private static void bundleShots(ClientGameTestContext context, int scale) {
		List<String> ids = List.of("attr_freezing_spread", "frozen_skin", "reaper_pepper", "attr_cold_resistance");
		context.runOnClient(mc -> ids.forEach(id -> Surveyor.PROGRESSION.mark(id, id.equals("attr_freezing_spread") ? 9 : 0)));
		rowsBuilt(context);
		String to = context.computeOnClient(mc -> Surveyor.PROGRESSION_ROWS.result().list().stream().filter(r -> r.isBundle())
				.map(r -> Character.toUpperCase(r.where().charAt(0)) + r.where().substring(1)).findFirst().orElse(null));
		Finder row = to == null ? r -> null : label(to + "…");
		if (has(context, row)) {
			reveal(context, row, "bundle row");
			click(context, row, "bundle row");
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-bundle-scale" + scale);
			if (scale == 4) {
				context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
				context.waitTicks(5);
			}
			click(context, button("What to buy"), "buy order chip");
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-bundle-order-scale" + scale);
			click(context, button("All upgrades"), "all chip");
			context.waitTicks(5);
		} else {
			skip("progression-bundle-scale" + scale);
		}
		context.runOnClient(mc -> ids.forEach(Surveyor.PROGRESSION::unmark));
		rowsBuilt(context);
	}

	private static void rowsBuilt(ClientGameTestContext context) {
		context.waitTicks(20);
		for (int i = 0; i < 60 && !context.computeOnClient(mc -> Surveyor.PROGRESSION_ROWS.state() == ProgressionRows.State.READY); i++) {
			context.waitTicks(5);
		}
		context.waitTicks(20);
	}

	private static void menuShots(ClientGameTestContext context, int scale) {
		if (!has(context, menuBar())) {
			skip("progression-menus-scale" + scale);
			return;
		}
		parkCursor(context);
		context.takeScreenshot("progression-menus-scale" + scale);
		if (scale == 2) {
			context.runOnClient(mc -> {
				for (Menu m : Menu.values()) {
					for (String text : List.of(m.label, "✔ " + m.label)) {
						ButtonComponent b = findStarting(root(mc), ProgressionText.tree(text));
						if (b != null) b.active(true);
					}
				}
			});
			context.waitTicks(2);
			context.takeScreenshot("progression-menus-lit-scale2");
			context.runOnClient(mc -> Surveyor.PROGRESSION.gear().loadoutsRead(System.currentTimeMillis() - 2 * 60 * 60_000L));
			click(context, button("All upgrades"), "all chip");
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-menus-read-scale2");
		}
		context.runOnClient(mc -> MenuGuideOverlay.started(Menu.PETS));
		context.setScreen(() -> fakeMenu("(1/3) Pets"));
		context.waitTicks(10);
		context.setScreen(() -> fakeMenu("(2/3) Pets"));
		context.waitTicks(10);
		parkCursor(context);
		context.takeScreenshot("progression-menu-panel-scale" + scale);
		context.setScreen(() -> null);
		context.waitTicks(20);
		boolean back = context.computeOnClient(mc -> mc.gui.screen() instanceof JournalScreen);
		if (!back) throw new AssertionError("closing the menu didnt bring the tab back");
		if (scale == 2) {
			parkCursor(context);
			context.takeScreenshot("progression-menu-back-scale2");
			context.runOnClient(mc -> MenuGuideOverlay.started(Menu.LEVELS));
			context.setScreen(ScreenShots::fakeLeveling);
			context.waitTicks(10);
			parkCursor(context);
			context.takeScreenshot("progression-menu-levels-scale2");
			context.setScreen(() -> null);
			context.waitTicks(20);
			context.runOnClient(mc -> MenuGuideOverlay.started(Menu.PETS));
			context.setScreen(() -> fakeMenu("Pets"));
			context.waitTicks(10);
			parkCursor(context);
			context.takeScreenshot("progression-menu-one-page-scale2");
			context.setScreen(() -> null);
			context.waitTicks(20);
			int reads = context.computeOnClient(mc -> Surveyor.PROGRESSION.gear().reads());
			for (int page = 9; page <= 12; page++) {
				String title = "(" + page + "/12) Attribute Menu";
				context.setScreen(() -> fakeMenu(title));
				context.waitTicks(2);
			}
			context.setScreen(() -> null);
			int read = context.computeOnClient(mc -> Surveyor.PROGRESSION.gear().reads()) - reads;
			if (read < 4) throw new AssertionError("only " + read + " of 4 fast pages read");
			context.waitTicks(5);
		}
	}

	private static net.minecraft.client.gui.screens.Screen fakeLeveling() {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		net.minecraft.world.SimpleContainer box = new net.minecraft.world.SimpleContainer(54);
		ItemStack pane = new ItemStack(Items.STAINED_GLASS_PANE.black());
		pane.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
		for (int i = 0; i < 54; i++) box.setItem(i, pane.copy());
		ItemStack ways = new ItemStack(Items.WRITABLE_BOOK);
		ways.set(DataComponents.CUSTOM_NAME, Component.literal("§aWays to Level Up"));
		box.setItem(16, ways);
		ItemStack close = new ItemStack(Items.BARRIER);
		close.set(DataComponents.CUSTOM_NAME, Component.literal("§cClose"));
		box.setItem(49, close);
		return new net.minecraft.client.gui.screens.inventory.ContainerScreen(net.minecraft.world.inventory.ChestMenu.sixRows(1, mc.player.getInventory(), box),
				mc.player.getInventory(), Component.literal("SkyBlock Leveling"));
	}

	private static net.minecraft.client.gui.screens.Screen fakeMenu(String title) {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		net.minecraft.world.SimpleContainer box = new net.minecraft.world.SimpleContainer(54);
		ItemStack pane = new ItemStack(Items.STAINED_GLASS_PANE.black());
		pane.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
		for (int i = 0; i < 54; i++) {
			if (i < 9 || i >= 45 || i % 9 == 0 || i % 9 == 8) box.setItem(i, pane.copy());
		}
		for (int i = 0; i < 12; i++) box.setItem(10 + i / 7 * 9 + i % 7, new ItemStack(Items.BONE));
		ItemStack next = new ItemStack(Items.ARROW);
		next.set(DataComponents.CUSTOM_NAME, Component.literal("§aNext Page"));
		box.setItem(53, next);
		ItemStack close = new ItemStack(Items.BARRIER);
		close.set(DataComponents.CUSTOM_NAME, Component.literal("§cClose"));
		box.setItem(49, close);
		return new net.minecraft.client.gui.screens.inventory.ContainerScreen(net.minecraft.world.inventory.ChestMenu.sixRows(1, mc.player.getInventory(), box),
				mc.player.getInventory(), Component.literal(title));
	}

	private static void powderShots(ClientGameTestContext context, int scale) {
		List<String> names = context.computeOnClient(mc -> Surveyor.PROGRESSION_ROWS.result().perks().stream().map(p -> p.perk().name()).toList());
		if (names.isEmpty() || !has(context, buttonStarting("Powder"))) {
			skip("progression-powder-scale" + scale);
			return;
		}
		click(context, buttonStarting("Powder"), "powder view");
		context.waitTicks(5);
		parkCursor(context);
		context.takeScreenshot("progression-powder-scale" + scale);
		List<String> picks = scale == 2 ? List.of(names.getFirst(), "Eager Adventurer") : List.of(names.getFirst());
		for (String pick : picks) {
			if (!has(context, label(pick + "…"))) {
				skip("progression-perk-" + pick + "-scale" + scale);
				continue;
			}
			click(context, label(pick + "…"), pick);
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-perk-" + (pick.equals(names.getFirst()) ? "top" : "nothing") + "-scale" + scale);
			if (scale == 4) {
				context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
				context.waitTicks(5);
			}
		}
		click(context, buttonStarting("Upgrades"), "upgrades view");
		context.waitTicks(3);
	}

	private static void consumableShots(ClientGameTestContext context, int scale) {
		List<String> names = context.computeOnClient(mc -> Surveyor.PROGRESSION_ROWS.result().uses().stream().map(u -> u.name()).toList());
		if (names.isEmpty() || !has(context, buttonStarting("Consumables"))) {
			skip("progression-consumables-scale" + scale);
			return;
		}
		click(context, buttonStarting("Consumables"), "consumables view");
		context.waitTicks(5);
		parkCursor(context);
		context.takeScreenshot("progression-consumables-scale" + scale);
		List<String> picks = scale == 2 ? List.of("Chilled Pri", "Cold Resistance IV") : List.of("Chilled Pri");
		for (String pick : picks) {
			if (!has(context, label(pick + "…"))) {
				skip("progression-consumable-" + pick + "-scale" + scale);
				continue;
			}
			click(context, label(pick + "…"), pick);
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-consumable-" + (pick.startsWith("Cold") ? "potion" : "potato") + "-scale" + scale);
			if (scale == 4) {
				context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
				context.waitTicks(5);
			}
		}
		click(context, buttonStarting("Upgrades"), "upgrades view");
		context.waitTicks(3);
	}

	private static void averageSpawnShots(ClientGameTestContext context, int scale) {
		CalculatorSettings before = context.computeOnClient(mc -> Surveyor.SETTINGS.get().calculator());
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(before.withTyped("spawn", null))));
		context.waitTicks(20);
		hoverLabel(context, "Average spawn");
		context.waitTicks(5);
		context.takeScreenshot("guide-spawn-average-scale" + scale);
		clickButton(context, "Average ▾");
		context.waitTicks(5);
		hover(context, inList("Middle"), "Middle");
		shot(context, "guide-spawn-list-scale" + scale);
		click(context, inList("Middle"), "Middle");
		context.waitTicks(20);
		hoverLabel(context, "Average spawn");
		context.waitTicks(5);
		context.takeScreenshot("guide-spawn-middle-scale" + scale);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(before)));
		context.waitTicks(20);
	}

	private static void guideShots(ClientGameTestContext context, int scale) {
		openJournal(context);
		clickCalculator(context);
		context.waitTicks(10);
		context.takeScreenshot("guide-scale" + scale);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withLegacyCells(true))));
		openJournal(context);
		clickCalculator(context);
		context.waitTicks(10);
		context.takeScreenshot("guide-legacy-scale" + scale);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withLegacyCells(false))));
		openJournal(context);
		clickCalculator(context);
		context.waitTicks(10);
		pageBar(context, "calculator", scale);
		checksShots(context, scale);
		unsureShots(context, scale);
		hoverLabel(context, "Your call");
		context.waitTicks(5);
		context.takeScreenshot("guide-legend-scale" + scale);
		hover(context, button("All-time"), "All-time");
		context.waitTicks(5);
		context.takeScreenshot("guide-range-scale" + scale);
		for (String[] row : new String[][] {{"Green shafts", "leaving"}, {"You made", "made"}}) {
			hover(context, label(row[0]), row[0]);
			context.waitTicks(5);
			context.takeScreenshot("guide-" + row[1] + "-scale" + scale);
		}
		toTop(context);
		hoverLabel(context, "Peridot");
		context.waitTicks(5);
		context.takeScreenshot("guide-gem-scale" + scale);
		pickShots(context, scale);
		mathShots(context, scale);
		if (scale == 2) {
			hoverLabel(context, "Mining Fiesta");
			context.waitTicks(5);
			context.takeScreenshot("guide-fiesta-scale" + scale);
		}
		clickButton(context, "?");
		context.waitTicks(10);
		context.takeScreenshot("guide-help-scale" + scale);
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(5);
		if (!has(context, label("Mine from"))) throw new AssertionError("Esc kept the help open");
		clickButton(context, "Your numbers");
		context.waitTicks(10);
		context.takeScreenshot("guide-numbers-scale" + scale);
		typeNumber(context, scale);
		if (scale == 2) {
			numberShots(context, scale);
		} else {
			hover(context, label("Shafts of your spawn gem"), "spawn gem");
			shot(context, "guide-numbers-scrolled-scale" + scale);
		}
		clickButton(context, "Shafts");
		context.waitTicks(5);
		click(context, label("Your last…"), "past row");
		context.waitTicks(10);
		context.takeScreenshot("guide-past-scale" + scale);
		hover(context, label("Off by"), "Off by");
		shot(context, "guide-past-off-scale" + scale);
		hover(context, label("You made"), "You made");
		shot(context, "guide-past-made-scale" + scale);
		clickButton(context, "Shafts");
		context.waitTicks(5);
		if (scale == 2) {
			greyShots(context);
			leftOutShots(context);
			mixedShots(context);
		}
		stateShots(context, scale);
		if (has(context, button("Reset all"))) throw new AssertionError("Reset all outside Your numbers");
		CalculatorSettings before = context.computeOnClient(mc -> Surveyor.SETTINGS.get().calculator());
		clickButton(context, "Your numbers");
		context.waitTicks(5);
		clickButton(context, "Reset all");
		context.waitTicks(5);
		context.takeScreenshot("guide-reset-scale" + scale);
		clickButton(context, "Really?");
		context.waitTicks(20);
		if (typed(context, "setup") || has(context, button("Reset all"))) throw new AssertionError("Reset all left a typed number");
		shot(context, "guide-reset-done-scale" + scale);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(before)));
		clickButton(context, "Shafts");
		context.waitTicks(20);
	}

	private static void numberShots(ClientGameTestContext context, int scale) {
		hover(context, numberUndo("Average spawn"), "spawn undo");
		context.waitTicks(5);
		context.takeScreenshot("guide-undo-mark-scale" + scale);
		hover(context, button("Reset all"), "Reset all");
		shot(context, "guide-reset-tip-scale" + scale);
		averageSpawnShots(context, scale);
		click(context, numberBox("Setup"), "setup box");
		context.getInput().pressKey(GLFW.GLFW_KEY_END);
		backspace(context, 12);
		context.getInput().typeChars("1.5 mil");
		context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		context.waitTicks(10);
		hoverLabel(context, "Setup");
		context.waitTicks(5);
		context.takeScreenshot("guide-unread-scale" + scale);
		click(context, numberBox("Setup"), "setup box");
		context.getInput().pressKey(GLFW.GLFW_KEY_END);
		backspace(context, 12);
		context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		context.waitTicks(10);
		hoverLabel(context, "Gems per block");
		context.waitTicks(5);
		context.takeScreenshot("guide-number-scale" + scale);
		hoverLabel(context, "Shafts of your spawn gem");
		context.waitTicks(5);
		context.takeScreenshot("guide-spawn-gem-scale" + scale);
		hoverLabel(context, "Back after mining");
		context.waitTicks(5);
		context.takeScreenshot("guide-back-mined-scale" + scale);
		hoverLabel(context, "Pristine per corpse");
		context.waitTicks(5);
		context.takeScreenshot("guide-pristine-per-corpse-scale" + scale);
		clickButton(context, "Peridot ▾");
		context.waitTicks(5);
		hover(context, inList("Jade"), "Jade");
		shot(context, "guide-gem-list-scale" + scale);
		click(context, inList("Jade"), "Jade");
		context.waitTicks(20);
		hoverLabel(context, "Shafts of your spawn gem");
		context.waitTicks(5);
		context.takeScreenshot("guide-gem-picked-scale" + scale);
		clickButton(context, "Jade ▾");
		context.waitTicks(5);
		click(context, inList("Tracked"), "Tracked");
		context.waitTicks(20);
		hoverLabel(context, "Freeze after");
		context.waitTicks(5);
		context.takeScreenshot("guide-campfire-adds-scale" + scale);
		hoverLabel(context, "Freeze after");
		context.waitTicks(5);
		context.takeScreenshot("guide-freeze-after-scale" + scale);
		hoverLabel(context, "Ticks on Topaz");
		context.waitTicks(5);
		context.takeScreenshot("guide-open-ticks-scale" + scale);
		parkCursor(context);
	}

	private static Finder numberBox(String name) {
		return child(sibling(label(name), 1), -1);
	}

	private static Finder numberUndo(String name) {
		return child(sibling(label(name), 1), 0);
	}

	private static void typeNumber(ClientGameTestContext context, int scale) {
		click(context, numberBox("Boost time"), "boost box");
		context.getInput().pressKey(GLFW.GLFW_KEY_END);
		backspace(context, 12);
		context.getInput().typeChars("30");
		shot(context, "guide-number-typing-scale" + scale);
		context.getInput().pressKey(GLFW.GLFW_KEY_TAB);
		context.waitTicks(5);
		context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		context.waitTicks(20);
		if (!typed(context, "boost")) throw new AssertionError("The typed number is gone");
		shot(context, "guide-number-typed-scale" + scale);
		click(context, numberUndo("Boost time"), "boost undo");
		context.waitTicks(20);
		if (typed(context, "boost")) throw new AssertionError("Undo kept the number");
	}

	private static Finder layoutBox(String layout, int column) {
		return child(sibling(label(layout), 1 + column), -1);
	}

	private static void pickShots(ClientGameTestContext context, int scale) {
		clickCell(context, "Peridot", 2);
		context.takeScreenshot("guide-picked-scale" + scale);
		for (String[] row : new String[][] {{"Gems", "gems"}, {"Leaving instead", "away"}, {"Gain over leaving", "gain"}, {"Ticks a block", "ticks"}}) {
			if (scale != 2 && !row[1].equals("gain")) continue;
			hover(context, label(row[0]), row[0]);
			shot(context, "guide-picked-" + row[1] + "-scale" + scale);
		}
		click(context, label("This shaft"), "This shaft heading");
		context.waitTicks(5);
		if (!has(context, label("Peridot with 2 Lapis"))) throw new AssertionError("A click on the panel picked a cell");
		hover(context, layoutBox("Peridot 2", 1), "Peridot 2 efficiency");
		shot(context, "guide-layout-tip-scale" + scale);
		hover(context, layoutBox("Crystal", 2), "crystal route");
		shot(context, "guide-layout-crystal-tip-scale" + scale);
		click(context, layoutBox("Peridot 2", 1), "Peridot 2 efficiency");
		context.getInput().pressKey(GLFW.GLFW_KEY_END);
		backspace(context, 12);
		context.getInput().typeChars("70");
		shot(context, "guide-layout-typing-scale" + scale);
		context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		context.waitTicks(20);
		context.takeScreenshot("guide-layout-typed-scale" + scale);
		if (!typed(context, "efficiency_PERI_2")) throw new AssertionError("The typed layout number is gone");
		click(context, layoutBox("Crystal", 2), "crystal route");
		context.getInput().pressKey(GLFW.GLFW_KEY_END);
		backspace(context, 12);
		context.getInput().typeChars("lots");
		context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		context.waitTicks(10);
		hover(context, layoutBox("Crystal", 2), "crystal route");
		shot(context, "guide-layout-unread-scale" + scale);
		click(context, child(sibling(label("Crystal"), 3), 0), "crystal undo");
		context.waitTicks(10);
		click(context, child(sibling(label("Peridot 2"), 2), 0), "Peridot 2 undo");
		context.waitTicks(20);
		if (typed(context, "efficiency_PERI_2")) throw new AssertionError("Undo kept the layout number");
		clickCell(context, "Opal", 0);
		context.takeScreenshot("guide-picked-skip-scale" + scale);
		click(context, label("Jasper"), "Jasper row");
		context.waitTicks(5);
		if (!has(context, label("Jasper with 0 Lapis"))) throw new AssertionError("A click on a name didnt pick its row");
		if (scale == 2) return;
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(5);
		if (has(context, label("This shaft"))) throw new AssertionError("Esc kept the picked cell open");
		if (!has(context, label("Mine from"))) throw new AssertionError("Esc left the Calculator");
	}

	private static boolean typed(ClientGameTestContext context, String key) {
		return context.computeOnClient(mc -> Surveyor.SETTINGS.get().calculator().typed().containsKey(key));
	}

	private static void checksShots(ClientGameTestContext context, int scale) {
		List<JournalEntry> before = context.computeOnClient(mc -> Surveyor.JOURNAL.entries());
		List<MiningEntry> tunnels = context.computeOnClient(mc -> List.copyOf(shownMining()));
		CalculatorSettings settings = context.computeOnClient(mc -> Surveyor.SETTINGS.get().calculator());
		long session = before.getLast().enteredAt() + 86_400_000L;
		List<JournalEntry> shafts = new ArrayList<>(before);
		List<MiningEntry> mining = new ArrayList<>(tunnels);
		for (int i = 1; i <= 6; i++) {
			long at = session + i * 140_000L;
			shafts.add(moved(before.getLast(), session, at));
			mining.add(new MiningEntry(1, session, at - 1_000, Map.of("Flawed Peridot Gemstone", i == 6 ? 65_000L : 4_000L), false, Map.of()));
		}
		context.runOnClient(mc -> {
			shownMining().clear();
			shownMining().addAll(mining);
			journalList("entries").addAll(shafts.subList(before.size(), shafts.size()));
			showShafts(shafts);
		});
		context.waitTicks(40);
		toTop(context);
		parkCursor(context);
		shot(context, "guide-checks-flagged-scale" + scale);
		if (!has(context, label("Without…"))) {
			skip("guide-checks-scale" + scale);
		} else {
			click(context, label("Without…"), "without row");
			shot(context, "guide-checks-preview-scale" + scale);
			hoverCell(context, "Peridot", 2);
			shot(context, "guide-checks-preview-tip-scale" + scale);
			clickButton(context, "Your numbers");
			shot(context, "guide-checks-preview-numbers-scale" + scale);
			clickButton(context, "Shafts");
			context.waitTicks(5);
			parkCursor(context);
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitTicks(5);
			if (has(context, button("Leave out of calculator"))) throw new AssertionError("Esc kept the preview open");
			click(context, label("Without…"), "without row");
			context.waitTicks(5);
			clickButton(context, "Leave out of calculator");
			context.waitTicks(40);
			shot(context, "guide-checks-left-out-scale" + scale);
			if (scale == 2) {
				clickButton(context, "Your numbers");
				context.waitTicks(5);
				hover(context, button("Reset all"), "Reset all");
				shot(context, "guide-checks-reset-tip-scale2");
				clickButton(context, "Shafts");
				context.waitTicks(5);
			}
			click(context, label("1 session left out"), "left out row");
			shot(context, "guide-checks-list-scale" + scale);
			List<Long> mined = before.stream().filter(Learner::mined).map(JournalEntry::enteredAt).toList();
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator()
					.withLeftOut(s.calculator().leftOutOrNone().withShaft(mined.getLast()).withShaft(mined.get(mined.size() - 2))))));
			context.waitTicks(40);
			shot(context, "guide-checks-list-more-scale" + scale);
			clickButton(context, "Put back");
			context.waitTicks(40);
			clickButton(context, "Back");
			shot(context, "guide-checks-put-back-scale" + scale);
			if (!has(context, label("2 shafts left out"))) throw new AssertionError("Put back left the session out");
		}
		context.runOnClient(mc -> {
			Surveyor.SETTINGS.change(s -> s.withCalculator(settings));
			shownMining().clear();
			shownMining().addAll(tunnels);
			journalList("entries").removeAll(shafts.subList(before.size(), shafts.size()));
			showShafts(before);
		});
		context.waitTicks(40);
	}

	private static JournalEntry moved(JournalEntry entry, long session, long at) {
		Gson gson = new Gson();
		JsonObject json = gson.toJsonTree(entry).getAsJsonObject();
		json.addProperty("sessionId", session);
		json.addProperty("enteredAt", at);
		return gson.fromJson(json, JournalEntry.class);
	}

	private static List<MiningEntry> shownMining() {
		return journalList("shownMining");
	}

	@SuppressWarnings("unchecked")
	private static <T> List<T> journalList(String name) {
		try {
			Field list = JournalRun.class.getDeclaredField(name);
			list.setAccessible(true);
			return (List<T>) list.get(Surveyor.JOURNAL);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void stateShots(ClientGameTestContext context, int scale) {
		MoneySettings money = context.computeOnClient(mc -> Surveyor.SETTINGS.get().money());
		CalculatorSettings before = context.computeOnClient(mc -> Surveyor.SETTINGS.get().calculator());
		List<JournalEntry> shafts = context.computeOnClient(mc -> Surveyor.JOURNAL.entries());
		toTop(context);
		parkCursor(context);
		if (scale != 2) {
			context.runOnClient(mc -> LiveGuide.range(StatsRange.LAST_7_DAYS));
			context.waitTicks(20);
			shot(context, "guide-grey-scale" + scale);
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(before.withTyped(NumberId.TICKS_4000.key(), 0.0))));
			context.waitTicks(20);
			shot(context, "guide-failed-scale" + scale);
		}
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(before).withMoney(money.withOwnMetal(MoneySettings.OwnMetal.DONT_COUNT).withCampfires(MoneySettings.OwnMetal.DONT_COUNT))));
		context.waitTicks(20);
		shot(context, "guide-campfire-column-scale" + scale);
		clickCell(context, "Peridot", 2);
		shot(context, "guide-campfire-column-picked-scale" + scale);
		if (scale != 2) {
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitTicks(5);
		}
		JournalEntry mined = shafts.stream().filter(Learner::mined).toList().getLast();
		context.runOnClient(mc -> {
			Surveyor.SETTINGS.change(s -> s.withMoney(money));
			showShafts(shafts.stream().filter(e -> e == mined || !Learner.mined(e)).toList());
		});
		context.waitTicks(20);
		shot(context, "guide-one-shaft-scale" + scale);
		Object book = context.computeOnClient(mc -> setBook(PriceBook.EMPTY));
		context.runOnClient(mc -> showShafts(shafts));
		context.waitTicks(20);
		shot(context, "guide-no-prices-scale" + scale);
		context.runOnClient(mc -> {
			setBook(book);
			showShafts(shafts);
		});
		context.waitTicks(20);
	}

	private static Object setBook(Object book) {
		try {
			Field feed = LiveMoney.class.getDeclaredField("feed");
			feed.setAccessible(true);
			Object live = feed.get(Surveyor.MONEY);
			Field field = live.getClass().getDeclaredField("book");
			field.setAccessible(true);
			Object was = field.get(live);
			field.set(live, book);
			return was;
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void greyShots(ClientGameTestContext context) {
		CalculatorSettings before = context.computeOnClient(mc -> Surveyor.SETTINGS.get().calculator());
		toTop(context);
		parkCursor(context);
		context.runOnClient(mc -> LiveGuide.range(StatsRange.LAST_7_DAYS));
		context.waitTicks(20);
		context.takeScreenshot("guide-grey-scale2");
		clickCell(context, "Peridot", 2);
		context.takeScreenshot("guide-grey-cell-scale2");
		hoverLabel(context, "Green shafts");
		context.waitTicks(5);
		context.takeScreenshot("guide-grey-leaving-scale2");
		hoverLabel(context, STARTING);
		context.waitTicks(5);
		context.takeScreenshot("guide-grey-tip-scale2");
		parkCursor(context);
		greyMath(context, "math-grey");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(before.withTyped(NumberId.TICKS_4000.key(), 0.0))));
		context.waitTicks(20);
		context.takeScreenshot("guide-failed-scale2");
		greyMath(context, "math-failed");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCalculator(before)));
		context.waitTicks(20);
		context.takeScreenshot("guide-after-failed-scale2");
	}

	private static void greyMath(ClientGameTestContext context, String name) {
		clickButton(context, "Math");
		parkCursor(context);
		context.waitTicks(10);
		context.takeScreenshot(name + "-scale2");
		clickLabel(context, "In a shaft");
		parkCursor(context);
		shot(context, name + "-live-scale2");
		clickButton(context, "Done");
		parkCursor(context);
		context.waitTicks(10);
	}

	private static void leftOutShots(ClientGameTestContext context) {
		List<JournalEntry> before = context.computeOnClient(mc -> Surveyor.JOURNAL.entries());
		context.runOnClient(mc -> showShafts(before.stream().map(e -> Learner.mined(e) ? broken(e) : e).toList()));
		context.waitTicks(20);
		toTop(context);
		clickCell(context, "Peridot", 2);
		clickButton(context, "Your numbers");
		context.waitTicks(5);
		hoverLabel(context, "Pristine");
		context.waitTicks(5);
		context.takeScreenshot("guide-left-out-scale2");
		clickButton(context, "Shafts");
		context.waitTicks(5);
		hover(context, layoutBox("Peridot 2", 1), "Peridot 2 efficiency");
		context.waitTicks(5);
		context.takeScreenshot("guide-left-out-layout-scale2");
		context.setScreen(() -> new SettingsScreen(null));
		context.waitTicks(10);
		clickLabel(context, "Bug reports");
		context.waitTicks(10);
		context.takeScreenshot("guide-left-out-check-scale2");
		context.runOnClient(mc -> showShafts(before));
		openJournal(context);
		clickCalculator(context);
		context.waitTicks(20);
	}

	private static void mixedShots(ClientGameTestContext context) {
		List<JournalEntry> before = context.computeOnClient(mc -> Surveyor.JOURNAL.entries());
		context.runOnClient(mc -> showShafts(before.subList(before.size() - 8, before.size())));
		context.waitTicks(20);
		clickButton(context, "Your numbers");
		context.waitTicks(5);
		hoverLabel(context, "Time per skip");
		shot(context, "guide-mixed-skip-scale2");
		Fiesta.State now = context.computeOnClient(mc -> Surveyor.fiestaState());
		if (now == null) {
			skip("guide-mixed-state-scale2");
		} else {
			JournalEntry newest = before.stream().filter(Learner::mined).toList().getLast();
			boolean on = now != Fiesta.State.NONE;
			context.runOnClient(mc -> showShafts(before.stream().map(e -> duringFiesta(e, e.enteredAt() >= newest.enteredAt() == on)).toList()));
			context.waitTicks(20);
			hoverLabel(context, "Gems per block");
			shot(context, "guide-mixed-state-scale2");
			hoverLabel(context, "Coins per spawn");
			shot(context, "guide-mixed-coins-scale2");
			clickButton(context, "Shafts");
			context.waitTicks(5);
			clickButton(context, "Math");
			context.waitTicks(10);
			clickLabel(context, "Your numbers");
			parkCursor(context);
			shot(context, "math-mixed-scale2");
			clickButton(context, "Done");
			context.waitTicks(10);
		}
		fiestaDropShots(context, before);
		clickButton(context, "Shafts");
		parkCursor(context);
		context.runOnClient(mc -> showShafts(before));
		context.waitTicks(20);
	}

	private static void fiestaDropShots(ClientGameTestContext context, List<JournalEntry> before) {
		JournalEntry mined = before.stream().filter(Learner::mined).toList().getLast();
		Object[] election = context.computeOnClient(mc -> setElection(true, System.currentTimeMillis()));
		for (int own : new int[] {2, 6}) {
			List<JournalEntry> shafts = new ArrayList<>(before.stream().map(e -> duringFiesta(e, false)).toList());
			int[] glossy = {2, 0, 1, 4, 0, 0, 3};
			for (int i = 0; i <= own; i++) shafts.add(glossyShaft(mined, before.getLast().enteredAt() + (i + 1) * 1_200_000L, i == 0, glossy[i]));
			context.runOnClient(mc -> showShafts(shafts));
			context.waitTicks(20);
			clickButton(context, "Your numbers");
			context.waitTicks(5);
			hoverLabel(context, "Other drops a minute");
			shot(context, "guide-fiesta-drops-" + own + "-scale2");
			clickButton(context, "Shafts");
			context.waitTicks(5);
			clickButton(context, "Math");
			context.waitTicks(10);
			clickLabel(context, "Your numbers");
			parkCursor(context);
			shot(context, "math-fiesta-drops-" + own + "-scale2");
			clickButton(context, "Done");
			context.waitTicks(10);
		}
		context.runOnClient(mc -> setElection((Boolean) election[0], (Long) election[1]));
	}

	private static Object[] setElection(Boolean on, long at) {
		try {
			Field fiesta = JournalRun.class.getDeclaredField("fiesta");
			Field election = Fiesta.class.getDeclaredField("election");
			Field electionAt = Fiesta.class.getDeclaredField("electionAt");
			for (Field field : List.of(fiesta, election, electionAt)) field.setAccessible(true);
			Object live = fiesta.get(Surveyor.JOURNAL);
			Object[] was = {election.get(live), electionAt.get(live)};
			election.set(live, on);
			electionAt.set(live, at);
			return was;
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static JournalEntry glossyShaft(JournalEntry entry, long at, boolean flask, int glossy) {
		Gson gson = new Gson();
		JsonObject json = gson.toJsonTree(entry.withFiesta(true, flask ? entry.durationMillis() : 0)).getAsJsonObject();
		JsonObject drops = new JsonObject();
		drops.addProperty("Glossy Gemstone", glossy);
		json.add("otherDrops", drops);
		json.addProperty("enteredAt", at);
		return gson.fromJson(json, JournalEntry.class);
	}

	private static JournalEntry duringFiesta(JournalEntry entry, boolean fiesta) {
		Gson gson = new Gson();
		JsonObject json = gson.toJsonTree(entry).getAsJsonObject();
		json.addProperty("fiesta", fiesta);
		return gson.fromJson(json, JournalEntry.class);
	}

	private static JournalEntry broken(JournalEntry entry) {
		Gson gson = new Gson();
		JsonObject json = gson.toJsonTree(entry).getAsJsonObject();
		json.remove("sacksRemoved");
		JsonObject gems = json.getAsJsonObject("gems");
		gems.addProperty("rough", 17_000);
		gems.addProperty("flawed", 83_000);
		gems.addProperty("tailRough", 0);
		gems.addProperty("tailFlawed", 0);
		JsonObject mining = json.getAsJsonObject("mining");
		mining.addProperty("blocks", 2 * mining.get("blocks").getAsInt());
		return gson.fromJson(json, JournalEntry.class);
	}

	@SuppressWarnings("unchecked")
	private static void showShafts(List<JournalEntry> entries) {
		try {
			Field shown = JournalRun.class.getDeclaredField("shown");
			shown.setAccessible(true);
			List<JournalEntry> list = (List<JournalEntry>) shown.get(Surveyor.JOURNAL);
			list.clear();
			list.addAll(entries);
			Field views = JournalRun.class.getDeclaredField("views");
			views.setAccessible(true);
			views.setInt(Surveyor.JOURNAL, views.getInt(Surveyor.JOURNAL) + 1);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void settingsShots(ClientGameTestContext context, int scale) {
		context.setScreen(() -> new SettingsScreen(null));
		context.waitTicks(10);
		context.takeScreenshot("settings-scale" + scale);
		for (String[] cat : new String[][]{{"In a shaft", "shaft"}, {"Mining", "mining"}, {"Journal", "journal"}, {"Badges", "badges"}, {"Bug reports", "dev"}}) {
			clickLabel(context, cat[0]);
			context.waitTicks(10);
			context.takeScreenshot("settings-" + cat[1] + "-scale" + scale);
		}
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMining(s.mining().withCountdownAlert(true))));
		clickLabel(context, "Mining");
		context.waitTicks(10);
		hoverLabel(context, "Ability countdown");
		shot(context, "settings-countdown-scale" + scale);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMining(s.mining().withCountdownAlert(false))));
		clickLabel(context, "In a shaft");
		context.waitTicks(10);
		hoverLabel(context, "Shaft summary");
		shot(context, "settings-row-hover-scale" + scale);
		if (scale > 2) {
			openDrop(context, "Shaft summary");
			hover(context, inList("Toast"), "Toast option");
			shot(context, "settings-option-tip-scale" + scale);
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitTicks(5);
		}
		parkCursor(context);
		perItemShots(context, scale);
	}

	private static void perItemShots(ClientGameTestContext context, int scale) {
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withItemRules(ItemRules.NONE).withIronman(false))));
		clickLabel(context, "Coins");
		context.waitTicks(10);
		click(context, button("Edit"), "Per item Edit");
		context.waitTicks(10);
		if (!context.computeOnClient(mc -> mc.gui.screen() instanceof PerItemScreen)) throw new AssertionError("Edit didnt open the panel");
		shot(context, "per-item-scale" + scale);
		Finder part = up(label("Mined gems…"), 3);
		if (!has(context, part)) {
			skip("per-item-open-scale" + scale + " (no mined gems)");
			context.setScreen(() -> null);
			return;
		}
		click(context, child(child(part, 0), 0), "fold Mined gems");
		context.waitTicks(5);
		clickChip(context, child(part, 1), 1);
		clickChip(context, child(sibling(part, 1), 1), 2);
		click(context, child(sibling(part, 2), -1), "2nd gem switch");
		click(context, child(up(label("Glossy Gemstones"), 3), -1), "Glossy switch");
		context.waitTicks(5);
		ItemRules rules = context.computeOnClient(mc -> Surveyor.SETTINGS.get().money().rules());
		if (rules.get(ItemRules.part(ShaftValue.Part.MINED)).sell() != ItemRules.Sell.SELL_OFFER || rules.rules().size() != 4
				|| !Boolean.FALSE.equals(rules.get(ItemRules.part(ShaftValue.Part.GLOSSY)).count())) {
			throw new AssertionError("Panel clicks gave " + rules.rules());
		}
		shot(context, "per-item-open-scale" + scale);
		hover(context, child(child(sibling(part, 1), 0), 0), "1st gem name");
		shot(context, "per-item-hover-scale" + scale);
		parkCursor(context);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withIronman(true))));
		context.waitTicks(5);
		shot(context, "per-item-ironman-scale" + scale);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withIronman(false))));
		context.waitTicks(5);
		if (scale == 2) {
			clickButton(context, "Done");
			context.waitTicks(10);
			hover(context, label("Per item"), "Per item row");
			shot(context, "settings-per-item-help-scale2");
			parkCursor(context);
			click(context, button("Edit"), "Per item Edit");
			context.waitTicks(10);
		}
		clickButton(context, "Reset all");
		context.waitTicks(5);
		if (!context.computeOnClient(mc -> Surveyor.SETTINGS.get().money().rules().isEmpty())) throw new AssertionError("Reset all left rules");
		context.setScreen(() -> null);
	}

	private static void clickChip(ClientGameTestContext context, Finder chips, int i) {
		reveal(context, chips, "chips");
		double[] at = context.computeOnClient(mc -> {
			UIComponent c = need(mc, chips, "chips");
			int scale = mc.getWindow().getGuiScale();
			return new double[]{(c.x() + c.width() * (i + 0.5) / 4) * scale, (c.y() + c.height() / 2.0) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		parkCursor(context);
		context.waitTicks(3);
	}

	private static void looksShots(ClientGameTestContext context, TestSingleplayerContext world, int scale) {
		LiveLooks.today = () -> CHRISTMAS;
		sidebar(world);
		Map<String, Boolean> elsewhere = new HashMap<>();
		context.runOnClient(mc -> {
			HudLayout layout = Surveyor.HUD.layout();
			layout.boxes.forEach(box -> {
				elsewhere.put(box.id, box.showElsewhere);
				box.showElsewhere = true;
			});
			Surveyor.HUD.setLayout(layout);
		});
		context.setScreen(() -> null);
		for (LooksSettings.Style style : LooksSettings.Style.values()) {
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withLooks(s.looks().withStyle(style))));
			context.waitTicks(20);
			context.takeScreenshot("looks-" + style.name().toLowerCase(Locale.ROOT) + "-scale" + scale);
		}
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withLooks(s.looks().withLook(LooksSettings.Look.OFF))));
		context.waitTicks(20);
		context.takeScreenshot("looks-off-scale" + scale);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withLooks(LooksSettings.DEFAULTS)));
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		context.takeScreenshot("looks-editor-scale" + scale);
		context.setScreen(() -> new SettingsScreen(null));
		context.waitTicks(10);
		clickLabel(context, "Looks");
		context.waitTicks(10);
		context.takeScreenshot("looks-settings-scale" + scale);
		hoverLabel(context, "Snowman moves");
		shot(context, "looks-help-scale" + scale);
		parkCursor(context);
		openDrop(context, "Colour");
		shot(context, "looks-colour-drop-scale" + scale);
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(5);
		context.setScreen(() -> null);
		context.runOnClient(mc -> {
			HudLayout layout = Surveyor.HUD.layout();
			layout.boxes.forEach(box -> box.showElsewhere = elsewhere.getOrDefault(box.id, box.showElsewhere));
			Surveyor.HUD.setLayout(layout);
		});
		world.getServer().runCommand("scoreboard objectives setdisplay sidebar");
		LiveLooks.today = () -> NOT_DECEMBER;
	}

	private static void sidebar(TestSingleplayerContext world) {
		world.getServer().runCommand("scoreboard objectives add sv dummy \"SKYBLOCK\"");
		world.getServer().runCommand("scoreboard objectives setdisplay sidebar sv");
		String[] lines = { "Glacite_Mineshafts", "Purse:_58,213,004", "Bits:_1,204", "Cold:_-12", "Corpses:_2", "www.hypixel.net" };
		for (int i = 0; i < lines.length; i++) {
			world.getServer().runCommand("scoreboard players set " + lines[i] + " sv " + (lines.length - i));
		}
	}

	private static void hudShots(ClientGameTestContext context, int scale) {
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		context.takeScreenshot("hud-editor-scale" + scale);
		placeShots(context, "hud-editor", scale);
		clickButton(context, "?");
		context.waitTicks(5);
		context.takeScreenshot("hud-help-scale" + scale);
		double[] card = helpCard(context);
		if (card[4] > 0) {
			context.getInput().setCursorPos(card[0], card[1]);
			context.getInput().scroll(-60);
			context.waitTicks(5);
			parkCursor(context);
			context.waitTicks(3);
			context.takeScreenshot("hud-help-end-scale" + scale);
		}
		clickButton(context, "?");
		context.waitTicks(5);
		clickButton(context, "+ Preset");
		context.waitTicks(5);
		context.takeScreenshot("hud-preset-scale" + scale);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(5);
		clickBox(context, "spawn");
		context.waitTicks(10);
		context.takeScreenshot("hud-edit-box-scale" + scale);
		click(context, sibling(up(label("Lines (…"), 1), 1), "first line");
		context.waitTicks(10);
		context.takeScreenshot("hud-line-page-scale" + scale);
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(10);
		clickButton(context, "+ Add line");
		context.waitTicks(10);
		context.takeScreenshot("hud-add-line-scale" + scale);
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(10);
		abilityLineShot(context, scale);
		titleShots(context, scale);
	}

	private static void abilityLineShot(ClientGameTestContext context, int scale) {
		HudLayout.Line ability = new HudLayout.Line(HudValue.PICKAXE_ABILITY);
		ability.labelColor = "b";
		context.runOnClient(mc -> Surveyor.HUD.layout().boxes.getFirst().lines.add(ability));
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		context.takeScreenshot("hud-ability-line-scale" + scale);
		context.runOnClient(mc -> Surveyor.HUD.layout().boxes.getFirst().lines.remove(ability));
		context.setScreen(() -> null);
		context.waitTicks(2);
	}

	private static void titleShots(ClientGameTestContext context, int scale) {
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		double[] from = boxCenter(context, HudLayout.ALERTS_ID);
		context.getInput().setCursorPos(from[0], from[1]);
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		double[] to = {from[0] * 0.6, from[1] * 0.45};
		context.getInput().setCursorPos((from[0] + to[0]) / 2, (from[1] + to[1]) / 2);
		context.waitTicks(2);
		context.getInput().setCursorPos(to[0], to[1]);
		context.waitTicks(2);
		context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.getInput().scroll(-3);
		context.waitTicks(5);
		parkCursor(context);
		context.waitTicks(5);
		context.takeScreenshot("hud-titles-moved-scale" + scale);
		HudLayout.Box moved = context.computeOnClient(mc -> Surveyor.HUD.layout().alerts);
		if (moved == null || Math.abs(moved.scale - 0.7f) > 0.01f) throw new AssertionError("Alert spot not moved + sized: " + moved);
		if (context.computeOnClient(mc -> Surveyor.HUD.layout().entryTitle) != null) throw new AssertionError("Entry title moved too");
		context.setScreen(() -> null);
		context.runOnClient(mc -> Surveyor.ABILITY.showReady());
		context.waitTicks(10);
		context.takeScreenshot("alert-moved-scale" + scale);
		context.runOnClient(mc -> {
			Surveyor.HUD.layout().alerts = null;
			Surveyor.HUD.save();
		});
		context.waitTicks(2);
	}

	private static void checkShots(ClientGameTestContext context) {
		if (context.computeOnClient(mc -> findLabel(root(mc), "Prices") != null)) {
			hoverLabel(context, "Prices");
			shot(context, "settings-checks-help-scale2");
		} else {
			skip("settings-checks-help (Prices is fine)");
		}
		for (int n = 1; n <= 12; n++) {
			String fine = n + " fine…";
			if (context.computeOnClient(mc -> findLabel(root(mc), fine) != null)) {
				clickLabel(context, fine);
				context.waitTicks(10);
				shot(context, "settings-checks-open-scale2");
				clickLabel(context, "Show less");
				context.waitTicks(10);
				return;
			}
		}
		skip("checks: no fine row");
	}

	private static void crashShots(ClientGameTestContext context) {
		setScale(context, 2);
		context.setScreen(() -> null);
		context.runOnClient(mc -> Guard.run("shots test", () -> {
			throw new IllegalStateException("test");
		}));
		context.waitTicks(10);
		shot(context, "error-notice-chat");
		Path file = Path.of("crash-reports", "crash-2026-12-04_10.00.00-client.txt");
		context.runOnClient(mc -> Surveyor.lastCrash = new CrashPickup.Crash(file, true, "Ticking screen",
				List.of("java.lang.IllegalStateException: boom", "at net.minecraft.client.Minecraft.tick(Minecraft.java:3)")));
		context.setScreen(() -> new SettingsScreen(null));
		context.waitTicks(10);
		clickLabel(context, "Bug reports");
		context.waitTicks(10);
		parkCursor(context);
		shot(context, "settings-crash-scale2");
		context.runOnClient(mc -> Surveyor.lastCrash = null);
		context.setScreen(() -> null);
	}

	private static void howtoShots(ClientGameTestContext context) {
		List<String> cursor = new ArrayList<>();
		setScale(context, 4);
		context.setScreen(() -> null);
		context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		context.setScreen(() -> new ChatScreen("", false));
		context.waitTicks(5);
		shot(context, "howto-chat-0");
		String command = "/sv bug";
		for (int i = 0; i < command.length(); i++) {
			context.getInput().typeChars(String.valueOf(command.charAt(i)));
			shot(context, "howto-chat-" + (i + 1));
		}
		context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		context.waitTicks(60);
		parkCursor(context);
		shot(context, "howto-report");
		cursor.add("howto-report-chip " + howtoAt(context, label -> findLabel(label, "Wrong number")));
		hoverLabel(context, "Wrong number");
		shot(context, "howto-report-chip");
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(60);
		shot(context, "howto-picked");
		parkCursor(context);
		shot(context, "howto-picked-plain");
		double[] save = context.computeOnClient(mc -> {
			ButtonComponent button = find(root(mc), "Save report");
			int scale = mc.getWindow().getGuiScale();
			return new double[]{(button.x() + button.width() / 2.0) * scale, (button.y() + button.height() / 2.0) * scale};
		});
		context.getInput().setCursorPos(save[0], save[1]);
		cursor.add("howto-save " + (int) save[0] + " " + (int) save[1]);
		shot(context, "howto-save");
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(60);
		shot(context, "howto-saved");
		parkCursor(context);
		try {
			java.nio.file.Path out = java.nio.file.Path.of("screenshots", "howto-cursor.txt");
			java.nio.file.Files.createDirectories(out.getParent());
			java.nio.file.Files.write(out, cursor);
		} catch (java.io.IOException e) {
			throw new AssertionError("Couldnt save the cursor spots", e);
		}
		context.setScreen(() -> null);
	}

	private static String howtoAt(ClientGameTestContext context, java.util.function.Function<UIComponent, LabelComponent> finder) {
		return context.computeOnClient(mc -> {
			LabelComponent label = finder.apply(root(mc));
			int scale = mc.getWindow().getGuiScale();
			return (int) ((label.x() + 4) * scale) + " " + (int) ((label.y() + label.height() / 2.0) * scale);
		});
	}

	private static void reportText(ClientGameTestContext context) {
		context.runOnClient(mc -> mc.keyboardHandler.setClipboard(""));
		for (int scale : SCALES) {
			setScale(context, scale);
			context.setScreen(() -> new SettingsScreen(null));
			context.waitTicks(10);
			clickLabel(context, "Bug reports");
			context.waitTicks(10);
			if (scale == 2) checkShots(context);
			reveal(context, button("Make a report"), "Make a report");
			clickButton(context, "Make a report");
			context.waitTicks(40);
			parkCursor(context);
			shot(context, "report-scale" + scale);
			if (scale == 2) {
				clickLabel(context, "Wrong number");
				click(context, first(TextBoxComponent.class), "report note");
				context.getInput().typeChars("coins / h looks low");
				clickLabel(context, "PC");
				context.waitTicks(40);
				parkCursor(context);
				shot(context, "report-picked-scale2");
				clickButton(context, "Close");
				context.waitTicks(5);
				parkCursor(context);
				shot(context, "report-not-sent-scale2");
			}
			clickButton(context, "Copy text");
			for (int i = 0; i < 100 && context.computeOnClient(mc -> mc.keyboardHandler.getClipboard()).isEmpty(); i++) context.waitTicks(2);
			context.waitTicks(20);
			parkCursor(context);
			shot(context, "report-copied-scale" + scale);
			if (scale == 2) {
				String copied = context.computeOnClient(mc -> mc.keyboardHandler.getClipboard());
				try {
					java.nio.file.Path out = java.nio.file.Path.of("screenshots", "report.txt");
					java.nio.file.Files.createDirectories(out.getParent());
					java.nio.file.Files.writeString(out, copied);
				} catch (java.io.IOException e) {
					throw new AssertionError("Couldnt save the report", e);
				}
			}
			context.runOnClient(mc -> mc.keyboardHandler.setClipboard(""));
		}
		setScale(context, 2);
		context.setScreen(() -> null);
	}

	private static void unsureShots(ClientGameTestContext context, int scale) {
		Unsure.Cell cell = context.computeOnClient(mc -> Surveyor.GUIDE.unsure().cells().entrySet().stream()
				.sorted(Comparator.comparing(e -> e.getKey().toString())).map(Map.Entry::getKey).findFirst().orElse(null));
		if (cell == null) {
			skip("guide-unsure-scale" + scale);
			return;
		}
		String gem = GameData.defaults().gem(cell.code()).name();
		reveal(context, label(gem), gem);
		parkCursor(context);
		context.waitTicks(5);
		context.takeScreenshot("guide-unsure-mark-scale" + scale);
		hoverCell(context, gem, cell.lapis());
		context.waitTicks(5);
		context.takeScreenshot("guide-unsure-scale" + scale);
		clickCell(context, gem, cell.lapis());
		hover(context, label("Gain over leaving"), "gain row");
		shot(context, "guide-unsure-picked-scale" + scale);
		clickButton(context, "Math");
		context.waitTicks(10);
		context.takeScreenshot("math-unsure-scale" + scale);
		clickButton(context, "Done");
		context.waitTicks(10);
		closePick(context, scale);
		toTop(context);
	}

	private static void closePick(ClientGameTestContext context, int scale) {
		if (scale == 2) return;
		clickButton(context, "x");
		context.waitTicks(5);
		if (has(context, button("Math"))) throw new AssertionError("The close button kept the picked cell open");
	}

	private static void mathShots(ClientGameTestContext context, int scale) {
		clickCell(context, "Jasper", 2);
		clickButton(context, "Math");
		context.waitTicks(10);
		context.takeScreenshot("math-scale" + scale);
		clickButton(context, "Done");
		context.waitTicks(10);
		closePick(context, scale);
		clickCell(context, "Peridot", 2);
		clickButton(context, "Math");
		context.waitTicks(10);
		context.takeScreenshot("math-cell-scale" + scale);
		if (scale == 2) {
			double[] at = context.computeOnClient(mc -> {
				LabelComponent name = findLabel(root(mc), "Time away");
				if (name == null) throw new AssertionError("No Time away on " + mc.gui.screen());
				UIComponent numbers = ((ParentUIComponent) name.parent().parent()).children().get(2);
				return center(mc, ((ParentUIComponent) numbers).children().get(2));
			});
			context.getInput().setCursorPos(at[0], at[1]);
			shot(context, "math-number-scale" + scale);
			hoverLabel(context, "Time away");
			shot(context, "math-name-scale" + scale);
			parkCursor(context);
			clickLabel(context, "Best loop");
			shot(context, "math-leaving-scale" + scale);
			clickLabel(context, "Coins");
			shot(context, "math-coins-scale" + scale);
			clickLabel(context, "Key corpse");
			shot(context, "math-key-scale" + scale);
			clickLabel(context, "In a shaft");
			shot(context, "math-live-scale" + scale);
			clickLabel(context, "Your numbers");
			shot(context, "math-yours-scale" + scale);
			clickButton(context, "Copy");
			shot(context, "math-copied-scale" + scale);
			String copied = context.computeOnClient(mc -> mc.keyboardHandler.getClipboard());
			try {
				java.nio.file.Path out = java.nio.file.Path.of("screenshots", "math-copy.txt");
				java.nio.file.Files.createDirectories(out.getParent());
				java.nio.file.Files.writeString(out, copied);
			} catch (java.io.IOException e) {
				throw new AssertionError("Couldnt save the copied math", e);
			}
		} else {
			scrollIn(context, label("Shaft gain"), -12);
			shot(context, "math-scrolled-scale" + scale);
			reveal(context, label("In a shaft"), "In a shaft");
			scrollIn(context, label("In a shaft"), -6);
			shot(context, "math-live-scale" + scale);
			reveal(context, label("Your gear"), "Your gear");
			scrollIn(context, label("Your gear"), -6);
			shot(context, "math-yours-scale" + scale);
		}
		clickButton(context, "Done");
		context.waitTicks(10);
		closePick(context, scale);
	}

	private static void controlsShot(ClientGameTestContext context, String name) {
		setScale(context, 2);
		context.setScreen(() -> new KeyBindsScreen(null, Minecraft.getInstance().options));
		context.waitTicks(10);
		boolean mark = context.computeOnClient(mc -> {
			try {
				Field field = KeyBindsScreen.class.getDeclaredField("keyBindsList");
				field.setAccessible(true);
				KeyBindsList keys = (KeyBindsList) field.get(mc.gui.screen());
				keys.setScrollAmount(keys.maxScrollAmount());
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
			return Arrays.stream(mc.options.keyMappings).anyMatch(key -> key.getName().equals(MarkKey.NAME));
		});
		context.waitTicks(5);
		context.takeScreenshot(name);
		System.out.println("[shots] mark key in controls: " + mark);
	}

	private static void firstTimeShots(ClientGameTestContext context) {
		setScale(context, 2);
		context.runOnClient(mc -> {
			Gear gear = Surveyor.PROGRESSION.gear();
			long now = System.currentTimeMillis();
			gear.slot("menu.cloak", null, now);
			gear.loadoutsRead(now);
			gear.page(Gear.PETS, 1, 3, List.of(), now);
		});
		context.setScreen(JournalScreen::onProgression);
		rowsBuilt(context);
		parkCursor(context);
		context.takeScreenshot("progression-fresh-some-scale2");
		if (has(context, menuBar())) throw new AssertionError("the list shows w/ menus left to read");
		context.runOnClient(mc -> {
			Gear gear = Surveyor.PROGRESSION.gear();
			long now = System.currentTimeMillis();
			for (int page = 1; page <= 3; page++) gear.page(Gear.PETS, page, 3, List.of(), now);
			gear.page(Gear.ACCESSORIES, 1, 1, List.of(), now);
			gear.page(Gear.ATTRIBUTES, 1, 1, List.of(), now);
			gear.page(Gear.LEVELS, Gear.LEVELS_ESSENCE, 2, List.of(), now);
			gear.page(Gear.LEVELS, Gear.LEVELS_CONSUMED, 2, List.of(), now);
			gear.tree("test", true, Map.of(), true, true, now);
		});
		context.setScreen(JournalScreen::onProgression);
		rowsBuilt(context);
		parkCursor(context);
		context.takeScreenshot("progression-fresh-done-scale2");
		if (!has(context, menuBar())) throw new AssertionError("every menu read and still no list");
		if (!context.computeOnClient(mc -> Surveyor.PROGRESSION.gear().synced())) throw new AssertionError("not saved as synced");
		clickButton(context, "Overview");
		context.waitTicks(10);
	}

	private static void freshShots(ClientGameTestContext context) {
		for (int scale : SCALES) {
			setScale(context, scale);
			Surveyor.MONEY.refresh();
			context.setScreen(JournalScreen::new);
			context.waitTicks(20);
			context.takeScreenshot("journal-scale" + scale);
			clickButton(context, "Stats");
			context.waitTicks(10);
			context.takeScreenshot("stats-scale" + scale);
			clickCalculator(context);
			context.waitTicks(20);
			context.takeScreenshot("guide-fresh-scale" + scale);
			hoverLabel(context, STARTING);
			context.waitTicks(5);
			context.takeScreenshot("guide-fresh-tip-scale" + scale);
			parkCursor(context);
			if (scale == 2) {
				clickButton(context, "Your numbers");
				context.waitTicks(5);
				clickButton(context, "Tracked ▾");
				context.waitTicks(5);
				context.takeScreenshot("guide-gem-list-scale" + scale);
				click(context, inList("Peridot"), "Peridot");
				context.waitTicks(20);
				hoverLabel(context, "Shafts of your spawn gem");
				context.waitTicks(5);
				context.takeScreenshot("guide-fresh-gem-scale" + scale);
				clickButton(context, "Peridot ▾");
				context.waitTicks(5);
				click(context, inList("Tracked"), "Tracked");
				context.waitTicks(20);
				clickButton(context, "Shafts");
				parkCursor(context);
			}
			clickButton(context, "Progression");
			rowsBuilt(context);
			parkCursor(context);
			context.takeScreenshot("progression-fresh-scale" + scale);
			clickButton(context, "Overview");
			context.waitTicks(10);
		}
		firstTimeShots(context);
		for (int scale : SCALES) {
			setScale(context, scale);
			context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
			context.waitTicks(10);
			context.takeScreenshot("hud-editor-scale" + scale);
			placeShots(context, "hud-editor", scale);
		}
		setScale(context, 2);
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		clickBox(context, "spawn");
		context.waitTicks(10);
		context.takeScreenshot("hud-click-elsewhere-scale2");
		place(context, false, true);
		clickLabel(context, "HUD");
		context.waitTicks(5);
		clickBox(context, "spawn");
		context.waitTicks(10);
		context.takeScreenshot("hud-click-shaft-scale2");
		clickBox(context, "spawn");
		context.waitTicks(10);
		context.takeScreenshot("hud-click-through-scale2");
		place(context, null, null);
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		place(context, false, true);
		clickBox(context, "shaft");
		context.waitTicks(10);
		context.takeScreenshot("hud-shaft-box-scale2");
		clickButton(context, "+ Add line");
		context.waitTicks(10);
		reveal(context, label("Shaft name"), "Shaft name");
		hoverLabel(context, "Shaft name");
		context.waitTicks(5);
		context.takeScreenshot("hud-add-line-shaft-name-scale2");
		parkCursor(context);
		reveal(context, label("Pickaxe ability"), "Pickaxe ability");
		hoverLabel(context, "Pickaxe ability");
		context.waitTicks(5);
		context.takeScreenshot("hud-add-line-ability-scale2");
		clickLabel(context, "Pickaxe ability");
		context.waitTicks(10);
		parkCursor(context);
		context.takeScreenshot("hud-ability-line-scale2");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(10);
		place(context, null, null);
		context.setScreen(() -> new SettingsScreen(null));
		context.waitTicks(10);
		context.takeScreenshot("settings-scale2");
		clickLabel(context, "In a shaft");
		context.waitTicks(10);
		context.takeScreenshot("settings-shaft-scale2");
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		clickButton(context, "+ Preset");
		context.waitTicks(5);
		context.takeScreenshot("hud-preset-scale2");
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(5);
		clickBox(context, null);
		context.waitTicks(10);
		context.takeScreenshot("hud-edit-box-scale2");
	}

	private static void overviewExtras(ClientGameTestContext context, String biggest) {
		context.setScreen(JournalScreen::new);
		context.waitTicks(20);
		if (has(context, label("Lapis"))) {
			hover(context, label("Lapis"), "Lapis header");
			shot(context, "overview-header-tip-scale2");
		} else {
			skip("overview-header-tip (no Lapis column)");
		}
		maybeHover(context, label("Avg spawn"), "overview-spawn-tip-scale2");
		maybeHover(context, label("Coins / h"), "overview-coinrate-tip-scale2");
		hover(context, label(biggest), "session row");
		shot(context, "overview-row-hover-scale2");
		hover(context, sibling(label(biggest), 1), "session length");
		shot(context, "overview-length-tip-scale2");
		String day = DAY.format(Instant.ofEpochMilli(biggestSession(context).start()).atZone(ZoneId.systemDefault()));
		if (has(context, label(day))) {
			hover(context, label(day), "day row");
			shot(context, "overview-day-hover-scale2");
			hover(context, sibling(label(day), 1), "day length");
			shot(context, "overview-day-length-tip-scale2");
		} else {
			skip("overview-day-hover (no " + day + " day row)");
		}
		hover(context, button("Settings"), "Settings button");
		shot(context, "topbar-hover-scale2");
		hover(context, button("Calculator (WIP)"), "Calculator tab");
		shot(context, "topbar-calculator-tip-scale2");
		parkCursor(context);
	}

	private static void layoutShots(ClientGameTestContext context, int scale) {
		hover(context, label("Shaft"), "Shaft header");
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		parkCursor(context);
		context.waitTicks(10);
		shown(context, label("Not shown"), "layout panel after a right-click");
		context.takeScreenshot("layout-scale" + scale);

		for (String add : List.of("Exit", "Pristine")) {
			click(context, lastLabel(add), add + " row");
			context.waitTicks(5);
		}
		click(context, lastLabel("Powder"), "Powder row");
		context.waitTicks(5);
		List<String> picked = context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout().shaftList());
		if (!picked.equals(List.of("number", "shaft", "time", "spawn", "inside", "corpses", "mined", "eff", "exit", "pristine", "right", "coins"))) {
			throw new AssertionError("Layout after 3 clicks: " + picked);
		}
		context.takeScreenshot("layout-changed-scale" + scale);

		hover(context, lastLabel("Pristine"), "Pristine row");
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		double[] to = context.computeOnClient(mc -> {
			UIComponent target = need(mc, lastLabel("Corpses"), "Corpses row");
			int guiScale = mc.getWindow().getGuiScale();
			return new double[]{(target.x() + 20) * guiScale, (target.y() + 2) * guiScale};
		});
		context.getInput().setCursorPos(to[0], to[1]);
		context.waitTicks(5);
		context.takeScreenshot("layout-row-drag-scale" + scale);
		context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		parkCursor(context);
		context.waitTicks(5);
		picked = context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout().shaftList());
		if (picked.indexOf("pristine") != picked.indexOf("corpses") - 1) throw new AssertionError("Pristine not before Corpses: " + picked);
		double[] free = context.computeOnClient(mc -> {
			UIComponent coins = need(mc, label("Coins"), "Coins header");
			int guiScale = mc.getWindow().getGuiScale();
			return new double[]{(coins.x() + 1) * guiScale, (coins.y() + 4) * guiScale};
		});
		hover(context, label("Corpses"), "Corpses header");
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.getInput().setCursorPos(free[0], free[1]);
		context.waitTicks(5);
		context.takeScreenshot("layout-title-side-scale" + scale);
		context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		parkCursor(context);
		context.waitTicks(5);
		picked = context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout().shaftList());
		if (picked.indexOf("corpses") != picked.indexOf("right") + 1) throw new AssertionError("Corpses not on the right: " + picked);
		reveal(context, label("Right"), "Right heading");
		hover(context, lastLabel("Inside"), "Inside row");
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		double[] under = context.computeOnClient(mc -> {
			UIComponent heading = need(mc, label("Right"), "Right heading").parent();
			int guiScale = mc.getWindow().getGuiScale();
			return new double[]{(heading.x() + 20) * guiScale, (heading.y() + heading.height() - 2) * guiScale};
		});
		context.getInput().setCursorPos(under[0], under[1]);
		context.waitTicks(5);
		context.takeScreenshot("layout-row-side-scale" + scale);
		context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		parkCursor(context);
		context.waitTicks(5);
		picked = context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout().shaftList());
		if (picked.indexOf("inside") != picked.indexOf("right") + 1) throw new AssertionError("Inside not first on the right: " + picked);
		context.takeScreenshot("layout-sides-scale" + scale);

		for (String add : List.of("Mayhem", "Cold", "Scrap", "Blocks", "In boost", "Campfire")) {
			click(context, lastLabel(add), add + " row");
			context.waitTicks(5);
		}
		context.takeScreenshot("layout-full-scale" + scale);
		if (has(context, label("no room"))) {
			reveal(context, label("no room"), "no room row");
			parkCursor(context);
			context.waitTicks(5);
			context.takeScreenshot("layout-no-room-scale" + scale);
		} else {
			skip("layout-no-room-scale" + scale);
		}
		double[] shaft = context.computeOnClient(mc -> {
			UIComponent target = need(mc, label("Shaft"), "Shaft header");
			int guiScale = mc.getWindow().getGuiScale();
			return new double[]{(target.x() + 1) * guiScale, (target.y() + 4) * guiScale};
		});
		hover(context, label("Coins"), "Coins header");
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.getInput().setCursorPos(shaft[0], shaft[1]);
		context.waitTicks(5);
		context.takeScreenshot("layout-title-drag-scale" + scale);
		context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		parkCursor(context);
		context.waitTicks(5);
		picked = context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout().shaftList());
		if (picked.indexOf("coins") != picked.indexOf("shaft") - 1) throw new AssertionError("Coins not before Shaft: " + picked);
		double[] mined = context.computeOnClient(mc -> center(mc, need(mc, label("Mined"), "Mined header")));
		context.getInput().setCursorPos(mined[0], mined[1]);
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.getInput().setCursorPos(mined[0] + 10, mined[1] + 40 * scale);
		context.waitTicks(5);
		context.takeScreenshot("layout-title-hide-scale" + scale);
		context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		parkCursor(context);
		context.waitTicks(5);
		picked = context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout().shaftList());
		if (picked.contains("mined")) throw new AssertionError("Mined still shown: " + picked);
		click(context, label("Shaft"), "Shaft header in edit mode");
		context.waitTicks(5);
		if (scale == 2) context.takeScreenshot("layout-sorted-scale2");
		click(context, label("Shaft…"), "Shaft header");
		context.waitTicks(5);
		click(context, label("Shaft…"), "Shaft header");
		context.waitTicks(5);

		click(context, button("Done"), "Done");
		context.waitTicks(10);
		context.takeScreenshot("layout-done-scale" + scale);

		click(context, button("Edit layout"), "Edit layout button");
		parkCursor(context);
		context.waitTicks(10);
		shown(context, label("Not shown"), "layout panel from the Edit layout button");
		context.takeScreenshot("layout-link-scale" + scale);
		helpShot(context, "layout-help-scale" + scale);
		click(context, button("Reset"), "Reset");
		context.waitTicks(10);
		if (!context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout()).equals(JournalLayout.DEFAULTS)) {
			throw new AssertionError("Reset left a layout");
		}
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(10);
		shown(context, button("< Session"), "shaft details after esc");
	}

	private static void flaskShot(ClientGameTestContext context, int scale) {
		if (!has(context, label("19:03"))) {
			skip("overview-flask (no 19:03 row)");
			return;
		}
		hover(context, sibling(label("19:03"), 1), "fiesta mark");
		shot(context, "overview-fiesta-scale" + scale);
		hover(context, sibling(label("19:03"), 2), "flask mark");
		shot(context, "overview-flask-scale" + scale);
		parkCursor(context);
	}

	private static void overviewShots(ClientGameTestContext context, int scale, String session) {
		reveal(context, label(session), "session " + session);
		rightClick(context, label(session));
		context.waitTicks(10);
		shown(context, button("Stats for these"), "picked panel after a right-click on a session");
		hover(context, label("Shafts"), "Shafts header");
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		parkCursor(context);
		context.waitTicks(10);
		shown(context, label("Not shown"), "layout panel on the overview");
		if (has(context, button("Stats for these"))) throw new AssertionError("Picked panel next to the layout panel");
		reveal(context, label(session), "session " + session);
		rightClick(context, label(session));
		context.waitTicks(10);
		shown(context, label("Not shown"), "layout panel after a right-click on a row");
		if (has(context, button("Stats for these"))) throw new AssertionError("A right-click picked in edit mode");
		context.takeScreenshot("layout-overview-scale" + scale);
		for (String add : List.of("Mined", "Coins / shaft")) {
			click(context, lastLabel(add), add + " row");
			context.waitTicks(5);
		}
		click(context, lastLabel("Lapis"), "Lapis row");
		context.waitTicks(5);
		List<String> picked = context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout().sessionList());
		if (!picked.equals(List.of("date", "start", "length", "shafts", "spawn", "rate", "powder", "mined", "perShaft", "right", "coins", "coinRate"))) {
			throw new AssertionError("Overview layout after 3 clicks: " + picked);
		}
		click(context, label(session), "session " + session + " in edit mode");
		context.waitTicks(5);
		shown(context, label("Not shown"), "still the overview after a row click");
		context.takeScreenshot("layout-overview-changed-scale" + scale);
		click(context, button("Done"), "Done");
		context.waitTicks(10);
		context.takeScreenshot("journal-layout-changed-scale" + scale);

		hover(context, label("Shafts"), "Shafts header");
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		parkCursor(context);
		context.waitTicks(10);
		click(context, button("Reset"), "Reset");
		context.waitTicks(10);
		if (!context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout()).equals(JournalLayout.DEFAULTS)) {
			throw new AssertionError("Reset left a layout");
		}
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(10);
		if (has(context, label("Not shown"))) throw new AssertionError("Esc left the layout panel open");
	}

	private static void shareCardShots(ClientGameTestContext context, int scale) {
		openJournal(context);
		if (!has(context, label("19:03")) && has(context, button("‹ All sessions"))) {
			click(context, button("‹ All sessions"), "All sessions");
			context.waitTicks(10);
		}
		if (!has(context, label("19:03"))) {
			skip("card (no 19:03 row)");
			return;
		}
		reveal(context, label("19:03"), "flask session");
		click(context, label("19:03"), "flask session");
		context.waitTicks(10);
		reveal(context, button("Copy card"), "Copy card");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withBadges(s.badges().withOwnRank(CARD_RANK, mc.getUser().getProfileId().toString()))));
		click(context, button("Copy card"), "Copy card");
		parkCursor(context);
		cardDone(context, "card-scale" + scale);
		BadgeList.Holder holder = context.computeOnClient(mc -> Surveyor.BADGES.list().holders().getFirst());
		String own = context.computeOnClient(mc -> mc.getUser().getName());
		swapCard(context, CardScreen.nameTag(own, CARD_RANK, holder, null));
		cardDone(context, "card-badge-scale" + scale);
		if (scale == 2) {
			swapCard(context, CardScreen.nameTag("Abcdefghijklmnop", "§6[MVP§c++§6]", holder, null), ScreenShots::longShaft);
			cardDone(context, "card-long-scale" + scale);
		}
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withBadges(s.badges().withOwnRank(null, null))));
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(5);
		shown(context, button("Copy card"), "the session after Esc on the card");
		context.setScreen(() -> null);
	}

	private static final String CARD_RANK = "§b[MVP§c+§b]";

	private static void swapCard(ClientGameTestContext context, Component name) {
		swapCard(context, name, card -> card);
	}

	private static void swapCard(ClientGameTestContext context, Component name, UnaryOperator<ShareCard> change) {
		context.setScreen(() -> {
			CardScreen now = (CardScreen) Minecraft.getInstance().gui.screen();
			return new CardScreen(now.parent(), change.apply(now.card()), name);
		});
	}

	private static ShareCard longShaft(ShareCard card) {
		List<ShareCard.Row> rows = new ArrayList<>(card.rows());
		ShareCard.Row first = rows.getFirst();
		rows.set(0, new ShareCard.Row("§bAquamarine crystal", first.spawnMillis(), first.spawn(), first.faster(), first.bar(), first.inside(), first.corpses(),
				first.mined(), first.efficiency(), first.coins(), first.cold(), true, "§74m 7s", first.fiesta()));
		return new ShareCard(card.start(), card.end(), card.lengthMillis(), card.shafts(), card.fiesta(), card.coins(), card.perHour(), card.allTime(), card.cells(),
				rows, card.more());
	}

	private static void cardDone(ClientGameTestContext context, String shot) {
		for (int i = 0; i < 400 && context.computeOnClient(mc -> !(mc.gui.screen() instanceof CardScreen card) || card.status() == null); i++) {
			context.waitTicks(1);
		}
		String status = context.computeOnClient(mc -> mc.gui.screen() instanceof CardScreen card ? card.status() : "no card screen");
		if (!"§aCopied".equals(status)) throw new AssertionError("Card not copied for " + shot + ": " + status);
		context.takeScreenshot(shot);
		Path saved = context.computeOnClient(mc -> ((CardScreen) mc.gui.screen()).saved());
		Path shots = context.computeOnClient(mc -> mc.gameDirectory.toPath().resolve("screenshots"));
		try {
			Files.copy(saved, shots.resolve(shot.replace("card", "card-png") + ".png"), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void cardShots(ClientGameTestContext context, int scale) {
		click(context, button("< Session"), "back to the session card");
		context.waitTicks(5);
		hover(context, label("Avg spawn"), "Avg spawn on the card");
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		parkCursor(context);
		context.waitTicks(10);
		shown(context, label("Session card"), "card part after a right-click on the card");
		context.takeScreenshot("layout-card-scale" + scale);

		for (String flip : List.of("Coins / shaft", "Fastest spawn", "Shafts / h")) {
			click(context, label(flip), flip + " row");
			context.waitTicks(5);
		}
		hover(context, label("Coins / h"), "Coins / h row");
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		reveal(context, label("Length"), "Length row");
		double[] to = context.computeOnClient(mc -> {
			UIComponent target = need(mc, label("Length"), "Length row");
			int guiScale = mc.getWindow().getGuiScale();
			return new double[]{(target.x() + 20) * guiScale, (target.y() + 2) * guiScale};
		});
		context.getInput().setCursorPos(to[0], to[1]);
		context.waitTicks(5);
		context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		parkCursor(context);
		context.waitTicks(5);
		List<String> card = context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout().cardList());
		if (!card.equals(List.of("coinRate", "length", "shafts", "spawn", "corpses", "powder", "eff", "coins", "perShaft", "fastest"))) {
			throw new AssertionError("Card after 3 clicks and a drag: " + card);
		}
		context.takeScreenshot("layout-card-changed-scale" + scale);
		click(context, button("Done"), "Done");
		context.waitTicks(10);
		shown(context, label("Fastest spawn"), "new number on the card");
		context.takeScreenshot("session-card-changed-scale" + scale);
		if (scale == 2) {
			hover(context, label("Coins / shaft"), "Coins / shaft on the card");
			shot(context, "session-card-per-shaft-tip-scale2");
		}

		hover(context, label("Shaft"), "Shaft header");
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		parkCursor(context);
		context.waitTicks(10);
		context.takeScreenshot("layout-both-scale" + scale);
		click(context, button("Reset"), "Reset");
		context.waitTicks(10);
		if (!context.computeOnClient(mc -> Surveyor.SETTINGS.get().journalLayout()).equals(JournalLayout.DEFAULTS)) {
			throw new AssertionError("Reset left a layout");
		}
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(10);
		shown(context, label("Avg spawn"), "session card after esc");
		click(context, label(lastShaftName(context)), "last shaft row");
		context.waitTicks(5);
	}

	private static void rareDropShot(ClientGameTestContext context) {
		context.setScreen(JournalScreen::new);
		context.waitTicks(20);
		context.runOnClient(mc -> {
			List<SessionSummary> all = JournalStats.sessions(Surveyor.JOURNAL.entries(), Surveyor.JOURNAL.mining(0), Surveyor.JOURNAL.breaks());
			((JournalScreen) mc.gui.screen()).openSession(all.stream().filter(s -> s.id() == 1794776185033L).findFirst().orElseThrow());
		});
		context.waitTicks(10);
		hover(context, label("Coins / h"), "card Coins / h line");
		shot(context, "session-rare-drops-tip-scale2");
		parkCursor(context);
		context.setScreen(() -> null);
	}

	private static void sessionExtras(ClientGameTestContext context, String biggest) {
		context.setScreen(JournalScreen::new);
		context.waitTicks(20);
		click(context, label(biggest), "session " + biggest);
		context.waitTicks(10);
		SessionSummary session = biggestSession(context);
		String other = session.entries().size() > 2 ? ShaftNames.defaults().shaftName(session.entries().get(2).shaftId()) : null;
		if (other != null && has(context, label(other))) {
			hover(context, label(other), "shaft row");
			shot(context, "session-row-hover-scale2");
		} else {
			skip("session-row-hover (no 3rd shaft id)");
		}
		hover(context, label("Corpses"), "Corpses header");
		shot(context, "session-header-tip-scale2");
		hover(context, label("Mined"), "Mined header");
		shot(context, "session-mined-header-tip-scale2");
		maybeHover(context, label("Shaft"), "session-shaft-header-tip-scale2");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withVanguardSales(true))));
		context.waitTicks(20);
		hover(context, lastLabel("Coins"), "card Coins line");
		shot(context, "session-coins-tip-scale2");
		context.getInput().holdShift();
		context.waitTicks(5);
		shot(context, "session-coins-shift-scale2");
		context.getInput().releaseShift();
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withVanguardSales(false))));
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withItemRules(ItemRules.NONE
				.withCount(ItemRules.part(ShaftValue.Part.SCRAP), false).withCount(ItemRules.gem("Amethyst"), false)))));
		context.waitTicks(10);
		hover(context, label("Shafts / h"), "card Shafts / h line");
		hover(context, lastLabel("Coins"), "card Coins line");
		shot(context, "session-coins-not-counted-scale2");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withItemRules(ItemRules.NONE))));
		context.waitTicks(10);
		hover(context, label("Shafts / h"), "card Shafts / h line");
		shot(context, "session-rate-tip-scale2");
		maybeHover(context, label("Efficiency"), "session-card-efficiency-tip-scale2");
		click(context, label(lastShaftName(context)), "last shaft row");
		context.waitTicks(5);
		hover(context, button("< Session"), "< Session button");
		shot(context, "session-to-card-hover-scale2");
		click(context, button("< Session"), "< Session button");
		context.waitTicks(5);
		shown(context, label("Shafts / h"), "card after < Session");
		click(context, label(lastShaftName(context)), "last shaft row");
		context.waitTicks(5);
		click(context, label(lastShaftName(context)), "last shaft row again");
		context.waitTicks(5);
		shown(context, label("Shafts / h"), "card after a 2nd click");
		click(context, label(lastShaftName(context)), "last shaft row");
		context.waitTicks(5);
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(5);
		shown(context, label("Shafts / h"), "card after esc");
		click(context, label(lastShaftName(context)), "last shaft row");
		context.waitTicks(5);
		maybeHover(context, label("Coins …"), "session-detail-coins-tip-scale2");
		maybeHover(context, label("Mined gems"), "session-detail-part-tip-scale2");
		maybeHover(context, label("Efficiency"), "session-detail-efficiency-tip-scale2");
		maybeHover(context, first(ItemComponent.class), "session-loot-tip-scale2");
		maybeHover(context, label("Outside shafts"), "session-outside-tip-scale2");
		click(context, label("Spawn"), "Spawn header");
		context.waitTicks(10);
		context.takeScreenshot("session-sorted-scale2");
		click(context, label("Spawn…"), "Spawn header");
		context.waitTicks(5);
		click(context, label("Spawn…"), "Spawn header");
		context.waitTicks(10);
		scrollIn(context, label(other != null ? other : "Corpses"), -60);
		context.takeScreenshot("session-table-scrolled-scale2");
		scrollIn(context, label("Spawned in"), -60);
		context.takeScreenshot("session-detail-scrolled-scale2");
		hover(context, button("‹ All sessions"), "back button");
		shot(context, "session-back-hover-scale2");
		parkCursor(context);

		setScale(context, 4);
		context.setScreen(JournalScreen::new);
		context.waitTicks(20);
		click(context, label(biggest), "session " + biggest);
		context.waitTicks(10);
		if (has(context, label("S"))) {
			click(context, label("S"), "Sessions strip");
			context.waitTicks(10);
			context.takeScreenshot("session-strip-open-scale4");
		} else {
			skip("session-strip-open (no strip)");
		}
		setScale(context, 2);
	}

	private static void statsExtras(ClientGameTestContext context) {
		context.setScreen(JournalScreen::new);
		context.waitTicks(20);
		clickButton(context, "Stats");
		context.waitTicks(10);
		hover(context, label("Coins"), "Coins total");
		shot(context, "stats-coins-tip-scale2");
		context.getInput().holdShift();
		context.waitTicks(5);
		shot(context, "stats-coins-shift-scale2");
		context.getInput().releaseShift();
		MoneySettings seeded = Surveyor.SETTINGS.get().money();
		for (boolean npc : new boolean[] {true, false}) {
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(seeded.withSellTo(npc, false))));
			context.setScreen(JournalScreen::new);
			context.waitTicks(20);
			clickButton(context, "Stats");
			context.waitTicks(10);
			hover(context, label("Coins"), "Coins total");
			shot(context, "stats-coins-npc-" + (npc ? "on" : "off") + "-scale2");
		}
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(seeded)));
		context.setScreen(JournalScreen::new);
		context.waitTicks(20);
		clickButton(context, "Stats");
		context.waitTicks(10);
		hover(context, label("Time shafting"), "Time shafting");
		shot(context, "stats-time-tip-scale2");
		maybeHover(context, label("Coins / h"), "stats-per-hour-tip-scale2");
		maybeHover(context, label("Mined gems"), "stats-source-tip-scale2");
		maybeHover(context, label("Keys"), "stats-source-cost-tip-scale2");
		maybeHover(context, label("Campfires"), "stats-campfires-hover-scale2");
		maybeHover(context, label("Efficiency"), "stats-efficiency-tip-scale2");
		hover(context, label("Lapis"), "Lapis corpses");
		shot(context, "stats-corpse-tip-scale2");
		maybeHover(context, label("Corpses looted"), "stats-corpse-share-tip-scale2");
		maybeHover(context, label("Pristine"), "stats-pristine-tip-scale2");
		maybeHover(context, sibling(up(label("Time shafting"), 1), 1), "stats-time-split-tip-scale2");
		maybeHover(context, nthLabel("Jade", 0), "stats-type-efficiency-tip-scale2");
		maybeHover(context, nthLabel("Jade", 1), "stats-type-coins-tip-scale2");
		maybeHover(context, nthLabel("Jade", 2), "stats-type-tip-scale2");
		maybeHover(context, nthLabel("Peridot", 0), "stats-type-layouts-efficiency-tip-scale2");
		maybeHover(context, nthLabel("Peridot", 1), "stats-type-layouts-coins-tip-scale2");
		maybeHover(context, nthLabel("Peridot", 2), "stats-type-layouts-tip-scale2");
		hover(context, label("Gems / shaft"), "Gems PB");
		shot(context, "stats-pb-hover-scale2");

		hover(context, label("Range"), "range word");
		shot(context, "stats-range-tip-scale2");
		hover(context, button("Since patch 0.27.3"), "since patch chip");
		shot(context, "stats-range-chip-tip-scale2");
		click(context, button("Last 7 days"), "Last 7 days chip");
		context.waitTicks(10);
		context.takeScreenshot("stats-range-next-scale2");
		click(context, button("All-time"), "All-time chip");
		context.waitTicks(10);

		hover(context, tallestBar(), "chart bar");
		shot(context, "stats-chart-bar-scale2");
		hover(context, label("Avg spawn per session"), "chart title");
		shot(context, "stats-chart-legend-scale2");
		hover(context, child(child(up(label("Avg spawn per session"), 1), 1), 1), "line chip");
		shot(context, "stats-chart-cycler-tip-scale2");
		click(context, child(child(up(label("Avg spawn per session"), 1), 1), 1), "line chip");
		context.waitTicks(10);
		context.takeScreenshot("stats-chart-line-scale2");
		hover(context, tallestBar(), "line chart point");
		shot(context, "stats-chart-line-hover-scale2");
		click(context, child(child(up(label("Avg spawn per session"), 1), 1), 0), "bars chip");
		context.waitTicks(10);

		click(context, label("Gems / shaft"), "Gems PB");
		context.waitTicks(10);
		context.takeScreenshot("stats-pb-open-scale2");
		clickButton(context, "‹ Stats");
		context.waitTicks(10);

		click(context, button("Edit"), "Edit");
		context.waitTicks(10);
		hover(context, label("Gems / shaft"), "pb edit row");
		shot(context, "stats-pb-edit-hover-scale2");
		hover(context, label("×"), "pb remove");
		shot(context, "stats-pb-remove-tip-scale2");
		if (has(context, button("Reset"))) {
			click(context, button("Reset"), "pb reset");
			context.waitTicks(10);
			maybeHover(context, button("Really reset?"), "stats-pb-reset-armed-scale2");
		} else {
			skip("stats-pb-reset-armed (default pb list)");
		}
		click(context, label("Gems / shaft"), "pb edit row");
		context.waitTicks(10);
		context.takeScreenshot("stats-pb-builder-edit-scale2");
		click(context, button("Gems / shaft ▾"), "value dropdown");
		context.waitTicks(10);
		context.takeScreenshot("stats-pb-dropdown-value-scale2");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(5);
		click(context, button("Any ▾"), "shaft dropdown");
		context.waitTicks(10);
		context.takeScreenshot("stats-pb-dropdown-shaft-scale2");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(5);
		click(context, first(TextBoxComponent.class), "pb name field");
		context.getInput().typeChars("My best gems");
		context.waitTicks(10);
		context.takeScreenshot("stats-pb-builder-named-scale2");
		clickButton(context, "Cancel");
		context.waitTicks(5);
		click(context, button("Done"), "Done");
		context.waitTicks(10);
	}

	private static void pickedShots(ClientGameTestContext context) {
		List<String> newest = context.computeOnClient(mc -> JournalStats.sessions(Surveyor.JOURNAL.entries(), Surveyor.JOURNAL.mining(0),
				Surveyor.JOURNAL.breaks()).stream().sorted(Comparator.comparingLong(SessionSummary::start).reversed()).limit(3)
				.map(s -> clock(s.start())).toList());
		for (int scale : SCALES) {
			setScale(context, scale);
			Surveyor.MONEY.refresh();
			context.setScreen(JournalScreen::new);
			context.waitTicks(20);
			drag(context, label(newest.getFirst()), label(newest.getLast()));
			context.waitTicks(10);
			context.takeScreenshot("picked-scale" + scale);
			if (scale == 2) {
				rightClick(context, label(newest.get(1)));
				context.waitTicks(10);
				context.takeScreenshot("picked-cleared-scale2");
				rightClick(context, label(newest.get(1)));
				context.waitTicks(10);
				context.takeScreenshot("picked-one-scale2");
				clickButton(context, "Stats for these");
				context.waitTicks(10);
				context.takeScreenshot("picked-stats-scale2");
				clickButton(context, "Overview");
				context.waitTicks(10);
				drag(context, label(newest.getFirst()), label(newest.getLast()));
				context.waitTicks(10);
				clickButton(context, "Archive 3");
				context.waitTicks(10);
				context.takeScreenshot("archived-undo-scale2");
				click(context, button("Show archived (3)"), "show archived");
				context.waitTicks(10);
				context.takeScreenshot("archived-shown-scale2");
				drag(context, label(newest.getFirst()), label(newest.getLast()));
				context.waitTicks(10);
				context.takeScreenshot("archived-picked-scale2");
				clickButton(context, "Restore 3");
				context.waitTicks(10);
				context.takeScreenshot("restored-scale2");
				double[] a = context.computeOnClient(mc -> center(mc, need(mc, label(newest.getFirst()), "scroll start")));
				double bottom = context.computeOnClient(mc -> (double) mc.getWindow().getHeight() - 4);
				context.getInput().setCursorPos(a[0], a[1]);
				context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
				context.waitTicks(2);
				context.getInput().setCursorPos(a[0], bottom);
				context.waitTicks(25);
				context.takeScreenshot("picked-scrolling-scale2");
				context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
				parkCursor(context);
				context.waitTicks(10);
				context.takeScreenshot("picked-scrolled-scale2");
				context.getInput().holdControl();
				context.getInput().pressKey(GLFW.GLFW_KEY_A);
				context.getInput().releaseControl();
				context.waitTicks(10);
				context.takeScreenshot("picked-all-scale2");
				double[] side = context.computeOnClient(mc -> new double[]{mc.getWindow().getWidth() - 100.0, mc.getWindow().getHeight() / 2.0});
				context.getInput().setCursorPos(side[0], side[1]);
				context.getInput().scroll(-20);
				context.waitTicks(10);
				context.takeScreenshot("picked-all-scrolled-scale2");
				parkCursor(context);
				context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
				context.waitTicks(5);
			}
		}
		shaftShots(context);
		context.setScreen(() -> null);
	}

	private static void sessionShots(ClientGameTestContext context) {
		long grouped = 1795284742981L;
		String named = "Jade & Amber run";
		String groupedClock = context.computeOnClient(mc -> JournalStats.sessions(Surveyor.JOURNAL.entries(), Surveyor.JOURNAL.mining(0),
				Surveyor.JOURNAL.breaks()).stream().filter(s -> s.id() == grouped).map(s -> clock(s.start())).findFirst().orElseThrow());
		SessionBook seeded = context.computeOnClient(mc -> Surveyor.JOURNAL.sessionBook());
		for (int scale : SCALES) {
			setScale(context, scale);
			Surveyor.MONEY.refresh();
			context.setScreen(JournalScreen::new);
			context.waitTicks(20);
			shown(context, label(named), "named session row");
			context.takeScreenshot("sessions-scale" + scale);
			click(context, groupBar(groupedClock), "group bar");
			context.waitTicks(10);
			shown(context, label("Flask week"), "group title on the panel");
			context.takeScreenshot("sessions-group-scale" + scale);
			rightClick(context, groupBar(groupedClock));
			context.waitTicks(10);
			shown(context, button("Ungroup"), "group popup");
			context.takeScreenshot("sessions-popup-scale" + scale);
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitTicks(5);
			if (has(context, button("Ungroup"))) throw new AssertionError("Esc left the group popup open");
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitTicks(5);
			rightClick(context, label(named));
			context.waitTicks(10);
			shown(context, label("Note"), "note box");
			context.takeScreenshot("sessions-one-scale" + scale);
			if (scale == 2) {
				hover(context, label(named), "named row");
				context.waitTicks(5);
				context.takeScreenshot("sessions-hover-scale2");
				double[] name = context.computeOnClient(mc -> center(mc, need(mc, r -> findBox(r, named), "name box")));
				context.getInput().setCursorPos(name[0], name[1]);
				context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
				context.waitTicks(2);
				context.getInput().pressKey(GLFW.GLFW_KEY_END);
				for (int i = 0; i < named.length(); i++) context.getInput().pressKey(GLFW.GLFW_KEY_BACKSPACE);
				context.getInput().typeChars("Renamed");
				context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
				context.waitTicks(10);
				String saved = context.computeOnClient(mc -> Surveyor.JOURNAL.sessionBook().name(1795287371827L));
				if (!"Renamed".equals(saved)) throw new AssertionError("Name after Enter: " + saved);
				shown(context, label("Renamed"), "renamed row");
				context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
				context.waitTicks(5);
				drag(context, label("Renamed"), label(groupedClock));
				context.waitTicks(10);
				click(context, button("Group"), "Group");
				context.waitTicks(10);
				context.takeScreenshot("sessions-new-group-scale2");
				context.getInput().typeChars("Test run");
				context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
				context.waitTicks(10);
				SessionBook.Group made = context.computeOnClient(mc -> Surveyor.JOURNAL.sessionBook().group(1795287371827L));
				if (made == null || !"Test run".equals(made.name()) || !made.has(grouped)) throw new AssertionError("Group after Enter: " + made);
				context.takeScreenshot("sessions-grouped-scale2");
				context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
				context.waitTicks(5);
				clickButton(context, "By session");
				context.waitTicks(5);
				parkCursor(context);
				context.takeScreenshot("sessions-by-session-scale2");
				clickButton(context, "By day");
				context.waitTicks(5);
				context.runOnClient(mc -> Surveyor.sessionBook(seeded));
			}
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitTicks(5);
		}
		flaskLineShots(context);
		context.setScreen(() -> null);
	}

	private static void flaskLineShots(ClientGameTestContext context) {
		long flask = 1795287371827L;
		Finder fold = r -> findEnding(r, " not mined");
		for (int scale : List.of(2, 3)) {
			setScale(context, scale);
			context.setScreen(JournalScreen::new);
			context.waitTicks(20);
			context.runOnClient(mc -> {
				List<SessionSummary> all = JournalStats.sessions(Surveyor.JOURNAL.entries(), Surveyor.JOURNAL.mining(0), Surveyor.JOURNAL.breaks());
				((JournalScreen) mc.gui.screen()).openSession(all.stream().filter(s -> s.id() == flask).findFirst().orElseThrow());
			});
			context.waitTicks(10);
			click(context, fold, "not mined fold");
			context.waitTicks(10);
			int lines = context.computeOnClient(mc -> flaskLines(root(mc)).size());
			if (lines != 5) throw new AssertionError("Flask line pieces: " + lines);
			shot(context, "flask-lines-scale" + scale);
			hover(context, r -> flaskLines(r).getFirst(), "first flask line");
			shot(context, "flask-line-hover-scale" + scale);
			click(context, r -> flaskLines(r).getLast(), "last flask line");
			context.waitTicks(10);
			shown(context, label("3 shafts"), "picked panel after a flask line click");
			shot(context, "flask-line-picked-scale" + scale);
			if (scale == 2) {
				context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
				context.waitTicks(5);
				for (int i = 0; i < 3; i++) {
					click(context, label("Spawn…"), "spawn header");
					context.waitTicks(5);
					if (i == 0) {
						if (has(context, r -> flaskLines(r).isEmpty() ? null : r)) throw new AssertionError("Flask lines drawn while sorted by Spawn");
						shot(context, "flask-lines-sorted-scale2");
					}
				}
			}
			context.setScreen(() -> null);
			context.waitTicks(5);
		}
	}

	private static void zoom(ClientGameTestContext context, int steps) {
		for (int i = 0; i < Math.abs(steps); i++) {
			context.getInput().scroll(Math.signum(steps));
			context.waitTicks(1);
		}
		context.waitTicks(2);
	}

	private static Finder withId(String id) {
		return r -> byId(r, id);
	}

	private static UIComponent byId(UIComponent component, String id) {
		if (id.equals(component.id())) return component;
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) {
				UIComponent found = byId(child, id);
				if (found != null) return found;
			}
		}
		return null;
	}

	private static UIComponent setupPoint(UIComponent component) {
		UIComponent out = null;
		String id = component.id();
		if (id != null && id.startsWith("setup-point-") && !id.equals("setup-point-now")) out = component;
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) {
				UIComponent found = setupPoint(child);
				if (found != null) out = found;
			}
		}
		return out;
	}

	private static List<UIComponent> flaskLines(UIComponent component) {
		List<UIComponent> out = new ArrayList<>();
		if ("flask-line".equals(component.id())) out.add(component);
		if (component instanceof ParentUIComponent parent) parent.children().forEach(c -> out.addAll(flaskLines(c)));
		return out;
	}

	private static Finder groupBar(String rowText) {
		return r -> {
			UIComponent at = findLabel(r, rowText);
			while (at != null) {
				if (at instanceof ParentUIComponent parent) {
					for (UIComponent child : parent.children()) {
						if (child.positioning().get().type == Positioning.Type.ABSOLUTE && child.width() == 3) return child;
					}
				}
				at = at.parent();
			}
			return null;
		};
	}

	private static TextBoxComponent findBox(UIComponent component, String text) {
		if (component instanceof TextBoxComponent box && box.getValue().equals(text)) return box;
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) {
				TextBoxComponent found = findBox(child, text);
				if (found != null) return found;
			}
		}
		return null;
	}

	private static void shaftShots(ClientGameTestContext context) {
		List<String> picks = context.computeOnClient(mc -> {
			List<SessionSummary> all = JournalStats.sessions(Surveyor.JOURNAL.entries(), Surveyor.JOURNAL.mining(0), Surveyor.JOURNAL.breaks());
			SessionSummary big = all.stream().max(Comparator.comparingInt(SessionSummary::shafts)).orElseThrow();
			List<String> taken = new ArrayList<>(all.stream().map(s -> clock(s.start())).toList());
			big.entries().forEach(e -> taken.add(Format.duration(e.durationMillis())));
			if (big.averageSearchMillis() != null) taken.add(Format.duration(big.averageSearchMillis()));
			List<String> spawns = big.entries().stream().map(e -> e.searchMillis() == null ? "-" : Format.duration(e.searchMillis())).toList();
			List<String> picks2 = null;
			for (int a = spawns.size() - 6; a >= 0 && picks2 == null; a--) {
				String from = spawns.get(a);
				String to = spawns.get(a + 5);
				if (!from.equals("-") && !to.equals("-") && Collections.frequency(spawns, from) == 1 && Collections.frequency(spawns, to) == 1
						&& !taken.contains(from) && !taken.contains(to)) {
					picks2 = List.of(from, to);
				}
			}
			List<String> names = big.entries().stream().map(e -> e.shaftId() == null ? "?" : ChatFormatting.stripFormatting(ShaftNames.defaults().coloredName(e.shaftId()))).toList();
			List<String> picks4 = null;
			for (int b = names.size() - 1; b > 0 && picks4 == null; b--) {
				for (int a = Math.max(0, b - 5); a < b && picks4 == null; a++) {
					if (Collections.frequency(names, names.get(a)) == 1 && Collections.frequency(names, names.get(b)) == 1) picks4 = List.of(names.get(a), names.get(b));
				}
			}
			if (picks2 == null || picks4 == null) throw new AssertionError("no clean shaft pick");
			return List.of(clock(big.start()), picks2.get(0), picks2.get(1), picks4.get(0), picks4.get(1));
		});
		for (int scale : SCALES) {
			setScale(context, scale);
			context.setScreen(JournalScreen::new);
			context.waitTicks(20);
			context.runOnClient(mc -> {
				List<SessionSummary> all = JournalStats.sessions(Surveyor.JOURNAL.entries(), Surveyor.JOURNAL.mining(0), Surveyor.JOURNAL.breaks());
				((JournalScreen) mc.gui.screen()).openSession(all.stream().max(Comparator.comparingInt(SessionSummary::shafts)).orElseThrow());
			});
			context.waitTicks(10);
			click(context, label("▶ …"), "not mined fold");
			context.waitTicks(5);
			int at = has(context, label(picks.get(1))) && has(context, label(picks.get(2))) ? 1 : 3;
			reveal(context, label(picks.get(at + 1)), "last shaft to pick");
			reveal(context, label(picks.get(at)), "first shaft to pick");
			drag(context, label(picks.get(at)), label(picks.get(at + 1)));
			context.waitTicks(10);
			context.takeScreenshot("shafts-picked-scale" + scale);
			if (scale == 2) {
				click(context, buttonStarting("Exclude "), "exclude picked");
				context.waitTicks(10);
				context.takeScreenshot("shafts-excluded-scale2");
				click(context, buttonStarting("Count "), "count picked");
				context.waitTicks(10);
				context.takeScreenshot("shafts-counted-scale2");
			}
		}
	}

	private static void drag(ClientGameTestContext context, Finder from, Finder to) {
		double[] a = context.computeOnClient(mc -> center(mc, need(mc, from, "drag start")));
		double[] b = context.computeOnClient(mc -> center(mc, need(mc, to, "drag end")));
		context.getInput().setCursorPos(a[0], a[1]);
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		context.waitTicks(2);
		context.getInput().setCursorPos((a[0] + b[0]) / 2, (a[1] + b[1]) / 2);
		context.waitTicks(2);
		context.getInput().setCursorPos(b[0], b[1]);
		context.waitTicks(2);
		context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		parkCursor(context);
	}

	private static void rightClick(ClientGameTestContext context, Finder at) {
		double[] a = context.computeOnClient(mc -> center(mc, need(mc, at, "right-click")));
		context.getInput().setCursorPos(a[0], a[1]);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		parkCursor(context);
	}

	private static void calcShots(ClientGameTestContext context) {
		for (int scale : SCALES) {
			setScale(context, scale);
			Surveyor.MONEY.refresh();
			context.setScreen(QuickCalcScreen::new);
			context.waitTicks(10);
			context.takeScreenshot("calc-empty-scale" + scale);
			context.getInput().typeChars("\"Fine Jade Gemstone\" * 64");
			context.waitTicks(5);
			context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
			context.waitTicks(5);
			context.takeScreenshot("calc-price-scale" + scale);
			context.setScreen(QuickCalcScreen::new);
			context.waitTicks(10);
			context.getInput().typeChars("shaft_type * 2");
			context.waitTicks(5);
			context.takeScreenshot("calc-text-scale" + scale);
			context.setScreen(QuickCalcScreen::new);
			context.waitTicks(10);
			context.getInput().typeChars("\"jade\" + 1");
			context.waitTicks(5);
			context.takeScreenshot("calc-two-items-scale" + scale);
			context.setScreen(QuickCalcScreen::new);
			context.waitTicks(10);
			for (String key : List.of("1", "2", "×", "3", "=", "+", "4")) click(context, button(key), key);
			context.waitTicks(5);
			context.takeScreenshot("calc-pad-scale" + scale);
		}
		context.setScreen(() -> null);
	}

	private static void goalShots(ClientGameTestContext context, int scale) {
		String top = context.computeOnClient(mc -> Surveyor.PROGRESSION_ROWS.result().list().stream()
				.filter(r -> r.priced() && r.valued().gain() > 0).map(r -> r.name()).findFirst().orElse(null));
		if (top == null) {
			skip("progression-goal-scale" + scale);
			return;
		}
		String start = (top.length() > 10 ? top.substring(0, 10) : top) + "…";
		click(context, label(start), "goal row");
		context.waitTicks(5);
		clickButton(context, "Set as goal");
		context.waitTicks(10);
		if (!has(context, label("Saved already"))) click(context, label(start), "goal row again");
		context.waitTicks(5);
		reveal(context, label("Saved already"), "saved already");
		click(context, sibling(label("Saved already"), 1), "saved already box");
		context.getInput().typeChars("50k");
		context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		context.waitTicks(20);
		parkCursor(context);
		context.takeScreenshot("progression-goal-scale" + scale);
		if (scale == 4) {
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitTicks(5);
			parkCursor(context);
			context.takeScreenshot("progression-goal-strip-scale4");
		}
		if (scale == 2) {
			String before = context.computeOnClient(mc -> Surveyor.HUD.layout().toJson());
			context.runOnClient(mc -> {
				HudLayout layout = HudLayout.fromJson(before);
				HudLayout.Box box = new HudLayout.Box();
				box.id = "goal-shot";
				box.title = "Goal";
				box.showElsewhere = true;
				box.anchorX = HudLayout.Anchor.MIDDLE;
				box.anchorY = HudLayout.Anchor.MIDDLE;
				for (HudLayout.ShowAs as : HudLayout.ShowAs.values()) {
					HudLayout.Line line = new HudLayout.Line(HudValue.GOAL);
					line.showAs(as);
					box.lines.add(line);
				}
				box.lines.add(new HudLayout.Line(HudValue.GOAL_LEFT));
				box.lines.add(new HudLayout.Line(HudValue.GOAL_TIME));
				layout.boxes.add(box);
				Surveyor.HUD.setLayout(layout);
			});
			context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
			context.waitTicks(10);
			context.takeScreenshot("hud-goal-lines-scale2");
			context.setScreen(() -> null);
			context.runOnClient(mc -> Surveyor.HUD.setLayout(HudLayout.fromJson(before)));
			context.waitTicks(5);
		}
		context.setScreen(() -> null);
		String name = top;
		context.runOnClient(mc -> Surveyor.GOAL_ALERT.show(name, System.currentTimeMillis()));
		context.waitTicks(10);
		context.takeScreenshot("goal-reached-scale" + scale);
		context.runOnClient(mc -> Surveyor.PROGRESSION.clearGoal());
		openJournal(context);
		clickButton(context, "Progression");
		context.waitTicks(10);
	}

	private static void pityShots(ClientGameTestContext context) {
		for (int scale : SCALES) {
			setScale(context, scale);
			context.setScreen(() -> null);
			context.runOnClient(mc -> Surveyor.PITY_STALL.show(System.currentTimeMillis()));
			context.waitTicks(10);
			context.takeScreenshot("pity-alert-scale" + scale);
			context.runOnClient(mc -> Surveyor.RAN_OUT.show(List.of(Consumable.PRISTINE_POTATO)));
			context.waitTicks(10);
			context.takeScreenshot("effect-alert-scale" + scale);
			context.runOnClient(mc -> Surveyor.RAN_OUT.show(List.of(Consumable.PRISTINE_POTATO, Consumable.FILET_O_FORTUNE)));
			context.waitTicks(10);
			context.takeScreenshot("effect-alert-two-scale" + scale);
			context.runOnClient(mc -> Surveyor.DEPLOYABLES.show(new DeployableAlert.Alert(DeployableAlert.Type.RAN_OUT, "Will-o'-wisp")));
			context.waitTicks(10);
			context.takeScreenshot("deployable-ran-out-scale" + scale);
			context.runOnClient(mc -> Surveyor.DEPLOYABLES.show(new DeployableAlert.Alert(DeployableAlert.Type.NONE, "Will-o'-wisp")));
			context.waitTicks(10);
			context.takeScreenshot("deployable-none-scale" + scale);
		}
		setScale(context, 2);
		context.setScreen(() -> null);
		context.runOnClient(mc -> Surveyor.ABILITY.showHold());
		context.waitTicks(10);
		context.takeScreenshot("hold-title-scale2");
		context.runOnClient(mc -> Surveyor.ABILITY.showReady());
		context.waitTicks(10);
		context.takeScreenshot("ready-title-scale2");
		context.setScreen(() -> new SettingsScreen(null));
		context.waitTicks(10);
		clickLabel(context, "Mining");
		context.waitTicks(10);
		hoverLabel(context, "Ability ready alert");
		shot(context, "settings-ready-title-scale2");
		hoverLabel(context, "Hold your boost");
		shot(context, "settings-hold-scale2");
		hoverLabel(context, "Pity stuck alert");
		shot(context, "settings-pity-scale2");
		hover(context, sibling(nthLabel("Pity stuck alert", 1), 1), "pity info icon");
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(5);
		hover(context, sibling(label("Title text"), 1), "codes info icon");
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(5);
		shot(context, "settings-info-open-scale2");
		click(context, sibling(label("Title"), 1), "pity title box");
		context.getInput().pressKey(GLFW.GLFW_KEY_END);
		backspace(context, 25);
		context.getInput().typeChars("&dPity stuck, &lswap lobby");
		context.waitTicks(15);
		shot(context, "settings-title-typed-scale2");
		hoverLabel(context, "Deployable alert");
		shot(context, "settings-title-kept-scale2");
		context.setScreen(() -> null);
		context.runOnClient(mc -> Surveyor.PITY_STALL.show(System.currentTimeMillis()));
		context.waitTicks(10);
		context.takeScreenshot("pity-alert-own-text-scale2");
		context.setScreen(() -> new SettingsScreen(null));
		context.waitTicks(10);
		clickLabel(context, "Mining");
		context.waitTicks(10);
		hoverLabel(context, "Pity stuck alert");
		context.waitTicks(5);
		hover(context, label("Reset text"), "reset text");
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(10);
		shot(context, "settings-title-reset-scale2");
		hoverLabel(context, "Effect ran out alert");
		shot(context, "settings-effect-alert-scale2");
		hoverLabel(context, "Deployable alert");
		shot(context, "settings-deployable-alert-scale2");
		context.runOnClient(mc -> ((SettingsScreen) mc.gui.screen()).openSounds("Effect ran out alert"));
		context.waitTicks(10);
		hoverLabel(context, "Effect ran out alert");
		shot(context, "settings-sounds-scale2");
		clickLabel(context, "Chime");
		context.waitTicks(5);
		shot(context, "settings-sounds-picked-scale2");
		clickLabel(context, "Coins");
		context.waitTicks(5);
		shot(context, "settings-sounds-closed-scale2");
		setScale(context, 3);
		context.waitTicks(10);
		context.runOnClient(mc -> ((SettingsScreen) mc.gui.screen()).openSounds("Deployable alert"));
		context.waitTicks(10);
		shot(context, "settings-sounds-scale3");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(5);
		setScale(context, 2);
		context.waitTicks(10);
		String before = context.computeOnClient(mc -> Surveyor.HUD.layout().toJson());
		context.runOnClient(mc -> {
			HudLayout layout = HudLayout.fromJson(before);
			layout.boxes.add(HudLayout.presets().stream().filter(p -> p.name().equals("Consumables")).findFirst().orElseThrow().box().get());
			Surveyor.HUD.setLayout(layout);
		});
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		context.takeScreenshot("hud-deployable-line-scale2");
		context.setScreen(() -> null);
		context.runOnClient(mc -> Surveyor.HUD.setLayout(HudLayout.fromJson(before)));
	}

	private static PortalSettings changedPortal(PortalSettings s) {
		return s.edit(e -> {
			e.lineWidth = 3;
			e.lineStyle = PortalSettings.LineStyle.DASHED;
			e.lineColor = 0xE0FFAA00;
			e.box = false;
			e.beam = true;
			e.labelText = "&e{owner} &7{age} &f{despawn}";
			e.whose = PortalSettings.Whose.ANY;
		});
	}

	private static void openPortal(ClientGameTestContext context, String name) {
		context.setScreen(() -> new PortalScreen(null));
		context.waitTicks(10);
		parkCursor(context);
		shot(context, name);
	}

	private static Finder swatchOf(String key) {
		return r -> {
			UIComponent name = findLabel(r, key);
			return name == null ? null : ((ParentUIComponent) name.parent()).children().get(1);
		};
	}

	private static void portalFlatShots(ClientGameTestContext context) {
		for (int scale : SCALES) {
			setScale(context, scale);
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withPortal(PortalSettings.DEFAULTS)));
			openPortal(context, "portal-flat-default-scale" + scale);
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withPortal(changedPortal(s.portal()))));
			openPortal(context, "portal-flat-changed-scale" + scale);
		}
		setScale(context, 2);
		context.setScreen(() -> new PortalScreen(null));
		context.waitTicks(10);
		click(context, swatchOf("Colour"), "line colour");
		context.waitTicks(5);
		hover(context, r -> {
			UIComponent name = findLabel(r, "Width");
			return name == null ? null : ((ParentUIComponent) name.parent()).children().get(2);
		}, "width reset");
		shot(context, "portal-flat-picker-scale2");
		context.setScreen(() -> new PortalScreen(null));
		context.waitTicks(10);
		hover(context, first(TextBoxComponent.class), "label text");
		shot(context, "portal-flat-tags-scale2");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withPortal(PortalSettings.DEFAULTS)));
		context.setScreen(() -> null);
	}

	private static void portalShots(ClientGameTestContext context, TestSingleplayerContext world) {
		setScale(context, 2);
		context.setScreen(() -> new SettingsScreen(null));
		context.waitTicks(10);
		clickLabel(context, "Mining");
		context.waitTicks(10);
		hover(context, label("Portal waypoint"), "Portal waypoint row");
		shot(context, "settings-portal-help-scale2");
		parkCursor(context);
		world.getServer().runCommand("time set noon");
		world.getServer().runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 10");
		context.waitTicks(10);
		for (int scale : SCALES) {
			setScale(context, scale);
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withPortal(PortalSettings.DEFAULTS)));
			openPortal(context, "portal-world-default-scale" + scale);
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withPortal(changedPortal(s.portal()))));
			openPortal(context, "portal-world-changed-scale" + scale);
		}
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withPortal(PortalSettings.DEFAULTS)));
		context.setScreen(() -> null);
		setScale(context, 2);
	}

	private static final double TEST_ALONG = 1.6;
	private static final double TEST_LIFT = 0.7;
	private static final float TEST_PITCH = 0;
	private static final double LEAP_CLOSE = 0.05;

	private static void leapShots(ClientGameTestContext context, TestSingleplayerContext world) {
		setScale(context, 2);
		context.setScreen(() -> null);
		TestServerContext server = world.getServer();
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("gamemode creative @a");
		server.runCommand("fill -12 199 -6 12 199 30 minecraft:smooth_stone");
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:golden_sword[minecraft:custom_data={id:\"LEAPING_SWORD\"}]");
		leapStart(context, server, TEST_PITCH);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withWaypoints(s.waypoints().withLeap(true))));
		context.waitTicks(5);
		if (context.computeOnClient(mc -> Surveyor.LEAP.shown()) != null) throw new AssertionError("A leap arc before the first leap");
		worldShot(context, "leap-before-first-scale2");

		leap(context, server);
		context.waitFor(mc -> Surveyor.LEAP.landing() != null, 40);
		context.waitTicks(1);
		if (context.computeOnClient(mc -> Surveyor.LEAP.shown()) != null) throw new AssertionError("An aim arc before the leap was learned");
		worldShot(context, "leap-flying-scale2");
		land(context);
		if (context.computeOnClient(mc -> Surveyor.LEAP.book().samples("LEAPING_SWORD").size()) != 1) {
			throw new AssertionError("The first leap was not learned");
		}

		leapStart(context, server, TEST_PITCH);
		LeapPath.Point flat = predicted(context, "open floor");
		worldShot(context, "leap-arc-scale2");
		leap(context, server);
		close(flat, land(context), "open floor");

		leapStart(context, server, -50);
		leap(context, server);
		land(context);
		leapStart(context, server, -50);
		LeapPath.Point steep = predicted(context, "steep look");
		worldShot(context, "leap-arc-steep-scale2");
		leap(context, server);
		close(steep, land(context), "steep look");

		server.runCommand("fill -4 200 5 4 201 5 minecraft:stone_bricks");
		leapStart(context, server, TEST_PITCH);
		LeapPath.Point over = predicted(context, "over a wall");
		if (over.z() < 6.5) throw new AssertionError("The test leap doesn't clear the wall: " + over);
		worldShot(context, "leap-behind-wall-scale2");
		leap(context, server);
		close(over, land(context), "over a wall");

		server.runCommand("fill -4 200 5 4 207 5 minecraft:stone_bricks");
		leapStart(context, server, TEST_PITCH);
		LeapPath.Point wall = predicted(context, "into a wall");
		if (wall.z() > 5) throw new AssertionError("The test leap went through the wall: " + wall);
		worldShot(context, "leap-into-wall-scale2");
		leap(context, server);
		close(wall, land(context), "into a wall");

		server.runCommand("fill -4 200 5 4 207 5 minecraft:air");
		leapStart(context, server, TEST_PITCH);
		int learned = context.computeOnClient(mc -> Surveyor.LEAP.book().samples("LEAPING_SWORD").size());
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(1);
		server.runOnServer(s -> {
			var player = s.getPlayerList().getPlayers().getFirst();
			player.setDeltaMovement(TEST_ALONG, TEST_LIFT, 0);
			player.hurtMarked = true;
		});
		context.waitFor(mc -> !mc.player.onGround(), 40);
		if (context.computeOnClient(mc -> Surveyor.LEAP.flying())) throw new AssertionError("A push from the side counted as a leap");
		land(context);
		context.waitTicks(15);
		if (context.computeOnClient(mc -> Surveyor.LEAP.book().samples("LEAPING_SWORD").size()) != learned) {
			throw new AssertionError("A push from the side was learned");
		}

		leapStart(context, server, TEST_PITCH);
		leap(context, server);
		context.waitFor(mc -> Surveyor.LEAP.flying() && Surveyor.LEAP.landing() != null && Surveyor.LEAP.shown() != null, 40);
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_pickaxe");
		context.waitFor(mc -> mc.player.getMainHandItem().is(Items.DIAMOND_PICKAXE), 40);
		context.waitTicks(1);
		if (context.computeOnClient(mc -> mc.player.onGround())) throw new AssertionError("Landed before the swap check");
		if (context.computeOnClient(mc -> Surveyor.LEAP.shown() != null || Surveyor.LEAP.landing() != null)) {
			throw new AssertionError("A leap arc without the sword in hand");
		}
		land(context);
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:golden_sword[minecraft:custom_data={id:\"LEAPING_SWORD\"}]");

		leapStart(context, server, TEST_PITCH);
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(3);
		leap(context, server);
		context.waitFor(mc -> Surveyor.LEAP.landing() != null, 40);
		context.waitTicks(2);
		LeapPath.Point held = landing(context, "forward held");
		close(held, land(context), "forward held");
		context.getInput().releaseKey(options -> options.keyUp);

		server.runCommand("fill -12 199 10 12 199 30 minecraft:air");
		server.runCommand("tp @a 0.5 200 0.8 0 " + TEST_PITCH);
		context.waitTicks(15);
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(3);
		LeapPath.Point edge = predicted(context, "sneak at an edge");
		if (edge.y() < 200 || edge.z() > 10.31) throw new AssertionError("The sneak ring went over the edge: " + edge);
		leap(context, server);
		close(edge, land(context), "sneak at an edge");
		context.getInput().releaseKey(options -> options.keyShift);
		server.runCommand("fill -12 199 10 12 199 30 minecraft:smooth_stone");

		leapStart(context, server, TEST_PITCH);
		leap(context, server);
		context.waitFor(mc -> Surveyor.LEAP.landing() != null, 40);
		context.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() + 40));
		context.waitTicks(2);
		LeapPath.Point flight = landing(context, "mid air");
		LeapPath.Point aim = predicted(context, "mid air aim");
		if (Math.abs(aim.x() - flight.x()) < 2) throw new AssertionError("The mid air aim didn't follow the look: " + aim + ", " + flight);
		worldShot(context, "leap-mid-air-scale2");
		close(flight, land(context), "mid air");

		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withWaypoints(s.waypoints().withLeapArc(false).withLeapColor(0x55FF55))));
		leapStart(context, server, TEST_PITCH);
		predicted(context, "ring only");
		worldShot(context, "leap-ring-only-scale2");
		context.setScreen(() -> new SettingsScreen(null));
		context.waitTicks(10);
		clickLabel(context, "In a shaft");
		context.waitTicks(10);
		parkCursor(context);
		shot(context, "leap-settings-scale2");
		context.setScreen(() -> null);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withWaypoints(WaypointSettings.DEFAULTS.withLeap(true))));

		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withWaypoints(s.waypoints().withLeap(false))));
		leapStart(context, server, TEST_PITCH);
		if (context.computeOnClient(mc -> Surveyor.LEAP.shown()) != null) throw new AssertionError("A leap arc with the setting off");
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:air");
		server.runCommand("gamemode survival @a");
	}

	// takeScreenshot drops gizmos
	private static void worldShot(ClientGameTestContext context, String name) {
		CompletableFuture<Void> saved = context.computeOnClient(mc -> {
			CompletableFuture<Void> done = new CompletableFuture<>();
			Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), image -> {
				try (image) {
					Path folder = mc.gameDirectory.toPath().resolve(Screenshot.SCREENSHOT_DIR);
					Files.createDirectories(folder);
					image.writeToFile(folder.resolve(name + ".png"));
					done.complete(null);
				} catch (IOException e) {
					done.completeExceptionally(e);
				}
			});
			return done;
		});
		while (!saved.isDone()) context.waitTicks(1);
		saved.join();
	}

	private static void leapStart(ClientGameTestContext context, TestServerContext server,
			float pitch) {
		server.runCommand("tp @a 0.5 200 0.5 0 " + pitch);
		context.waitTicks(15);
	}

	private static void leap(ClientGameTestContext context, TestServerContext server) {
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(1);
		server.runOnServer(s -> {
			var player = s.getPlayerList().getPlayers().getFirst();
			player.setDeltaMovement(player.getLookAngle().scale(TEST_ALONG).add(0, TEST_LIFT, 0));
			player.hurtMarked = true;
		});
	}

	private static LeapPath.Point predicted(ClientGameTestContext context, String what) {
		LeapPath.Path path = context.computeOnClient(mc -> Surveyor.LEAP.shown());
		if (path == null || !path.landed()) throw new AssertionError("No landing ring, " + what);
		return path.end();
	}

	private static LeapPath.Point landing(ClientGameTestContext context, String what) {
		LeapPath.Path path = context.computeOnClient(mc -> Surveyor.LEAP.landing());
		if (path == null || !path.landed()) throw new AssertionError("No landing mark, " + what);
		return path.end();
	}

	private static LeapPath.Point land(ClientGameTestContext context) {
		context.waitFor(mc -> !mc.player.onGround(), 40);
		context.waitFor(mc -> mc.player.onGround(), 200);
		double last = Double.NaN;
		for (int tick = 0; tick < 100; tick++) {
			double speed = context.computeOnClient(mc -> mc.player.getDeltaMovement().horizontalDistance());
			if (speed * speed < 9.0E-6 || Math.abs(speed - last) < 0.005) break;
			last = speed;
			context.waitTicks(1);
		}
		LeapPath.Point at = context.computeOnClient(mc -> new LeapPath.Point(mc.player.getX(), mc.player.getY(), mc.player.getZ()));
		context.waitTicks(10);
		return at;
	}

	private static void close(LeapPath.Point ring, LeapPath.Point landed, String what) {
		double off = Math.sqrt(Math.pow(ring.x() - landed.x(), 2) + Math.pow(ring.y() - landed.y(), 2) + Math.pow(ring.z() - landed.z(), 2));
		System.out.println("[leap] " + what + ": ring " + ring + ", landed " + landed + ", off " + off);
		if (off > LEAP_CLOSE) throw new AssertionError("Leap ring off by " + off + " blocks, " + what + ": ring " + ring + ", landed " + landed);
	}

	private static void entryTitleShots(ClientGameTestContext context) {
		EntryTemplate own = new EntryTemplate("&e&l{shaft_name}",
				List.of("&9{corpses:lapis} Lapis &6{corpses:umber} Umber &7{corpses:tungsten} Tungsten &b{corpses:vanguard} Vanguard",
						"&eEvent: &f{event}", "&7Mayhem: &f{mayhem}", "&7Dry: &f{dry}"),
				"{corpses:vanguard} >= 1 &a");
		EntryTemplate corpseLine = new EntryTemplate("{shaft_name}", List.of("{corpse_list}", "&7Mayhem: &f{mayhem}", "{event}", "{verdict}"), "");
		for (int scale : new int[] {2, 4}) {
			setScale(context, scale);
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withEntryTitle(s.entryTitle().withTemplate(EntryTemplate.DEFAULT))));
			context.setScreen(() -> new EntryTitleScreen(null));
			context.waitTicks(10);
			parkCursor(context);
			shot(context, "entry-title-default-scale" + scale);
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withEntryTitle(s.entryTitle().withTemplate(own))));
			context.setScreen(() -> new EntryTitleScreen(null));
			context.waitTicks(10);
			parkCursor(context);
			shot(context, "entry-title-own-scale" + scale);
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withEntryTitle(s.entryTitle().withTemplate(corpseLine))));
			context.setScreen(() -> new EntryTitleScreen(null));
			context.waitTicks(10);
			parkCursor(context);
			shot(context, "entry-title-corpses-scale" + scale);
		}
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withEntryTitle(EntryTitleSettings.DEFAULTS)));
		context.setScreen(() -> null);
		setScale(context, 2);
	}

	private static void settingsExtras(ClientGameTestContext context) {
		context.setScreen(() -> new SettingsScreen(null));
		context.waitTicks(10);
		clickLabel(context, "In a shaft");
		context.waitTicks(10);
		hover(context, label("Mine or skip"), "Mine or skip row");
		shot(context, "settings-help-verdict-scale2");
		parkCursor(context);
		clickLabel(context, "Coins");
		context.waitTicks(10);
		scrollIn(context, label("Ironman"), -60);
		context.takeScreenshot("settings-money-bottom-scale2");
		hover(context, label("Keys"), "keys row");
		shot(context, "settings-help-keys-scale2");
		hover(context, label("Sell to"), "Sell to row");
		shot(context, "settings-help-sell-to-scale2");
		click(context, button("Sell offer"), "Sell offer button");
		context.waitTicks(10);
		hover(context, label("Sell offers within"), "Sell offers within row");
		shot(context, "settings-sell-offer-on-scale2");
		click(context, button("Sell offer"), "Sell offer button");
		context.waitTicks(10);
		hover(context, label("Gem tier"), "Gem tier row");
		shot(context, "settings-help-choice-scale2");
		openDrop(context, "Gem tier");
		hover(context, inList("Fine"), "Fine option");
		shot(context, "settings-dropdown-scale2");
		click(context, label("Ironman"), "outside the list");
		context.waitTicks(5);
		reveal(context, label("Metal tier"), "Metal tier row");
		openDrop(context, "Metal tier");
		hover(context, inList("Plate"), "Plate option");
		shot(context, "settings-metal-tier-scale2");
		click(context, inList("Plate"), "Plate option");
		context.waitTicks(10);
		hover(context, label("Metal tier"), "Metal tier row");
		shot(context, "settings-metal-plate-scale2");
		parkCursor(context);
		reveal(context, label("Rare corpse drops in Coins / h"), "Rare drops row");
		openDrop(context, "Rare corpse drops in Coins / h");
		hover(context, inList("As dropped"), "As dropped option");
		shot(context, "settings-rare-drops-scale2");
		click(context, label("Ironman"), "outside the list");
		context.waitTicks(5);
		reveal(context, label("Vanguard sales"), "Vanguard sales row");
		hover(context, label("Vanguard sales"), "Vanguard sales row");
		shot(context, "settings-vanguard-sales-scale2");
		parkCursor(context);
		reveal(context, label("Ironman"), "Ironman row");
		hover(context, first(Switch.class), "Ironman switch");
		shot(context, "settings-toggle-tip-scale2");
		click(context, first(Switch.class), "Ironman switch");
		context.waitTicks(10);
		context.takeScreenshot("settings-ironman-on-scale2");
		hover(context, sibling(label("Ironman"), 1), "reset icon");
		shot(context, "settings-reset-tip-scale2");
		parkCursor(context);
		context.waitTicks(5);
		hover(context, button("Reset all"), "Reset all");
		shot(context, "settings-reset-all-tip-scale2");
		click(context, button("Reset all"), "Reset all");
		context.waitTicks(5);
		hover(context, button("Really reset all?"), "armed reset all");
		shot(context, "settings-reset-confirm-scale2");
		click(context, button("Really reset all?"), "Really reset all");
		context.waitTicks(10);
		context.takeScreenshot("settings-reset-done-scale2");
		hover(context, label("Bug reports"), "Bug reports entry");
		shot(context, "settings-side-hover-scale2");
		parkCursor(context);

		clickLabel(context, "In a shaft");
		context.waitTicks(10);
		for (String[] row : new String[][]{{"Entry title", "title"}, {"Fossil waypoints", "waypoint"}, {"Toast style", "toast"}}) {
			hover(context, label(row[0]), row[0]);
			shot(context, "settings-preview-" + row[1] + "-scale2");
		}
		pick(context, "Shaft summary", "Both");
		pick(context, "Toast style", "Frame");
		context.waitTicks(5);
		hover(context, label("Shaft summary"), "Shaft summary");
		shot(context, "settings-changed-both-scale2");
		hover(context, label("Toast style"), "Toast style");
		shot(context, "settings-changed-frame-scale2");
		pick(context, "Shaft summary", "Chat");
		context.waitTicks(10);
		hover(context, label("Shaft summary"), "Shaft summary");
		shot(context, "settings-folded-toast-scale2");
		click(context, first(Switch.class), "Entry title switch");
		context.waitTicks(10);
		hover(context, label("Entry title"), "Entry title");
		shot(context, "settings-folded-title-scale2");
		parkCursor(context);

		Finder swatch = child(child(up(label("Fossil waypoints"), 3), 2), 0);
		hover(context, swatch, "waypoint swatch");
		shot(context, "settings-swatch-tip-scale2");
		click(context, swatch, "waypoint swatch");
		context.waitTicks(10);
		context.takeScreenshot("settings-color-picker-scale2");
		click(context, swatch, "waypoint swatch");
		context.waitTicks(5);

		click(context, first(TextBoxComponent.class), "search");
		context.getInput().typeChars("toast");
		context.waitTicks(10);
		context.takeScreenshot("settings-search-folded-scale2");
		backspace(context, 5);
		context.getInput().typeChars("price");
		context.waitTicks(10);
		context.takeScreenshot("settings-search-scale2");
		backspace(context, 5);
		context.getInput().typeChars("zzz");
		context.waitTicks(10);
		context.takeScreenshot("settings-search-none-scale2");
		backspace(context, 3);
		context.waitTicks(5);
		parkCursor(context);
		context.waitTicks(5);
		click(context, button("Reset all"), "Reset all");
		context.waitTicks(5);
		click(context, button("Really reset all?"), "Really reset all");
		context.waitTicks(10);

		clickLabel(context, "Bug reports");
		context.waitTicks(10);
		click(context, first(TextBoxComponent.class), "search");
		context.getInput().typeChars("keep");
		context.waitTicks(10);
		context.takeScreenshot("settings-search-keep-scale2");
		backspace(context, 4);
		context.waitTicks(5);
		pick(context, "Auto-log", "Off");
		context.waitTicks(10);
		pick(context, "Auto-log", "Mining areas");
		context.waitTicks(10);
		context.takeScreenshot("settings-dev-auto-scale2");
		int indent = context.computeOnClient(mc -> findLabel(root(mc), "Keep game logs").x() - findLabel(root(mc), "Auto-log").x());
		if (indent != 10) throw new AssertionError("Keep game logs sits " + indent + " px in, not 10");
		hoverLabel(context, "Developer log");
		context.waitTicks(5);
		hover(context, sibling(nthLabel("Developer log", 1), 1), "developer log info icon");
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(5);
		context.takeScreenshot("settings-dev-log-info-scale2");
		click(context, r -> firstOf(up(label("Developer log"), 3).find(r), Switch.class), "Developer log switch");
		context.waitTicks(5);
		hoverLabel(context, "Log screens");
		shot(context, "settings-dev-log-on-scale2");
		click(context, r -> firstOf(up(label("Developer log"), 3).find(r), Switch.class), "Developer log switch off");
		context.waitTicks(5);
		pick(context, "Auto-log", "Off");
		context.waitTicks(10);

		click(context, button("Edit HUD"), "Edit HUD");
		context.waitTicks(10);
		context.takeScreenshot("settings-hud-editor-scale2");
		click(context, button("Done"), "Edit HUD done");
		context.waitTicks(10);
		context.takeScreenshot("settings-hud-back-scale2");
	}

	private static void cooldownShots(ClientGameTestContext context) {
		context.setScreen(() -> new SettingsScreen(null));
		context.waitTicks(10);
		clickLabel(context, "Mining");
		context.waitTicks(10);
		reveal(context, label("Block early entry"), "Block early entry row");
		hoverLabel(context, "Shaft cooldown");
		shot(context, "settings-cooldown-scale2");
		hoverLabel(context, "Block early entry");
		shot(context, "settings-block-entry-scale2");
		parkCursor(context);

		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		clickButton(context, "+ New box");
		context.waitTicks(10);
		parkCursor(context);
		context.getInput().typeChars("cooldown");
		context.waitTicks(5);
		context.takeScreenshot("hud-cooldown-search-scale2");
		click(context, label("Shaft cooldown"), "Shaft cooldown");
		context.waitTicks(10);
		context.takeScreenshot("hud-cooldown-added-scale2");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(10);
		context.takeScreenshot("hud-cooldown-box-scale2");
		hover(context, sibling(button("+ New box"), -2), "undo");
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(5);

		context.setScreen(() -> null);
		context.runOnClient(mc -> Surveyor.ENTRY_COOLDOWN.showWait(12_000, System.currentTimeMillis()));
		context.waitTicks(10);
		context.takeScreenshot("cooldown-wait-title-scale2");
		context.runOnClient(mc -> Surveyor.ENTRY_COOLDOWN.showOver(System.currentTimeMillis()));
		context.waitTicks(10);
		context.takeScreenshot("cooldown-over-title-scale2");

		context.runOnClient(mc -> Surveyor.ENTRY_COOLDOWN.onEntered(System.currentTimeMillis() - 18_000));
		openEntryMenu(context);
		context.takeScreenshot("cooldown-menu-scale2");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMining(s.mining().withBlockEarlyEntry(true))));
		context.waitTicks(5);
		context.takeScreenshot("cooldown-menu-blocked-scale2");
		context.runOnClient(mc -> Surveyor.ENTRY_COOLDOWN.onEntered(System.currentTimeMillis() - 30_000));
		context.waitTicks(4);
		context.takeScreenshot("cooldown-menu-go-scale2");
		context.runOnClient(mc -> Surveyor.ENTRY_COOLDOWN.onEntered(System.currentTimeMillis() - 18_000));
		clickEntrySlot(context, 13);
		if (!carried(context).isEmpty()) throw new AssertionError("Enter click not blocked, carried " + carried(context));
		clickEntrySlot(context, 31);
		if (!carried(context).is(Items.BARRIER)) throw new AssertionError("Close click blocked, carried " + carried(context));
		clickEntrySlot(context, 31);
		openEntryMenu(context);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMining(s.mining().withBlockEarlyEntry(false))));
		clickEntrySlot(context, 13);
		if (!carried(context).is(Items.IRON_PICKAXE)) throw new AssertionError("Enter click blocked w/ the setting off, carried " + carried(context));
		context.runOnClient(mc -> Surveyor.ENTRY_COOLDOWN.onEntered(Long.MIN_VALUE / 2));
		context.setScreen(() -> null);
		context.runOnClient(mc -> mc.player.containerMenu = mc.player.inventoryMenu);
	}

	private static void gemPriceShots(ClientGameTestContext context) {
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		clickButton(context, "+ New box");
		context.waitTicks(10);
		parkCursor(context);
		context.getInput().typeChars("gem");
		context.waitTicks(5);
		context.takeScreenshot("hud-gem-price-search-scale2");
		click(context, label("Gem price"), "Gem price");
		context.waitTicks(10);
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(10);
		context.takeScreenshot("hud-gem-price-box-scale2");
		hover(context, sibling(button("+ New box"), -2), "undo");
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(5);
		context.setScreen(() -> null);
	}

	private static void xpShots(ClientGameTestContext context) {
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withSkills(s.skills().withMiningTotal(622_721_426L))));
		context.setScreen(() -> new SettingsScreen(null));
		context.waitTicks(10);
		clickLabel(context, "Mining");
		context.waitTicks(10);
		reveal(context, label("Mining level up"), "Mining level up row");
		hoverLabel(context, "Mining level up");
		shot(context, "settings-level-up-scale2");
		parkCursor(context);

		String before = context.computeOnClient(mc -> Surveyor.HUD.layout().toJson());
		context.runOnClient(mc -> {
			HudLayout layout = HudLayout.fromJson(before);
			HudLayout.Box box = HudLayout.presets().stream().filter(p -> p.name().equals("Consumables")).findFirst().orElseThrow().box().get();
			box.id = "mining_xp_test";
			box.title = "Mining";
			box.showTitle = true;
			box.lines.clear();
			box.lines.add(new HudLayout.Line(HudValue.MINING_XP));
			HudLayout.Line perHour = new HudLayout.Line(HudValue.MINING_XP);
			perHour.setRange(HudValue.Range.PER_HOUR);
			box.lines.add(perHour);
			HudLayout.Line level = new HudLayout.Line(HudValue.MINING_LEVEL);
			level.format = 1;
			level.showAs = "both";
			box.lines.add(level);
			box.lines.add(new HudLayout.Line(HudValue.NEXT_LEVEL));
			layout.boxes.add(box);
			Surveyor.HUD.setLayout(layout);
		});
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		context.takeScreenshot("hud-mining-xp-scale2");
		clickButton(context, "+ New box");
		context.waitTicks(10);
		parkCursor(context);
		context.getInput().typeChars("mining");
		context.waitTicks(5);
		context.takeScreenshot("hud-mining-xp-search-scale2");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(5);
		context.setScreen(() -> null);
		context.runOnClient(mc -> Surveyor.HUD.setLayout(HudLayout.fromJson(before)));

		context.runOnClient(mc -> Surveyor.SKILLS.show(84, System.currentTimeMillis()));
		context.waitTicks(10);
		context.takeScreenshot("mining-level-up-title-scale2");

		openJournal(context);
		clickButton(context, "Stats");
		context.waitTicks(10);
		hoverLabel(context, "Mining XP");
		context.takeScreenshot("stats-mining-xp-scale2");
		parkCursor(context);
		context.setScreen(() -> null);
	}

	private static void openEntryMenu(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			SimpleContainer items = new SimpleContainer(36);
			for (int i = 0; i < 36; i++) items.setItem(i, new ItemStack(Items.STAINED_GLASS_PANE.pick(DyeColor.BLACK)));
			items.setItem(13, named(Items.IRON_PICKAXE, "Enter Mineshaft", ChatFormatting.GREEN));
			items.setItem(31, named(Items.BARRIER, "Close", ChatFormatting.RED));
			items.setItem(32, named(Items.REDSTONE_TORCH, "Mineshaft Info!", ChatFormatting.GREEN));
			ChestMenu menu = new ChestMenu(MenuType.GENERIC_9x4, 77, mc.player.getInventory(), items, 4);
			mc.player.containerMenu = menu;
			mc.gui.setScreen(new ContainerScreen(menu, mc.player.getInventory(), Component.literal("Glacite Mineshaft")));
		});
		context.waitTicks(10);
	}

	private static ItemStack named(Item item, String name, ChatFormatting color) {
		ItemStack stack = new ItemStack(item);
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(name).withStyle(color));
		return stack;
	}

	private static ItemStack carried(ClientGameTestContext context) {
		return context.computeOnClient(mc -> mc.player.containerMenu.getCarried().copy());
	}

	private static void clickEntrySlot(ClientGameTestContext context, int index) {
		double[] at = context.computeOnClient(mc -> {
			AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) mc.gui.screen();
			AbstractContainerScreenAccessor pos = (AbstractContainerScreenAccessor) screen;
			Slot slot = screen.getMenu().slots.get(index);
			int scale = mc.getWindow().getGuiScale();
			return new double[]{(pos.skysurveyor$getLeftPos() + slot.x + 8) * scale, (pos.skysurveyor$getTopPos() + slot.y + 8) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(3);
		parkCursor(context);
	}

	private static void editorExtras(ClientGameTestContext context) {
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		hover(context, button("+ New box"), "+ New box");
		shot(context, "hud-toolbar-tip-scale2");
		click(context, button("Reset all"), "Reset all");
		context.waitTicks(5);
		context.takeScreenshot("hud-reset-armed-scale2");
		clickLabel(context, "Edit HUD");
		context.waitTicks(5);

		clickButton(context, "+ Preset");
		context.waitTicks(5);
		hover(context, label("Spawn"), "Spawn preset");
		shot(context, "hud-preset-tip-scale2");
		click(context, label("Performance"), "Performance preset");
		context.waitTicks(10);
		context.takeScreenshot("hud-preset-added-scale2");
		clickLabel(context, "HUD");
		context.waitTicks(5);

		clickBox(context, "spawn");
		context.waitTicks(10);
		Finder linesHead = up(label("Lines (…"), 1);
		Finder firstLine = sibling(linesHead, 1);
		hover(context, child(firstLine, 2), "line text");
		shot(context, "hud-line-tip-scale2");
		Finder tag = r -> child(sibling(linesHead, 2), 3).find(r) instanceof LabelComponent label
				&& !"›".equals(ChatFormatting.stripFormatting(label.text().getString())) ? label : null;
		maybeHover(context, tag, "hud-period-tip-scale2");
		hover(context, label("Elsewhere"), "Elsewhere check");
		shot(context, "hud-showin-tip-scale2");
		click(context, sibling(label("Labels"), 1), "labels colour");
		context.waitTicks(5);
		context.takeScreenshot("hud-color-menu-scale2");
		hover(context, child(child(child(lastRootChild(), -1), -1), 3), "colour swatch");
		shot(context, "hud-color-swatch-tip-scale2");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(5);
		click(context, first(TextBoxComponent.class), "title field");
		context.getInput().pressKey(GLFW.GLFW_KEY_END);
		context.getInput().typeChars(" test");
		context.waitTicks(10);
		context.takeScreenshot("hud-title-edit-scale2");
		click(context, child(child(up(linesHead, 1), -1), 0), "Delete box");
		context.waitTicks(5);
		context.takeScreenshot("hud-delete-armed-scale2");
		click(context, label("Lines (…"), "Lines heading");
		context.waitTicks(5);

		click(context, firstLine, "first line");
		context.waitTicks(10);
		context.takeScreenshot("hud-line-page-scale2");
		hover(context, sibling(up(label("Mode"), 1), -1), "line preview");
		shot(context, "hud-line-preview-tip-scale2");
		if (has(context, label("Period"))) {
			hover(context, child(sibling(label("Period"), 1), 0), "period choice");
			shot(context, "hud-line-period-choice-tip-scale2");
		} else {
			skip("hud-line-period-choice-tip (no Period row)");
		}
		click(context, sibling(label("Colour"), 1), "line colour");
		context.waitTicks(5);
		context.takeScreenshot("hud-line-color-menu-scale2");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(5);
		click(context, button("Advanced"), "Advanced");
		context.waitTicks(10);
		context.takeScreenshot("hud-line-advanced-scale2");
		hover(context, label("{…"), "value list row");
		shot(context, "hud-value-tip-scale2");
		click(context, first(TextBoxComponent.class), "value search");
		context.getInput().typeChars("coin");
		context.waitTicks(10);
		context.takeScreenshot("hud-value-search-scale2");
		backspace(context, 4);
		context.waitTicks(5);
		hover(context, label("Colour rules"), "rules heading");
		shot(context, "hud-rules-tip-scale2");
		click(context, button("+ Rule"), "+ Rule");
		context.waitTicks(10);
		context.takeScreenshot("hud-rule-added-scale2");
		click(context, button("Values"), "Values");
		context.waitTicks(10);
		context.takeScreenshot("hud-line-advanced-nolist-scale2");
		click(context, button("Values"), "Values");
		context.waitTicks(5);
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(10);
		context.takeScreenshot("hud-box-after-advanced-scale2");

		clickButton(context, "?");
		context.waitTicks(5);
		context.takeScreenshot("hud-help-box-scale2");
		clickButton(context, "?");
		context.waitTicks(5);

		clickButton(context, "+ New box");
		context.waitTicks(10);
		context.takeScreenshot("hud-new-box-scale2");
		hover(context, sibling(up(label("Pick a value…"), 1), 2), "first value");
		shot(context, "hud-add-line-tip-scale2");
		scrollIn(context, label("Pick a value…"), -10);
		context.takeScreenshot("hud-add-line-scrolled-scale2");
		scrollIn(context, label("Pick a value…"), -300);
		context.takeScreenshot("hud-add-line-bottom-scale2");
		parkCursor(context);
		context.getInput().typeChars("pity");
		context.waitTicks(5);
		context.takeScreenshot("hud-add-line-search-scale2");
		click(context, label("Shaft pity"), "Shaft pity");
		context.waitTicks(10);
		context.takeScreenshot("hud-add-line-added-scale2");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(10);
		context.takeScreenshot("hud-new-box-empty-scale2");
		hover(context, sibling(button("+ New box"), -2), "undo");
		shot(context, "hud-undo-tip-scale2");
		hover(context, sibling(button("+ New box"), -1), "redo");
		shot(context, "hud-redo-tip-scale2");

		String[] drops = context.computeOnClient(mc -> {
			for (HudLayout.Box box : Surveyor.HUD.layout().boxes) {
				for (int i = 0; i < box.lines.size(); i++) {
					if (box.lines.get(i).hudValue() == HudValue.DROPS) return new String[]{box.id, String.valueOf(i)};
				}
			}
			return null;
		});
		if (drops != null) {
			clickLabel(context, "HUD");
			context.waitTicks(5);
			clickBox(context, drops[0]);
			context.waitTicks(10);
			click(context, sibling(up(label("Lines (…"), 1), 1 + Integer.parseInt(drops[1])), "drops line");
			context.waitTicks(10);
			context.takeScreenshot("hud-drops-page-scale2");
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitTicks(10);
		} else {
			skip("hud-drops-page (no drops line)");
		}

		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withSummary(s.summary().withPosition(SummarySettings.Position.MOVABLE))));
		clickLabel(context, "HUD");
		context.waitTicks(10);
		context.takeScreenshot("hud-editor-toast-scale2");
		clickBox(context, HudLayout.TOAST_ID);
		context.waitTicks(10);
		context.takeScreenshot("hud-toast-page-scale2");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withSummary(s.summary().withPosition(SummarySettings.Position.TOP_RIGHT))));
		context.waitTicks(5);
	}

	private static void overlays(ClientGameTestContext context) {
		context.setScreen(() -> null);
		context.waitTicks(10);
		for (SummarySettings.Style style : SummarySettings.Style.values()) {
			context.runOnClient(mc -> {
				mc.gui.toastManager().clear();
				JournalEntry last = Surveyor.JOURNAL.entries().getLast();
				ToastText text = ToastText.of(last, null, Surveyor.MONEY.value(last), false);
				mc.gui.toastManager().addToast(new ShaftToast(mc.font, text, style, 20));
			});
			context.waitTicks(25);
			context.takeScreenshot("toast-" + style.name().toLowerCase(Locale.ROOT) + "-scale2");
		}
		context.runOnClient(mc -> mc.gui.toastManager().clear());
		context.runOnClient(mc -> {
			HudLayout layout = Surveyor.HUD.layout();
			layout.boxes.forEach(box -> box.showElsewhere = true);
			Surveyor.HUD.setLayout(layout);
		});
		context.waitTicks(20);
		context.takeScreenshot("world-hud-scale2");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withDev(s.dev().withDebugOverlay(true))));
		context.waitTicks(20);
		context.takeScreenshot("world-debug-overlay-scale2");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withDev(s.dev().withDebugOverlay(false))));
	}

	private static void badgeShots(ClientGameTestContext context) {
		chatModCheck(context);
		for (int scale : SCALES) {
			setScale(context, scale);
			context.setScreen(() -> new SettingsScreen(null));
			context.waitTicks(10);
			clickLabel(context, "Badges");
			context.waitTicks(10);
			context.takeScreenshot("badges-settings-scale" + scale);
		}
		context.setScreen(() -> null);
		for (Placement placement : Placement.values()) {
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withBadges(s.badges().withPlacement(placement))));
			String name = switch (placement) {
				case FRONT -> "";
				case BEFORE_NAME -> "-before";
				case AFTER -> "-after";
			};
			int[] scales = placement == Placement.FRONT ? SCALES : new int[] {2};
			chatShots(context, name, scales);
			tabShots(context, name, scales);
			nametagShots(context, name);
			loreShots(context, name, scales);
		}
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withBadges(BadgeSettings.DEFAULTS)));
		setScale(context, 2);
	}

	private static void chatModCheck(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			OtherChatSeen.last = null;
			mc.gui.hud.getChat().addServerSystemMessage(prinsesAllChat());
		});
		context.waitTicks(2);
		context.runOnClient(mc -> {
			String seen = OtherChatSeen.last;
			if (seen == null || seen.equals(prinsesAllChat().getString()))
				throw new AssertionError("other chat mod got no badge: " + seen);
			System.out.println("[shots] other chat mod saw: " + seen);
			mc.gui.hud.getChat().clearMessages(false);
		});
	}

	private static void chatShots(ClientGameTestContext context, String name, int[] scales) {
		for (int scale : scales) {
			setScale(context, scale);
			context.setScreen(() -> null);
			context.runOnClient(mc -> {
				ChatComponent chat = mc.gui.hud.getChat();
				chat.clearMessages(false);
				chat.addClientSystemMessage(Component.literal("§8[§e91§8] §7IceCrawler_§7: anyone got an umber key"));
				chat.addClientSystemMessage(Surveyor.BADGES.decorate(Component.literal("§2Guild > §b[MVP§a+§b] Prinses §3[Officer]§f: 7 lapis in a jade shaft lol")));
				chat.addClientSystemMessage(Component.literal("§8[§3266§8] §a[VIP] TunnelRat42§f: gg"));
				chat.addClientSystemMessage(Surveyor.BADGES.decorate(Component.literal("§dFrom §b[MVP§a+§b] Prinses§7: the cold timer works now")));
				chat.addClientSystemMessage(Surveyor.BADGES.decorate(Component.literal("§9Party §8> §b[MVP§a+§b] Prinses§f: warping in 5")));
				chat.addClientSystemMessage(Surveyor.BADGES.decorate(prinsesAllChat()));
			});
			context.waitTicks(5);
			context.takeScreenshot("badges-chat" + name + "-scale" + scale);
			if (!name.isEmpty()) continue;
			context.setScreen(() -> new ChatScreen("", false));
			context.waitTicks(5);
			context.runOnClient(mc -> {
				double x = 4 + mc.font.width("[") + 4;
				double y = mc.getWindow().getGuiScaledHeight() - 44;
				int guiScale = mc.getWindow().getGuiScale();
				setMouse(mc, x * guiScale, y * guiScale);
			});
			context.waitTicks(2);
			context.runOnClient(mc -> setMouse(mc, mouse(mc, "xpos"), mouse(mc, "ypos")));
			shot(context, "badges-hover-scale" + scale);
			parkCursor(context);
			context.setScreen(() -> null);
		}
		context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
	}

	private static void loreShots(ClientGameTestContext context, String name, int[] scales) {
		loreShots(context, "badges-lore" + name, scales, Items.ROTTEN_FLESH, "§6Digested Mosquito",
				List.of("§eRight-click to view recipes!", "", "§6§lLEGENDARY", "§8§m-----------------", "§7Seller: §b[MVP§a+§b] Prinses",
						"§7Buy it now: §623,999,900 coins", "", "§7Ends in: §e3d", "", "§eClick to inspect!"));
		loreShots(context, "badges-pf" + name, scales, Items.PLAYER_HEAD, "§bPrinses's Party",
				List.of("§7Dungeon: §bMaster Mode The Catacombs", "§7Floor: §bFloor I", "§7Note: §f41", "§7Dungeon Level Required: §b40", "",
						"§7Members: ", "§r §bPrinses§f: §eArcher§b (§e37§b)",
						"§r§8[§aT§8] §6Mole_22 §8[§e38 §7| §642§8] §8[§32.64K §7| §b4.6§8] §8[§a2:36§8]", "§8 Empty", "§8 Empty", "§8 Empty", "",
						"§eClick to join!"));
	}

	private static void loreShots(ClientGameTestContext context, String prefix, int[] scales, Item item, String name, List<String> lines) {
		context.runOnClient(mc -> {
			ItemStack stack = new ItemStack(item);
			stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
			List<Component> lore = new ArrayList<>();
			for (String line : lines) {
				lore.add(Component.literal(line));
			}
			stack.set(DataComponents.LORE, new ItemLore(lore));
			mc.player.getInventory().setItem(0, stack);
		});
		for (int scale : scales) {
			setScale(context, scale);
			context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
			context.waitTicks(5);
			context.runOnClient(mc -> {
				AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) mc.gui.screen();
				int guiScale = mc.getWindow().getGuiScale();
				setMouse(mc, (containerPos(screen, "leftPos") + 16) * guiScale, (containerPos(screen, "topPos") + 150) * guiScale);
			});
			context.waitTicks(2);
			context.runOnClient(mc -> setMouse(mc, mouse(mc, "xpos"), mouse(mc, "ypos")));
			shot(context, prefix + "-scale" + scale);
			parkCursor(context);
			context.setScreen(() -> null);
		}
		context.runOnClient(mc -> mc.player.getInventory().setItem(0, ItemStack.EMPTY));
	}

	private static int containerPos(AbstractContainerScreen<?> screen, String name) {
		try {
			Field field = AbstractContainerScreen.class.getDeclaredField(name);
			field.setAccessible(true);
			return field.getInt(screen);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void nametagShots(ClientGameTestContext context, String name) {
		List<RemotePlayer> fakes = new ArrayList<>();
		context.runOnClient(mc -> {
			mc.player.setYRot(0);
			mc.player.setXRot(0);
			Scoreboard board = mc.level.getScoreboard();
			PlayerTeam mvp = board.addPlayerTeam("sv_mvp");
			mvp.setPlayerPrefix(Component.literal("§b[MVP§a+§b] "));
			mvp.setColor(Optional.of(TeamColor.AQUA));
			PlayerTeam vip = board.addPlayerTeam("sv_vip");
			vip.setPlayerPrefix(Component.literal("§a[VIP] "));
			vip.setColor(Optional.of(TeamColor.GREEN));
			Object[][] players = {{"a50427ae-48e9-4dfa-b44e-f2814d58eda0", "Prinses", mvp, -0.9, 2.6}, {UUID.nameUUIDFromBytes("rat".getBytes()).toString(), "TunnelRat42", vip, 1.2, 4.0}};
			for (Object[] p : players) {
				RemotePlayer fake = new RemotePlayer(mc.level, new GameProfile(UUID.fromString((String) p[0]), (String) p[1]));
				fake.setId(900_000 + fakes.size());
				fake.snapTo(mc.player.getX() + (double) p[3], mc.player.getY(), mc.player.getZ() + (double) p[4], 180, 0);
				fake.setYHeadRot(180);
				fake.setYBodyRot(180);
				board.addPlayerToTeam((String) p[1], (PlayerTeam) p[2]);
				mc.level.addEntity(fake);
				fakes.add(fake);
			}
		});
		context.waitTicks(10);
		context.takeScreenshot("badges-nametag" + name);
		context.runOnClient(mc -> {
			for (RemotePlayer fake : fakes) mc.level.removeEntity(fake.getId(), Entity.RemovalReason.DISCARDED);
			Scoreboard board = mc.level.getScoreboard();
			board.removePlayerTeam(board.getPlayerTeam("sv_mvp"));
			board.removePlayerTeam(board.getPlayerTeam("sv_vip"));
		});
	}

	private static void tabShots(ClientGameTestContext context, String name, int[] scales) {
		List<String> lines = List.of("§r         §a§lPlayers §f(5)", "§8[§d338§8] §bPrinses §7α", "§8[§5393§8] §bTunnelRat42 §b§lᛝ§7♲",
				"§8[§6403§8] §bIceCrawler_", "§8[§2180§8] §aGreenGem §7§l⚝§7♲", "§8[§715§8] §7lapislad", "§r               §3§lInfo",
				"§b§lArea: §7Dwarven Mines", "§r Server: §8mini18BU");
		List<PlayerInfo> fakes = new ArrayList<>();
		context.runOnClient(mc -> {
			for (int i = 0; i < lines.size(); i++) {
				PlayerInfo info = new PlayerInfo(new GameProfile(UUID.nameUUIDFromBytes(("tab" + i).getBytes()), "!tab" + i), false);
				info.setTabListDisplayName(Component.literal(lines.get(i)));
				info.setTabListOrder(100 - i);
				fakes.add(info);
				tabEntries(mc, "playerInfoMap", Map.class).put(info.getProfile().id(), info);
				tabEntries(mc, "listedPlayers", Set.class).add(info);
			}
			mc.options.keyPlayerList.setDown(true);
		});
		for (int scale : scales) {
			setScale(context, scale);
			context.waitTicks(5);
			context.takeScreenshot("badges-tab" + name + "-scale" + scale);
		}
		context.runOnClient(mc -> {
			mc.options.keyPlayerList.setDown(false);
			for (PlayerInfo info : fakes) {
				tabEntries(mc, "playerInfoMap", Map.class).remove(info.getProfile().id());
				tabEntries(mc, "listedPlayers", Set.class).remove(info);
			}
		});
	}

	@SuppressWarnings("unchecked")
	private static <T> T tabEntries(Minecraft mc, String name, Class<T> type) {
		try {
			Field field = ClientPacketListener.class.getDeclaredField(name);
			field.setAccessible(true);
			return (T) field.get(mc.getConnection());
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void setMouse(Minecraft mc, double x, double y) {
		GLFW.glfwSetCursorPos(mc.getWindow().handle(), x, y);
		try {
			for (String name : new String[]{"xpos", "ypos"}) {
				Field field = MouseHandler.class.getDeclaredField(name);
				field.setAccessible(true);
				field.setDouble(mc.mouseHandler, name.equals("xpos") ? x : y);
			}
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static double mouse(Minecraft mc, String name) {
		try {
			Field field = MouseHandler.class.getDeclaredField(name);
			field.setAccessible(true);
			return field.getDouble(mc.mouseHandler);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static Component prinsesAllChat() {
		Style card = Style.EMPTY.withHoverEvent(new HoverEvent.ShowText(Component.literal("§b[MVP§a+§b] Prinses§f\n\n§7SkyBlock Level: §8[§d338§8]")));
		return Component.empty()
				.append(Component.literal("[").withStyle(ChatFormatting.DARK_GRAY))
				.append(Component.literal("338").withStyle(ChatFormatting.LIGHT_PURPLE))
				.append(Component.literal("] ").withStyle(ChatFormatting.DARK_GRAY))
				.append(Component.literal("α ").withStyle(ChatFormatting.GRAY))
				.append(Component.literal("[MVP").setStyle(card.withColor(ChatFormatting.AQUA)))
				.append(Component.literal("+").setStyle(card.withColor(ChatFormatting.GREEN)))
				.append(Component.literal("] Prinses").setStyle(card.withColor(ChatFormatting.AQUA)))
				.append(Component.literal(": fiesta flask").withStyle(ChatFormatting.WHITE));
	}

	private void reportShots(ClientGameTestContext context) {
		String[] size = System.getProperty("skysurveyor.report").split("x");
		context.getInput().resizeWindow(Integer.parseInt(size[0]), Integer.parseInt(size[1]));
		setScale(context, Integer.getInteger("skysurveyor.report.scale", 2));
		Surveyor.MONEY.refresh();
		context.setScreen(JournalScreen::new);
		context.waitTicks(20);
		context.takeScreenshot("their-journal");
		Long id = Long.getLong("skysurveyor.report.session");
		SessionSummary picked = id == null ? null : context.computeOnClient(mc -> JournalStats.sessions(Surveyor.JOURNAL.entries(),
				Surveyor.JOURNAL.mining(0), Surveyor.JOURNAL.breaks()).stream().filter(s -> s.id() == id).findFirst().orElse(null));
		if (picked != null && has(context, label(clock(picked.start())))) {
			click(context, label(clock(picked.start())), "their session");
			context.waitTicks(10);
			context.takeScreenshot("their-session");
			maybeHover(context, label("Length"), "their-session-length-tip");
		} else {
			skip("their-session (not in the list)");
		}
		clickButton(context, "Stats");
		context.waitTicks(10);
		context.takeScreenshot("their-stats");
		clickCalculator(context);
		context.waitTicks(40);
		context.takeScreenshot("their-guide");
		clickButton(context, "Your numbers");
		context.waitTicks(5);
		context.takeScreenshot("their-numbers");
		clickButton(context, "Past shafts");
		context.waitTicks(5);
		context.takeScreenshot("their-past");
		clickButton(context, "Shafts");
		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		context.takeScreenshot("their-hud-editor");
		context.setScreen(() -> null);
	}

	private static void shown(ClientGameTestContext context, Finder finder, String what) {
		context.runOnClient(mc -> need(mc, finder, what));
	}

	private static void foldShots(ClientGameTestContext context, int scale) {
		Finder fold = r -> findEnding(r, " not mined");
		if (!has(context, fold)) {
			skip("session-fold-open-scale" + scale + " (no not mined row)");
			return;
		}
		click(context, fold, "not mined row");
		shot(context, "session-fold-open-scale" + scale);
		if (scale == 2) {
			Finder inside = r -> findEnding(r, "Inside");
			click(context, inside, "Inside header");
			shot(context, "session-fold-sorted-scale2");
			click(context, inside, "Inside header");
			click(context, inside, "Inside header");
			context.waitTicks(5);
		}
		click(context, fold, "not mined row");
		context.waitTicks(5);
		if (scale != 2) return;
		drag(context, fold, lastLabel(lastShaftName(context)));
		shot(context, "session-fold-picked-scale2");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(5);
		rightClick(context, fold);
		shot(context, "session-fold-excluded-scale2");
		rightClick(context, fold);
		context.waitTicks(5);
	}

	private static LabelComponent findEnding(UIComponent component, String end) {
		if (component instanceof LabelComponent label && ChatFormatting.stripFormatting(label.text().getString()).endsWith(end)) return label;
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) {
				LabelComponent found = findEnding(child, end);
				if (found != null) return found;
			}
		}
		return null;
	}

	private static String lastShaftName(ClientGameTestContext context) {
		return ShaftNames.defaults().shaftName(biggestSession(context).entries().getLast().shaftId());
	}

	private static SessionSummary biggestSession(ClientGameTestContext context) {
		return context.computeOnClient(mc -> JournalStats.sessions(Surveyor.JOURNAL.entries(), Surveyor.JOURNAL.mining(0), Surveyor.JOURNAL.breaks())
				.stream().max(Comparator.comparingInt(SessionSummary::shafts)).orElseThrow(() -> new AssertionError("No sessions")));
	}

	private static String clock(long millis) {
		return CLOCK.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()));
	}

	private static void setScale(ClientGameTestContext context, int scale) {
		context.runOnClient(mc -> {
			mc.options.guiScale().set(scale);
			mc.resizeGui();
		});
	}

	private static void shot(ClientGameTestContext context, String name) {
		context.waitTicks(5);
		context.takeScreenshot(name);
	}

	private static void skip(String what) {
		SKIPPED.add(what);
	}

	private static void logSkipped() {
		System.out.println("[shots] skipped: " + (SKIPPED.isEmpty() ? "none" : String.join("; ", SKIPPED)));
	}

	private static void backspace(ClientGameTestContext context, int times) {
		for (int i = 0; i < times; i++) context.getInput().pressKey(GLFW.GLFW_KEY_BACKSPACE);
	}

	private static void clickCalculator(ClientGameTestContext context) {
		clickButton(context, has(context, button("Calculator (WIP)")) ? "Calculator (WIP)" : "Calculator");
	}

	private static void clickButton(ClientGameTestContext context, String text) {
		double[] at = context.computeOnClient(mc -> {
			ButtonComponent button = find(root(mc), text);
			if (button == null) throw new AssertionError("No button " + text + " on " + mc.gui.screen());
			int scale = mc.getWindow().getGuiScale();
			return new double[]{(button.x() + button.width() / 2.0) * scale, (button.y() + button.height() / 2.0) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		parkCursor(context);
	}

	private static void openDrop(ClientGameTestContext context, String row) {
		click(context, child(child(up(label(row), 3), -1), 0), row + " dropdown");
		context.waitTicks(5);
	}

	private static Finder inList(String text) {
		return r -> {
			UIComponent list = lastRootChild().find(r);
			if (list == null) return null;
			LabelComponent plain = findLabel(list, text);
			return plain != null ? plain : findLabel(list, text + " (default)");
		};
	}

	private static void pick(ClientGameTestContext context, String row, String option) {
		openDrop(context, row);
		click(context, inList(option), option);
		context.waitTicks(5);
	}

	private static void clickVanilla(ClientGameTestContext context, String text) {
		double[] at = context.computeOnClient(mc -> {
			for (var child : mc.gui.screen().children()) {
				if (child instanceof AbstractWidget w && text.equals(w.getMessage().getString())) {
					int scale = mc.getWindow().getGuiScale();
					return new double[]{(w.getX() + w.getWidth() / 2.0) * scale, (w.getY() + w.getHeight() / 2.0) * scale};
				}
			}
			throw new AssertionError("No vanilla button " + text + " on " + mc.gui.screen());
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		parkCursor(context);
	}

	private static void clickLabel(ClientGameTestContext context, String text) {
		hoverLabel(context, text);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		parkCursor(context);
	}

	private static void toTop(ClientGameTestContext context) {
		double[] mid = context.computeOnClient(mc -> new double[]{mc.getWindow().getWidth() / 2.0, mc.getWindow().getHeight() / 2.0});
		context.getInput().setCursorPos(mid[0], mid[1]);
		for (int i = 0; i < 4; i++) context.getInput().scroll(60);
		context.waitTicks(5);
	}

	private static void hoverLabel(ClientGameTestContext context, String text) {
		double[] at = context.computeOnClient(mc -> {
			LabelComponent label = findLabel(root(mc), text);
			if (label == null) throw new AssertionError("No label " + text + " on " + mc.gui.screen());
			int scale = mc.getWindow().getGuiScale();
			return new double[]{(label.x() + 4) * scale, (label.y() + label.height() / 2.0) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
	}

	private static void clickCell(ClientGameTestContext context, String gem, int lapis) {
		hoverCell(context, gem, lapis);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		parkCursor(context);
		context.waitTicks(5);
	}

	private static void hoverCell(ClientGameTestContext context, String rowLabel, int lapis) {
		reveal(context, label(rowLabel), rowLabel);
		double[] at = context.computeOnClient(mc -> {
			LabelComponent label = findLabel(root(mc), rowLabel);
			if (label == null) throw new AssertionError("No label " + rowLabel + " on " + mc.gui.screen());
			UIComponent row = label.parent().parent();
			List<? extends UIComponent> cells = ((ParentUIComponent) row).children();
			boolean campfire = findLabel(root(mc), "Campfire") != null && cells.size() % 10 % 7 == 1;
			UIComponent cell = cells.get(2 + (campfire ? 1 : 0) + lapis);
			int scale = mc.getWindow().getGuiScale();
			return new double[]{(cell.x() + cell.width() / 2.0) * scale, (cell.y() + cell.height() / 2.0) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
	}

	private static void hover(ClientGameTestContext context, Finder finder, String what) {
		reveal(context, finder, what);
		double[] at = context.computeOnClient(mc -> center(mc, need(mc, finder, what)));
		context.getInput().setCursorPos(at[0], at[1]);
	}

	private static void click(ClientGameTestContext context, Finder finder, String what) {
		hover(context, finder, what);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		parkCursor(context);
	}

	private static void maybeHover(ClientGameTestContext context, Finder finder, String name) {
		if (!has(context, finder)) {
			skip(name);
			return;
		}
		hover(context, finder, name);
		shot(context, name);
	}

	private static boolean has(ClientGameTestContext context, Finder finder) {
		return context.computeOnClient(mc -> finder.find(root(mc)) != null);
	}

	private static void scrollIn(ClientGameTestContext context, Finder finder, double amount) {
		double[] at = context.computeOnClient(mc -> {
			ScrollContainer<?> scroll = scrollOf(need(mc, finder, "scroll anchor"));
			if (scroll == null) throw new AssertionError("No scroll around anchor on " + mc.gui.screen());
			return center(mc, scroll);
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().scroll(amount);
		context.waitTicks(10);
		parkCursor(context);
		context.waitTicks(5);
	}

	private static void reveal(ClientGameTestContext context, Finder finder, String what) {
		for (int i = 0; i < 150; i++) {
			double[] step = context.computeOnClient(mc -> {
				UIComponent c = need(mc, finder, what);
				ScrollContainer<?> scroll = scrollOf(c);
				if (scroll == null) return null;
				int top = scroll.y();
				int bottom = scroll.y() + scroll.height();
				if (c.y() >= top && c.y() + Math.min(c.height(), 12) <= bottom) return null;
				double[] at = center(mc, scroll);
				return new double[]{at[0], at[1], c.y() < top ? 1 : -1};
			});
			if (step == null) {
				if (i > 0) context.waitTicks(8);
				return;
			}
			context.getInput().setCursorPos(step[0], step[1]);
			context.getInput().scroll(step[2]);
			context.waitTicks(3);
		}
		throw new AssertionError("Couldnt scroll to " + what);
	}

	private static ScrollContainer<?> scrollOf(UIComponent c) {
		for (UIComponent p = c.parent(); p != null; p = p.parent()) {
			if (p instanceof ScrollContainer<?> scroll) return scroll;
		}
		return null;
	}

	private static double[] center(Minecraft mc, UIComponent c) {
		int scale = mc.getWindow().getGuiScale();
		return new double[]{(c.x() + c.width() / 2.0) * scale, (c.y() + c.height() / 2.0) * scale};
	}

	private static UIComponent need(Minecraft mc, Finder finder, String what) {
		UIComponent c = finder.find(root(mc));
		if (c == null) throw new AssertionError("No " + what + " on " + mc.gui.screen());
		return c;
	}

	private static Finder label(String text) {
		return r -> findLabel(r, text);
	}

	private static Finder lastLabel(String text) {
		return r -> {
			List<LabelComponent> all = new ArrayList<>();
			allLabels(r, text, all);
			return all.isEmpty() ? null : all.getLast();
		};
	}

	private static Finder nthLabel(String text, int n) {
		return r -> {
			List<LabelComponent> all = new ArrayList<>();
			allLabels(r, text, all);
			return all.size() > n ? all.get(n) : null;
		};
	}

	private static Finder button(String text) {
		return r -> find(r, text);
	}

	private static Finder buttonStarting(String text) {
		return r -> findStarting(r, text);
	}

	private static ButtonComponent findStarting(UIComponent component, String text) {
		if (component instanceof ButtonComponent button && buttonText(button).startsWith(text)) return button;
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) {
				ButtonComponent found = findStarting(child, text);
				if (found != null) return found;
			}
		}
		return null;
	}

	private static Finder first(Class<? extends UIComponent> type) {
		return r -> firstOf(r, type);
	}

	private static Finder child(Finder of, int index) {
		return r -> {
			if (!(of.find(r) instanceof ParentUIComponent parent)) return null;
			List<? extends UIComponent> kids = parent.children();
			int i = index < 0 ? kids.size() + index : index;
			return i >= 0 && i < kids.size() ? kids.get(i) : null;
		};
	}

	private static Finder sibling(Finder of, int offset) {
		return r -> {
			UIComponent c = of.find(r);
			if (c == null || c.parent() == null) return null;
			List<? extends UIComponent> kids = c.parent().children();
			int i = kids.indexOf(c) + offset;
			return i >= 0 && i < kids.size() ? kids.get(i) : null;
		};
	}

	private static Finder up(Finder of, int levels) {
		return r -> {
			UIComponent c = of.find(r);
			for (int i = 0; i < levels && c != null; i++) c = c.parent();
			return c;
		};
	}

	private static Finder lastRootChild() {
		return r -> r instanceof ParentUIComponent parent && !parent.children().isEmpty() ? parent.children().getLast() : null;
	}

	private static Finder tallestBar() {
		return r -> {
			List<UIComponent> bars = new ArrayList<>();
			allOf(r, HoverFlow.Box.class, bars);
			return bars.stream().max(Comparator.comparingInt(UIComponent::height)).orElse(null);
		};
	}

	private static void place(ClientGameTestContext context, Boolean mines, Boolean shaft) {
		context.runOnClient(mc -> Surveyor.HUD.testPlace(mines, shaft));
		context.waitTicks(5);
	}

	private static void placeShots(ClientGameTestContext context, String name, int scale) {
		place(context, true, false);
		context.takeScreenshot(name + "-mines-scale" + scale);
		place(context, false, true);
		context.takeScreenshot(name + "-shaft-scale" + scale);
		place(context, null, null);
	}

	private static void clickBox(ClientGameTestContext context, String id) {
		double[] at = boxCenter(context, id);
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		parkCursor(context);
	}

	@SuppressWarnings("unchecked")
	private static double[] boxCenter(ClientGameTestContext context, String id) {
		return context.computeOnClient(mc -> {
			try {
				Field field = EditHudScreen.class.getDeclaredField("drawn");
				field.setAccessible(true);
				Map<HudLayout.Box, HudRenderer.Bounds> drawn = (Map<HudLayout.Box, HudRenderer.Bounds>) field.get(mc.gui.screen());
				String wanted = id != null ? id : Surveyor.HUD.layout().boxes.getFirst().id;
				for (Map.Entry<HudLayout.Box, HudRenderer.Bounds> box : drawn.entrySet()) {
					if (!wanted.equals(box.getKey().id)) continue;
					HudRenderer.Bounds b = box.getValue();
					int scale = mc.getWindow().getGuiScale();
					return new double[]{(b.x() + b.width() / 2.0) * scale, (b.y() + b.height() / 2.0) * scale};
				}
				throw new AssertionError("No box " + wanted + " drawn");
			} catch (ReflectiveOperationException e) {
				throw new AssertionError("Not the hud editor: " + mc.gui.screen(), e);
			}
		});
	}

	private static double[] helpCard(ClientGameTestContext context) {
		return context.computeOnClient(mc -> {
			try {
				Field helpField = EditHudScreen.class.getDeclaredField("help");
				helpField.setAccessible(true);
				Object help = helpField.get(mc.gui.screen());
				int x = intField(help, "x");
				int y = intField(help, "y");
				int w = intField(help, "w");
				int h = intField(help, "h");
				int full = intField(help, "height");
				int scale = mc.getWindow().getGuiScale();
				return new double[]{(x + w / 2.0) * scale, (y + h / 2.0) * scale, w, h, Math.max(0, full - h)};
			} catch (ReflectiveOperationException e) {
				throw new AssertionError("No help card on " + mc.gui.screen(), e);
			}
		});
	}

	private static int intField(Object of, String name) throws ReflectiveOperationException {
		Field field = of.getClass().getDeclaredField(name);
		field.setAccessible(true);
		return field.getInt(of);
	}

	private static LabelComponent findLabel(UIComponent component, String text) {
		if (component instanceof LabelComponent label && matches(label, text)) return label;
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) {
				LabelComponent found = findLabel(child, text);
				if (found != null) return found;
			}
		}
		return null;
	}

	private static void allLabels(UIComponent component, String text, List<LabelComponent> into) {
		if (component instanceof LabelComponent label && matches(label, text)) into.add(label);
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) allLabels(child, text, into);
		}
	}

	private static boolean matches(LabelComponent label, String text) {
		String shown = ChatFormatting.stripFormatting(label.text().getString());
		return text.equals(shown) || text.endsWith("…") && shown.startsWith(text.substring(0, text.length() - 1));
	}

	private static UIComponent firstOf(UIComponent component, Class<? extends UIComponent> type) {
		if (type.isInstance(component)) return component;
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) {
				UIComponent found = firstOf(child, type);
				if (found != null) return found;
			}
		}
		return null;
	}

	private static void allOf(UIComponent component, Class<? extends UIComponent> type, List<UIComponent> into) {
		if (type.isInstance(component)) into.add(component);
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) allOf(child, type, into);
		}
	}

	private static void parkCursor(ClientGameTestContext context) {
		context.getInput().setCursorPos(0, 0);
	}

	private static UIComponent root(Minecraft mc) {
		try {
			Field field = BaseOwoScreen.class.getDeclaredField("uiAdapter");
			field.setAccessible(true);
			return ((OwoUIAdapter<?>) field.get(mc.gui.screen())).rootComponent;
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("Not an owo screen: " + mc.gui.screen(), e);
		}
	}

	private static String buttonText(ButtonComponent button) {
		String message = ChatFormatting.stripFormatting(button.getMessage().getString());
		if (!message.isEmpty()) return message;
		try {
			Field name = button.getClass().getDeclaredField("name");
			name.setAccessible(true);
			return ChatFormatting.stripFormatting((String) name.get(button));
		} catch (ReflectiveOperationException | ClassCastException e) {
			return message;
		}
	}

	private static ButtonComponent find(UIComponent component, String text) {
		if (component instanceof ButtonComponent button && text.equals(buttonText(button))) return button;
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) {
				ButtonComponent found = find(child, text);
				if (found != null) return found;
			}
		}
		return null;
	}
}
