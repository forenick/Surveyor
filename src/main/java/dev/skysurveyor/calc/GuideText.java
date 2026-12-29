package dev.skysurveyor.calc;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.ToDoubleFunction;

import dev.skysurveyor.data.ShaftNames;

public final class GuideText {
	public static final String GREY = "§7";

	private GuideText() {
	}

	public static String lapis(int count) {
		return count + " Lapis";
	}

	public static String from(int count) {
		return count == 0 ? "Always" : lapis(count);
	}

	public static String mineFrom(ShaftModel.Guide guide, ShaftModel.Row row) {
		return row.mineFrom() == null ? never(guide, row) : "§a" + from(row.mineFrom());
	}

	public static String never(ShaftModel.Guide guide, ShaftModel.Row row) {
		return guide.skips(row) ? "§cSkip" : "§eYour call";
	}

	public static String campfire(ShaftModel.Row row, ToDoubleFunction<ShaftModel.Shaft> band) {
		Integer from = row.campfireFrom(band);
		return from == null ? "§7Never" : "§a" + from(from);
	}

	public static String yellowUpTo(ShaftModel.Guide guide) {
		return NumberId.CLOSE_CALL.format(guide.yellowUpTo()) + (NumberId.isShare(guide.yellowUpTo()) ? " of its coins" : "");
	}

	public static String numberFrom(NumberId id, YourNumbers yours) {
		YourNumbers.Num num = yours.num(id);
		String text = num.source().mark().label();
		if (num.source() == YourNumbers.Source.TRACKED && num.basis() > 0) text += ", " + basis(num, num.older() || yours.fiesta().pooled(id));
		return num.leftOut() ? text + ", §c" + num.rejected().shortText(id) : text;
	}

	private static String basis(YourNumbers.Num num, boolean older) {
		if (older || num.mixed() == null) return num.basis() + (older ? " older " : " ") + num.unit();
		return num.basis() + " of " + num.mixed().full() + " " + num.basisText();
	}

	public static String leftOut(YourNumbers numbers) {
		Set<String> found = new LinkedHashSet<>();
		new TreeMap<>(numbers.numbers()).forEach((id, num) -> {
			if (num.leftOut()) found.add(id.displayName() + ": " + num.rejected().text(id));
		});
		GameData data = GameData.defaults();
		numbers.layouts().forEach((id, layout) -> {
			if (layout.efficiency().leftOut()) found.add(Layouts.groupName(ShaftNames.defaults(), data.layout(id), data) + " efficiency: "
					+ layout.efficiency().rejected().text(NumberId.EFFICIENCY));
		});
		if (found.isEmpty()) return null;
		return found.iterator().next() + (found.size() > 1 ? ", and " + (found.size() - 1) + " more" : "");
	}

	public static String colour(double gain, double band) {
		return Verdict.State.of(gain, band).colour();
	}
}
