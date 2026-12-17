package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.List;

public enum Mark {
	TRACKED("Tracked", "§a", 0xFF55FF55, "green", "§f", true, ".###.", "#####", "#####", "#####", ".###."),
	SET("Set by you", "§e", 0xFFFFFF55, "yellow", "§e", true, "..#..", ".###.", "#####", ".###.", "..#.."),
	START("Starting value", "§7", 0xFFAAAAAA, "grey", "§f", true, ".###.", "#...#", "#...#", "#...#", ".###."),
	CALCULATED("Calculated", "§9", 0xFF5599FF, "blue", "§f", true, "#####", ".....", "#####", ".....", "#####"),
	GAME("Game data", "§b", 0xFF55FFFF, "aqua", "§b", false, "#####", "#...#", "#.#.#", "#...#", "#####");

	private final String label;
	private final String colour;
	private final int argb;
	private final String colourName;
	private final String numberColour;
	private final boolean inSums;
	private final int[] rects;

	Mark(String label, String colour, int argb, String colourName, String numberColour, boolean inSums, String... shape) {
		this.label = label;
		this.colour = colour;
		this.argb = argb;
		this.colourName = colourName;
		this.numberColour = numberColour;
		this.inSums = inSums;
		this.rects = rects(shape);
	}

	public String label() {
		return label;
	}

	public String colour() {
		return colour;
	}

	public int argb() {
		return argb;
	}

	public String colourName() {
		return colourName;
	}

	public String numberColour() {
		return numberColour;
	}

	public boolean inSums() {
		return inSums;
	}

	public String line() {
		return colour + label;
	}

	public String legend() {
		return this == GAME ? line() : "§7" + label;
	}

	public int[] rects() {
		return rects;
	}

	public static int[] rects(String... shape) {
		List<Integer> out = new ArrayList<>();
		for (int y = 0; y < shape.length; y++) {
			int x = 0;
			while (x < shape[y].length()) {
				if (shape[y].charAt(x) != '#') {
					x++;
					continue;
				}
				int end = x;
				while (end < shape[y].length() && shape[y].charAt(end) == '#') end++;
				out.add(x);
				out.add(y);
				out.add(end);
				x = end;
			}
		}
		return out.stream().mapToInt(Integer::intValue).toArray();
	}
}
