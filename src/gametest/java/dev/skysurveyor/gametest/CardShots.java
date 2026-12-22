package dev.skysurveyor.gametest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.badges.BadgeList;
import dev.skysurveyor.card.ShareCard;
import dev.skysurveyor.screen.CardScreen;

import static dev.skysurveyor.gametest.ShotKit.*;

final class CardShots {
	static void perScale(ClientGameTestContext context, int scale) {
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
			swapCard(context, CardScreen.nameTag("Abcdefghijklmnop", "§6[MVP§c++§6]", holder, null), CardShots::longShaft);
			cardDone(context, "card-long-scale" + scale);
		}
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withBadges(s.badges().withOwnRank(null, null))));
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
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
}
