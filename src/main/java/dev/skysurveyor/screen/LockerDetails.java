package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import io.wispforest.owo.ui.base.BaseUIComponent;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.locker.Locker;
import dev.skysurveyor.locker.LockerItem;
import dev.skysurveyor.locker.Place;
import dev.skysurveyor.settings.Settings;
import dev.skysurveyor.settings.SettingsList;
import dev.skysurveyor.wear.Gem;

import static dev.skysurveyor.screen.ScreenParts.label;

// what's picked: its name, what it takes to get it, its gem and the buttons
final class LockerDetails {
	interface Host {
		void equip();

		void backToYours();

		void gem(Gem gem);

		void openSetting(String name);
	}

	private static final int GAP = 5;
	private static final int MARK_GAP = 4;

	private final LockerSizes sizes;
	private final Font font;
	private final ItemIcons icons;
	private final Host host;
	private final int inner;
	private LabelComponent status;

	LockerDetails(LockerSizes sizes, Font font, ItemIcons icons, Host host) {
		this.sizes = sizes;
		this.font = font;
		this.icons = icons;
		this.host = host;
		inner = sizes.player() - 2 * sizes.panelPad();
	}

	FlowLayout build(Locker locker, Settings settings) {
		FlowLayout panel = UIContainers.verticalFlow(Sizing.fill(100), Sizing.fixed(sizes.panel()));
		panel.surface(Parts.PANEL);
		panel.padding(Insets.of(sizes.panelPad()));
		panel.gap(GAP);
		LockerItem item = locker.picked(settings);
		List<ButtonComponent> buttons = new ArrayList<>();
		if (item == null) {
			panel.child(label("§f" + locker.place().text));
			panel.child(label("§7Nothing on"));
		} else {
			boolean owned = Locker.isOwned(item, settings);
			boolean worn = item == item.place().worn(settings);
			panel.child(title(item));
			panel.child(milestone(item, owned));
			if (item.place() == Place.GROUND) panel.child(ScreenParts.wrapped("§7Stand still for 10s"));
			if (item.place().isShared()) panel.child(settings.cosmetics().isOnline() ? status() : off());
			if (item.gem()) panel.child(gems(settings.wear().gem()));
			ButtonComponent equip = Parts.button(worn ? "Take off" : owned ? "Equip" : "Locked", host::equip);
			equip.active(worn || owned);
			buttons.add(equip);
		}
		if (locker.isTrying()) buttons.add(Parts.button(sizes.isSmall() ? "Undo" : "Back to yours", host::backToYours));
		panel.child(UIContainers.verticalFlow(Sizing.fixed(1), Sizing.expand()));
		if (!buttons.isEmpty()) panel.child(Parts.buttons(buttons, inner));
		return panel;
	}

	private FlowLayout title(LockerItem item) {
		// the name and its colour say enough when there is no room for both
		if (sizes.isSmall()) return Parts.pair("§" + item.rarity().colour + ScreenParts.clip(font, item.text(), inner), "");
		int room = inner - font.width(item.rarity().text) - 2 * GAP;
		return Parts.pair("§" + item.rarity().colour + ScreenParts.clip(font, item.text(), room), "§7" + item.rarity().text);
	}

	private UIComponent milestone(LockerItem item, boolean owned) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(MARK_GAP);
		row.child(new Mark(owned));
		LabelComponent text = label("§f" + (item.isFree() ? "Free for everyone" : item.milestone()));
		text.horizontalSizing(Sizing.fixed(inner - LockerPaint.WORN_WIDE - MARK_GAP));
		return row.child(text);
	}

	private static final class Mark extends BaseUIComponent {
		private final boolean owned;

		Mark(boolean owned) {
			this.owned = owned;
			sizing(Sizing.fixed(LockerPaint.WORN_WIDE), Sizing.fixed(LockerPaint.LOCK_HIGH));
		}

		@Override
		public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
			if (owned) LockerPaint.worn(graphics, x, y);
			else LockerPaint.lock(graphics, x + 1, y - 1);
		}
	}

	private UIComponent status() {
		status = ScreenParts.wrapped("");
		tick();
		return status;
	}

	// the answer comes from another thread
	void tick() {
		String now = Surveyor.COSMETICS.lookStatus();
		if (status != null) status.text(Component.literal(now == null ? "" : now));
	}

	private UIComponent off() {
		LabelComponent text = ScreenParts.wrapped("§7§n" + SettingsList.SHOW_COSMETICS + " is off");
		ScreenParts.clickable(text, "locker setting", () -> host.openSetting(SettingsList.SHOW_COSMETICS));
		return text;
	}

	private FlowLayout gems(Gem on) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(sizes.gem()));
		Gem[] all = Gem.values();
		int left = inner - all.length * sizes.gem();
		for (int i = 0; i < all.length; i++) {
			Gem gem = all[i];
			FlowLayout box = new HoverFlow(Sizing.fixed(sizes.gem()), Sizing.fixed(sizes.gem()), HoverFlow.SMALL);
			box.padding(Insets.of(1));
			String name = "Fine " + gem.text + " Gemstone";
			int size = sizes.gem() - 2;
			box.child(icons.ownLook(name) ? icons.sized(null, name, size) : UIContainers.horizontalFlow(Sizing.fixed(size), Sizing.fixed(size))
					.surface((graphics, c) -> graphics.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), 0xFF000000 | gem.rgb)));
			if (gem == on) box.surface((graphics, c) -> graphics.drawRectOutline(c.x(), c.y(), c.width(), c.height(), 0xFF000000 | ScreenLook.onRgb()));
			box.margins(Insets.left(i == 0 ? 0 : left * i / (all.length - 1) - left * (i - 1) / (all.length - 1)));
			ScreenParts.clickable(box, "locker gem", () -> host.gem(gem));
			ScreenParts.tip(box, List.of(gem.text));
			row.child(box);
		}
		return row;
	}
}
