package dev.skysurveyor.ability;

import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

import dev.skysurveyor.ability.AbilityText.Available;
import dev.skysurveyor.ability.AbilityText.Expired;
import dev.skysurveyor.ability.AbilityText.OnCooldown;
import dev.skysurveyor.ability.AbilityText.Used;
import dev.skysurveyor.detection.LiveTracker;
import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.ShaftEvent.ShaftEntered;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.hud.AlertText;
import dev.skysurveyor.hud.AlertTitle;
import dev.skysurveyor.hud.EntryTitle;
import dev.skysurveyor.settings.TitleSettings;
import dev.skysurveyor.sound.AlertSound;
import dev.skysurveyor.util.GameText;

public final class LiveAbility {
	private final AbilityText text = new AbilityText(TextPatterns.defaults());
	private final AbilityTimer timer = new AbilityTimer();
	private final BoostHold hold = new BoostHold();
	private final AbilityCountdown countdown = new AbilityCountdown();
	public static final long COUNT_MILLIS = 1_000;
	private final LiveTracker tracker;
	private final BooleanSupplier ready;
	private final Supplier<Long> freezeIn;
	private final BooleanSupplier holdOn;
	private final AlertTitle title;
	private final Consumer<String> recorder;
	private final BooleanSupplier countdownOn;
	private final IntSupplier countdownSeconds;
	private volatile boolean holding;
	private PlayerInfo widget;
	private String lastLine;
	private AbilityText.Widget lastWidget;
	private boolean missing;
	private int tick;

	public LiveAbility(LiveTracker tracker, BooleanSupplier ready, Supplier<Long> freezeIn, BooleanSupplier holdOn, AlertTitle title,
			Consumer<String> recorder, BooleanSupplier countdownOn, IntSupplier countdownSeconds) {
		this.tracker = tracker;
		this.countdownOn = countdownOn;
		this.countdownSeconds = countdownSeconds;
		this.ready = ready;
		this.freezeIn = freezeIn;
		this.holdOn = holdOn;
		this.title = title;
		this.recorder = recorder;
	}

	public void onTick(Minecraft client) {
		long now = System.currentTimeMillis();
		if (client.level == null) {
			widget = null;
		} else {
			// finding the line is slow, reading it is not. every tick, a later look makes the timer less exact
			if (++tick % 10 == 0) find(client);
			read(client, now);
		}
		timer.tick(now);
		boolean inMines = tracker.inMiningArea() || tracker.currentShaft() != null;
		BoostHold.Step step = hold.tick(now, freezeIn.get(), timer, holdOn.getAsBoolean(), inMines);
		holding = step.holding();
		Integer count = countdown.tick(now, timer.readyAt(), countdownSeconds.getAsInt(),
				countdownOn.getAsBoolean() && inMines && !hold.holds() && client.gui.screen() == null);
		if (count != null) {
			title.show(AlertText.COUNTDOWN, countText(count, title.titles()), now, COUNT_MILLIS);
			title.sound(client, AlertSound.COUNTDOWN);
		}
		if (step.title()) {
			AbilityTimer.View view = timer.view(now);
			title.show(AlertText.HOLD, BoostHold.text(view == null ? null : view.ability(), title.titles()), now);
			title.sound(client, AlertSound.HOLD);
		}
		if (step.readyNow() && ready.getAsBoolean()) {
			AbilityTimer.View view = timer.view(now);
			title.show(AlertText.READY, readyText(view == null ? null : view.ability(), title.titles()), now);
			title.sound(client, AlertSound.READY);
		}
	}

	public void onChat(String legacy) {
		AbilityText.Chat chat = text.chat(legacy);
		if (chat == null) return;
		long now = System.currentTimeMillis();
		switch (chat) {
			case Used used -> timer.onUse(now, used.ability(), tracker.currentShaft() != null);
			case Expired expired -> timer.onExpired(now, expired.ability());
			case Available available -> timer.onAvailable(now, available.ability());
			case OnCooldown cooldown -> timer.onCooldown(now, cooldown.seconds());
		}
	}

	public void onWorldChange() {
		timer.onWorldChange(System.currentTimeMillis());
	}

	public void onEvent(ShaftEvent event) {
		if (event instanceof ShaftEntered) timer.onShaftEntered(System.currentTimeMillis());
	}

	public void onBlockHit() {
		if (tracker.inMiningArea() || tracker.currentShaft() != null) timer.onHit(System.currentTimeMillis());
	}

	public AbilityTimer.View view() {
		return timer.view(System.currentTimeMillis(), holding);
	}

	public static EntryTitle.Text readyText(String ability, TitleSettings titles) {
		return titles.text(AlertText.READY, ability == null ? "Pickaxe ability" : ability);
	}

	public static EntryTitle.Text countText(int seconds, TitleSettings titles) {
		return titles.text(AlertText.COUNTDOWN, Integer.toString(seconds));
	}

	public void showReady() {
		title.show(AlertText.READY, readyText("Mining Speed Boost", title.titles()), System.currentTimeMillis());
	}

	public void showHold() {
		title.show(AlertText.HOLD, BoostHold.text(null, title.titles()), System.currentTimeMillis());
	}

	public boolean widgetMissing() {
		return missing;
	}

	private void find(Minecraft client) {
		List<PlayerInfo> entries = GameText.tabListEntries(client);
		for (int i = 0; i + 1 < entries.size(); i++) {
			if (text.isHeader(GameText.tabListLine(client, entries.get(i)))) {
				widget = entries.get(i + 1);
				missing = false;
				return;
			}
		}
		widget = null;
		missing = !entries.isEmpty() && tracker.inMiningArea();
	}

	private void read(Minecraft client, long now) {
		String line = widget == null ? null : GameText.tabListLine(client, widget);
		if (!Objects.equals(line, lastLine)) {
			lastLine = line;
			lastWidget = line == null ? null : text.widget(line);
			if (line != null) recorder.accept(line);
		}
		timer.onWidget(now, lastWidget);
	}
}
