package dev.skysurveyor.leap;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public final class LeapBook {
	public static final LeapBook EMPTY = new LeapBook(Map.of());
	static final double BUCKET = 5;
	static final double STEEP = 85;

	public record Sample(double pitch, double forward, double up) {
		double along() {
			return forward / Math.cos(Math.toRadians(pitch));
		}

		double lift() {
			return up + along() * Math.sin(Math.toRadians(pitch));
		}

		long bucket() {
			return Math.round(pitch / BUCKET);
		}

		boolean usable() {
			return Double.isFinite(pitch) && Double.isFinite(forward) && Double.isFinite(up) && Math.abs(pitch) <= STEEP && forward > 0;
		}
	}

	public record Launch(double forward, double up) {
	}

	private final Map<String, List<Sample>> swords;

	private LeapBook(Map<String, List<Sample>> swords) {
		this.swords = swords;
	}

	public LeapBook with(String sword, Sample sample) {
		if (!sample.usable()) return this;
		List<Sample> list = new ArrayList<>(swords.getOrDefault(sword, List.of()));
		list.removeIf(old -> old.bucket() == sample.bucket());
		list.add(sample);
		list.sort(Comparator.comparingDouble(Sample::pitch));
		Map<String, List<Sample>> out = new LinkedHashMap<>(swords);
		out.put(sword, List.copyOf(list));
		return new LeapBook(out);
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
		double along = low.along() + (high.along() - low.along()) * share;
		double lift = low.lift() + (high.lift() - low.lift()) * share;
		double radians = Math.toRadians(pitch);
		return new Launch(along * Math.cos(radians), lift - along * Math.sin(radians));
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
