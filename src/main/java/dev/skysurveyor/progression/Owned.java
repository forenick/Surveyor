package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.skysurveyor.progression.Upgrades.On;
import dev.skysurveyor.progression.Upgrades.Tier;
import dev.skysurveyor.progression.Upgrades.Upgrade;
import dev.skysurveyor.progression.Valued.Have;

public final class Owned {
	public enum State {
		HAS,
		NONE,
		NOT_SEEN
	}

	public enum Place {
		SHAFT("shaft"),
		TUNNELS("tunnels");

		public final String key;

		Place(String key) {
			this.key = key;
		}
	}

	// partly = not every page was read, a better one may be on the rest
	// top = the highest rung of a pet owned at any level, have can be a lower one worth more. -1 = same as have
	// otherGems = a gem in a Relic of Power whose nine gems without mining stats are all Perfect
	public record Answer(State state, Have have, boolean recombed, String from, long at, boolean partly, int top, boolean otherGems) {
		public static final Answer NOT_SEEN = new Answer(State.NOT_SEEN, Have.NONE, false, null, -1);

		public Answer(State state, Have have, boolean recombed, String from, long at) {
			this(state, have, recombed, from, at, false, -1, false);
		}

		Answer asPartly() {
			return new Answer(state, have, recombed, from, at, true, top, otherGems);
		}

		Answer withTop(int tier) {
			return new Answer(state, have, recombed, from, at, partly, tier, otherGems);
		}

		Answer withOtherGems(boolean perfect) {
			return new Answer(state, have, recombed, from, at, partly, top, perfect);
		}

		public int highest() {
			return Math.max(have.tier(), top);
		}

		static Answer none(String from, long at) {
			return new Answer(State.NONE, Have.NONE, false, from, at);
		}
	}

	public interface Source {
		Answer answer(Upgrade upgrade, Place place, long now);
	}

	// in this order: the price feed keys pets by the index, SCATHA;4 is the legendary
	static final List<String> RARITY = List.of("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC");

	private static final String PERKS = "player_data.perks.";
	private final Upgrades all;
	private final List<Source> sources;

	public Owned(Upgrades all, List<Source> sources) {
		this.all = all;
		this.sources = List.copyOf(sources);
	}

	public static Owned of(Upgrades all, Gear gear) {
		// marks first, the player knows better than an old look
		return new Owned(all, List.of(marks(gear), seen(gear)));
	}

	public Answer answer(String id, Place place, long now) {
		Upgrade u = all.get(id);
		if (u == null) throw new IllegalArgumentException("No upgrade " + id);
		Answer a = sameSlot(u, first(u, place, now), place, now);
		if (!PowerGems.is(u) || a.otherGems()) return a;
		// a gem marked by hand says nothing about the other nine, the bag still does
		return a.withOtherGems(sources.stream().map(s -> s.answer(u, place, now)).anyMatch(seen -> seen != null && seen.otherGems()));
	}

	private Answer first(Upgrade u, Place place, long now) {
		Answer none = null;
		for (Source s : sources) {
			Answer a = s.answer(u, place, now);
			if (a == null || a.state() == State.NOT_SEEN) continue;
			if (none != null) return a.state() == State.HAS && a.at() > none.at() ? a : onSeenPiece(u, none, a, place, now);
			if (!"mark".equals(a.from()) || a.state() != State.NONE) return a;
			none = a;
		}
		return none != null ? none : Answer.NOT_SEEN;
	}

	// a gem or reforge marked as not owned still goes on the piece that was seen, a recombed one makes it give more
	private Answer onSeenPiece(Upgrade u, Answer mark, Answer seen, Place place, long now) {
		if (u.on().item() || seen.have().rarity() < 0) return mark;
		Upgrade piece = ProgressionList.piece(all, u);
		if (piece == null || "mark".equals(first(piece, place, now).from())) return mark;
		Have none = mark.have();
		return new Answer(mark.state(), new Have(none.tier(), seen.have().rarity(), none.unlocked(), none.stats()), seen.recombed(), mark.from(), mark.at());
	}

	// both Goblin Omelettes go in one drill slot, so a mark on one also says what the other one finds there
	private Answer sameSlot(Upgrade u, Answer a, Place place, long now) {
		if (u.on().value() == null || u.replaces().isEmpty() || a.state() == State.HAS || "mark".equals(a.from())) return a;
		for (Upgrades.Replace r : u.replaces()) {
			Upgrade other = holder(u, r.is());
			if (other == null) continue;
			Answer o = first(other, place, now);
			if (!"mark".equals(o.from())) continue;
			Have have = a.have();
			if (o.state() == State.HAS) return new Answer(State.NONE, new Have(-1, have.rarity(), true, r.stats(have.rarity())), a.recombed(), "mark", o.at());
			if (r.stats(have.rarity()).equals(have.stats())) return new Answer(State.NONE, new Have(-1, have.rarity(), true, null), a.recombed(), "mark", o.at());
		}
		return a;
	}

	private Upgrade holder(Upgrade u, String is) {
		for (Upgrade w : all.list()) {
			if (w == u || !u.on().value().equals(w.on().value())) continue;
			for (Tier t : w.tiers()) {
				if (is.equals(t.is())) return w;
			}
		}
		return null;
	}

	public Integer level(String id, long now) {
		Answer a = answer(id, Place.SHAFT, now);
		return a.state() == State.HAS ? (Integer) (a.have().tier() + 1) : a.state() == State.NONE ? (Integer) 0 : null;
	}

	public Map<String, Answer> all(Place place, long now) {
		Map<String, Answer> out = new LinkedHashMap<>();
		for (Upgrade u : all.list()) out.put(u.id(), answer(u.id(), place, now));
		return out;
	}

	public static Source marks(Gear gear) {
		return (u, place, now) -> {
			Gear.Mark m = gear.mark(u.id());
			if (m == null) return null;
			if (m.tier() < 0) return Answer.none("mark", m.at());
			return new Answer(State.HAS, new Have(Math.min(m.tier(), u.tiers().size() - 1)), false, "mark", m.at());
		};
	}

	public static Source seen(Gear gear) {
		return (u, place, now) -> {
			Answer a = new Rules(gear, place, now).answer(u);
			if (a == null || a.state() != State.HAS || a.have().tier() >= u.tiers().size() - 1) return a;
			String menu = u.on().pet() != null && u.on().pet().held() == null && u.tiers().getFirst().held() == null ? Gear.PETS : u.on().item() && "accessory".equals(u.on().slot()) ? Gear.ACCESSORIES : null;
			return menu == null || gear.whole(menu, now) ? a : a.asPartly();
		};
	}

	public enum Base {
		OK,
		MISSING,
		UNKNOWN // something the file has no stats for, a gain counted from 0 would be made up
	}

	static Checked check(Gear gear, Upgrade u, Place place, long now) {
		return new Rules(gear, place, now).check(u);
	}

	record Checked(Base base, Gear.Item item) {
		static final Checked OK = new Checked(Base.OK, null);
		static final Checked MISSING = new Checked(Base.MISSING, null);

		String inTheWay() {
			return base == Base.UNKNOWN && item != null ? item.name() : null;
		}
	}

	public record ReadFrom(Menu menu, String text) {
		static ReadFrom of(Menu menu) {
			return new ReadFrom(menu, menu.label);
		}
	}

	public static ReadFrom readFrom(Upgrade u) {
		On on = u.on();
		if (on.typed() != null) {
			if (!on.typed().equals("level")) return new ReadFrom(null, "Can't be read");
			return on.path() != null && on.path().startsWith("attributes.") ? ReadFrom.of(Menu.ATTRIBUTES) : ReadFrom.of(Menu.LEVELS);
		}
		if (on.pet() != null) return ReadFrom.of(Menu.PETS);
		String slot = on.slot();
		if (slot == null || slot.equals("island")) return new ReadFrom(null, "Can't be read");
		if (slot.equals("accessory")) return ReadFrom.of(Menu.ACCESSORIES);
		if (slot.equals("drill") || slot.equals(Gear.DEPLOYABLE)) return new ReadFrom(null, "Inventory or storage");
		return ReadFrom.of(Menu.STATS);
	}

	private record Rules(Gear gear, Place place, long now) {
		Answer answer(Upgrade u) {
			On on = u.on();
			if (on.typed() != null) return typed(u);
			if (on.pet() != null) return pet(u);
			if (on.second()) return second(u);
			List<Found> pool = new ArrayList<>();
			boolean seen = look(on, pool);
			List<String> ids = ids(u);
			if (!on.item() && "accessory".equals(on.slot())) pool = highest(pool, ids);
			Answer best = null;
			for (Found f : pool) {
				if (f.item() == null) continue;
				Map<String, Double> other = u.others().get(f.item().id());
				if (other == null && !ids.contains(f.item().id())) continue;
				Answer a = other != null ? has(-1, -1, true, other, false, f) : rule(u, f);
				if (better(a, best)) best = a;
			}
			if (best != null) return best;
			if (!seen) return null;
			Found first = pool.isEmpty() ? null : pool.getFirst();
			return Answer.none(first == null ? on.slot() : first.from(), first == null ? -1 : first.at());
		}

		// an old Ring of Power next to the relic: only the relic's gems count. ids go from low to high
		// of two the same, the one with the best gems: gems of two items never add up
		private static List<Found> highest(List<Found> pool, List<String> ids) {
			int top = -1;
			for (Found f : pool) top = Math.max(top, f.item() == null ? -1 : ids.indexOf(f.item().id()));
			if (top < 0) return pool;
			String id = ids.get(top);
			return pool.stream().filter(f -> f.item() != null && f.item().id().equals(id)).max(Comparator.comparingInt(f -> gemScore(f.item()))).stream().toList();
		}

		private static int gemScore(Gear.Item item) {
			JsonObject gems = gems(item);
			int score = 0;
			for (String slot : PowerGems.SLOTS) {
				String quality = quality(gems, slot);
				if (quality != null) score += PowerGems.QUALITIES.indexOf(quality) + 1;
			}
			return score;
		}

		Checked check(Upgrade u) {
			On on = u.on();
			if (on.second()) return new Checked(main(on), null);
			if (on.typed() != null || on.pet() != null) return Checked.OK;
			List<Found> pool = new ArrayList<>();
			if (!look(on, pool)) return Checked.OK;
			List<String> ids = ids(u);
			boolean bag = "accessory".equals(on.slot());
			boolean any = false;
			for (Found f : pool) {
				if (f.item() == null || u.others().containsKey(f.item().id())) continue;
				if (!ids.contains(f.item().id())) {
					if (on.item() && !bag) return new Checked(Base.UNKNOWN, f.item());
					continue;
				}
				any = true;
				if (!on.item() && unknown(u, f)) return new Checked(Base.UNKNOWN, f.item());
			}
			if (!on.item() && !on.loose() && !on.items().isEmpty() && !any) return Checked.MISSING;
			return Checked.OK;
		}

		private Base main(On on) {
			if (on.main() == null && on.without() == null) return Base.OK;
			List<Found> pool = new ArrayList<>();
			for (Place p : Place.values()) add(p.key + ".drill", pool);
			drills(pool);
			if (pool.isEmpty()) return Base.OK;
			boolean main = on.main() == null;
			for (Found f : pool) {
				String reforge = f.item() == null ? null : text(f.item().data(), "modifier");
				if (reforge == null) continue;
				if (reforge.equals(on.without())) return Base.MISSING;
				if (reforge.equals(on.main())) main = true;
			}
			return main ? Base.OK : Base.MISSING;
		}

		private boolean unknown(Upgrade u, Found f) {
			Answer a = rule(u, f);
			if (a.state() == State.HAS || a.have().stats() != null) return false;
			JsonObject data = f.item().data();
			if (u.on().value() != null) return text(data, u.on().value()) != null;
			if (u.on().gem() != null) {
				JsonObject gems = data.has("gems") && data.get("gems").isJsonObject() ? data.getAsJsonObject("gems") : null;
				return gems != null && gems.has(u.on().gem().slot());
			}
			return false;
		}

		private boolean look(On on, List<Found> pool) {
			String slot = on.slot();
			if (slot == null || slot.equals("island")) return false;
			if (slot.equals(Gear.DEPLOYABLE)) {
				// a wisp or lantern is never worn, so none found only means it wasn't in what the player opened
				gear.loose(Gear.DEPLOYABLE, now).forEach((key, s) -> pool.add(new Found(s.item(), key, s.at())));
				return !pool.isEmpty();
			}
			if (slot.equals("accessory")) {
				for (Gear.Seen i : gear.pageSeen(Gear.ACCESSORIES, now)) pool.add(new Found(i.item(), Gear.ACCESSORIES, i.at()));
				return gear.whole(Gear.ACCESSORIES, now);
			}
			if (slot.equals("drill") && on.loose()) {
				for (Place p : Place.values()) add(p.key + ".drill", pool);
				drills(pool);
				return !pool.isEmpty();
			}
			if (slot.equals("drill")) return add(place.key + "." + slot, pool) || drills(pool);
			if (GearText.ARMOR.contains(slot)) return add(worn(slot), pool) || add(GearText.MENU + "." + slot, pool);
			String menu = GearText.MENU + "." + slot;
			String loadout = gear.loadoutKey(place.key, slot, now);
			if (loadout != null && !newerLook(menu, loadout) && add(loadout, pool)) return true;
			return add(menu, pool);
		}

		private boolean newerLook(String key, String than) {
			Gear.Seen a = gear.slot(key, now);
			Gear.Seen b = gear.slot(than, now);
			if (a == null || b == null || a.item() == null || b.item() == null || a.at() <= b.at()) return false;
			String uuid = text(a.item().data(), "uuid");
			return uuid != null && uuid.equals(text(b.item().data(), "uuid"));
		}

		private String worn(String slot) {
			String shaft = Place.SHAFT.key + "." + slot;
			String tunnels = Place.TUNNELS.key + "." + slot;
			Gear.Seen a = gear.slot(shaft, now);
			Gear.Seen b = gear.slot(tunnels, now);
			return b != null && (a == null || b.at() > a.at()) ? tunnels : shaft;
		}

		private boolean drills(List<Found> pool) {
			Map<String, Gear.Seen> all = gear.drills(now);
			all.forEach((key, s) -> pool.add(new Found(s.item(), key, s.at())));
			return !all.isEmpty();
		}

		private Answer typed(Upgrade u) {
			if (!u.on().typed().equals("level")) return null;
			String path = u.on().path();
			if (path != null && path.startsWith("attributes.")) return attribute(u);
			if (path != null && path.startsWith(PERKS)) return essence(u, path.substring(PERKS.length()));
			return consumed(u);
		}

		private Answer attribute(Upgrade u) {
			String shard = shard(u);
			if (shard == null) return null;
			for (Map.Entry<String, Gear.Attribute> e : gear.attributes(now).entrySet()) {
				if (shard.equals("SHARD_" + e.getKey().toUpperCase(Locale.ROOT).replace(' ', '_'))) return level(u, e.getValue(), Gear.ATTRIBUTES);
			}
			return null;
		}

		private Answer essence(Upgrade u, String perk) {
			for (Map.Entry<String, Gear.Attribute> e : gear.essence(now).entrySet()) {
				if (perk.equals(e.getKey().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_"))) return level(u, e.getValue(), Gear.LEVELS);
			}
			return null;
		}

		private Answer consumed(Upgrade u) {
			Map<String, Gear.Attribute> eaten = gear.consumed(now);
			for (Tier t : u.tiers()) {
				for (Upgrades.Part p : t.buy()) {
					if (p.id() != null && eaten.containsKey(p.id())) return level(u, eaten.get(p.id()), Gear.LEVELS);
				}
			}
			return null;
		}

		private static Answer level(Upgrade u, Gear.Attribute a, String from) {
			int tier = -1;
			for (int i = 0; i < u.tiers().size(); i++) {
				Integer level = u.tiers().get(i).level();
				if (level != null && level <= a.level()) tier = i;
			}
			return tier < 0 ? Answer.none(from, a.at()) : new Answer(State.HAS, new Have(tier), false, from, a.at());
		}

		private static String shard(Upgrade u) {
			for (Tier t : u.tiers()) {
				for (Upgrades.Part p : t.buy()) {
					if (p.id() != null && p.id().startsWith("SHARD_")) return p.id();
				}
			}
			return null;
		}

		private boolean add(String key, List<Found> pool) {
			Gear.Seen s = gear.slot(key, now);
			if (s == null) return false;
			pool.add(new Found(s.item(), key, s.at()));
			return true;
		}

		private static List<String> ids(Upgrade u) {
			if (!u.on().item()) return u.on().items();
			List<String> out = new ArrayList<>();
			for (Tier t : u.tiers()) {
				out.addAll(t.items());
				for (Upgrades.OwnedAs a : t.ownedAs()) out.addAll(a.items());
			}
			return out;
		}

		private Answer rule(Upgrade u, Found f) {
			On on = u.on();
			JsonObject data = f.item().data();
			boolean recombed = number(data, "rarity_upgrades") > 0;
			int rarity = on.rarityOn(f.item().id(), recombed);
			if (on.item()) return item(u, f, recombed, rarity);
			if (on.level() != null) {
				double n = number(data, on.level());
				int tier = -1;
				for (int i = 0; i < u.tiers().size(); i++) {
					Integer need = u.tiers().get(i).level();
					if (n >= (need == null ? 1 : need)) tier = i;
				}
				return has(tier, rarity, true, null, recombed, f);
			}
			if (on.value() != null) {
				String v = text(data, on.value());
				for (int i = 0; i < u.tiers().size(); i++) {
					if (u.tiers().get(i).is() != null && u.tiers().get(i).is().equals(v)) return has(i, rarity, true, null, recombed, f);
				}
				for (Upgrades.Replace r : u.replaces()) {
					if (r.is().equals(v)) return has(-1, rarity, true, r.stats(rarity), recombed, f);
				}
				return has(-1, rarity, true, null, recombed, f);
			}
			if (on.gem() != null) return gem(u, f, data, recombed, rarity).withOtherGems(otherGems(f.item()));
			throw new IllegalStateException("No rule for " + u.id());
		}

		private Answer item(Upgrade u, Found f, boolean recombed, int rarity) {
			String id = f.item().id();
			for (int i = u.tiers().size() - 1; i >= 0; i--) {
				Tier t = u.tiers().get(i);
				if (t.items().contains(id)) {
					Upgrades.Reforge r = t.reforges().get(text(f.item().data(), "modifier"));
					Map<String, Double> stats = r == null ? null : plus(t.stats(), recombed && r.recomb() != null ? r.recomb() : r.stats());
					return has(i, rarity, true, stats, recombed, f);
				}
				for (Upgrades.OwnedAs a : t.ownedAs()) {
					if (a.items().contains(id)) return has(i, rarity, true, a.stats(), recombed, f);
				}
			}
			return has(-1, rarity, true, null, recombed, f);
		}

		private Answer gem(Upgrade u, Found f, JsonObject data, boolean recombed, int rarity) {
			Upgrades.Gem g = u.on().gem();
			JsonObject gems = gems(f.item());
			// a universal slot names its gem in <slot>_gem
			String quality = quality(gems, g.slot());
			String type = gems.has(g.slot() + "_gem") ? gems.get(g.slot() + "_gem").getAsString() : g.gem();
			boolean unlocked = u.unlock().isEmpty() || quality != null || contains(gems, "unlocked_slots", g.slot());
			if (quality == null) return has(-1, rarity, unlocked, null, recombed, f);
			if (g.gem() == null || g.gem().equals(type)) {
				for (int i = 0; i < u.tiers().size(); i++) {
					if (quality.equals(u.tiers().get(i).quality())) return has(i, rarity, unlocked, null, recombed, f);
				}
			}
			List<Tier> alt = type == null ? null : u.alt().get(type);
			if (alt != null) {
				for (Tier t : alt) {
					if (quality.equals(t.quality())) return has(-1, rarity, unlocked, at(t, rarity), recombed, f);
				}
			}
			return has(-1, rarity, unlocked, null, recombed, f);
		}

		private static JsonObject gems(Gear.Item item) {
			JsonElement gems = item.data().get("gems");
			return gems != null && gems.isJsonObject() ? gems.getAsJsonObject() : new JsonObject();
		}

		// two shapes: {quality: PERFECT} or just PERFECT
		private static String quality(JsonObject gems, String slot) {
			JsonElement in = gems.get(slot);
			return in == null ? null : in.isJsonObject() ? text(in.getAsJsonObject(), "quality") : in.getAsString();
		}

		private static boolean otherGems(Gear.Item item) {
			if (!item.id().equals(PowerGems.RELIC)) return false;
			JsonObject gems = gems(item);
			return PowerGems.OTHER_SLOTS.stream().allMatch(slot -> PowerGems.PERFECT.equals(quality(gems, slot)));
		}

		private Answer second(Upgrade u) {
			List<Found> pool = new ArrayList<>();
			for (Place p : Place.values()) add(p.key + ".drill", pool);
			drills(pool);
			if (pool.isEmpty()) return null;
			List<String> uuids = new ArrayList<>();
			for (Found f : pool) {
				String uuid = text(f.item().data(), "uuid");
				if (u.on().items().contains(f.item().id()) && uuid != null && !uuids.contains(uuid)) uuids.add(uuid);
			}
			if (uuids.size() >= 2) {
				for (Found f : pool) {
					if (!u.on().items().contains(f.item().id())) continue;
					Answer a = rule(u, f);
					if (a.state() == State.HAS) return a;
				}
			}
			return Answer.none(pool.getFirst().from(), pool.getFirst().at());
		}

		private Answer pet(Upgrade u) {
			Upgrades.Pet want = u.on().pet();
			List<Found> pets = new ArrayList<>();
			for (Gear.Seen i : gear.pageSeen(Gear.PETS, now)) pets.add(new Found(i.item(), Gear.PETS, i.at()));
			add(GearText.MENU + ".pet", pets);
			Answer best = null;
			int top = -1;
			for (Found f : pets) {
				if (f.item() == null || !f.item().data().has("petInfo")) continue;
				JsonObject info = f.item().data().getAsJsonObject("petInfo");
				if (!want.type().equals(text(info, "type"))) continue;
				int tier = -1;
				Map<String, Double> grown = null;
				boolean levelKnown = true;
				for (int i = 0; i < u.tiers().size(); i++) {
					Tier t = u.tiers().get(i);
					if (t.held() != null) {
						if (t.held().equals(text(info, "heldItem"))) tier = i;
					} else if (atLeast(text(info, "tier"), t.rarity() != null ? t.rarity() : want.tier())) {
						tier = i;
						levelKnown = info.has("level");
						int level = levelKnown ? info.get("level").getAsInt() : 100;
						grown = t.level() == null || level >= t.level() ? null : part(t.stats(), (double) level / t.level());
					}
				}
				Answer a = has(tier, -1, true, grown, false, f);
				if (!levelKnown) a = a.asPartly();
				top = Math.max(top, tier);
				if (want.held() != null || best == null ? better(a, best) : worth(u, a) > worth(u, best)) best = a;
			}
			if (best != null) return best.withTop(top);
			return gear.whole(Gear.PETS, now) ? Answer.none(Gear.PETS, now) : null;
		}

		private static Map<String, Double> part(Map<String, Double> stats, double share) {
			Map<String, Double> out = new LinkedHashMap<>();
			stats.forEach((key, x) -> out.put(key, x * share));
			return out;
		}

		private static double worth(Upgrade u, Answer a) {
			if (a.have().tier() < 0 || u.tiers().getFirst().held() != null) return a.have().tier();
			return a.have().statsOf(u).values().stream().mapToDouble(x -> x).sum() + a.have().tier() * 1e-3;
		}

		private static boolean atLeast(String tier, String need) {
			if (need == null) return true;
			return tier != null && RARITY.indexOf(tier) >= RARITY.indexOf(need) && RARITY.contains(need);
		}

		private static Answer has(int tier, int rarity, boolean unlocked, Map<String, Double> stats, boolean recombed, Found f) {
			Have have = new Have(tier, rarity, unlocked, stats);
			return new Answer(tier >= 0 ? State.HAS : State.NONE, have, recombed, f.from(), f.at());
		}

		private static boolean better(Answer a, Answer best) {
			if (best == null) return true;
			if (a.have().tier() != best.have().tier()) return a.have().tier() > best.have().tier();
			return a.have().stats() != null && best.have().stats() == null;
		}
	}

	private record Found(Gear.Item item, String from, long at) {
	}

	private static Map<String, Double> at(Tier t, int rarity) {
		if (t.byRarity() == null || rarity < 0) return t.stats();
		return t.byRarity().get(Math.min(rarity, t.byRarity().size() - 1));
	}

	private static Map<String, Double> plus(Map<String, Double> a, Map<String, Double> b) {
		Map<String, Double> out = new LinkedHashMap<>(a);
		b.forEach((k, x) -> out.merge(k, x, Double::sum));
		return out;
	}

	static double number(JsonObject data, String path) {
		JsonElement e = path(data, path);
		return e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber() ? 0 : e.getAsDouble();
	}

	static String text(JsonObject data, String path) {
		JsonElement e = path(data, path);
		return e == null || !e.isJsonPrimitive() ? null : e.getAsString();
	}

	private static JsonElement path(JsonObject data, String path) {
		JsonElement e = data;
		for (String part : path.split("\\.")) {
			if (e == null || !e.isJsonObject()) return null;
			e = e.getAsJsonObject().get(part);
		}
		return e;
	}

	private static boolean contains(JsonObject o, String key, String value) {
		if (!o.has(key) || !o.get(key).isJsonArray()) return false;
		for (JsonElement e : o.getAsJsonArray(key)) {
			if (e.isJsonPrimitive() && e.getAsString().equals(value)) return true;
		}
		return false;
	}
}
