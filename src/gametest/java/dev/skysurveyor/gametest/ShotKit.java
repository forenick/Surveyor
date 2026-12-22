package dev.skysurveyor.gametest;

import java.lang.reflect.Field;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.base.BaseOwoScreen;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.OwoUIAdapter;
import io.wispforest.owo.ui.core.ParentUIComponent;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.hud.EditHudScreen;
import dev.skysurveyor.hud.HudLayout;
import dev.skysurveyor.hud.HudRenderer;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.screen.JournalScreen;

final class ShotKit {
	private static final List<String> GROUPS = List.of("journal", "stats", "guide", "settings", "hud", "overlays", "badges", "report", "controls",
			"looks", "portal", "progression", "cooldown", "xp", "gemprice", "leap", "card", "guard");
	// without this a run at scale 3 or 4 passes and shoots nothing
	private static final Set<String> SCALE_2_ONLY = Set.of("cooldown", "xp", "gemprice", "overlays", "badges");
	private static final Set<String> SHOTS = groups();
	static final int[] SCALES = scales();
	static final String STARTING = "Starting values until…";
	private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);
	static final LocalDate NOT_DECEMBER = LocalDate.of(2026, 11, 20);
	private static final List<String> SKIPPED = new ArrayList<>();
	private static final Map<Integer, List<Integer>> BARS = new HashMap<>();

	@FunctionalInterface
	interface Finder {
		UIComponent find(UIComponent root);
	}

	private ShotKit() {}

	static boolean mode(String name) {
		return Boolean.getBoolean("skysurveyor." + name);
	}

	private static Set<String> groups() {
		String list = System.getProperty("skysurveyor.shots", "");
		Set<String> out = new LinkedHashSet<>();
		for (String group : list.split(",")) {
			if (group.isBlank()) continue;
			if (!GROUPS.contains(group.trim())) throw new AssertionError("Unknown -Pshots group " + group + ", pick from " + GROUPS);
			out.add(group.trim());
		}
		return out;
	}

	private static int[] scales() {
		String list = System.getProperty("skysurveyor.scales", "");
		int[] out = Arrays.stream(list.split(",")).filter(s -> !s.isBlank()).mapToInt(s -> Integer.parseInt(s.trim())).toArray();
		if (out.length == 0) return new int[] {2, 3, 4};
		for (int scale : out) if (scale < 2 || scale > 4) throw new AssertionError("Unknown -Pscales " + scale + ", pick from 2, 3 and 4");
		if (Arrays.stream(out).noneMatch(scale -> scale == 2)) {
			for (String group : SHOTS) if (SCALE_2_ONLY.contains(group)) throw new AssertionError("-Pshots=" + group + " is only shot at scale 2");
		}
		return out;
	}

	static boolean wants(String group) {
		return SHOTS.isEmpty() || SHOTS.contains(group);
	}

	static void openJournal(ClientGameTestContext context) {
		if (context.computeOnClient(mc -> mc.gui.screen() instanceof JournalScreen)) return;
		context.setScreen(JournalScreen::new);
		context.waitTicks(20);
	}

	static void helpShot(ClientGameTestContext context, String name) {
		int parts = context.computeOnClient(mc -> ((ParentUIComponent) root(mc)).children().size());
		clickButton(context, "?");
		parkCursor(context);
		context.waitTicks(5);
		if (context.computeOnClient(mc -> ((ParentUIComponent) root(mc)).children().size()) == parts) throw new AssertionError("No help card for " + name);
		context.takeScreenshot(name);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
		if (context.computeOnClient(mc -> ((ParentUIComponent) root(mc)).children().size()) != parts) throw new AssertionError("Esc kept the help card of " + name);
	}

	static void pageBar(ClientGameTestContext context, String tab, int scale) {
		List<Integer> at = context.computeOnClient(mc -> {
			UIComponent row = need(mc, button("?"), "? button").parent().parent();
			UIComponent bar = row.parent();
			UIComponent first = firstOf(bar, ButtonComponent.class);
			return List.of(bar.x(), bar.y(), bar.width(), bar.height(), first.x(), first.height());
		});
		System.out.println("[shots] page bar " + tab + " scale " + scale + ": x, y, width, height, first button x and height " + at);
		List<Integer> other = BARS.putIfAbsent(scale, at);
		if (other == null) return;
		int same = scale == 2 ? at.size() : 4;
		if (!other.subList(0, same).equals(at.subList(0, same))) throw new AssertionError("The page bar moved on " + tab + " at scale " + scale + ": " + at + ", was " + other);
	}

	static void drag(ClientGameTestContext context, Finder from, Finder to) {
		double[] a = context.computeOnClient(mc -> center(mc, need(mc, from, "drag start")));
		double[] b = context.computeOnClient(mc -> center(mc, need(mc, to, "drag end")));
		context.getInput().setCursorPos(a[0], a[1]);
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		context.waitTicks(2);
		context.getInput().setCursorPos((a[0] + b[0]) / 2, (a[1] + b[1]) / 2);
		context.waitTicks(2);
		context.getInput().setCursorPos(b[0], b[1]);
		context.waitTicks(2);
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		parkCursor(context);
	}

	static void rightClick(ClientGameTestContext context, Finder at) {
		double[] a = context.computeOnClient(mc -> center(mc, need(mc, at, "right-click")));
		context.getInput().setCursorPos(a[0], a[1]);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		parkCursor(context);
	}

	static void shown(ClientGameTestContext context, Finder finder, String what) {
		context.runOnClient(mc -> need(mc, finder, what));
	}

	static LabelComponent findEnding(UIComponent component, String end) {
		if (component instanceof LabelComponent label && ChatFormatting.stripFormatting(label.text().getString()).endsWith(end)) return label;
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) {
				LabelComponent found = findEnding(child, end);
				if (found != null) return found;
			}
		}
		return null;
	}

	static String lastShaftName(ClientGameTestContext context) {
		return ShaftNames.defaults().shaftName(biggestSession(context).entries().getLast().shaftId());
	}

	static SessionSummary biggestSession(ClientGameTestContext context) {
		return context.computeOnClient(mc -> JournalStats.sessions(Surveyor.JOURNAL.entries(), Surveyor.JOURNAL.mining(0), Surveyor.JOURNAL.breaks())
				.stream().max(Comparator.comparingInt(SessionSummary::shafts)).orElseThrow(() -> new AssertionError("No sessions")));
	}

	static String clock(long millis) {
		return CLOCK.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()));
	}

	static void setScale(ClientGameTestContext context, int scale) {
		context.runOnClient(mc -> {
			mc.options.guiScale().set(scale);
			mc.resizeGui();
		});
	}

	static void shot(ClientGameTestContext context, String name) {
		context.waitTicks(5);
		context.takeScreenshot(name);
	}

	static void skip(String what) {
		SKIPPED.add(what);
	}

	static void logSkipped() {
		System.out.println("[shots] skipped: " + (SKIPPED.isEmpty() ? "none" : String.join("; ", SKIPPED)));
	}

	static void backspace(ClientGameTestContext context, int times) {
		for (int i = 0; i < times; i++) context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
	}

	static void clickCalculator(ClientGameTestContext context) {
		clickButton(context, has(context, button("Calculator (WIP)")) ? "Calculator (WIP)" : "Calculator");
	}

	static void clickButton(ClientGameTestContext context, String text) {
		double[] at = context.computeOnClient(mc -> {
			ButtonComponent button = find(root(mc), text);
			if (button == null) throw new AssertionError("No button " + text + " on " + mc.gui.screen());
			int scale = mc.getWindow().getGuiScale();
			return new double[]{(button.x() + button.width() / 2.0) * scale, (button.y() + button.height() / 2.0) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		parkCursor(context);
	}

	static void openDrop(ClientGameTestContext context, String row) {
		click(context, child(child(up(label(row), 3), -1), 0), row + " dropdown");
		context.waitTicks(5);
	}

	static Finder inList(String text) {
		return r -> {
			UIComponent list = lastRootChild().find(r);
			if (list == null) return null;
			LabelComponent plain = findLabel(list, text);
			return plain != null ? plain : findLabel(list, text + " (default)");
		};
	}

	static void pick(ClientGameTestContext context, String row, String option) {
		openDrop(context, row);
		click(context, inList(option), option);
		context.waitTicks(5);
	}

	static void clickLabel(ClientGameTestContext context, String text) {
		hoverLabel(context, text);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		parkCursor(context);
	}

	static void toTop(ClientGameTestContext context) {
		double[] mid = context.computeOnClient(mc -> new double[]{mc.getWindow().getWidth() / 2.0, mc.getWindow().getHeight() / 2.0});
		context.getInput().setCursorPos(mid[0], mid[1]);
		for (int i = 0; i < 4; i++) context.getInput().scroll(60);
		context.waitTicks(5);
	}

	static void hoverLabel(ClientGameTestContext context, String text) {
		double[] at = context.computeOnClient(mc -> {
			LabelComponent label = findLabel(root(mc), text);
			if (label == null) throw new AssertionError("No label " + text + " on " + mc.gui.screen());
			int scale = mc.getWindow().getGuiScale();
			return new double[]{(label.x() + 4) * scale, (label.y() + label.height() / 2.0) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
	}

	static void clickCell(ClientGameTestContext context, String gem, int lapis) {
		hoverCell(context, gem, lapis);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		parkCursor(context);
		context.waitTicks(5);
	}

	static void hoverCell(ClientGameTestContext context, String rowLabel, int lapis) {
		reveal(context, label(rowLabel), rowLabel);
		double[] at = context.computeOnClient(mc -> {
			LabelComponent label = findLabel(root(mc), rowLabel);
			if (label == null) throw new AssertionError("No label " + rowLabel + " on " + mc.gui.screen());
			UIComponent row = label.parent().parent();
			List<? extends UIComponent> cells = ((ParentUIComponent) row).children();
			boolean campfire = findLabel(root(mc), "Campfire") != null && cells.size() % 10 % 7 == 1;
			UIComponent cell = cells.get(2 + (campfire ? 1 : 0) + lapis);
			int scale = mc.getWindow().getGuiScale();
			return new double[]{(cell.x() + cell.width() / 2.0) * scale, (cell.y() + cell.height() / 2.0) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
	}

	static void hover(ClientGameTestContext context, Finder finder, String what) {
		reveal(context, finder, what);
		double[] at = context.computeOnClient(mc -> center(mc, need(mc, finder, what)));
		context.getInput().setCursorPos(at[0], at[1]);
	}

	static void click(ClientGameTestContext context, Finder finder, String what) {
		hover(context, finder, what);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		parkCursor(context);
	}

	static void maybeHover(ClientGameTestContext context, Finder finder, String name) {
		if (!has(context, finder)) {
			skip(name);
			return;
		}
		hover(context, finder, name);
		shot(context, name);
	}

	static boolean has(ClientGameTestContext context, Finder finder) {
		return context.computeOnClient(mc -> finder.find(root(mc)) != null);
	}

	static void scrollIn(ClientGameTestContext context, Finder finder, double amount) {
		double[] at = context.computeOnClient(mc -> {
			ScrollContainer<?> scroll = scrollOf(need(mc, finder, "scroll anchor"));
			if (scroll == null) throw new AssertionError("No scroll around anchor on " + mc.gui.screen());
			return center(mc, scroll);
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().scroll(amount);
		context.waitTicks(10);
		parkCursor(context);
		context.waitTicks(5);
	}

	static void reveal(ClientGameTestContext context, Finder finder, String what) {
		for (int i = 0; i < 150; i++) {
			double[] step = context.computeOnClient(mc -> {
				UIComponent c = need(mc, finder, what);
				ScrollContainer<?> scroll = scrollOf(c);
				if (scroll == null) return null;
				int top = scroll.y();
				int bottom = scroll.y() + scroll.height();
				if (c.y() >= top && c.y() + Math.min(c.height(), 12) <= bottom) return null;
				double[] at = center(mc, scroll);
				return new double[]{at[0], at[1], c.y() < top ? 1 : -1};
			});
			if (step == null) {
				if (i > 0) context.waitTicks(8);
				return;
			}
			context.getInput().setCursorPos(step[0], step[1]);
			context.getInput().scroll(step[2]);
			context.waitTicks(3);
		}
		throw new AssertionError("Couldnt scroll to " + what);
	}

	private static ScrollContainer<?> scrollOf(UIComponent c) {
		for (UIComponent p = c.parent(); p != null; p = p.parent()) {
			if (p instanceof ScrollContainer<?> scroll) return scroll;
		}
		return null;
	}

	static double[] center(Minecraft mc, UIComponent c) {
		int scale = mc.getWindow().getGuiScale();
		return new double[]{(c.x() + c.width() / 2.0) * scale, (c.y() + c.height() / 2.0) * scale};
	}

	static UIComponent need(Minecraft mc, Finder finder, String what) {
		UIComponent c = finder.find(root(mc));
		if (c == null) throw new AssertionError("No " + what + " on " + mc.gui.screen());
		return c;
	}

	static Finder label(String text) {
		return r -> findLabel(r, text);
	}

	static Finder lastLabel(String text) {
		return r -> {
			List<LabelComponent> all = new ArrayList<>();
			allLabels(r, text, all);
			return all.isEmpty() ? null : all.getLast();
		};
	}

	static Finder nthLabel(String text, int n) {
		return r -> {
			List<LabelComponent> all = new ArrayList<>();
			allLabels(r, text, all);
			return all.size() > n ? all.get(n) : null;
		};
	}

	static Finder button(String text) {
		return r -> find(r, text);
	}

	static Finder buttonStarting(String text) {
		return r -> findStarting(r, text);
	}

	static ButtonComponent findStarting(UIComponent component, String text) {
		if (component instanceof ButtonComponent button && buttonText(button).startsWith(text)) return button;
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) {
				ButtonComponent found = findStarting(child, text);
				if (found != null) return found;
			}
		}
		return null;
	}

	static Finder first(Class<? extends UIComponent> type) {
		return r -> firstOf(r, type);
	}

	static Finder child(Finder of, int index) {
		return r -> {
			if (!(of.find(r) instanceof ParentUIComponent parent)) return null;
			List<? extends UIComponent> kids = parent.children();
			int i = index < 0 ? kids.size() + index : index;
			return i >= 0 && i < kids.size() ? kids.get(i) : null;
		};
	}

	static Finder sibling(Finder of, int offset) {
		return r -> {
			UIComponent c = of.find(r);
			if (c == null || c.parent() == null) return null;
			List<? extends UIComponent> kids = c.parent().children();
			int i = kids.indexOf(c) + offset;
			return i >= 0 && i < kids.size() ? kids.get(i) : null;
		};
	}

	static Finder up(Finder of, int levels) {
		return r -> {
			UIComponent c = of.find(r);
			for (int i = 0; i < levels && c != null; i++) c = c.parent();
			return c;
		};
	}

	static Finder lastRootChild() {
		return r -> r instanceof ParentUIComponent parent && !parent.children().isEmpty() ? parent.children().getLast() : null;
	}

	static void place(ClientGameTestContext context, Boolean mines, Boolean shaft) {
		context.runOnClient(mc -> Surveyor.HUD.testPlace(mines, shaft));
		context.waitTicks(5);
	}

	static void placeShots(ClientGameTestContext context, String name, int scale) {
		place(context, true, false);
		context.takeScreenshot(name + "-mines-scale" + scale);
		place(context, false, true);
		context.takeScreenshot(name + "-shaft-scale" + scale);
		place(context, null, null);
	}

	static void clickBox(ClientGameTestContext context, String id) {
		double[] at = boxCenter(context, id);
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		parkCursor(context);
	}

	@SuppressWarnings("unchecked")
	static double[] boxCenter(ClientGameTestContext context, String id) {
		return context.computeOnClient(mc -> {
			try {
				Field field = EditHudScreen.class.getDeclaredField("drawn");
				field.setAccessible(true);
				Map<HudLayout.Box, HudRenderer.Bounds> drawn = (Map<HudLayout.Box, HudRenderer.Bounds>) field.get(mc.gui.screen());
				String wanted = id != null ? id : Surveyor.HUD.layout().boxes.getFirst().id;
				for (Map.Entry<HudLayout.Box, HudRenderer.Bounds> box : drawn.entrySet()) {
					if (!wanted.equals(box.getKey().id)) continue;
					HudRenderer.Bounds b = box.getValue();
					int scale = mc.getWindow().getGuiScale();
					return new double[]{(b.x() + b.width() / 2.0) * scale, (b.y() + b.height() / 2.0) * scale};
				}
				throw new AssertionError("No box " + wanted + " drawn");
			} catch (ReflectiveOperationException e) {
				throw new AssertionError("Not the hud editor: " + mc.gui.screen(), e);
			}
		});
	}

	static LabelComponent findLabel(UIComponent component, String text) {
		if (component instanceof LabelComponent label && matches(label, text)) return label;
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) {
				LabelComponent found = findLabel(child, text);
				if (found != null) return found;
			}
		}
		return null;
	}

	static void allLabels(UIComponent component, String text, List<LabelComponent> into) {
		if (component instanceof LabelComponent label && matches(label, text)) into.add(label);
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) allLabels(child, text, into);
		}
	}

	private static boolean matches(LabelComponent label, String text) {
		String shown = ChatFormatting.stripFormatting(label.text().getString());
		return text.equals(shown) || text.endsWith("…") && shown.startsWith(text.substring(0, text.length() - 1));
	}

	static UIComponent firstOf(UIComponent component, Class<? extends UIComponent> type) {
		if (type.isInstance(component)) return component;
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) {
				UIComponent found = firstOf(child, type);
				if (found != null) return found;
			}
		}
		return null;
	}

	static void allOf(UIComponent component, Class<? extends UIComponent> type, List<UIComponent> into) {
		if (type.isInstance(component)) into.add(component);
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) allOf(child, type, into);
		}
	}

	static void parkCursor(ClientGameTestContext context) {
		context.getInput().setCursorPos(0, 0);
	}

	static UIComponent root(Minecraft mc) {
		try {
			Field field = BaseOwoScreen.class.getDeclaredField("uiAdapter");
			field.setAccessible(true);
			return ((OwoUIAdapter<?>) field.get(mc.gui.screen())).rootComponent;
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("Not an owo screen: " + mc.gui.screen(), e);
		}
	}

	static String buttonText(ButtonComponent button) {
		String message = ChatFormatting.stripFormatting(button.getMessage().getString());
		if (!message.isEmpty()) return message;
		try {
			Field name = button.getClass().getDeclaredField("name");
			name.setAccessible(true);
			return ChatFormatting.stripFormatting((String) name.get(button));
		} catch (ReflectiveOperationException | ClassCastException e) {
			return message;
		}
	}

	static ButtonComponent find(UIComponent component, String text) {
		if (component instanceof ButtonComponent button && text.equals(buttonText(button))) return button;
		if (component instanceof ParentUIComponent parent) {
			for (UIComponent child : parent.children()) {
				ButtonComponent found = find(child, text);
				if (found != null) return found;
			}
		}
		return null;
	}
}
