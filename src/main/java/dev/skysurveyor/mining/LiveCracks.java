package dev.skysurveyor.mining;

import java.util.List;
import java.util.function.BooleanSupplier;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.level.BlockBreakingRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import dev.skysurveyor.detection.LiveTracker;

public final class LiveCracks {
	private final BlockCracks cracks = new BlockCracks();
	private final BooleanSupplier setting;
	private final LiveTracker tracker;

	public LiveCracks(BooleanSupplier setting, LiveTracker tracker) {
		this.setting = setting;
		this.tracker = tracker;
	}

	// also with the setting off, so it knows your blocks once you turn it on
	public void onHit(Level level, BlockPos pos, boolean boost) {
		if (tracker.inMiningArea()) cracks.onHit(pos.asLong(), BlockWatch.id(level.getBlockState(pos).getBlock()), boost, System.currentTimeMillis());
	}

	public void onRelease() {
		cracks.onRelease(System.currentTimeMillis());
	}

	public void onBreak(BlockPos pos) {
		cracks.onBreak(pos.asLong(), System.currentTimeMillis());
	}

	public void onWorldChange() {
		cracks.onWorldChange();
	}

	public void draw(ClientLevel level, List<BlockBreakingRenderState> states) {
		if (level == null || !setting.getAsBoolean() || !tracker.inMiningArea()) return;
		cracks.draw(System.currentTimeMillis(), (at, stage) -> {
			BlockPos pos = BlockPos.of(at);
			BlockState block = level.getBlockState(pos);
			if (block.isAir()) return;
			for (int i = 0; i < states.size(); i++) {
				BlockBreakingRenderState shown = states.get(i);
				if (!shown.blockPos().equals(pos)) continue;
				if (shown.progress() < stage) states.set(i, new BlockBreakingRenderState(pos, block, stage));
				return;
			}
			states.add(new BlockBreakingRenderState(pos, block, stage));
		});
	}
}
