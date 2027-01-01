package dev.skysurveyor.gametest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.UnaryOperator;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.badges.BadgeList;
import dev.skysurveyor.card.CardShafts;
import dev.skysurveyor.card.ShareCard;
import dev.skysurveyor.detection.ItemCount;
import dev.skysurveyor.journal.FiestaUse;
import dev.skysurveyor.screen.CardScreen;

import static dev.skysurveyor.gametest.ShotKit.*;

final class CardShots {
	static void perScale(ClientGameTestContext context, int scale) {
		SurveyorShots.byDay(context, false);
		openJournal(context);
		reveal(context, label("19:03"), "flask session");
		click(context, label("19:03"), "flask session");
		context.waitTicks(10);
		if (!has(context, button("Copy card"))) clickButton(context, "Details");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withBadges(s.badges().withOwnRank(CARD_RANK, mc.getUser().getProfileId().toString()))));
		click(context, button("Copy card"), "Copy card");
		parkCursor(context);
		cardDone(context, "card-scale" + scale);
		BadgeList.Holder holder = context.computeOnClient(mc -> Surveyor.BADGES.list().holders().getFirst());
		String own = context.computeOnClient(mc -> mc.getUser().getName());
		swapCard(context, CardScreen.names(own, CARD_RANK, holder, null));
		cardDone(context, "card-badge-scale" + scale);
		if (scale == 2) {
			swapCard(context, CardScreen.names("Abcdefghijklmnop", "§6[MVP§c++§6]", holder, null), CardShots::fullCard);
			cardDone(context, "card-long-scale" + scale);
			swapCard(context, CardScreen.names(own, CARD_RANK, holder, null), CardShots::everyGem);
			cardDone(context, "card-gems-scale" + scale);
			context.getInput().resizeWindow(1280, 720);
			swapCard(context, CardScreen.names(own, CARD_RANK, holder, null));
			cardDone(context, "card-small-scale" + scale);
			context.getInput().resizeWindow(1920, 1080);
		}
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withBadges(s.badges().withOwnRank(null, null))));
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
		shown(context, button("Copy card"), "the session after Esc on the card");
		ReviewShots.onJournal(context, () -> {
			review(context, ReviewShots.ABOVE, "card-above-scale" + scale);
			review(context, ReviewShots.UNDER, "card-under-scale" + scale);
		});
		context.setScreen(() -> null);
	}

	private static void review(ClientGameTestContext context, long session, String shot) {
		ReviewShots.open(context, session);
		if (!has(context, button("Copy card"))) clickButton(context, "Details");
		clickButton(context, "Copy card");
		cardDone(context, shot);
		if (context.computeOnClient(mc -> ((CardScreen) mc.gui.screen()).card().usual() == null)) throw new AssertionError("No review on " + shot);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
	}

	private static final String CARD_RANK = "§b[MVP§c+§b]";

	private static void swapCard(ClientGameTestContext context, List<Component> names) {
		swapCard(context, names, card -> card);
	}

	private static void swapCard(ClientGameTestContext context, List<Component> names, UnaryOperator<ShareCard> change) {
		context.setScreen(() -> {
			CardScreen now = (CardScreen) Minecraft.getInstance().gui.screen();
			return new CardScreen(now.parent(), change.apply(now.card()), names);
		});
	}

	// the widest and the most of everything
	private static ShareCard fullCard(ShareCard card) {
		List<String> looted = List.of("§f12/14", "§f3/5", "§70/2", "§f4/4");
		List<CardShafts.Row> rows = new ArrayList<>();
		for (int i = 0; i < 4; i++) rows.add(new CardShafts.Row("§bAquamarine crystal", "§f12m 34s", looted, "§f1,234", "§6+123.4M"));
		rows.add(new CardShafts.Row("§7+ 12 more", "§71h 02m", looted, "§f9,876", "§6+456.7M"));
		rows.add(new CardShafts.Row("§731 not mined", "§712m 34s", looted, "§7-", "§6+12.3M"));
		List<ItemCount> loot = new ArrayList<>();
		for (String item : List.of("Flawless Onyx Gemstone", "Glacite Jewel", "Goblin Egg", "Green Goblin Egg", "Red Goblin Egg", "Yellow Goblin Egg", "Blue Goblin Egg",
				"Umber Key", "Tungsten Key", "Enchanted Umber", "Enchanted Tungsten", "Refined Umber")) {
			loot.add(new ItemCount(item, loot.isEmpty() ? 1234 : 88));
		}
		List<ShareCard.Row> wrong = new ArrayList<>();
		for (int i = 0; i < 9; i++) wrong.add(new ShareCard.Row("Fewer Glossy drops", "§c-123.4M"));
		ShareCard.Usual usual = new ShareCard.Usual("§c-123.4M / h", List.of(new ShareCard.Row("Luck", "§c-123.4M"), new ShareCard.Row("Your play", "§c-123.4M"),
				new ShareCard.Row("Unexplained", "§f+123.4M")), wrong.subList(0, 2), wrong);
		return new ShareCard(card.start(), 36_000_000, new FiestaUse(12, 47), "10th best of 1234", "§6+999.9M", "§f123.4M", "Aquamarine", card.numbers(), loot,
				new CardShafts(List.of("Lapis", "Umber", "Tungsten", "Vanguard"), "Mined", rows), usual, card.mined(), card.corpses(), card.from());
	}

	private static ShareCard everyGem(ShareCard card) {
		List<ShareCard.Row> mined = Collections.nCopies(12, new ShareCard.Row("§bAquamarine", "§f1,234 §7Fine"));
		return new ShareCard(card.start(), card.timeMillis(), card.fiesta(), card.place(), card.coins(), card.perHour(), null, card.numbers(), List.of(), card.shafts(),
				null, mined, card.corpses(), card.from());
	}

	static void cardDone(ClientGameTestContext context, String shot) {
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
}
