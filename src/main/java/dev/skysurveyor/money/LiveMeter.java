package dev.skysurveyor.money;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import java.util.regex.Matcher;

import net.minecraft.client.Minecraft;

import dev.skysurveyor.detection.CorpseLoot;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.ShaftEvent.CorpseLooted;
import dev.skysurveyor.detection.ShaftEvent.CorpsesChanged;
import dev.skysurveyor.detection.ShaftEvent.ShaftEntered;
import dev.skysurveyor.detection.ShaftEvent.ShaftLeft;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.hud.AlertText;
import dev.skysurveyor.hud.AlertTitle;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.settings.MiningSettings;
import dev.skysurveyor.sound.AlertSound;

public final class LiveMeter {
	// display choice: how long the last gain stays on the HUD
	private static final long GAIN_MILLIS = 3000;

	private record Solved(Double share) {
	}

	private final LiveMoney money;
	private final Supplier<List<JournalEntry>> entries;
	private final IntSupplier entryCount;
	private final DoubleSupplier extraRoll;
	private final Supplier<MiningSettings> settings;
	private final BooleanSupplier titleBusy;
	private final AlertTitle title;
	private final Executor background;
	private volatile Solved solved;
	private MeterSwitch.Pace asked;
	private final MeterReminder reminder = new MeterReminder();
	private final AtomicInteger changes = new AtomicInteger();
	private Map<String, Integer> counts = Map.of();
	private int counted;
	private double gained;
	private long gainedAt;

	public LiveMeter(LiveMoney money, Supplier<List<JournalEntry>> entries, IntSupplier entryCount, DoubleSupplier extraRoll, Supplier<MiningSettings> settings,
			BooleanSupplier titleBusy, AlertTitle title, Executor background) {
		this.money = money;
		this.entries = entries;
		this.entryCount = entryCount;
		this.extraRoll = extraRoll;
		this.settings = settings;
		this.titleBusy = titleBusy;
		this.title = title;
		this.background = background;
	}

	public void onChat(String legacy) {
		Matcher line = TextPatterns.defaults().match("sell.profile", TextPatterns.clean(legacy));
		if (line == null) return;
		// a co-op has one profile ID and every member an own meter. hashed: the file goes along with a bug report
		String own = Minecraft.getInstance().getUser().getProfileId() + line.group("id");
		money.meterProfile(UUID.nameUUIDFromBytes(own.getBytes(StandardCharsets.UTF_8)).toString(), System.currentTimeMillis());
		changes.incrementAndGet();
	}

	public void onWorldChange() {
		money.meterWorldChange(System.currentTimeMillis());
	}

	public void onEvent(ShaftEvent event) {
		switch (event) {
			case ShaftEntered entered -> {
				reminder.entered(entered.shaft().corpses());
				best();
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
		money.changeMeter(meter -> meter.looted(loot), System.currentTimeMillis());
		RngMeter after = money.meter();
		changes.incrementAndGet();
		gained = after.each(loot.type());
		gainedAt = System.currentTimeMillis();
		reminder.looted(loot.type(), before, after, best());
	}

	public void onTick() {
		money.saveMeter(System.currentTimeMillis());
		// the entry title sits in the same spot, so this one comes after it
		if (!reminder.due() || titleBusy.getAsBoolean()) return;
		RngMeter meter = money.meter();
		if (meter == null || !settings.get().isMeterAlert()) return;
		Double best = best();
		alert(reminder.next(meter, best, settings.get().isBestMeterTiming() && asked != null && solved == null), meter);
	}

	// goes up when the meter fills or the best point is worked out
	public int changes() {
		return changes.get();
	}

	// null until the saved meter is read
	public MeterView view(Shaft shaft, long now) {
		RngMeter meter = money.meter();
		if (meter == null) return null;
		return MeterView.of(meter, best(), now - gainedAt < GAIN_MILLIS ? gained : null, shaft == null ? List.of() : shaft.corpses(),
				extraRoll.getAsDouble());
	}

	private void alert(MeterAdvice advice, RngMeter meter) {
		if (advice == null) return;
		AlertText text = advice == MeterAdvice.PICK ? AlertText.METER_PICK : AlertText.METER_OFF;
		title.show(text, title.titles().text(text, meter.item()), System.currentTimeMillis());
		title.sound(Minecraft.getInstance(), AlertSound.METER);
	}

	// client thread. the last answer until the new one is worked out, null before the first and with best timing off
	public Double best() {
		if (!settings.get().isBestMeterTiming()) return null;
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
		if (entryCount.getAsInt() == counted) return counts;
		List<JournalEntry> all = entries.get();
		Map<String, Integer> now = new HashMap<>();
		for (JournalEntry entry : all) {
			for (CorpseLoot loot : entry.loots()) now.merge(loot.type(), 1, Integer::sum);
		}
		counted = all.size();
		counts = now;
		return counts;
	}
}
