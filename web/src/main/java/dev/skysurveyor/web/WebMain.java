package dev.skysurveyor.web;

import java.util.List;

import com.google.gson.JsonParser;
import org.teavm.jso.JSExport;

import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.progression.Upgrades;

public final class WebMain {
	private static WebPage page;

	private WebMain() {
	}

	// the compiler wants one
	public static void main(String[] args) {
	}

	@JSExport
	public static void load(String upgrades, String sets) {
		page = new WebPage(Upgrades.parse(upgrades), WebSets.parse(sets));
	}

	@JSExport
	public static String answer(String asked) {
		return page.answer(JsonParser.parseString(asked).getAsJsonObject()).toString();
	}

	@JSExport
	public static String gives(String asked, String[] ids) {
		return page.gives(JsonParser.parseString(asked).getAsJsonObject(), List.of(ids)).toString();
	}

	@JSExport
	public static String sold(String bazaar) {
		return page.sold(JsonParser.parseString(bazaar).getAsJsonObject()).toString();
	}

	// NaN = the mod can't read it either
	@JSExport
	public static double read(String number, String text) {
		Double x = NumberId.byKey(number).parse(text);
		return x == null ? Double.NaN : x;
	}

	@JSExport
	public static String show(String number, double value) {
		return NumberId.byKey(number).format(value);
	}
}
