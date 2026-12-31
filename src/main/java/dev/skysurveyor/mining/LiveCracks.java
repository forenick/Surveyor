package dev.skysurveyor.mining;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.level.BlockBreakingRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BeaconBeamBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;

import dev.skysurveyor.settings.MiningSettings;
import dev.skysurveyor.settings.MiningSettings.BreakStyle;

public final class LiveCracks {
	private static final double ABOVE = 0.002;
	// only a display choice: stone is 112 and still gets the dark fill
	private static final int DARK = 110;

	private record Filled(BlockPos pos, BlockState block, double share) {
	}

	private final BlockCracks cracks = new BlockCracks();
	private final Supplier<MiningSettings> settings;
	private final BooleanSupplier inMines;
	private final Map<BlockState, BreakShape> shapes = new IdentityHashMap<>();
	private final List<Filled> filled = new ArrayList<>();
	private boolean broken;

	public LiveCracks(Supplier<MiningSettings> settings, BooleanSupplier inMines) {
		this.settings = settings;
		this.inMines = inMines;
	}

	// also with the setting off, so it knows your blocks once you turn it on
	public void onHit(Level level, BlockPos pos, boolean boost) {
		if (inMines.getAsBoolean()) cracks.onHit(pos.asLong(), BlockWatch.id(level.getBlockState(pos).getBlock()), boost, System.currentTimeMillis());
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
		filled.clear();
		if (!settings.get().isSmoothCracks() || !inMines.getAsBoolean()) return;
		if (settings.get().breakStyle() == BreakStyle.CRACKS || broken) drawCracks(level, states);
		else takeOver(level, states);
	}

	private void drawCracks(ClientLevel level, List<BlockBreakingRenderState> states) {
		cracks.draw(System.currentTimeMillis(), (at, share) -> {
			BlockPos pos = BlockPos.of(at);
			BlockState block = level.getBlockState(pos);
			if (block.isAir()) return;
			int stage = BlockCracks.stage(share);
			for (int i = 0; i < states.size(); i++) {
				BlockBreakingRenderState shown = states.get(i);
				if (!shown.blockPos().equals(pos)) continue;
				if (shown.progress() < stage) states.set(i, new BlockBreakingRenderState(pos, block, stage));
				return;
			}
			states.add(new BlockBreakingRenderState(pos, block, stage));
		});
	}

	// Hypixel's crack on your own block gets the style too, or the look would jump on a block it can't time
	private void takeOver(ClientLevel level, List<BlockBreakingRenderState> states) {
		Map<Long, Double> shares = new HashMap<>();
		states.removeIf(shown -> {
			long at = shown.blockPos().asLong();
			if (!cracks.isYours(at)) return false;
			shares.put(at, (shown.progress() + 1) / 10.0);
			return true;
		});
		cracks.draw(System.currentTimeMillis(), (at, share) -> shares.merge(at, share, Math::max));
		shares.forEach((at, share) -> {
			BlockPos pos = BlockPos.of(at);
			BlockState block = level.getBlockState(pos);
			if (!block.isAir()) filled.add(new Filled(pos, block, share));
		});
	}

	public void render() {
		ClientLevel level = Minecraft.getInstance().level;
		if (filled.isEmpty() || level == null) return;
		Vec3 eye = Minecraft.getInstance().gameRenderer.mainCamera().position();
		MiningSettings mining = settings.get();
		for (Filled one : filled) {
			GizmoStyle color = GizmoStyle.fill(color(level, one, mining.breakOpacity()));
			BlockPos pos = one.pos();
			shape(level, one).fill(mining.breakStyle(), one.share(), ABOVE, side -> isSeen(level, one, side, eye),
					(side, c) -> Gizmos.rect(at(pos, c, 0), at(pos, c, 3), at(pos, c, 6), at(pos, c, 9), color));
		}
	}

	// the game's cracks for the rest of the session
	public void onDrawFailed() {
		broken = true;
	}

	private BreakShape shape(ClientLevel level, Filled one) {
		return shapes.computeIfAbsent(one.block(), block -> new BreakShape(block.getShape(level, one.pos()).toAabbs().stream()
				.map(b -> new BreakShape.Box(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ)).toList()));
	}

	// a pane has no map colour of its own, so glass goes by its dye
	private static int color(ClientLevel level, Filled one, int opacity) {
		MapColor map = one.block().getBlock() instanceof BeaconBeamBlock glass ? glass.getColor().getMapColor() : one.block().getMapColor(level, one.pos());
		int rgb = map.col;
		double light = 0.299 * (rgb >> 16 & 255) + 0.587 * (rgb >> 8 & 255) + 0.114 * (rgb & 255);
		return opacity * 255 / 100 << 24 | (light < DARK ? 0xFFFFFF : 0);
	}

	// glass lets its far sides and the ones against other glass through, so only what faces you is drawn
	private static boolean isSeen(ClientLevel level, Filled one, BreakShape.Side side, Vec3 eye) {
		Direction.Axis axis = Direction.Axis.VALUES[side.axis()];
		double plane = one.pos().get(axis) + side.at();
		if (side.positive() ? eye.get(axis) <= plane : eye.get(axis) >= plane) return false;
		if (side.at() != (side.positive() ? 1 : 0)) return true;
		Direction out = Direction.fromAxisAndDirection(axis, side.positive() ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
		return Block.shouldRenderFace(one.block(), level.getBlockState(one.pos().relative(out)), out);
	}

	private static Vec3 at(BlockPos pos, double[] c, int i) {
		return new Vec3(pos.getX() + c[i], pos.getY() + c[i + 1], pos.getZ() + c[i + 2]);
	}
}
