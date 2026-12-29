package dev.skysurveyor.leap;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public final class LeapBook {
	public static final LeapBook EMPTY = new LeapBook(Map.of(), Map.of());
	static final double BUCKET = 5;
	static final double STEEP = 85;
	static final double AGREE = 0.2;
	static final String SNEAK = ":sneak";
	static final String SNEAK_AIR = ":sneak_air";

	public record Sample(double pitch, double forward, double up) {
		long bucket() {
			return Math.round(pitch / BUCKET);
		}

		boolean agrees(Sample other) {
			return Math.hypot(forward - other.forward, up - other.up) <= Math.hypot(forward, up) * AGREE;
		}

		boolean usable() {
			return Double.isFinite(pitch) && Double.isFinite(forward) && Double.isFinite(up) && Math.abs(pitch) <= STEEP && forward > 0;
		}
	}

	public record Launch(double forward, double up) {
	}

	private final Map<String, List<Sample>> swords;
	private final Map<String, List<Sample>> doubts;

	private LeapBook(Map<String, List<Sample>> swords, Map<String, List<Sample>> doubts) {
		this.swords = swords;
		this.doubts = doubts;
	}

	public static String kind(String sword, boolean sneaking, boolean onGround) {
		if (!sneaking) return sword;
		return sword + (onGround ? SNEAK : SNEAK_AIR);
	}

	public Set<String> kinds() {
		return swords.keySet();
	}

	public LeapBook with(String sword, Sample sample) {
		if (!sample.usable()) return this;
		return new LeapBook(put(swords, sword, sample, true), put(doubts, sword, sample, false));
	}

	public LeapBook learn(String sword, Sample sample) {
		if (!sample.usable()) return this;
		Sample known = in(swords, sword, sample.bucket());
		if (known == null || known.agrees(sample)) return with(sword, sample);
		Sample doubt = in(doubts, sword, sample.bucket());
		// one odd leap changes nothing, a second one like it does
		if (doubt != null && doubt.agrees(sample)) return with(sword, sample);
		return new LeapBook(swords, put(doubts, sword, sample, true));
	}

	private static Sample in(Map<String, List<Sample>> map, String sword, long bucket) {
		for (Sample sample : map.getOrDefault(sword, List.of())) {
			if (sample.bucket() == bucket) return sample;
		}
		return null;
	}

	private static Map<String, List<Sample>> put(Map<String, List<Sample>> map, String sword, Sample sample, boolean keep) {
		List<Sample> list = new ArrayList<>(map.getOrDefault(sword, List.of()));
		list.removeIf(old -> old.bucket() == sample.bucket());
		if (keep) list.add(sample);
		list.sort(Comparator.comparingDouble(Sample::pitch));
		Map<String, List<Sample>> out = new LinkedHashMap<>(map);
		out.put(sword, List.copyOf(list));
		return out;
	}

	public List<Sample> samples(String sword) {
		return swords.getOrDefault(sword, List.of());
	}

	public Launch launch(String sword, double pitch) {
		List<Sample> list = samples(sword);
		if (list.isEmpty()) return null;
		Sample low = null;
		Sample high = null;
		for (Sample sample : list) {
			if (sample.pitch() <= pitch) low = sample;
			else if (high == null) high = sample;
		}
		if (low == null) low = high;
		if (high == null) high = low;
		double share = high.pitch() == low.pitch() ? 0 : (pitch - low.pitch()) / (high.pitch() - low.pitch());
		return new Launch(low.forward() + (high.forward() - low.forward()) * share, low.up() + (high.up() - low.up()) * share);
	}

	public String json() {
		JsonObject json = new JsonObject();
		swords.forEach((sword, list) -> {
			JsonArray array = new JsonArray();
			for (Sample sample : list) {
				JsonArray one = new JsonArray();
				one.add(sample.pitch());
				one.add(sample.forward());
				one.add(sample.up());
				array.add(one);
			}
			json.add(sword, array);
		});
		return json.toString();
	}

	public static LeapBook read(String raw) {
		JsonObject json = JsonParser.parseString(raw).getAsJsonObject();
		LeapBook book = EMPTY;
		for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
			if (!entry.getValue().isJsonArray()) continue;
			for (JsonElement item : entry.getValue().getAsJsonArray()) {
				Sample sample = sample(item);
				if (sample != null) book = book.with(entry.getKey(), sample);
			}
		}
		return book.splitSneaking();
	}

	// files from before the sneak keys mix both, the clearly slower ones are the sneaking leaps
	private LeapBook splitSneaking() {
		LeapBook book = this;
		for (String sword : swords.keySet()) {
			if (sword.contains(":") || swords.containsKey(sword + SNEAK)) continue;
			double fastest = samples(sword).stream().mapToDouble(Sample::forward).max().orElse(0);
			for (Sample sample : samples(sword)) {
				if (sample.forward() >= fastest * (1 - AGREE)) continue;
				book = new LeapBook(put(book.swords, sword, sample, false), book.doubts).with(sword + SNEAK, sample);
			}
		}
		return book;
	}

	private static Sample sample(JsonElement item) {
		if (!item.isJsonArray() || item.getAsJsonArray().size() < 3) return null;
		JsonArray array = item.getAsJsonArray();
		for (int i = 0; i < 3; i++) {
			if (!array.get(i).isJsonPrimitive() || !array.get(i).getAsJsonPrimitive().isNumber()) return null;
		}
		return new Sample(array.get(0).getAsDouble(), array.get(1).getAsDouble(), array.get(2).getAsDouble());
	}
}
