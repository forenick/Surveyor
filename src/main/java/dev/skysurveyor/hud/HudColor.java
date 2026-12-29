package dev.skysurveyor.hud;

public final class HudColor {
	public static final String CODES = "0123456789abcdef";
	public static final int[] RGB = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
			0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};

	private HudColor() {
	}

	public static int index(String code) {
		int i = code == null || code.isEmpty() ? -1 : CODES.indexOf(Character.toLowerCase(code.charAt(0)));
		return i < 0 ? CODES.indexOf('f') : i;
	}

	public static int argb(String code) {
		return 0xFF000000 | RGB[index(code)];
	}

	static boolean isColor(String code) {
		return code != null && code.length() == 1 && CODES.indexOf(code.charAt(0)) >= 0;
	}
}
