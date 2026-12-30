package dev.skysurveyor.progression;

import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import dev.skysurveyor.ability.AbilityTimer;
import dev.skysurveyor.calc.LiveGuide;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.progression.HotmPlan.Changes;
import dev.skysurveyor.progression.HotmPlan.Step;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.SmallFile;
import dev.skysurveyor.util.TextUtil;
import dev.skysurveyor.util.Threads;

public final class LiveHotmPlans {
	public record View(String tree, HotmPlan plan, Changes changes, HotmWorth worth) {
		public static View of(String tree, HotmPlan plan, HotmWorth worth) {
			return new View(tree, plan, plan.changes(s -> worth.powder().getOrDefault(s.perk().name(), 0.0)), worth);
		}
	}

	private record Inputs(HotmPlan plan, int guide, int prices, int gear, String ability) {
		boolean samePlayer(Inputs other) {
			return other != null && guide == other.guide && prices == other.prices && gear == other.gear && Objects.equals(ability, other.ability);
		}
	}

	private record Built(Valued.Player player, View view, HotmPlan best, HotmWorth.Gain bestAdds) {
	}

	private record Marked(String tree, HotmPlan plan, Changes changes, long at) {
	}

	private static final int MAX_UNDO = 100;
	private static final long MARKS_MS = 2_000;
	private static final Deque<Map<String, Integer>> NO_UNDO = new ArrayDeque<>();

	private final TreeKind kind = TreeKind.HOTM;
	private final ExecutorService worker = Threads.single("Surveyor HOTM plan");
	private final Executor client;
	private final LiveSettings settings;
	private final LiveGuide guide;
	private final LiveMoney money;
	private final LiveProgression progression;
	private final Supplier<AbilityTimer.View> ability;
	private Path file;
	private Consumer<Runnable> io;
	private HotmPlans plans;
	private boolean canWrite;
	private boolean dirty;
	private volatile boolean failed;
	private final Map<String, HotmNow> last = new HashMap<>();
	private final Map<String, String> started = new HashMap<>();
	private final Map<String, Deque<Map<String, Integer>>> undo = new HashMap<>();
	private final List<String> trees = new ArrayList<>();
	private Upgrades list;
	private HotmTree table;
	private int gearSeen = -1;
	private String tree;
	private String picked;
	private HotmPlan plan;
	private Inputs built;
	private Valued.Player player;
	private boolean pending;
	private View view;
	private HotmPlan best;
	private HotmWorth.Gain bestAdds;
	private Inputs bestFrom;
	private int version;
	private Marked marked;

	public LiveHotmPlans(Executor client, LiveSettings settings, LiveGuide guide, LiveMoney money, LiveProgression progression,
			Supplier<AbilityTimer.View> ability) {
		this.client = client;
		this.settings = settings;
		this.guide = guide;
		this.money = money;
		this.progression = progression;
		this.ability = ability;
	}

	public void start(Path folder, Consumer<Runnable> io) {
		this.io = io;
		file = folder.resolve(kind.plansFile());
		io.accept(() -> {
			// read here once, the first use would read them while the game draws
			HotmTree.defaults();
			HotmLore.load(kind);
			HotmBest.load();
			HotmPlans read = SmallFile.read(file, HotmPlans::fromJson, HotmPlans::json, new HotmPlans(), "HOTM plans");
			client.execute(() -> Guard.run("hotm plans load", () -> {
				// broken file, never save over it
				canWrite = read != null;
				plans = read == null ? new HotmPlans() : read;
			}));
		});
	}

	public void onTick() {
		if (plans == null) return;
		read(progression, System.currentTimeMillis());
		if (dirty) save();
	}

	private void read(LiveProgression live, long now) {
		Upgrades upgrades = Upgrades.current();
		if (live.gear() == null || live.changes() == gearSeen && upgrades == list) return;
		gearSeen = live.changes();
		list = upgrades;
		table = HotmTree.defaults().with(upgrades);
		trees.clear();
		for (String name : live.gear().allTrees().keySet()) {
			HotmNow is = HotmNow.of(table, live.gear(), name, now);
			if (is == null || !is.whole()) continue;
			HotmNow before = last.put(name, is);
			dirty |= plans.follow(table, name, before, is);
			if (before != null) started.put(name, HotmPlan.started(before, is, started.get(name)));
			trees.add(name);
		}
		// right after an unlock the tokens and the perks don't add up for a moment, and the tree is gone until they do
		if (trees.contains(picked)) tree = picked;
		else if (!trees.contains(tree)) tree = trees.stream().max(Comparator.comparingLong(name -> live.gear().allTrees().get(name).bar().at())).orElse(null);
		open();
	}

	private void open() {
		version++;
		if (view != null && !view.tree().equals(tree)) view = null;
		if (tree == null) {
			plan = null;
			return;
		}
		HotmNow now = last.get(tree);
		Map<String, Integer> saved = plans.get(tree);
		plan = HotmPlan.of(table, now, saved == null ? now.levels() : saved);
	}

	public int version() {
		return version;
	}

	public TreeKind kind() {
		return kind;
	}

	// read, but the perks and tokens don't fit together: half of it is old, or Hypixel changed the tree
	public boolean unclear() {
		return plan == null && progression.gear() != null && progression.gear().allTrees().values().stream().anyMatch(t -> t.bar() != null);
	}

	public String tree() {
		return tree;
	}

	public String otherTree() {
		return trees.size() < 2 ? null : trees.get((trees.indexOf(tree) + 1) % trees.size());
	}

	public void swap() {
		if (otherTree() == null) return;
		pick(otherTree());
		refresh();
	}

	private void pick(String name) {
		picked = name;
		if (name.equals(tree)) return;
		tree = name;
		open();
	}

	public HotmMenu.Shown menu(AbstractContainerScreen<?> screen) {
		TextPatterns patterns = TextPatterns.defaults();
		if (plans == null || !patterns.matches(kind.menu().title, clean(TextUtil.toLegacy(screen.getTitle())))) return null;
		Map<Integer, String> names = new HashMap<>();
		String shown = null;
		for (Slot s : screen.getMenu().slots) {
			if (s.container instanceof Inventory || s.getItem().isEmpty()) continue;
			String name = name(s);
			names.put(s.index, name);
			if (patterns.matches(kind.pattern("slot"), name)) shown = GearText.tree(patterns, LiveProgression.slot(s.index, s.getItem(), true).lore());
		}
		if (shown == null) return null;
		HotmMenu.Bought bought = (slot, perk) -> {
			Slot s = screen.getMenu().slots.get(slot);
			return s.hasItem() ? progression.bought(s, perk) : -1;
		};
		long at = System.currentTimeMillis();
		// between two clicks the perks and the tokens don't always add up, the marks go on from the last time they did
		if (!trees.contains(shown)) {
			if (marked == null || !marked.tree().equals(shown) || at - marked.at() > MARKS_MS) return null;
			return HotmMenu.of(patterns, marked.plan(), marked.changes(), started.get(shown), names, bought);
		}
		// the tree open in the menu is also the one the planner shows next
		pick(shown);
		if (plans.get(tree) == null) return null;
		refresh();
		if (view == null) return null;
		Changes changes = view.plan() == plan ? view.changes() : View.of(tree, plan, view.worth()).changes();
		marked = new Marked(tree, plan, changes, at);
		return HotmMenu.of(patterns, plan, changes, started.get(tree), names, bought);
	}

	public static String name(Slot slot) {
		return clean(TextUtil.toLegacy(slot.getItem().getHoverName()));
	}

	private static String clean(String text) {
		return TextPatterns.clean(text).strip();
	}

	public HotmPlan plan() {
		return plan;
	}

	public Step next() {
		return view.plan().next(view.changes(), started.get(tree));
	}

	public View view() {
		return view;
	}

	public void change(HotmPlan next) {
		if (next.levels().equals(plan.levels())) return;
		Deque<Map<String, Integer>> before = undo.computeIfAbsent(tree, name -> new ArrayDeque<>());
		before.push(plan.levels());
		if (before.size() > MAX_UNDO) before.removeLast();
		set(next);
	}

	public boolean canUndo() {
		return !undo.getOrDefault(tree, NO_UNDO).isEmpty();
	}

	public void undo() {
		if (canUndo()) set(HotmPlan.of(table, plan.now(), undo.get(tree).pop()));
	}

	private void set(HotmPlan next) {
		plan = next;
		if (next.levels().equals(next.now().levels())) plans.remove(tree);
		else plans.put(tree, next);
		dirty = true;
		version++;
		refresh();
	}

	public void startOver() {
		change(HotmPlan.of(table, plan.now(), plan.now().levels()));
	}

	public void clear() {
		change(HotmPlan.of(table, plan.now(), Map.of()));
	}

	// null = nothing better, or its coins aren't known
	public HotmWorth.Gain bestAdds() {
		return hasBetter() ? bestAdds : null;
	}

	public boolean hasBetter() {
		return best != null && best.now() == plan.now() && inputs().samePlayer(bestFrom) && !best.levels().equals(plan.levels());
	}

	public void best() {
		if (hasBetter()) change(best);
	}

	public Map<String, Map<String, Integer>> saved() {
		return plans.trees();
	}

	public boolean canWrite() {
		return canWrite;
	}

	public boolean picksAny() {
		return plan != null && !plan.picked().isEmpty();
	}

	public void saveTree(String name) {
		plans.putTree(name, plan.picked());
		dirty = true;
	}

	public void deleteTree(String name) {
		plans.removeTree(name);
		dirty = true;
	}

	// false = Hypixel moved perks since the tree was made and some don't connect anymore
	public boolean load(Map<String, Integer> levels) {
		change(HotmPlan.of(table, plan.now(), levels));
		return plan.picked().keySet().containsAll(levels.keySet());
	}

	public boolean planned(Map<String, Integer> levels) {
		return plan.levels().equals(HotmPlan.of(table, plan.now(), levels).levels());
	}

	public String code() {
		return HotmCode.write(table, plan.levels());
	}

	public HotmCode.Read read(String text) {
		return HotmCode.read(table, text);
	}

	private Inputs inputs() {
		AbilityTimer.View timer = ability.get();
		return new Inputs(plan, guide.version(), money.priceChanges(), gearSeen, timer == null ? null : timer.ability());
	}

	public void refresh() {
		if (pending || plan == null) return;
		Inputs now = inputs();
		if (now.equals(built)) return;
		String of = tree;
		HotmPlan planned = plan;
		Upgrades upgrades = list;
		Gear.Trees sides = progression.gear().trees(System.currentTimeMillis());
		Valued.Player same = now.samePlayer(built) ? player : null;
		HotmPlan known = same != null && best != null && now.samePlayer(bestFrom) && best.now() == planned.now() ? best : null;
		RowsBuild.Snapshot snapshot = same == null ? snapshot(now.ability()) : null;
		pending = true;
		try {
			CompletableFuture.supplyAsync(() -> Guard.get("hotm plan", () -> {
				Valued.Player p = snapshot == null ? same : RowsBuild.player(snapshot);
				if (p == null) return new Built(null, View.of(of, planned, HotmWorth.NONE), null, null);
				HotmPlan top = known != null ? known : HotmBest.of(p, upgrades, sides, of, planned.table(), planned.now());
				return new Built(p, View.of(of, planned, HotmWorth.of(p, upgrades, sides, of, planned)),
						top, top == null ? null : HotmWorth.of(p, upgrades, sides, of, top).adds());
			}, () -> new Built(null, View.of(of, planned, HotmWorth.NONE), null, null)), worker)
					.whenComplete((result, error) -> client.execute(() -> Guard.run("hotm plan landed", () -> land(now, result))));
		} catch (RejectedExecutionException e) {
			pending = false;
		}
	}

	private RowsBuild.Snapshot snapshot(String ability) {
		YourNumbers numbers = guide.cachedNumbers();
		if (numbers == null) {
			guide.refresh();
			return null;
		}
		Map<String, Double> gems = RowsBuild.gemPrices(money.rules());
		if (gems.isEmpty()) return null;
		return RowsBuild.snapshot(progression.gear(), numbers, guide.cachedTunnel(), ability, gems,
				settings.get().money().upgradePrices(), null, Set.of(), money.book(), money.allItemIds(), money.tiers(),
				money.uses(), System.currentTimeMillis());
	}

	private void land(Inputs inputs, Built result) {
		pending = false;
		built = inputs;
		version++;
		// the worker died on an Error, trying again every tick wouldn't help
		if (result == null) {
			view = plan == null ? null : View.of(tree, plan, HotmWorth.NONE);
			best = null;
			return;
		}
		player = result.player();
		if (result.view().tree().equals(tree)) {
			view = result.view();
			best = result.best();
			bestAdds = result.bestAdds();
			bestFrom = inputs;
		}
	}

	private void save() {
		dirty = false;
		if (!canWrite) return;
		String json = plans.json();
		io.accept(() -> failed = !SmallFile.write(file, json));
	}

	public void close() {
		// a full disk can have room again by now
		if (dirty || failed) save();
		worker.shutdownNow();
	}
}
