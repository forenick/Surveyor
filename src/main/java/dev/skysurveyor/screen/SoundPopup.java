package dev.skysurveyor.screen;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.DiscreteSliderComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.sound.AlertSound;
import dev.skysurveyor.sound.BuiltInSound;
import dev.skysurveyor.sound.LiveSounds;
import dev.skysurveyor.sound.SoundFiles;
import dev.skysurveyor.sound.SoundPick;

import static dev.skysurveyor.screen.ScreenParts.label;

// the sounds and the volume of one alert, opened by a button
final class SoundPopup {
	private static final int INNER = 172;
	private static final int BUTTON = PackButton.HEIGHT;
	private static final int HEAD = 8 + 14;
	private static final Surface PANEL = Surface.flat(0xFA0C0C0C).and(Surface.outline(0xFF8A8A8A));

	private final AlertSound alert;
	private final SettingsHost host;
	private final Object key;
	private final Font font = Minecraft.getInstance().font;
	private UIComponent button;
	private KeptScroll scroll;
	private boolean filesInfo;
	private List<String> files;

	SoundPopup(AlertSound alert, SettingsHost host, Object key) {
		this.alert = alert;
		this.host = host;
		this.key = key;
	}

	boolean silent() {
		return SoundPick.parse(host.settings().sounds().pick(alert)) instanceof SoundPick.Silent || host.settings().sounds().volume(alert) == 0;
	}

	String name() {
		SoundPick pick = SoundPick.parse(host.settings().sounds().pick(alert));
		return pick == null ? alert.fallback().label() : SoundPick.label(pick);
	}

	// for a button without room for the volume
	String shown() {
		return host.settings().sounds().volume(alert) == 0 ? "Muted" : name();
	}

	boolean isOpen() {
		return host.dropdown().isOpen(key);
	}

	void toggle(UIComponent button) {
		this.button = button;
		scroll = null;
		filesInfo = false;
		host.dropdown().toggle(key, button, this::popup);
		if (!isOpen()) return;
		Minecraft client = Minecraft.getInstance();
		Path folder = LiveSounds.folder(client);
		// read on every open, so files added since then show up
		CompletableFuture.supplyAsync(() -> SoundFiles.list(folder), Util.nonCriticalIoPool()).thenAcceptAsync(found -> {
			if (found.equals(files)) return;
			files = found;
			if (isOpen()) host.dropdown().refresh();
		}, client);
	}

	private UIComponent popup() {
		FlowLayout body = UIContainers.verticalFlow(Sizing.fixed(INNER), Sizing.content());
		int needed = builtIn(body) + ownFiles(body) + foot(body);
		Dropdown.Anchor anchor = Dropdown.Anchor.of(button);
		int margin = host.margin();
		int below = host.screen().height - margin - (anchor.y() + anchor.height() + 2);
		int above = anchor.y() - 2 - margin;
		boolean up = needed + HEAD > below && (needed + HEAD <= above || above > below);
		int bodyHeight = Math.max(40, Math.min(needed, (up ? above : below) - HEAD));
		UIComponent shown = body;
		int panelWidth = INNER + 8;
		if (bodyHeight < needed) {
			double keep = scroll == null ? 0 : scroll.offset();
			scroll = new KeptScroll(Sizing.fixed(INNER + KeptScroll.GUTTER), Sizing.fixed(bodyHeight), body);
			scroll.offset(keep);
			shown = scroll;
			panelWidth += KeptScroll.GUTTER;
		} else scroll = null;
		FlowLayout panel = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
		panel.surface(PANEL);
		panel.padding(Insets.of(4));
		panel.gap(2);
		panel.child(head());
		panel.child(shown);
		int shownHeight = Math.min(needed, bodyHeight) + HEAD;
		int top = up ? anchor.y() - 2 - shownHeight : anchor.y() + anchor.height() + 2;
		int left = Math.max(margin, anchor.x() + anchor.width() - panelWidth);
		panel.positioning(Positioning.absolute(left - margin, top - margin));
		return panel;
	}

	private FlowLayout head() {
		FlowLayout head = UIContainers.horizontalFlow(Sizing.fixed(INNER), Sizing.fixed(12));
		head.verticalAlignment(VerticalAlignment.CENTER);
		head.child(label("§f" + alert.setting()));
		head.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
		LabelComponent x = label("§7x");
		x.margins(Insets.horizontal(3));
		ScreenParts.clickable(x, "close sound panel", host.dropdown()::close);
		head.child(x);
		return head;
	}

	// each part adds its rows and says how high they are, the popup has to know before it is laid out
	private int builtIn(FlowLayout body) {
		List<String[]> sounds = new ArrayList<>();
		sounds.add(new String[]{"None", SoundPick.NONE});
		for (BuiltInSound sound : BuiltInSound.values()) sounds.add(new String[]{sound.label(), sound.id()});
		int perColumn = (sounds.size() + 1) / 2;
		FlowLayout columns = UIContainers.horizontalFlow(Sizing.fixed(INNER), Sizing.content());
		for (int c = 0; c < 2; c++) {
			FlowLayout column = UIContainers.verticalFlow(Sizing.fixed(INNER / 2), Sizing.content());
			for (String[] sound : sounds.subList(c * perColumn, Math.min(sounds.size(), (c + 1) * perColumn))) {
				column.child(item(sound[0], sound[1], INNER / 2));
			}
			columns.child(column);
		}
		body.child(columns);
		return perColumn * Dropdown.ITEM;
	}

	private int ownFiles(FlowLayout body) {
		FlowLayout line = UIContainers.horizontalFlow(Sizing.fixed(INNER), Sizing.fixed(1));
		line.surface(Surface.flat(0x50FFFFFF));
		line.margins(Insets.vertical(3));
		body.child(line);
		FlowLayout title = UIContainers.horizontalFlow(Sizing.content(), Sizing.fixed(10));
		title.gap(4);
		title.verticalAlignment(VerticalAlignment.CENTER);
		title.child(label("§7Your files" + (files == null ? " §8..." : files.isEmpty() ? " §8none" : "")));
		title.child(Info.icon(filesInfo, () -> {
			filesInfo = !filesInfo;
			host.dropdown().refresh();
		}).holder);
		body.child(title);
		int needed = 7 + 10;
		if (filesInfo) needed += text(body, "§7Your own .ogg files go in the sounds folder. Alerts also follow Minecraft's UI volume.");
		if (files == null) return needed;
		for (String name : files) body.child(item(name, SoundPick.FILE + name, INNER));
		return needed + files.size() * Dropdown.ITEM;
	}

	private int text(FlowLayout body, String text) {
		LabelComponent label = label(text);
		label.horizontalSizing(Sizing.fixed(INNER));
		label.margins(Insets.vertical(1));
		body.child(label);
		return font.split(Component.literal(text), INNER).size() * font.lineHeight + 2;
	}

	private int foot(FlowLayout body) {
		ButtonComponent open = PackButton.button(Component.literal("Open sounds folder"), b -> {
			Path folder = LiveSounds.folder(Minecraft.getInstance());
			ScreenParts.openFolder(Surveyor.EVENT_LOG, "sounds", () -> folder);
		});
		open.horizontalSizing(Sizing.fixed(INNER));
		open.verticalSizing(Sizing.fixed(BUTTON));
		open.margins(Insets.top(4));
		body.child(open);
		DiscreteSliderComponent volume = UIComponents.discreteSlider(Sizing.fixed(INNER), 0, 100);
		volume.verticalSizing(Sizing.fixed(BUTTON));
		volume.setFromDiscreteValue(host.settings().sounds().volume(alert));
		volume.message(text -> Component.literal("Volume: " + text + "%"));
		volume.slideEnd().subscribe(() -> {
			int v = (int) Math.round(volume.discreteValue());
			host.apply(s -> s.withSounds(s.sounds().withVolume(alert, v)));
			Surveyor.SOUNDS.play(Minecraft.getInstance(), alert);
		});
		volume.margins(Insets.top(2));
		body.child(volume);
		return BUTTON * 2 + 6;
	}

	private FlowLayout item(String label, String id, int width) {
		String text = Dropdown.itemText(label, id.equals(host.settings().sounds().pick(alert)), id.equals(alert.fallback().id()));
		return Dropdown.item(Sizing.fixed(width), Dropdown.ITEM, text, () -> {
			host.apply(s -> s.withSounds(s.sounds().with(alert, id)));
			Surveyor.SOUNDS.play(Minecraft.getInstance(), alert);
			host.dropdown().refresh();
		});
	}
}
