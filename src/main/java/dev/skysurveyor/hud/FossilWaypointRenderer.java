package dev.skysurveyor.hud;

import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import dev.skysurveyor.data.FossilSpots;
import dev.skysurveyor.data.FossilSpots.Spot;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.settings.WaypointSettings;

// vanilla gizmos, always on top = through walls (nicks exception, fixed spots only). nothing read from the world
public final class FossilWaypointRenderer {
	// display choices
	private static final int FILL_ALPHA = 0x30000000;
	private static final float WIDTH = 2.5f;
	private static final double LABEL_ABOVE = 1.5;

	private final Supplier<Shaft> shaft;
	private final Supplier<WaypointSettings> settings;

	public FossilWaypointRenderer(Supplier<Shaft> shaft, Supplier<WaypointSettings> settings) {
		this.shaft = shaft;
		this.settings = settings;
	}

	// LevelRenderEvents.BEFORE_GIZMOS, inside vanillas per frame collector
	public void render() {
		WaypointSettings shown = settings.get();
		if (!shown.isFossil()) return;
		int stroke = 0xFF000000 | shown.colorRgb();
		int fill = FILL_ALPHA | shown.colorRgb();
		Spot spot = FossilWaypoint.spot(shaft.get(), FossilSpots.defaults());
		if (spot == null) return;
		Vec3 eye = Minecraft.getInstance().gameRenderer.mainCamera().position();
		double distance = FossilWaypoint.distance(spot, eye.x, eye.y, eye.z);
		GizmoStyle style = FossilWaypoint.filled(distance) ? GizmoStyle.strokeAndFill(stroke, WIDTH, fill) : GizmoStyle.stroke(stroke, WIDTH);
		Gizmos.cuboid(new AABB(spot.minX(), spot.minY(), spot.minZ(), spot.maxX() + 1, spot.maxY() + 1, spot.maxZ() + 1), style)
				.setAlwaysOnTop();
		Vec3 label = new Vec3(spot.centerX(), spot.maxY() + 1 + LABEL_ABOVE, spot.centerZ());
		Gizmos.billboardText(FossilWaypoint.label(distance), label,
				TextGizmo.Style.forColorAndCentered(stroke).withScale(FossilWaypoint.textScale(eye.distanceTo(label)))).setAlwaysOnTop();
	}
}
