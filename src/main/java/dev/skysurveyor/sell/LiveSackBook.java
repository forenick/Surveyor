package dev.skysurveyor.sell;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.util.GameText;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.SmallFile;
import dev.skysurveyor.util.TextUtil;

public final class LiveSackBook {
	private static final int SCREEN_TICKS = 10;
	private static final int INVENTORY_TICKS = 20;

	private final SackBook book = new SackBook();
	private final SackKeeper keeper = new SackKeeper(book);
	private final SackText text = new SackText(TextPatterns.defaults());
	private final BooleanSupplier onSkyblock;
	private final Set<String> fromSack = new HashSet<>();
	private int tick;
	private long offeredAt;
	private Path file;
	private Consumer<Runnable> io;

	public LiveSackBook(BooleanSupplier onSkyblock) {
		this.onSkyblock = onSkyblock;
	}

	public void start(Path folder, Consumer<Runnable> io) {
		this.file = folder.resolve(SackFile.FILE);
		this.io = io;
		io.accept(() -> {
			SackFile read = SmallFile.read(file, SackFile::fromJson, SackFile::toJson, SackFile.NONE, "sack contents");
			// the file is there but broken: never loaded, so the keeper never saves over it
			if (read == null) return;
			Minecraft.getInstance().execute(() -> Guard.run("sack book load", () -> keeper.load(read)));
		});
	}

	private void save(long now, boolean force) {
		SackFile out = keeper.toSave(now, force);
		if (out == null) return;
		Path target = file;
		io.accept(() -> {
			if (!SmallFile.write(target, out.toJson())) keeper.failed();
		});
	}

	public void close() {
		save(System.currentTimeMillis(), true);
	}

	public SackBook book() {
		return book;
	}

	// 0 = no sell offer made since the game started
	public long offeredAt() {
		return offeredAt;
	}

	public void onEvent(ShaftEvent event) {
		if (event instanceof ShaftEvent.SacksChanged sacks) {
			book.sacksMessage(sacks.windowSeconds(), sacks.added(), sacks.removed(), System.currentTimeMillis());
		}
	}

	public void onChat(String legacy) {
		long now = System.currentTimeMillis();
		switch (text.chat(legacy)) {
			case SackText.Crafted craft -> book.crafted(craft, now);
			case SackText.NpcSold sold -> book.npcSold(sold.item(), sold.count());
			case SackText.BazaarSold sold -> book.bazaarSold(sold.item(), sold.count(), now);
			case SackText.Profile profile -> keeper.profile(profile.id());
			case SackText.Offer offer -> {
				book.offer(offer);
				if (offer.change() == SackText.OfferChange.SETUP) offeredAt = now;
			}
			case null -> {
			}
		}
	}

	public void onWorldChange() {
		keeper.onWorldChange(System.currentTimeMillis());
	}

	public void onTick(Minecraft client) {
		tick++;
		if (tick % SCREEN_TICKS != 0) return;
		long now = System.currentTimeMillis();
		save(now, false);
		if (!onSkyblock.getAsBoolean()) return;
		screen(client, now);
		if (tick % INVENTORY_TICKS == 0) inventory(client, now);
	}

	private void screen(Minecraft client, long now) {
		AbstractContainerScreen<?> shown = GameText.container(client.gui.screen());
		if (shown == null) return;
		List<SackText.Slot> slots = slots(shown);
		if (text.otherSack(TextUtil.toLegacy(shown.getTitle()))) slots.forEach(slot -> fromSack.add(SackText.item(slot.name())));
		if (text.gemSack(TextUtil.toLegacy(shown.getTitle()))) {
			book.gemSack(text.gemSack(slots), now);
			return;
		}
		SackText.Tier ingredient = text.recipe(TextUtil.toLegacy(shown.getTitle()), slots) == null ? null : text.ingredient(slots);
		if (ingredient != null) book.ingredient(ingredient, now);
		Boolean toClaim = text.toClaim(slots);
		if (toClaim != null) book.toClaim(toClaim);
		SackText.SellSacks lore = text.sellSacks(slots);
		if (lore != null) book.sellSacks(lore, now);
		SackText.Ignore ignore = text.ignore(slots);
		if (ignore != null) book.ignored(ignore.item(), ignore.ignored());
	}

	public static List<SackText.Slot> slots(AbstractContainerScreen<?> screen) {
		List<SackText.Slot> slots = new ArrayList<>();
		for (Slot slot : screen.getMenu().slots) {
			if (slot.container instanceof Inventory || slot.getItem().isEmpty()) continue;
			slots.add(new SackText.Slot(TextUtil.toLegacy(slot.getItem().getHoverName()), GameText.lore(slot.getItem())));
		}
		return slots;
	}

	private void inventory(Minecraft client, long now) {
		// a stack on the cursor left its slot, but it isn't gone
		if (client.player == null || !client.player.containerMenu.getCarried().isEmpty()) return;
		Map<String, Long> counts = new HashMap<>();
		for (ItemStack stack : client.player.getInventory().getNonEquipmentItems()) {
			if (stack.isEmpty()) continue;
			counts.merge(SackText.item(TextUtil.toLegacy(stack.getHoverName())), (long) stack.getCount(), Long::sum);
		}
		book.inventory(counts, fromSack, now);
		fromSack.clear();
	}
}
