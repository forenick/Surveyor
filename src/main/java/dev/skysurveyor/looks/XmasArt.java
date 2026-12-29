package dev.skysurveyor.looks;

import static dev.skysurveyor.looks.Pix.mix;
import static dev.skysurveyor.looks.Pix.mul;
import static dev.skysurveyor.looks.Pix.rgb;

// every piece is drawn by hand, one letter per pixel, so only where a piece goes is left to the box's seed
final class XmasArt {
	static final double[] PANEL = rgb(0x141414);
	static final double[] EDGE = mix(PANEL, rgb(0xFFFFFF), 0.19);
	static final double[] SNOW_TOP = rgb(0xFFFFFF);
	static final double[] SNOW = rgb(0xE6EEF8);
	static final double[] SNOW_MID = rgb(0xBED0E6);
	static final double[] SNOW_SHADE = rgb(0x8FA8C8);
	static final double[] LIGHT = rgb(0xFFD98A);

	// snow heights above the box
	static final int[][] MOUNDS = { { 3, 3, 4, 4, 4, 5, 5, 5, 5, 5, 4, 4, 4, 3, 3 }, { 3, 3, 4, 4, 4, 4, 4, 4, 3, 3 }, { 3, 3, 3, 3, 3, 3, 3 },
			{ 3, 4, 4, 4, 4, 4, 3 } };
	// how far the snow hangs down over the box's top edge
	static final String DRIPS = "0001110000122100000011100001221000001100";

	// the j pixels are the tips that glint
	static final String[][] ICE = { { "Ii..I", "Ii..j", "Ii...", "I....", "j...." }, { "I.Ii", "j.Ii", "..I.", "..I.", "..j." },
			{ "Ii.I.Ii", "Ii.j.I.", "I....j.", "j......" } };

	static final String[] TREE = { "....Y....", "...WGg...", "..WGGgd..", "...GGg...", "..WGGgd..", ".WWGGggd.", "..GGGgd..", ".WGGGggd.",
			"WWGGGgggd", "....b....", "....b...." };

	// the painter adds one light per repeat at this column
	static final String[] GARLAND = { "..GTG.....GTG...", ".GGGgGG..GGGgGG.", "GGggggGgGGggggGg", "gggddgggdggddggg", "dgdDDdgddgdDAagd",
			".Dd..DD..DD.zDd.", "..D.......D....." };
	static final int GARLAND_LIGHT = 8;
	static final String[] BOW = { ".zz.....zz.", "zAAz...zAAz", "zaAaz.zaAaz", "zaaaazaaaaz", "zaaz.z.zaaz", ".zz.aza.zz.", "...az.za...", "..az...za.." };

	private XmasArt() {
	}

	static double[] colour(char ch, double[] accent) {
		return switch (ch) {
			case 'W' -> SNOW_TOP;
			case 'I' -> rgb(0xE4F2FF);
			case 'i' -> rgb(0x9CC4EC);
			case 'j' -> rgb(0x6A9AD0);
			case 'T' -> rgb(0x86CF8C);
			case 'G' -> rgb(0x46A05E);
			case 'g' -> rgb(0x2A6B43);
			case 'd' -> rgb(0x173A26);
			case 'D' -> rgb(0x0E2418);
			case 'b' -> rgb(0x6A4528);
			case 'Y' -> rgb(0xFFE58A);
			case 'a' -> accent;
			case 'A' -> mix(accent, SNOW_TOP, 0.4);
			case 'z' -> mul(accent, 0.6);
			default -> null;
		};
	}
}
