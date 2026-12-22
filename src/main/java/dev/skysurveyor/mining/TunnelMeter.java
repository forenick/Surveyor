package dev.skysurveyor.mining;

import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.ShaftEvent.AbilityExpired;
import dev.skysurveyor.detection.ShaftEvent.ColdChanged;
import dev.skysurveyor.detection.ShaftEvent.PickaxeAbility;

public final class TunnelMeter {
	public record Counts(int blocks, int spread, Double cold, long minedMillis, long boostMillis, String ability) {
	}

	private final long gapMillis;
	private int blocks;
	private int spread;
	private long coldSum;
	private long minedMillis;
	private long boostMillis;
	private int cold; // the tunnels hide the cold line at 0, so not seen means 0
	private String ability;
	private long lastMined = -1;
	private long boostSince = -1;
	private long boostedSince;

	public TunnelMeter(long gapMillis) {
		this.gapMillis = gapMillis;
	}

	public void onWorldChange() {
		clear();
		cold = 0;
		lastMined = -1;
		boostSince = -1;
		boostedSince = 0;
	}

	public void onShaftLeft() {
		lastMined = -1;
		boostedSince = 0;
	}

	public void onEvent(ShaftEvent event, long now) {
		switch (event) {
			case ColdChanged changed -> cold = Math.abs(changed.cold());
			case PickaxeAbility used when MiningMeter.BOOST.equals(used.ability()) -> {
				endBoost(now);
				boostSince = now;
			}
			case AbilityExpired expired when MiningMeter.BOOST.equals(expired.ability()) -> {
				endBoost(now);
				boostSince = -1;
			}
			default -> {
			}
		}
	}

	private void endBoost(long now) {
		if (boostSince >= 0 && lastMined >= 0) boostedSince += Math.max(0, now - Math.max(boostSince, lastMined));
	}

	public void onAbility(String used) {
		ability = used;
	}

	public void onMined(long now) {
		if (lastMined >= 0 && now > lastMined) {
			long gap = now - lastMined;
			long boosted = boostedSince + (boostSince >= 0 ? now - Math.max(boostSince, lastMined) : 0);
			long counted = Math.min(gap, gapMillis);
			minedMillis += counted;
			boostMillis += Math.max(0, Math.min(boosted, counted));
		}
		lastMined = now;
		boostedSince = 0;
	}

	public void onBreak(int spreadBlocks) {
		blocks++;
		spread += Math.max(0, spreadBlocks);
		coldSum += cold;
	}

	public Counts take() {
		Counts counts = new Counts(blocks, spread, blocks == 0 ? null : (double) coldSum / blocks, minedMillis, boostMillis, ability);
		clear();
		return counts;
	}

	private void clear() {
		blocks = 0;
		spread = 0;
		coldSum = 0;
		minedMillis = 0;
		boostMillis = 0;
	}
}
