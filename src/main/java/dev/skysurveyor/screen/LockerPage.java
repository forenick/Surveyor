package dev.skysurveyor.screen;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.locker.Locker;
import dev.skysurveyor.locker.Locker.Filter;
import dev.skysurveyor.locker.LockerItem;
import dev.skysurveyor.locker.Place;
import dev.skysurveyor.settings.Settings;
import dev.skysurveyor.wear.Gem;

import static dev.skysurveyor.screen.ScreenParts.label;

final class LockerPage implements Page, LockerDetails.Host {
	private static final int WIDE_SEARCH = 120;
	private static final int SEARCH = 76;
	private static final int SMALL_SEARCH = 52;
	private static final int EMPTY_TOP = 20;

	private final PageHost host;
	private final Font font = Minecraft.getInstance().font;
	private final ItemIcons icons = new ItemIcons();
	private final Locker locker = new Locker();
	private final LockerPlayer.View view = new LockerPlayer.View();
	private Settings settings = Surveyor.SETTINGS.get();
	private Component name;
	private LockerSizes sizes;
	private LockerPlayer player;
	private LockerDetails details;
	private LabelComponent count;
	private TextBoxComponent search;
	private KeptScroll scroll;
	private FlowLayout grid;
	private int gridWidth;
	private boolean reveal = true;
	private Double dragged;

	LockerPage(PageHost host) {
		this.host = host;
	}

	@Override
	public void beforeBuild() {
		settings = Surveyor.SETTINGS.get();
		name = LockerPaint.ownName();
		sizes = LockerSizes.of(host.look());
	}

	@Override
	public Answer answer() {
		return null;
	}

	@Override
	public void bar(ViewBar bar) {
		count = label(count());
		bar.left(count);
		for (Filter filter : Filter.values()) {
			bar.right(Parts.button(filter.text, filter == locker.filter(), () -> {
				locker.filter(filter);
				again(false);
			}));
		}
		search = UIComponents.textBox(Sizing.fixed(host.wide() ? WIDE_SEARCH : host.look().folds() ? SMALL_SEARCH : SEARCH));
		search.verticalSizing(Sizing.fixed(Parts.SQUARE));
		search.setMaxLength(64);
		search.text(locker.find());
		search.setHint(Component.literal("Search").setStyle(EditBox.SEARCH_HINT_STYLE));
		bar.right(search);
	}

	private String count() {
		if (locker.isSearching()) return "§7" + locker.items(settings).size() + " found";
		List<LockerItem> all = locker.place().items().stream().filter(item -> !item.isSoon()).toList();
		long owned = all.stream().filter(item -> Locker.isOwned(item, settings)).count();
		String title = host.look().folds() ? "" : "§f" + locker.place().text + "  ";
		return title + "§7" + owned + (host.wide() ? " of " + all.size() + " owned" : "/" + all.size());
	}

	@Override
	public UIComponent list(Metrics look, int width, int height) {
		FlowLayout body = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.expand());
		int gap = look.pad() / 2;
		body.gap(gap);
		body.child(LockerSlots.of(locker, settings, sizes, font, name, this::open));
		gridWidth = width - sizes.slots() - gap - KeptScroll.GUTTER;
		grid = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		grid.gap(LockerSizes.GAP);
		grid.padding(Insets.right(KeptScroll.GUTTER));
		scroll = host.scroll(Sizing.fixed(gridWidth + KeptScroll.GUTTER), Sizing.fill(100), grid);
		scroll.tag("locker");
		body.child(scroll);
		fill();
		return body;
	}

	private void fill() {
		grid.clearChildren();
		List<LockerItem> items = locker.items(settings);
		if (items.isEmpty()) {
			FlowLayout none = Parts.message("§7Nothing here");
			none.verticalSizing(Sizing.content());
			none.margins(Insets.top(EMPTY_TOP));
			grid.child(none);
			return;
		}
		Place place = locker.isSearching() ? null : locker.place();
		int columns = sizes.columns(place);
		int room = gridWidth - LockerSizes.GAP * (columns - 1);
		int high = sizes.height(place);
		LockerItem picked = locker.picked(settings);
		FlowLayout row = null;
		for (int i = 0; i < items.size(); i++) {
			int column = i % columns;
			if (column == 0) {
				row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(high));
				row.gap(LockerSizes.GAP);
				grid.child(row);
			}
			LockerItem item = items.get(i);
			LockerTile.State state = new LockerTile.State(Locker.isOwned(item, settings), item == item.place().worn(settings), item == picked, name, settings.wear().gem());
			// what doesn't divide goes to the last columns, so the right edge is straight
			int wide = room * (column + 1) / columns - room * column / columns;
			row.child(new LockerTile(item, state, font, wide, high, sizes.picture(place), sizes.named(place), this::pick));
			if (reveal && item == picked) {
				int top = i / columns * (high + LockerSizes.GAP);
				scroll.reveal(top, top + high, high);
			}
		}
		reveal = false;
	}

	@Override
	public UIComponent beside(Metrics look, int height) {
		FlowLayout side = UIContainers.verticalFlow(Sizing.fixed(sizes.player()), Sizing.fixed(height));
		side.gap(look.gap());
		player = new LockerPlayer(view, locker.outfit(settings), locker.look(settings), name, font, sizes.tag());
		side.child(player);
		details = new LockerDetails(sizes, font, icons, this);
		side.child(details.build(locker, settings));
		return side;
	}

	@Override
	public List<FlowLayout> details(Metrics look, int width) {
		return List.of();
	}

	@Override
	public List<Help> help() {
		return List.of();
	}

	private void again(boolean keepScroll) {
		reveal = !keepScroll;
		host.rebuild(keepScroll);
	}

	private void open(Place place) {
		turn(place);
		locker.open(place);
		again(false);
	}

	// what's on your back is seen from behind
	private void turn(Place next) {
		if (next != locker.place() && (next == Place.BACK || locker.place() == Place.BACK)) view.turnTo(next == Place.BACK);
	}

	private void pick(LockerItem item, boolean doubled) {
		if (doubled && item == locker.picked(settings)) {
			if (item != item.place().worn(settings)) equip();
			return;
		}
		turn(item.place());
		locker.pick(item, settings);
		again(true);
	}

	@Override
	public void equip() {
		settings = Surveyor.SETTINGS.change(locker::equip);
		again(true);
	}

	@Override
	public void backToYours() {
		locker.backToYours();
		again(true);
	}

	@Override
	public void gem(Gem gem) {
		settings = Surveyor.SETTINGS.change(s -> s.withWear(s.wear().withGem(gem)));
		again(true);
	}

	@Override
	public void openSetting(String name) {
		host.openSetting(name);
	}

	@Override
	public void tick() {
		details.tick();
		if (search.getValue().equals(locker.find())) return;
		// the box that is typed in has to stay, so only the tiles are filled again
		locker.find(search.getValue());
		count.text(Component.literal(count()));
		fill();
		scroll.offset(0);
	}

	@Override
	public boolean stale() {
		return !settings.equals(Surveyor.SETTINGS.get());
	}

	@Override
	public boolean busy() {
		return dragged != null;
	}

	@Override
	public boolean click(MouseButtonEvent click) {
		if (click.button() != InputConstants.MOUSE_BUTTON_LEFT || !player.isInBoundingBox(click.x(), click.y())) return false;
		dragged = click.x();
		return true;
	}

	@Override
	public boolean drag(MouseButtonEvent drag) {
		if (dragged == null) return false;
		view.drag(drag.x() - dragged);
		dragged = drag.x();
		return true;
	}

	@Override
	public boolean release(MouseButtonEvent release) {
		boolean was = dragged != null;
		dragged = null;
		return was;
	}

	@Override
	public boolean stepBack() {
		if (!locker.isSearching()) return false;
		locker.find("");
		again(false);
		return true;
	}

	@Override
	public void leave() {
		dragged = null;
		locker.backToYours();
	}
}
