package dev.skysurveyor.detection;

import java.util.List;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.skysurveyor.data.MiningPlaces;
import dev.skysurveyor.detection.ShaftEvent.ShaftEntered;
import dev.skysurveyor.detection.ShaftEvent.ShaftLeft;
import dev.skysurveyor.util.GameText;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.Listeners;
import dev.skysurveyor.util.TextUtil;

public final class LiveTracker {
	private static final Logger LOGGER = LoggerFactory.getLogger("Surveyor Detection");

	private final ShaftTracker tracker = new ShaftTracker(TextPatterns.defaults(), this::onEvent);
	private final Listeners<ShaftEvent> listeners = new Listeners<>("event listener");
	private final Listeners<Long> worldChanges = new Listeners<>("world change listener");
	private final Listeners<String> chatListeners = new Listeners<>("chat listener");
	private final Listeners<String> actionBarListeners = new Listeners<>("action bar listener");
	private final Listeners<Poll> pollListeners = new Listeners<>("poll listener");
	private ClientLevel lastLevel;
	private int tick;

	public void addListener(Consumer<ShaftEvent> listener) {
		listeners.add(listener);
	}

	public void addListener(String step, Consumer<ShaftEvent> listener) {
		listeners.add(step, listener);
	}

	public void addChatListener(Consumer<String> listener) {
		chatListeners.add(listener);
	}

	public void addChatListener(String step, Consumer<String> listener) {
		chatListeners.add(step, listener);
	}

	public void addActionBarListener(String step, Consumer<String> listener) {
		actionBarListeners.add(step, listener);
	}

	public record Poll(long at, List<String> scoreboard, List<String> tab) {
	}

	public void addPollListener(Consumer<Poll> listener) {
		pollListeners.add(listener);
	}

	public void addPollListener(String step, Consumer<Poll> listener) {
		pollListeners.add(step, listener);
	}

	// runs after the tracker, so ShaftLeft has already gone out
	public void onWorldChange(Runnable listener) {
		worldChanges.add(now -> listener.run());
	}

	public void onWorldChange(String step, Runnable listener) {
		worldChanges.add(step, now -> listener.run());
	}

	public void onWorldChangeAt(Consumer<Long> listener) {
		worldChanges.add(listener);
	}

	public boolean inMiningArea() {
		return tracker.inMiningArea();
	}

	public String elsewherePlace() {
		return MiningPlaces.defaults().elsewhere(tracker.area(), tracker.zone());
	}

	public String zone() {
		return tracker.zone();
	}

	public boolean inMiningPlace() {
		return MiningPlaces.defaults().place(tracker.area(), tracker.zone()) != null;
	}

	public Pet pet() {
		return tracker.pet();
	}

	public String petLine() {
		return tracker.petLine();
	}

	public Shaft currentShaft() {
		return tracker.current();
	}

	public void onGameMessage(Component message, boolean overlay) {
		String legacy = Guard.get("chat", () -> TextUtil.toLegacy(message), () -> null);
		if (legacy == null) return;
		if (overlay) {
			Guard.run("action bar", () -> tracker.onActionBar(legacy));
			actionBarListeners.each(legacy);
			return;
		}
		Guard.run("chat", () -> tracker.onChat(System.currentTimeMillis(), legacy, TextUtil.hoverTexts(message)));
		chatListeners.each(legacy);
	}

	public void onBlockHit() {
		tracker.onBlockHit(System.currentTimeMillis());
	}

	public void onBlockBreak(String block, List<String> gone) {
		tracker.onBlockBreak(block, gone);
	}

	public void onQuit() {
		worldChange(System.currentTimeMillis());
	}

	public void onTick(Minecraft client) {
		tick++;
		long now = System.currentTimeMillis();
		if (client.level != lastLevel) {
			lastLevel = client.level;
			worldChange(now);
		}
		if (client.level == null || tick % 10 != 0) return;
		ClientLevel level = client.level;
		List<String> board = Guard.get("scoreboard", () -> GameText.scoreboardLines(level.getScoreboard()), () -> null);
		if (board != null) Guard.run("scoreboard", () -> tracker.onScoreboard(now, board));
		List<String> tab = Guard.get("tab list", () -> GameText.tabListLines(client), () -> null);
		if (tab == null) return;
		Guard.run("tab list", () -> tracker.onTabList(now, tab));
		pollListeners.each(new Poll(now, board == null ? List.of() : board, tab));
	}

	private void worldChange(long now) {
		Guard.run("world change", () -> tracker.onWorldChange(now));
		worldChanges.each(now);
	}

	private void onEvent(ShaftEvent event) {
		Guard.run("event log", () -> {
			switch (event) {
				case ShaftEntered entered -> LOGGER.info("Entered shaft {}", entered.shaft().id().id());
				case ShaftLeft left -> LOGGER.info("Left shaft {} after {}s", EventText.summary(left.shaft()), left.shaft().durationMillis() / 1000);
				default -> LOGGER.debug("{}", event);
			}
		});
		listeners.each(event);
	}
}
