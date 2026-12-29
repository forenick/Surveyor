package dev.skysurveyor.wear;

import java.util.Locale;

import com.google.gson.JsonArray;

// one part going back and forth or round: kind is t(urn), p(lace) or s(ize), turns are in degrees
record Move(char kind, int axis, float amount, float perSecond, float phase, Wave wave) {
	enum Wave {
		SIN, UP, SPIN, BLINK, HOP, SAW
	}

	static Move parse(JsonArray move) {
		String channel = move.get(0).getAsString();
		char kind = channel.charAt(0) == 'r' ? 't' : channel.charAt(0);
		return new Move(kind, channel.charAt(1) - 'x', move.get(1).getAsFloat(), move.get(2).getAsFloat(), move.get(3).getAsFloat(),
				Wave.valueOf(move.get(4).getAsString().toUpperCase(Locale.ROOT)));
	}

	float at(double seconds) {
		double turns = perSecond * seconds + phase;
		double part = turns - Math.floor(turns);
		return (float) (amount * switch (wave) {
			case SIN -> Math.sin(2 * Math.PI * part);
			case UP -> Math.max(0, Math.sin(2 * Math.PI * part));
			case SPIN -> 360 * part;
			case BLINK -> part < 0.12 ? Math.sin(Math.PI * part / 0.12) : 0;
			case HOP -> part < 0.3 ? Math.sin(Math.PI * part / 0.3) : 0;
			case SAW -> part;
		});
	}
}
