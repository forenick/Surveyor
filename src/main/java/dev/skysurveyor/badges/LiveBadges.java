package dev.skysurveyor.badges;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import net.minecraft.ChatFormatting;
import net.minecraft.data.AtlasIds;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.objects.AtlasSprite;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.settings.BadgeSettings;
import dev.skysurveyor.settings.BadgeSettings.Placement;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.RemoteText;
import dev.skysurveyor.util.Resources;
import dev.skysurveyor.util.SafeWrite;

public final class LiveBadges {
	private static final Logger LOGGER = LoggerFactory.getLogger("Surveyor");
	static final URI SOURCE = URI.create("https://raw.githubusercontent.com/forenick/Surveyor/main/badges.json");
	private static final String BUILT_IN = "/skysurveyor/badges.json";
	private static final String CACHE = "badges.json";
	private static final int MAX_CHARS = 256 * 1024;
	private static final int MEMO_SIZE = 512;
	private static final Style BADGE = Style.EMPTY.withColor(ChatFormatting.WHITE).withBold(false).withItalic(false)
			.withUnderlined(false).withStrikethrough(false).withObfuscated(false);
	private static final Style BRACKET = BADGE.withColor(ChatFormatting.DARK_GRAY);
	static final Style GAP = BADGE.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("skysurveyor", "gap")));

	private final NameFinder chat = NameFinder.chat(TextPatterns.defaults());
	private final NameFinder tab = NameFinder.tab(TextPatterns.defaults());
	private final NameFinder lore = NameFinder.lore(TextPatterns.defaults());
	private final NameFinder friends = NameFinder.friends(TextPatterns.defaults());
	private final NameFinder anywhere = NameFinder.anywhere(TextPatterns.defaults());
	private final NameFinder island = NameFinder.island(TextPatterns.defaults());
	private final NameFinder members = NameFinder.member(TextPatterns.defaults());
	private boolean inIsland;
	private volatile BadgeList list = builtIn();
	private final KnownNames known = new KnownNames();
	private final Supplier<Placement> placement;
	private final Map<Memo, Component> memo = new LinkedHashMap<>(64, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Memo, Component> eldest) {
			return size() > MEMO_SIZE;
		}
	};
	private static final Component NO_BADGE = Component.empty();
	private Plates plates = Plates.NONE;
	private BadgeList memoList;
	private Object memoPlates;
	private Placement memoPlacement;
	private int memoKnown = -1;

	public LiveBadges() {
		this(() -> BadgeSettings.DEFAULTS.placement());
	}

	public LiveBadges(Supplier<Placement> placement) {
		this.placement = placement;
	}

	public void plates(Plates value) {
		plates = value;
	}

	public KnownNames known() {
		return known;
	}

	public BadgeList list() {
		return list;
	}

	public void start(Path folder, String version) {
		Thread thread = new Thread(() -> Guard.run("badges load", () -> load(folder, version)), "Surveyor badges");
		thread.setDaemon(true);
		thread.start();
	}

	private void load(Path folder, String version) {
		Path cache = folder.resolve(CACHE);
		String cached = null;
		try {
			if (Files.exists(cache)) {
				cached = Files.readString(cache, StandardCharsets.UTF_8);
				BadgeList fromCache = BadgeList.parse(cached);
				if (fromCache.updated().compareTo(list.updated()) >= 0) list = fromCache;
			}
		} catch (IOException | RuntimeException e) {
			LOGGER.warn("Ignoring broken {}: {}", cache, e.toString());
		}
		String fetched;
		try {
			fetched = RemoteText.get(SOURCE, version, MAX_CHARS);
			BadgeList fromMain = BadgeList.parse(fetched);
			// a jar can be ahead of main, then its own list stays
			if (fromMain.updated().compareTo(list.updated()) < 0) return;
			list = fromMain;
		} catch (IOException | RuntimeException e) {
			LOGGER.info("Badge list not fetched ({}), using {}", e.toString(), cached != null ? "the cache" : "the built-in one");
			return;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return;
		}
		if (fetched.equals(cached)) return;
		try {
			SafeWrite.write(cache, fetched);
		} catch (IOException e) {
			LOGGER.warn("Could not save {}: {}", cache, e.toString());
		}
	}

	private static BadgeList builtIn() {
		try {
			List<String> lines = Resources.lines(BUILT_IN);
			return lines == null ? BadgeList.EMPTY : BadgeList.parse(String.join("\n", lines));
		} catch (RuntimeException e) {
			LOGGER.warn("Broken built-in badge list: {}", e.toString());
			return BadgeList.EMPTY;
		}
	}

	// no memo here: a chat line is asked for once and would only push tab and tooltip lines out
	public Component decorate(Component message) {
		return message == null ? null : find(message, chat);
	}

	// only for the name being drawn, detection reads the tab list without badges
	public Component decorateTab(Component name) {
		if (nothing() || name == null) return name;
		boolean after = inIsland;
		List<String> texts = pieces(name).texts();
		boolean member = after && members.matches(texts);
		inIsland = island.matches(texts) || member || after && tab.matches(texts);
		return decorate(name, member ? members : tab);
	}

	public List<Component> decorateLore(List<Component> lines) {
		if (list.isEmpty()) return lines;
		List<Component> copy = null;
		for (int i = 0; i < lines.size(); i++) {
			Component line = lines.get(i);
			Component out = decorate(line, lore);
			if (out == line) continue;
			if (copy == null) copy = new ArrayList<>(lines);
			copy.set(i, out);
		}
		return copy == null ? lines : copy;
	}

	private boolean nothing() {
		return list.isEmpty() && plates.version() == null;
	}

	private record Memo(NameFinder names, Component in, UUID uuid, String name) {
	}

	private Component memo(Memo key, Supplier<Component> work) {
		BadgeList badges = list;
		Placement now = placement.get();
		int seen = known.version();
		Object looks = plates.version();
		if (badges != memoList || !Objects.equals(looks, memoPlates) || now != memoPlacement || seen != memoKnown) {
			memo.clear();
			memoList = badges;
			memoPlates = looks;
			memoPlacement = now;
			memoKnown = seen;
		}
		Component out = memo.get(key);
		if (out == null) {
			out = work.get();
			memo.put(key, out == key.in() ? NO_BADGE : out);
			return out;
		}
		// callers see with == whether a badge went in, so they get their own object back
		return out == NO_BADGE ? key.in() : out;
	}

	private Component decorate(Component message, NameFinder names) {
		if (nothing() || message == null) return message;
		return memo(new Memo(names, message, null, null), () -> find(message, names));
	}

	private Component find(Component message, NameFinder names) {
		BadgeList badges = list;
		if (nothing()) return message;
		Pieces pieces = pieces(message);
		NameFinder.Spot spot = names.find(pieces.texts(), placement.get());
		if (spot != null) {
			BadgeList.Holder holder = known.holder(badges, spot.name());
			Added badge = holder == null ? null : Added.badge(spot, holder);
			List<Added> added = withPlate(pieces, names, badge);
			return added.isEmpty() ? message : rebuild(pieces, added);
		}
		if (names != chat) return message;
		List<Added> found = new ArrayList<>();
		for (NameFinder.Spot line : friends.findLines(pieces.texts(), placement.get(), "badge.friends")) {
			BadgeList.Holder holder = known.holder(badges, line.name());
			if (holder != null) found.add(Added.badge(line, holder));
		}
		if (found.isEmpty()) {
			for (NameFinder.Spot name : anywhere.findAll(pieces.texts(), placement.get(), word -> known.holder(badges, word) != null)) {
				found.add(Added.badge(name, known.holder(badges, name.name())));
			}
		}
		return found.isEmpty() ? message : rebuild(pieces, found);
	}

	private List<Added> withPlate(Pieces pieces, NameFinder names, Added badge) {
		List<Added> added = new ArrayList<>();
		if (badge != null) added.add(badge);
		if (plates.version() == null) return added;
		NameFinder.Tag tag = names.tag(pieces.texts());
		if (tag == null) return added;
		NameFinder.Spot name = names.find(pieces.texts(), Placement.BEFORE_NAME);
		boolean holds = badge != null && tag.holds(badge.spot());
		Component drawn = rebuild(pieces.cut(tag), List.of());
		if (holds) drawn = Component.empty().append(drawn).append(badge.what());
		Plates.Around plate = plates.behind(name.name(), drawn, pieces.styles().get(name.piece()), names == chat);
		if (plate == null) return added;
		boolean first = badge != null && tag.after(badge.spot());
		added.add(first ? 1 : 0, new Added(tag.from(), plate.before()));
		added.add(first || holds ? 2 : 1, new Added(tag.to(), plate.after()));
		return added;
	}

	private record Added(NameFinder.Spot spot, Component what) {
		static Added badge(NameFinder.Spot spot, BadgeList.Holder holder) {
			MutableComponent space = Component.literal(" ");
			return new Added(spot, spot.lead() ? Component.empty().append(badges(holder)).append(space) : Component.empty().append(space).append(badges(holder)));
		}
	}

	public Component decorateNametag(Component tag, UUID uuid, String name) {
		BadgeList.Holder holder = list.byUuid(uuid);
		if (holder == null) return tag;
		known.learn(uuid, name);
		if (tag == null) return null;
		return memo(new Memo(null, tag, uuid, name), () -> nametag(tag, holder, name));
	}

	private Component nametag(Component tag, BadgeList.Holder holder, String name) {
		if (!plainText(tag)) return tag;
		Pieces pieces = pieces(tag);
		if (pieces.texts().isEmpty()) return tag;
		NameFinder.Spot front = new NameFinder.Spot(name, 0, 0, "", true);
		NameFinder.Spot spot = switch (placement.get()) {
			case FRONT -> front;
			case BEFORE_NAME -> Objects.requireNonNullElse(NameFinder.beforeWord(pieces.texts(), name), front);
			case AFTER -> {
				int last = pieces.texts().size() - 1;
				yield new NameFinder.Spot(name, last, pieces.texts().get(last).length(), "", false);
			}
		};
		return rebuild(pieces, List.of(Added.badge(spot, holder)));
	}

	private record Pieces(List<String> texts, List<Style> styles, List<Component> whole) {
		void add(String text, Style style, Component part) {
			texts.add(text);
			styles.add(style);
			whole.add(part);
		}

		// the same pieces with only the tag left in them
		Pieces cut(NameFinder.Tag tag) {
			NameFinder.Spot from = tag.from();
			NameFinder.Spot to = tag.to();
			Pieces out = new Pieces(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
			for (int i = from.piece(); i <= to.piece(); i++) {
				String text = i == to.piece() ? texts.get(i).substring(0, to.at()) : texts.get(i);
				out.add(i == from.piece() ? from.carry() + text.substring(from.at()) : text, styles.get(i), whole.get(i));
			}
			return out;
		}
	}

	private static final String PART = "\uFFFC";

	private static Pieces pieces(Component component) {
		Pieces out = new Pieces(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
		walk(component, Style.EMPTY, out);
		return out;
	}

	private static void walk(Component component, Style parent, Pieces out) {
		Style style = component.getStyle().applyTo(parent);
		ComponentContents contents = component.getContents();
		if (contents instanceof PlainTextContents) {
			contents.visit((piece, text) -> {
				out.add(text, piece, null);
				return Optional.empty();
			}, style);
		} else out.add(PART, style, MutableComponent.create(contents).setStyle(style));
		for (Component sibling : component.getSiblings()) walk(sibling, style, out);
	}

	private static Component rebuild(Pieces pieces, List<Added> all) {
		MutableComponent out = Component.empty();
		int next = 0;
		for (int i = 0; i < pieces.texts().size(); i++) {
			String text = pieces.texts().get(i);
			Style style = pieces.styles().get(i);
			Component whole = pieces.whole().get(i);
			if (whole != null) {
				boolean added = false;
				for (; next < all.size() && all.get(next).spot().piece() == i; next++) {
					NameFinder.Spot spot = all.get(next).spot();
					if (spot.at() > 0 && !added) {
						out.append(whole);
						added = true;
					}
					out.append(all.get(next).what());
				}
				if (!added) out.append(whole);
				continue;
			}
			String carry = "";
			int from = 0;
			boolean placed = false;
			for (; next < all.size() && all.get(next).spot().piece() == i; next++) {
				NameFinder.Spot spot = all.get(next).spot();
				String part = text.substring(from, spot.at());
				if (!placed || !part.isEmpty()) out.append(Component.literal(carry + part).setStyle(style));
				placed = true;
				out.append(all.get(next).what());
				carry = spot.carry();
				from = spot.at();
			}
			String rest = text.substring(from);
			if (!placed || !rest.isEmpty()) out.append(Component.literal(carry + rest).setStyle(style));
		}
		return out;
	}

	private static boolean plainText(Component component) {
		if (!(component.getContents() instanceof PlainTextContents)) return false;
		for (Component sibling : component.getSiblings()) {
			if (!plainText(sibling)) return false;
		}
		return true;
	}

	public static MutableComponent badges(BadgeList.Holder holder) {
		HoverEvent hover = card(holder.roles().getFirst(), holder.note());
		MutableComponent out = Component.literal("[").setStyle(BRACKET.withHoverEvent(hover));
		for (Role role : holder.roles()) {
			out.append(badge(role, holder.note()));
			out.append(Component.literal(" ").setStyle(GAP));
		}
		return out.append(Component.literal("]").setStyle(BRACKET.withHoverEvent(hover)));
	}

	private static HoverEvent card(Role role, String note) {
		MutableComponent card = Component.empty();
		List<String> lines = role.card(note);
		for (int i = 0; i < lines.size(); i++) {
			if (i > 0) card.append(Component.literal("\n"));
			card.append(Component.literal(lines.get(i)));
		}
		return new HoverEvent.ShowText(card);
	}

	public static MutableComponent badge(Role role, String note) {
		// badges only go on drawn copies, so no parser sees the brackets or the empty fallback text
		return Component.object(new AtlasSprite(AtlasIds.ITEMS, Identifier.parse(role.sprite)), Component.empty())
				.setStyle(BADGE.withHoverEvent(card(role, note)));
	}
}
