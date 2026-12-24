package dev.skysurveyor.screen;

import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.ScreenParts.label;

// how old the Bazaar and BIN prices are
final class PriceAges {
	private static final int GAP = 12;

	final FlowLayout row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
	private final LabelComponent bazaar = label("");
	private final LabelComponent bins = label("");
	private String bazaarText;
	private String binsText;

	PriceAges() {
		row.gap(GAP);
		row.child(bazaar);
		row.child(bins);
	}

	void update() {
		PriceBook book = Surveyor.MONEY.book();
		long now = System.currentTimeMillis();
		String bazaarNow = "§7Bazaar " + age(book.bazaarAt(), LiveMoney.BAZAAR_MAX_AGE, now);
		String binsNow = "§7Lowest BIN " + age(book.binsAt(), LiveMoney.BINS_MAX_AGE, now);
		// text() lays the page out again even when nothing changed
		if (!bazaarNow.equals(bazaarText)) bazaar.text(Component.literal(bazaarText = bazaarNow));
		if (!binsNow.equals(binsText)) bins.text(Component.literal(binsText = binsNow));
	}

	private static String age(long at, long maxAge, long now) {
		boolean fresh = at > 0 && now - at <= maxAge;
		if (!fresh && Surveyor.MONEY.refreshing()) return "§7fetching";
		if (at <= 0) return "§8never";
		return (fresh ? "§a" : "§7") + Format.ago(now - at);
	}
}
