package dev.skysurveyor.wear;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.renderer.entity.state.EntityRenderState.ShadowPiece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

// the blocks a pet walks on. only read, a pet never touches the world
record LiveFloor(Level level) implements Floor {
	private static final int DEEP = 12;
	private static final float SHADOW = 0.42f;
	private static final double SHADOW_REACH = 3;

	@Override
	public double under(double x, double y, double z) {
		BlockPos.MutableBlockPos at = BlockPos.containing(x, y, z).mutable();
		double inX = x - at.getX();
		double inZ = z - at.getZ();
		for (int i = 0; i < DEEP; i++) {
			VoxelShape shape = level.getBlockState(at).getCollisionShape(level, at);
			// z before x, that's how the game wants them for the y axis
			double top = shape.isEmpty() ? Double.NEGATIVE_INFINITY : shape.max(Direction.Axis.Y, inZ, inX);
			if (top > Double.NEGATIVE_INFINITY) return at.getY() + top;
			at.move(Direction.DOWN);
		}
		return Double.NaN;
	}

	int light(double x, double y, double z) {
		return LightCoordsUtil.getLightCoords(level, BlockPos.containing(x, y + 0.3, z));
	}

	// like the game's own under a mob: only on whole blocks, weaker the higher the pet is
	List<ShadowPiece> shadow(double x, double y, double z, float radius) {
		double floor = under(x, y + 0.1, z);
		double strength = SHADOW * (1 - (y - floor) / SHADOW_REACH);
		if (!(strength > 0)) return List.of();
		List<ShadowPiece> pieces = new ArrayList<>();
		int above = Mth.floor(floor + 0.01);
		for (BlockPos at : BlockPos.betweenClosed(Mth.floor(x - radius), above, Mth.floor(z - radius), Mth.floor(x + radius), above, Mth.floor(z + radius))) {
			BlockPos below = at.below();
			BlockState state = level.getBlockState(below);
			if (!state.isCollisionShapeFullBlock(level, below)) continue;
			pieces.add(new ShadowPiece((float) (at.getX() - x), (float) (at.getY() - y), (float) (at.getZ() - z), state.getShape(level, below), (float) strength));
		}
		return pieces;
	}
}
