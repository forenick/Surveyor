package dev.skysurveyor.gametest;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.TextBoxComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.coleweight.LiveColeweight;
import dev.skysurveyor.coleweight.PlayerNumbers;
import dev.skysurveyor.coleweight.WeightBoard;
import dev.skysurveyor.hud.HudLayout;

import static dev.skysurveyor.gametest.ShotKit.*;

final class PlayersShots {
	// in the seeded journal, so there is something mined after it
	private static final long SINCE = Instant.parse("2026-11-21T00:00:00Z").toEpochMilli();
	private static final int PLAYERS = 5_000;
	private static final int YOURS = 1_206;
	private static final String[] NAMES = {"Quartzel", "IceVein", "Tungstona", "Parka_Pete", "kai_mines", "Topaz_Toad61", "WWWWWWWWWWWWWWWW"};

	static void perScale(ClientGameTestContext context, int scale) {
		openJournal(context);
		setBoard(context, null);
		clickButton(context, "Players");
		shot(context, "players-none-scale" + scale);
		setBoard(context, board(null));
		shot(context, "players-not-listed-scale" + scale);
		setBoard(context, board(context.computeOnClient(mc -> mc.getUser().getName())));
		shot(context, "players-scale" + scale);
		if (has(context, button("Details"))) {
			clickButton(context, "Details");
			shot(context, "players-details-scale" + scale);
			clickButton(context, "Details");
		}
		clickButton(context, "Top");
		shot(context, "players-top-scale" + scale);
		hoverLabel(context, "Tungstona");
		shot(context, "players-pointed-scale" + scale);
		for (int i = 0; i < 4; i++) context.getInput().scroll(-60);
		context.waitTicks(20);
		shot(context, "players-scrolled-scale" + scale);
		parkCursor(context);
		click(context, first(TextBoxComponent.class), "search");
		context.getInput().typeChars("t");
		context.waitTicks(5);
		context.getInput().typeChars("oad61_12");
		context.waitTicks(5);
		shot(context, "players-found-scale" + scale);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
		click(context, first(TextBoxComponent.class), "search");
		context.getInput().typeChars("kowawa");
		context.waitTicks(5);
		shot(context, "players-badge-scale" + scale);
		context.getInput().typeChars("zz");
		context.waitTicks(5);
		context.takeScreenshot("players-nobody-scale" + scale);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
		click(context, first(TextBoxComponent.class), "search");
		context.getInput().typeChars("#250");
		context.waitTicks(5);
		shot(context, "players-place-above-scale" + scale);
		context.getInput().typeChars("0");
		context.waitTicks(5);
		shot(context, "players-place-scale" + scale);
		context.getInput().typeChars("0");
		context.waitTicks(5);
		shot(context, "players-past-end-scale" + scale);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
		if (LiveColeweight.LOOKUP) lookups(context, scale);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withSkills(s.skills().withColeweightList(false))));
		context.waitTicks(10);
		shot(context, "players-off-scale" + scale);
		clickButton(context, "Turn on");
		shot(context, "players-on-again-scale" + scale);
		openSettings(context, "Coleweight leaderboard");
		shot(context, "settings-coleweight-scale" + scale);
		hud(context, scale);
		setBoard(context, null);
		context.setScreen(() -> null);
	}

	private static void lookups(ClientGameTestContext context, int scale) {
		String you = context.computeOnClient(mc -> mc.getUser().getName());
		parkCursor(context);
		clickButton(context, "Top");
		click(context, first(TextBoxComponent.class), "search");
		context.getInput().typeChars("Nobody_Knows");
		context.waitTicks(5);
		shot(context, "lookup-unlisted-scale" + scale);
		if (scale > 2) {
			clickButton(context, "Look up");
			context.waitTicks(60);
			shot(context, "lookup-from-list-scale" + scale);
			clickButton(context, "Details");
		}
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
		if (scale == 2) {
			click(context, first(TextBoxComponent.class), "search");
			context.getInput().typeChars("toad");
			context.waitTicks(5);
			shot(context, "lookup-two-buttons-scale" + scale);
			// the dev client has no account key, so this one fails
			clickButton(context, "Look up toad");
			context.waitTicks(60);
			shot(context, "lookup-no-login-scale" + scale);
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(5);
		}
		keep(context, player("Quartzel", 37_045.1, 10));
		clickButton(context, "Top");
		hoverLabel(context, "Quartzel");
		shot(context, "lookup-them-only-scale" + scale);
		keep(context, player(you, 3_402.6, 1));
		keep(context, new PlayerNumbers("IceVein", System.currentTimeMillis(), null, Map.of(), 812L, null, null, 7L));
		clickButton(context, "Top");
		hoverLabel(context, "Quartzel");
		shot(context, "lookup-them-scale" + scale);
		if (has(context, button("Details"))) {
			clickButton(context, "Details");
			shot(context, "lookup-details-scale" + scale);
			clickButton(context, "Details");
		}
		hoverLabel(context, "IceVein");
		shot(context, "lookup-hidden-scale" + scale);
		clickButton(context, "Around you");
		shot(context, "lookup-you-scale" + scale);
		setBoard(context, board(null));
		keep(context, player(you, 912.4, 1));
		shot(context, "lookup-you-low-scale" + scale);
		click(context, first(TextBoxComponent.class), "search");
		context.getInput().typeChars(you);
		context.waitTicks(5);
		shot(context, "lookup-you-typed-scale" + scale);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
		forget(context);
	}

	private static PlayerNumbers player(String name, double weight, int times) {
		Map<String, Double> parts = Map.of("Gemstone", weight * 0.6, "Mining Experience", weight * 0.12, "Glacite", weight * 0.08, "Glacite Powder", weight * 0.06,
				"Mithril", weight * 0.04, "Umber", weight * 0.03, "Timite", weight * 0.02, "Coal", weight * 0.05);
		return new PlayerNumbers(name, System.currentTimeMillis(), weight, parts, 2_299L * times, 3_227L * times, 77L * times, 10L);
	}

	// the next scale starts with nobody looked up
	private static void forget(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			try {
				Field field = LiveColeweight.class.getDeclaredField("lookups");
				field.setAccessible(true);
				Object lookups = field.get(Surveyor.COLEWEIGHT);
				for (String name : List.of("found", "weighed", "states")) {
					Field map = lookups.getClass().getDeclaredField(name);
					map.setAccessible(true);
					((Map<?, ?>) map.get(lookups)).clear();
				}
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	private static void keep(ClientGameTestContext context, PlayerNumbers player) {
		context.runOnClient(mc -> {
			try {
				Field field = LiveColeweight.class.getDeclaredField("lookups");
				field.setAccessible(true);
				Object lookups = field.get(Surveyor.COLEWEIGHT);
				Method keep = lookups.getClass().getDeclaredMethod("keep", PlayerNumbers.class);
				keep.setAccessible(true);
				keep.invoke(lookups, player);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
		context.waitTicks(10);
	}

	private static void hud(ClientGameTestContext context, int scale) {
		String before = context.computeOnClient(mc -> Surveyor.HUD.layout().toJson());
		context.runOnClient(mc -> {
			HudLayout layout = HudLayout.fromJson(before);
			layout.boxes.add(HudLayout.presets().stream().filter(preset -> preset.name().equals("Coleweight")).findFirst().orElseThrow().box().get());
			Surveyor.HUD.setLayout(layout);
		});
		openHudEditor(context);
		context.takeScreenshot("hud-coleweight-editor-scale" + scale);
		context.setScreen(() -> null);
		place(context, true, false);
		context.waitTicks(20);
		context.takeScreenshot("hud-coleweight-scale" + scale);
		place(context, null, null);
		context.runOnClient(mc -> Surveyor.HUD.setLayout(HudLayout.fromJson(before)));
	}

	private static WeightBoard board(String you) {
		List<WeightBoard.Row> rows = new ArrayList<>();
		for (int i = 1; i <= PLAYERS; i++) {
			String name = i <= NAMES.length ? NAMES[i - 1] : i == 779 ? "KowawaBungle" : NAMES[i % 6] + "_" + i;
			rows.add(new WeightBoard.Row(i, i == YOURS && you != null ? you : name, 37_045.1 / Math.pow(i, 0.36), SINCE));
		}
		return new WeightBoard(System.currentTimeMillis(), Map.of(), rows);
	}

	private static void setBoard(ClientGameTestContext context, WeightBoard board) {
		context.runOnClient(mc -> {
			try {
				Field feed = Surveyor.COLEWEIGHT.getClass().getDeclaredField("feed");
				feed.setAccessible(true);
				Object boardFeed = feed.get(Surveyor.COLEWEIGHT);
				Field nextAt = boardFeed.getClass().getDeclaredField("nextAt");
				nextAt.setAccessible(true);
				nextAt.set(boardFeed, Long.MAX_VALUE);
				Field boardField = boardFeed.getClass().getDeclaredField("board");
				boardField.setAccessible(true);
				boardField.set(boardFeed, board);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
		context.waitTicks(10);
	}
}
