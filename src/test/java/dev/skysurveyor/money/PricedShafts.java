package dev.skysurveyor.money;

import java.util.HashMap;
import java.util.Map;

import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.money.ShaftValue.Line;
import dev.skysurveyor.money.ShaftValue.Part;
import dev.skysurveyor.settings.MoneySettings;

public final class PricedShafts {
	public static final MoneySettings INSTA_SELL = MoneySettings.DEFAULTS.withSellPrice(MoneySettings.SellPrice.INSTA_SELL)
			.withGemTier(MoneySettings.GemTier.FLAWLESS);

	private final Map<JournalEntry, ShaftValue> values = new HashMap<>();
	private final Map<MiningEntry, Double> outside = new HashMap<>();

	public JournalEntry mined(EntryBuilder shaft, double net) {
		return add(shaft.build(), new Line(Part.MINED, "Fine Jasper Gemstone", 1, net));
	}

	public JournalEntry add(JournalEntry shaft, Line... lines) {
		values.put(shaft, ShaftValues.of(lines));
		return shaft;
	}

	public void remove(JournalEntry shaft) {
		values.remove(shaft);
	}

	public MiningEntry outside(long session, long at, double coins) {
		MiningEntry entry = new MiningEntry(MiningEntry.VERSION, session, at, Map.of("Flawed Jade Gemstone", 1L), false, null);
		outside.put(entry, coins);
		return entry;
	}

	public ShaftValue get(JournalEntry shaft) {
		return values.get(shaft);
	}

	public Double net(JournalEntry shaft) {
		return MoneyStats.net(values.get(shaft));
	}

	public Double coins(MiningEntry entry) {
		return outside.get(entry);
	}

	public Valuer nets() {
		return Valuer.ofNets(this::net, this::coins);
	}
}
