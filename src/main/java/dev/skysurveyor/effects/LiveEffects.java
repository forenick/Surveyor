package dev.skysurveyor.effects;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import dev.skysurveyor.detection.LiveTracker;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.mixin.PlayerTabOverlayAccessor;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.SmallFile;
import dev.skysurveyor.util.TextUtil;

public final class LiveEffects {
	private static final String FILE = "effects.json";
	private static final Gson GSON = new Gson();
	private static final long USE_WINDOW_MILLIS = 2_000;
	private static final long SAVE_EVERY_MILLIS = 30_000;

	private final EffectText text = new EffectText(TextPatterns.defaults());
	private final EffectTimers timers = new EffectTimers(text);
	private final CakeTimers cakes = new CakeTimers(TextPatterns.defaults());
	private Path file;
	private Consumer<Runnable> io;
	private boolean loaded;
	private long lastUse = Long.MIN_VALUE / 2;
	private int tick;
	private boolean onSkyblock;
	private ItemStack lastStack;
	private int lastCount;
	private int lastSlot = -1;
	private long slotSince;
	private long lastTickAt;
	private LocalPlayer lastPlayer;
	private int savedVersion;
	private int savedCakes;
	private long savedAt;
	private Consumer<EffectTimers.Used> used = u -> {
	};

	public void start(Path folder, Consumer<Runnable> io) {
		this.file = folder.resolve(FILE);
		this.io = io;
		io.accept(() -> {
			Saved read = read(file);
			// null = broken and couldn't be moved aside, loaded stays false so it's never overwritten
			if (read == null) return;
			Minecraft.getInstance().execute(() -> Guard.run("effects load", () -> {
				timers.restore(read.left());
				cakes.restore(read.cakes(), System.currentTimeMillis());
				loaded = true;
			}));
		});
	}

	private record Saved(Map<String, Long> left, Map<String, Long> cakes) {
	}

	private static Saved read(Path file) {
		return SmallFile.read(file, raw -> {
			JsonObject json = GSON.fromJson(raw, JsonObject.class);
			return new Saved(times(json, "left"), times(json, "cakes"));
		}, new Saved(Map.of(), Map.of()), "consumable timers");
	}

	private static Map<String, Long> times(JsonObject json, String key) {
		Map<String, Long> out = json == null || !json.has(key) ? null : GSON.fromJson(json.get(key), new TypeToken<LinkedHashMap<String, Long>>() {
		}.getType());
		return out == null ? Map.of() : out;
	}

	public Set<String> cakes() {
		return cakes.running(System.currentTimeMillis());
	}

	public Set<String> runningWithCakes() {
		Set<String> out = new TreeSet<>(running());
		out.addAll(cakes());
		return out;
	}

	public Map<Consumable, Long> left() {
		return timers.all();
	}

	public Set<String> running() {
		Set<String> out = new TreeSet<>();
		timers.all().forEach((c, ms) -> {
			if (ms != null && ms > 0) out.add(c.id());
		});
		return out;
	}

	public Long left(Consumable consumable) {
		return timers.left(consumable);
	}

	public List<Consumable> takeRanOut() {
		return timers.takeRanOut();
	}

	public void onUsed(Consumer<EffectTimers.Used> listener) {
		used = listener;
	}

	public boolean tabMissing() {
		return timers.tabMissing();
	}

	public void onUse() {
		lastUse = System.currentTimeMillis();
	}

	public void onChat(String legacy) {
		long now = System.currentTimeMillis();
		timers.onChat(now, legacy);
		cakes.onChat(now, legacy);
	}

	public void onPoll(LiveTracker.Poll poll) {
		List<String> board = poll.scoreboard();
		onSkyblock = !board.isEmpty() && text.skyblock(board.getFirst());
		timers.onTab(poll.at(), onSkyblock, text.hasWidgets(poll.tab()), text.widget(poll.tab()));
		if (onSkyblock) cakes.onTab(System.currentTimeMillis(), poll.tab());
	}

	public boolean onSkyblock() {
		return onSkyblock;
	}

	public void onTick(Minecraft client) {
		long now = System.currentTimeMillis();
		tick++;
		if (client.level == null) onSkyblock = false;
		timers.tick(now, onSkyblock);
		LocalPlayer player = client.player;
		if (player != lastPlayer) {
			lastPlayer = player;
			timers.onNewPlayer();
			lastUse = Long.MIN_VALUE / 2;
			lastStack = null;
			lastSlot = -1;
		}
		if (player != null) {
			if (client.options.keyUse.isDown()) lastUse = now;
			boolean noMenu = client.gui.screen() == null;
			swapped(player.getInventory(), now, noMenu);
			held(player.getInventory(), now, noMenu);
			lastTickAt = now;
		}
		if (tick % 10 == 0 && client.level != null) {
			Component footer = ((PlayerTabOverlayAccessor) client.gui.hud.getTabList()).skysurveyor$getFooter();
			if (footer != null) timers.onFooter(now, text.footer(TextUtil.toLegacy(footer)));
			screen(client);
		}
		for (EffectTimers.Used use : timers.takeUsed()) used.accept(use);
		if (loaded && (timers.version() != savedVersion || cakes.version() != savedCakes || !timers.isEmpty() && onSkyblock && now - savedAt >= SAVE_EVERY_MILLIS)) {
			save(now);
		}
	}

	private void held(Inventory inventory, long now, boolean noMenu) {
		int slot = inventory.getSelectedSlot();
		ItemStack stack = inventory.getSelectedItem();
		int count = stack.isEmpty() ? 0 : stack.getCount();
		if (stack == lastStack && count == lastCount && slot == lastSlot) return;
		boolean used = noMenu && lastUse > slotSince && now - lastUse <= USE_WINDOW_MILLIS;
		// the game handles slot keys before clicks, so a click in this tick was on the new item
		if (slot != lastSlot) slotSince = lastTickAt;
		lastStack = stack;
		lastCount = count;
		lastSlot = slot;
		String name = stack.isEmpty() ? null : TextUtil.toLegacy(stack.getHoverName());
		timers.onHeld(now, slot, name, count, () -> lore(stack), used);
	}

	private void swapped(Inventory inventory, long now, boolean noMenu) {
		for (int slot : timers.swappedSlots()) {
			ItemStack stack = inventory.getItem(slot);
			String name = stack.isEmpty() ? null : TextUtil.toLegacy(stack.getHoverName());
			timers.onSwappedSlot(now, slot, name, stack.isEmpty() ? 0 : stack.getCount(), noMenu);
		}
	}

	private static List<String> lore(ItemStack stack) {
		ItemLore lore = stack.get(DataComponents.LORE);
		if (lore == null) return List.of();
		List<String> lines = new ArrayList<>();
		lore.lines().forEach(line -> lines.add(TextUtil.toLegacy(line)));
		return lines;
	}

	private void screen(Minecraft client) {
		if (!(client.gui.screen() instanceof AbstractContainerScreen<?> shown) || shown instanceof InventoryScreen
				|| shown instanceof CreativeModeInventoryScreen) {
			return;
		}
		String title = TextUtil.toLegacy(shown.getTitle());
		if (!text.isScreen(title)) return;
		List<EffectText.Item> items = new ArrayList<>();
		for (Slot slot : shown.getMenu().slots) {
			if (slot.container instanceof Inventory || slot.getItem().isEmpty()) continue;
			items.add(new EffectText.Item(TextUtil.toLegacy(slot.getItem().getHoverName()), lore(slot.getItem())));
		}
		timers.onScreen(text.screen(title, items));
	}

	private void save(long now) {
		savedVersion = timers.version();
		savedCakes = cakes.version();
		savedAt = now;
		if (file == null) return;
		JsonObject json = new JsonObject();
		json.add("left", GSON.toJsonTree(timers.saved()));
		json.add("cakes", GSON.toJsonTree(cakes.saved()));
		String out = GSON.toJson(json);
		Path target = file;
		io.accept(() -> SmallFile.write(target, out));
	}

	public void close() {
		if (loaded) save(System.currentTimeMillis());
	}
}
