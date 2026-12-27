package dev.skysurveyor.money;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;

import dev.skysurveyor.detection.CorpseLoot;
import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.ShaftEvent.CorpseLooted;
import dev.skysurveyor.detection.ShaftEvent.CorpsesChanged;
import dev.skysurveyor.detection.ShaftEvent.ShaftEntered;
import dev.skysurveyor.detection.ShaftEvent.ShaftLeft;
import dev.skysurveyor.hud.AlertText;
import dev.skysurveyor.hud.AlertTitle;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.settings.MiningSettings;
import dev.skysurveyor.sound.AlertSound;

public final class LiveMeter {
	private record Solved(Double share) {
	}

	private final LiveMoney money;
	private final Supplier<List<JournalEntry>> entries;
	private final DoubleSupplier extraRoll;
	private final Supplier<MiningSettings> settings;
	private final BooleanSupplier titleBusy;
	private final AlertTitle title;
	private final Executor background;
	private volatile Solved solved;
	private MeterSwitch.Pace asked;
	private final MeterReminder reminder = new MeterReminder();
	private final AtomicInteger changes = new AtomicInteger();

	public LiveMeter(LiveMoney money, Supplier<List<JournalEntry>> entries, DoubleSupplier extraRoll, Supplier<MiningSettings> settings,
			BooleanSupplier titleBusy, AlertTitle title, Executor background) {
		this.money = money;
		this.entries = entries;
		this.extraRoll = extraRoll;
		this.settings = settings;
		this.titleBusy = titleBusy;
		this.title = title;
		this.background = background;
	}

	public void onEvent(ShaftEvent event) {
		switch (event) {
			case ShaftEntered entered -> {
				reminder.entered(entered.shaft().corpses());
				timing();
			}
			case ShaftLeft left -> reminder.left();
			case CorpsesChanged changed -> reminder.corpses(changed.corpses());
			case CorpseLooted looted -> looted(looted.loot());
			default -> {
			}
		}
	}

	private void looted(CorpseLoot loot) {
		RngMeter before = money.meter();
		if (before == null) return;
		RngMeter after = before.looted(loot);
		money.meter(after);
		changes.incrementAndGet();
		reminder.looted(loot.type(), before, after, timing());
	}

	// the entry title sits in the same spot, so this one comes after it
	public void onTick() {
		if (!reminder.due() || titleBusy.getAsBoolean()) return;
		RngMeter meter = money.meter();
		if (meter == null || !settings.get().isMeterAlert()) return;
		Double best = timing();
		alert(reminder.next(meter, best, settings.get().isBestMeterTiming() && asked != null && solved == null), meter);
	}

	// goes up when the meter fills or the best point is worked out
	public int changes() {
		return changes.get();
	}

	private void alert(MeterAdvice advice, RngMeter meter) {
		if (advice == null) return;
		AlertText text = advice == MeterAdvice.PICK ? AlertText.METER_PICK : AlertText.METER_OFF;
		title.show(text, title.titles().text(text, meter.item()), System.currentTimeMillis());
		title.sound(Minecraft.getInstance(), AlertSound.METER);
	}

	private Double timing() {
		return settings.get().isBestMeterTiming() ? best() : null;
	}

	// client thread. the last answer until the new one is worked out, null before the first
	public Double best() {
		RngMeter meter = money.meter();
		MeterSwitch.Pace pace = meter == null ? null : meter.pace(looted(), extraRoll.getAsDouble());
		if (pace == null) return null;
		if (!pace.equals(asked)) {
			asked = pace;
			background.execute(() -> {
				solved = new Solved(MeterSwitch.best(pace));
				changes.incrementAndGet();
			});
		}
		Solved now = solved;
		return now == null ? null : now.share();
	}

	private Map<String, Integer> looted() {
		Map<String, Integer> counts = new HashMap<>();
		for (JournalEntry entry : entries.get()) {
			for (CorpseLoot loot : entry.loots()) counts.merge(loot.type(), 1, Integer::sum);
		}
		return counts;
	}
}
