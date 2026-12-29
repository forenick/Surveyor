package dev.skysurveyor.progression;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import dev.skysurveyor.detection.LiveTracker;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.SmallFile;
import dev.skysurveyor.util.TextUtil;

public final class LiveProgression {
	private static final String FILE = "progression.json";
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final EquipmentSlot[] ARMOR = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final long SAVE_EVERY_MILLIS = 10 * 60_000;
	private static final int INVENTORY_TICKS = 100;

	private final Supplier<Owned.Place> place;
	private final BooleanSupplier onSkyblock;
	private final BiConsumer<String, JsonElement> seen;
	private GearText text;
	private Path file;
	private Consumer<Runnable> io;
	private Gear gear;
	private boolean canSave;
	private boolean dirty;
	private boolean timesMoved;
	private long savedAt;
	private Gear.Pet tabPet;
	private String loadout;
	private int tick;
	private AbstractContainerScreen<?> read;
	private final KeptSlot tool = new KeptSlot();
	private final KeptSlot[] worn = { new KeptSlot(), new KeptSlot(), new KeptSlot(), new KeptSlot() };
	private int changes;

	public LiveProgression(Supplier<Owned.Place> place, BooleanSupplier onSkyblock, BiConsumer<String, JsonElement> seen) {
		this.place = place;
		this.onSkyblock = onSkyblock;
		this.seen = seen;
	}

	public void start(Path folder, Consumer<Runnable> io) {
		this.file = folder.resolve(FILE);
		this.io = io;
		Path target = file;
		io.accept(() -> {
			Gear read = SmallFile.read(target, Gear::fromJson, new Gear(), "owned gear");
			GearText parsed = new GearText(TextPatterns.defaults(), Upgrades.current());
			Minecraft.getInstance().execute(() -> Guard.run("progression load", () -> {
				// null = a broken file that couldn't be moved aside, never save over it
				canSave = read != null;
				// newer upgrade data can be in before this
				if (text == null) text = parsed;
				gear = read == null ? new Gear() : read;
				changes++;
				goalOwned();
			}));
		});
	}

	public void upgradesChanged() {
		text = new GearText(TextPatterns.defaults(), Upgrades.current());
		changes++;
	}

	public Gear gear() {
		return gear;
	}

	public int changes() {
		return changes;
	}

	public void synced() {
		if (gear == null || gear.synced()) return;
		gear.synced(true);
		dirty = true;
	}

	public Goal goal() {
		return gear == null ? null : gear.goal();
	}

	public void setGoal(String id, int tier) {
		long now = System.currentTimeMillis();
		int from = -1;
		List<String> gems = null;
		Upgrades all = Upgrades.current();
		if (gear != null && all.get(id) != null) {
			Map<String, Owned.Answer> answers = Owned.of(all, gear).all(Owned.Place.SHAFT, now);
			Owned.Answer a = answers.get(id);
			if (a.state() == Owned.State.HAS) from = a.have().tier();
			gems = PowerGems.had(all, answers, id, tier);
		}
		goal(new Goal(id, tier, now, 0, false, from, gems));
	}

	public void clearGoal() {
		goal(null);
	}

	public void goalSaved(double coins) {
		Goal g = goal();
		if (g != null && g.saved() != coins) goal(g.withSaved(coins));
	}

	public void goalReached() {
		Goal g = goal();
		if (g != null && !g.reached()) goal(g.withReached());
	}

	private void goal(Goal value) {
		if (gear == null) return;
		gear.goal(value);
		dirty = true;
	}

	private void goalOwned() {
		Goal g = gear.goal();
		if (g == null || Upgrades.current().get(g.id()) == null) return;
		Owned.Answer a = Owned.of(Upgrades.current(), gear).answer(g.id(), Owned.Place.SHAFT, System.currentTimeMillis());
		if (a.state() == Owned.State.HAS && a.highest() >= g.tier()) goal(null);
	}

	public void onBlockHit(Player player) {
		Owned.Place at = place.get();
		if (gear == null || at == null) return;
		long now = System.currentTimeMillis();
		List<GearText.Slot> armor = new ArrayList<>();
		for (int i = 0; i < ARMOR.length; i++) armor.add(worn[i].slot(player.getItemBySlot(ARMOR[i])));
		Gear.Pet pet = tabPet != null && Gear.fresh(tabPet.at(), now) ? tabPet : null;
		changed(text.blockHit(gear, at.key, tool.slot(player.getMainHandItem()), armor, pet, loadout, now));
		timesMoved = true;
	}

	// up to 14 block hits a second, and turning an item into json each time is most of what a hit costs
	private static final class KeptSlot {
		private ItemStack stack = ItemStack.EMPTY;
		private GearText.Slot slot;

		GearText.Slot slot(ItemStack now) {
			if (!ItemStack.isSameItemSameComponents(now, stack)) {
				stack = now.copy();
				slot = LiveProgression.slot(-1, now, false);
			}
			return slot;
		}
	}

	public void onChat(String legacy) {
		if (text == null) return;
		String name = text.equipped(legacy);
		if (name != null) loadout = name;
	}

	public void onPoll(LiveTracker.Poll poll) {
		if (text == null) return;
		Gear.Pet pet = text.tabPet(poll.tab(), poll.at());
		if (pet != null) tabPet = pet;
	}

	public void onTick(Minecraft client) {
		tick++;
		if (gear == null) return;
		long now = System.currentTimeMillis();
		screen(client, now);
		// other Hypixel lobbies fill the inventory too, that doesn't mean the drills are gone
		if (tick % INVENTORY_TICKS == 0 && onSkyblock.getAsBoolean()) inventory(client, now);
		if (dirty || timesMoved && now - savedAt >= SAVE_EVERY_MILLIS) save(now);
	}

	private void screen(Minecraft client, long now) {
		if (!(client.gui.screen() instanceof AbstractContainerScreen<?> shown) || shown instanceof InventoryScreen
				|| shown instanceof CreativeModeInventoryScreen) {
			read = null;
			return;
		}
		// every tick until the items are in, a page can be turned again within 10
		if (shown == read && tick % 10 != 0) return;
		// an item on the cursor left its slot, but it isn't gone
		if (!shown.getMenu().getCarried().isEmpty()) return;
		String title = TextUtil.toLegacy(shown.getTitle());
		if (text.menu(title) == null) return;
		List<GearText.Slot> slots = new ArrayList<>();
		for (Slot s : shown.getMenu().slots) {
			if (s.container instanceof Inventory || s.getItem().isEmpty()) continue;
			slots.add(slot(s.index, s.getItem(), true));
		}
		if (text.closes(slots)) read = shown;
		int reads = gear.reads();
		changed(text.screen(gear, title, slots, place.get(), loadout, now));
		if (gear.reads() != reads) timesMoved = true;
	}

	private void inventory(Minecraft client, long now) {
		if (client.player == null) return;
		List<GearText.Slot> slots = new ArrayList<>();
		for (ItemStack stack : client.player.getInventory().getNonEquipmentItems()) {
			if (!stack.isEmpty()) slots.add(slot(-1, stack, false));
		}
		// empty for a moment on a world change, that must not drop the drills
		if (slots.isEmpty()) return;
		int reads = gear.reads();
		changed(text.inventory(gear, slots, now));
		if (gear.reads() != reads) timesMoved = true;
	}

	private void changed(List<String> keys) {
		if (keys.isEmpty()) return;
		dirty = true;
		changes++;
		for (String key : keys) seen.accept(key, gear.seenJson(key));
		goalOwned();
	}

	int bought(Slot slot, String perk) {
		Gear.Perk seen = text.perk(slot(slot.index, slot.getItem(), true), perk, 0);
		return seen == null ? -1 : seen.bought();
	}

	static GearText.Slot slot(int index, ItemStack stack, boolean withLore) {
		if (stack.isEmpty()) return null;
		List<String> lore = new ArrayList<>();
		ItemLore lines = withLore ? stack.get(DataComponents.LORE) : null;
		if (lines != null) lines.lines().forEach(line -> lore.add(TextUtil.toLegacy(line)));
		CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
		return new GearText.Slot(index, TextUtil.toLegacy(stack.getHoverName()), lore, custom == null || custom.isEmpty() ? null : json(custom.copyTag()));
	}

	public static JsonObject json(CompoundTag tag) {
		return NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE, tag).getAsJsonObject();
	}

	public void mark(String id, int tier) {
		if (gear == null) return;
		gear.mark(id, tier, System.currentTimeMillis());
		dirty = true;
		changes++;
		goalOwned();
	}

	public void unmark(String id) {
		if (gear == null) return;
		gear.unmark(id);
		dirty = true;
		changes++;
	}

	private void save(long now) {
		dirty = false;
		timesMoved = false;
		savedAt = now;
		if (!canSave || file == null) return;
		// a copy, gear can change while the io thread writes
		JsonObject out = gear.toJson();
		Path target = file;
		io.accept(() -> SmallFile.write(target, GSON.toJson(out)));
	}

	public void close() {
		if (gear != null && (dirty || timesMoved)) save(System.currentTimeMillis());
	}

	public List<String> listing() {
		if (gear == null) return List.of("§7[Surveyor] Owned gear not loaded yet.");
		return GearListing.lines(gear, Upgrades.current(), System.currentTimeMillis());
	}
}
