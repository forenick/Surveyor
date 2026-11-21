package dev.skysurveyor.mining;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

// sees a block u were hitting turn into another block. reads the clients world only, sends nothing
// hypixel breaks blocks server side (gap between hits = 13 ticks on jasper, research/11), so no client prediction to trip on
public final class BlockWatch {
	// gone = touching blocks that went w/ it (gemstone spread, unconfirmed)
	public interface Listener {
		void onBreak(BlockPos pos, String block, int ticks, boolean clean, List<String> gone);
	}

	// crosshair left it, server can still finish the break. first value, tune on a recording
	private static final int LATE_TICKS = 10;
	// own breaks kept this long so they dont count as spread of the next block
	private static final int OWN_TICKS = 20;
	// game minimum, research/11 section 8. less = crosshair passing, cant be ur break
	private static final int MIN_TICKS = 4;

	private static final class Target {
		final BlockPos pos;
		final Block block;
		final int since;
		// refreshed while held, so neighbours that went before it arent spread
		Block[] around;
		int lastHit;
		// false = looked away and came back, time says nothing
		boolean clean = true;

		Target(BlockPos pos, Block block, int since, Block[] around) {
			this.pos = pos;
			this.block = block;
			this.since = since;
			this.around = around;
			this.lastHit = since;
		}
	}

	private record Own(BlockPos pos, int tick) {
	}

	private final Listener listener;
	private final List<Target> left = new ArrayList<>();
	private final Deque<Own> own = new ArrayDeque<>();
	private Target target;
	private int tick;

	public BlockWatch(Listener listener) {
		this.listener = listener;
	}

	// LiveTracker world change, before this ticks
	public void reset() {
		target = null;
		left.clear();
		own.clear();
	}

	// AttackBlockCallback: once per new target in survival, fabric only fires it every tick in creative
	public void onAttack(Level level, BlockPos pos) {
		if (target != null && target.pos.equals(pos)) {
			target.lastHit = tick;
			return;
		}
		if (target != null) left.add(target);
		Block block = level.getBlockState(pos).getBlock();
		// back on a block from a moment ago: same target, else it would count twice
		for (Iterator<Target> it = left.iterator(); it.hasNext();) {
			Target old = it.next();
			if (!old.pos.equals(pos)) continue;
			it.remove();
			if (old.block != block) break;
			old.clean = false;
			old.lastHit = tick;
			target = old;
			return;
		}
		target = new Target(pos.immutable(), block, tick, around(level, pos));
	}

	// end of the client tick, after packets and the attack
	public void onTick(Minecraft client) {
		ClientLevel level = client.level;
		if (level == null) {
			tick++;
			return;
		}
		// still on it: vanillas own flag, the callback doesnt come again
		if (target != null && client.gameMode != null && client.gameMode.isDestroying()) target.lastHit = tick;
		// button released or looked away
		if (target != null && target.lastHit < tick) {
			left.add(target);
			target = null;
		}
		if (target != null && gone(level, target)) {
			if (tick - target.since >= MIN_TICKS) report(level, target, tick - target.since, target.clean);
			target = null;
		} else if (target != null) {
			target.around = around(level, target.pos);
		}
		for (Iterator<Target> it = left.iterator(); it.hasNext();) {
			Target old = it.next();
			if (gone(level, old)) {
				// went the tick the crosshair moved on = still a clean time
				if (held(old)) report(level, old, old.lastHit - old.since + 1, old.clean && tick - old.lastHit <= 1);
				it.remove();
			} else if (tick - old.lastHit > LATE_TICKS) {
				it.remove();
			}
		}
		while (!own.isEmpty() && tick - own.peekFirst().tick() > OWN_TICKS) own.removeFirst();
		tick++;
	}

	// still on a block after this tick, counts as mining
	public boolean holding() {
		return target != null;
	}

	private static boolean held(Target target) {
		return target.lastHit - target.since + 1 >= MIN_TICKS;
	}

	private static boolean gone(ClientLevel level, Target target) {
		return level.getBlockState(target.pos).getBlock() != target.block;
	}

	private void report(ClientLevel level, Target target, int ticks, boolean clean) {
		own.addLast(new Own(target.pos, tick));
		List<String> gone = new ArrayList<>();
		int i = 0;
		for (BlockPos pos : BlockPos.betweenClosed(target.pos.offset(-1, -1, -1), target.pos.offset(1, 1, 1))) {
			if (pos.equals(target.pos)) continue;
			Block before = target.around[i++];
			if (before == null || level.getBlockState(pos).getBlock() == before || isOwn(pos)) continue;
			gone.add(id(before));
		}
		listener.onBreak(target.pos, id(target.block), ticks, clean, gone);
	}

	private boolean isOwn(BlockPos pos) {
		for (Own o : own) {
			if (o.pos().equals(pos)) return true;
		}
		for (Target old : left) {
			if (old.pos.equals(pos) && held(old)) return true;
		}
		return target != null && target.pos.equals(pos);
	}

	// the 26 around it, null = air
	private static Block[] around(Level level, BlockPos center) {
		Block[] blocks = new Block[26];
		int i = 0;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
			if (pos.equals(center)) continue;
			var state = level.getBlockState(pos);
			blocks[i++] = state.isAir() ? null : state.getBlock();
		}
		return blocks;
	}

	// f.e. magenta_stained_glass
	private static String id(Block block) {
		return BuiltInRegistries.BLOCK.getKey(block).getPath();
	}
}
