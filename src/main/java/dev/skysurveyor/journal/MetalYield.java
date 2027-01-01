package dev.skysurveyor.journal;

import java.util.LinkedHashMap;
import java.util.Map;

import dev.skysurveyor.data.ItemNames;
import dev.skysurveyor.data.Ladder;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.util.Format;

public record MetalYield(String metal, long raw, long enchanted, long refined) {
	public static final int RAW = 0;
	public static final int ENCHANTED = 1;
	public static final int REFINED = 2;
	public static final int PLATE = 3;

	public static double rawPer(int tier) {
		return Ladder.metalOf("TUNG").base(tier);
	}

	public static MetalYield of(Shaft shaft) {
		Ladder ladder = Ladder.metalOf(shaft.id() == null ? null : shaft.id().type());
		if (ladder == null) return null;
		String metal = ladder.name(RAW, null);
		MinedCount mined = MinedCount.of(ladder, item -> metal, shaft.sacksNet(), shaft.notMinedInSacks());
		MetalYield yield = new MetalYield(metal, mined.at(RAW), mined.at(ENCHANTED), mined.at(REFINED));
		return yield.raw + yield.enchanted + yield.refined > 0 ? yield : null;
	}

	public static boolean isShaftMetal(String item, String type) {
		Ladder ladder = Ladder.metalOf(type);
		return ladder != null && ladder.tier(item, null) != null;
	}

	public MetalYield plus(MetalYield other) {
		return new MetalYield(metal, raw + other.raw, enchanted + other.enchanted, refined + other.refined);
	}

	public Ladder ladder() {
		return Ladder.metal(metal);
	}

	public double in(int tier) {
		return in(ladder(), tier);
	}

	private double in(Ladder ladder, int tier) {
		return ladder == null ? 0 : ladder.in(new long[] {raw, enchanted, refined}, tier);
	}

	public Map<String, Long> items() {
		Map<String, Long> items = new LinkedHashMap<>();
		if (raw > 0) items.put(metal, raw);
		if (enchanted > 0) items.put("Enchanted " + metal, enchanted);
		if (refined > 0) items.put("Refined " + metal, refined);
		return items;
	}

	public String text(int tier) {
		Ladder ladder = ladder();
		if (ladder == null) {
			return String.join(", ", items().entrySet().stream().map(e -> Format.number(e.getValue()) + " " + e.getKey()).toList());
		}
		return amount(ladder, tier) + " " + ladder.name(tier, null);
	}

	public String styledText(int tier, ItemNames names) {
		Ladder ladder = ladder();
		if (ladder == null) {
			return String.join("§7, ", items().entrySet().stream().map(e -> names.styled(e.getKey(), Format.number(e.getValue()))).toList());
		}
		return names.styled(ladder.name(tier, null), amount(ladder, tier));
	}

	public String shortText(int tier) {
		if (ladder() == null || tier == RAW) return amount(RAW) + " " + metal;
		return amount(tier) + (tier == ENCHANTED ? " Enchanted" : tier == REFINED ? " Refined" : " Plate");
	}

	public String amount(int tier) {
		Ladder ladder = ladder();
		return ladder == null ? Format.number(raw) : amount(ladder, tier);
	}

	private String amount(Ladder ladder, int tier) {
		if (tier == RAW) return Format.number(Math.round(in(ladder, RAW)));
		return Format.decimal(in(ladder, tier));
	}
}
