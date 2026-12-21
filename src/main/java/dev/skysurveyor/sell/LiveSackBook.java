package dev.skysurveyor.sell;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.SmallFile;
import dev.skysurveyor.util.TextUtil;

public final class LiveSackBook {
	private static final int SCREEN_TICKS = 10;
	private static final int INVENTORY_TICKS = 20;
	private static final long SAVE_MS = 15_000;

	private final SackBook book = new SackBook();
	private final SackText text = new SackText(TextPatterns.defaults());
	private final BooleanSupplier onSkyblock;
	private int tick;
	private Path file;
	private Consumer<Runnable> io;
	private boolean loaded;
	private SackFile saved = SackFile.NONE;
	private int savedChanges;
	private long savedAt;

	public LiveSackBook(BooleanSupplier onSkyblock) {
		this.onSkyblock = onSkyblock;
	}

	public void start(Path folder, Consumer<Runnable> io) {
		this.file = folder.resolve(SackFile.FILE);
		this.io = io;
		io.accept(() -> {
			SackFile read = SmallFile.read(file, SackFile::fromJson, SackFile::toJson, SackFile.NONE, "sack contents");
			// broken file, never save over
			if (read == null) return;
			Minecraft.getInstance().execute(() -> Guard.run("sack book load", () -> load(read)));
		});
	}

	private void load(SackFile read) {
		saved = read;
		SackBook.Saved mine = book.profile() == null ? read.lastSaved() : read.get(book.profile());
		if (mine != null && book.sacks().isEmpty()) book.restore(mine);
		loaded = true;
		savedChanges = book.changes();
	}

	private void profile(String id) {
		SackBook.Saved before = book.saved();
		if (!book.profile(id)) return;
		saved = saved.with(before);
		SackBook.Saved mine = saved.get(id);
		if (mine != null) book.restore(mine);
	}

	private void save(long now, boolean force) {
		if (!loaded || book.changes() == savedChanges || !force && now - savedAt < SAVE_MS) return;
		savedChanges = book.changes();
		SackBook.Saved mine = book.saved();
		if (mine.equals(saved.get(mine.profile())) && Objects.equals(mine.profile(), saved.last())) return;
		saved = saved.with(mine);
		savedAt = now;
		SackFile out = saved;
		Path target = file;
		io.accept(() -> SmallFile.write(target, out.toJson()));
	}

	public void close() {
		save(System.currentTimeMillis(), true);
	}

	public SackBook book() {
		return book;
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
			case SackText.Profile profile -> profile(profile.id());
			case SackText.Offer offer -> book.offer(offer);
			case null -> {
			}
		}
	}

	public void onTick(Minecraft client) {
		tick++;
		if (tick % SCREEN_TICKS != 0) return;
		long now = System.currentTimeMillis();
		save(now, false);
		if (!onSkyblock.getAsBoolean()) return;
		screen(client, now);
		if (tick % INVENTORY_TICKS == 0) inventory(client);
	}

	private void screen(Minecraft client, long now) {
		if (!(client.gui.screen() instanceof AbstractContainerScreen<?> shown) || shown instanceof InventoryScreen
				|| shown instanceof CreativeModeInventoryScreen) {
			return;
		}
		List<SackText.Slot> slots = new ArrayList<>();
		for (Slot slot : shown.getMenu().slots) {
			if (slot.container instanceof Inventory || slot.getItem().isEmpty()) continue;
			ItemLore lore = slot.getItem().get(DataComponents.LORE);
			List<String> lines = lore == null ? List.of() : lore.lines().stream().map(TextUtil::toLegacy).toList();
			slots.add(new SackText.Slot(TextUtil.toLegacy(slot.getItem().getHoverName()), lines));
		}
		if (text.gemSack(TextUtil.toLegacy(shown.getTitle()))) {
			book.gemSack(text.gemSack(slots), now);
			return;
		}
		SackText.SellSacks lore = text.sellSacks(slots);
		if (lore != null) book.sellSacks(lore, now);
		SackText.Ignore ignore = text.ignore(slots);
		if (ignore != null) book.ignored(ignore.item(), ignore.ignored());
	}

	private void inventory(Minecraft client) {
		if (client.player == null) return;
		Map<String, Long> counts = new HashMap<>();
		for (ItemStack stack : client.player.getInventory().getNonEquipmentItems()) {
			if (stack.isEmpty()) continue;
			counts.merge(SackText.item(TextUtil.toLegacy(stack.getHoverName())), (long) stack.getCount(), Long::sum);
		}
		book.inventory(counts);
	}
}
