package dev.skysurveyor.leap;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.settings.WaypointSettings;
import dev.skysurveyor.util.GameText;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.SmallFile;

// only from your own look and your own earlier leaps, and drawn with depth: never through walls
public final class LiveLeap {
	private static final String FILE = "leaps.json";
	private static final Set<String> SWORDS = Set.of("LEAPING_SWORD", "SILK_EDGE_SWORD");
	private static final int OPAQUE = 0xFF000000;
	private static final int FILL_ALPHA = 0x60000000;
	private static final float WIDTH = 2.5f;
	private static final float RING = 0.5f;
	private static final double RING_ABOVE = 0.02;
	private static final int LIFT_OFF_TICKS = 2;
	private static final double HAND_SIDE = 0.35;
	private static final double EDGE_STEP = 0.05;
	private static final float ON_POS = 0.500001F;

	private final Supplier<WaypointSettings> settings;
	private final Consumer<LeapWatch.Leap> log;
	private final Consumer<Landing> landingLog;
	private final LeapWatch watch = new LeapWatch();
	private final LeapDelay delay = new LeapDelay();
	private final LeapText text = new LeapText(TextPatterns.defaults());
	private LeapBook book = LeapBook.EMPTY;
	private String saved;
	private String flightSword;
	private Path file;
	private Consumer<Runnable> io;
	private boolean loaded;
	private boolean flying;
	private int flightTicks;
	private ItemStack heldStack;
	private String heldSword;
	private LeapPath.Path shown;
	private LeapPath.Path landing;
	private Arc arc;
	private LeapPath.Path arcPath;
	private LocalPlayer landingPlayer;
	private int landingTick;
	private LeapPath.Path landingPath;
	private Aim aim;
	private Aim flightAim;
	private int launchTicks;
	private LeapPath.Point flightRing;
	private LeapPath.Push flightPush;
	private boolean steady;

	private record Arc(LeapPath.Start start, LeapPath.Launch launch, LeapPath.Body body, LeapPath.Push push, int tick) {
	}

	public record Aim(LeapPath.Point touch, int delay) {
	}

	// where the arc at the click and the first ring in the air touched the floor, and where you did
	public record Landing(Aim aim, LeapPath.Point ring, Vec3 touched, int delay, boolean keys, boolean steady) {
	}

	public LiveLeap(Supplier<WaypointSettings> settings, Consumer<LeapWatch.Leap> log, Consumer<Landing> landingLog) {
		this.settings = settings;
		this.log = log;
		this.landingLog = landingLog;
	}

	public void start(Path folder, Consumer<Runnable> io) {
		this.file = folder.resolve(FILE);
		this.io = io;
		io.accept(() -> {
			LeapBook read = SmallFile.read(file, LeapBook::read, LeapBook::json, LeapBook.EMPTY, "learned leaps");
			// broken and could not be moved aside, stays unloaded so it is never saved over
			if (read == null) return;
			Minecraft.getInstance().execute(() -> Guard.run("leaps load", () -> {
				LeapBook merged = read;
				for (String kind : book.kinds()) {
					for (LeapBook.Sample sample : book.samples(kind)) merged = merged.learn(kind, sample);
				}
				saved = read.json();
				book = merged;
				loaded = true;
				save();
			}));
		});
	}

	public LeapBook book() {
		return book;
	}

	public LeapPath.Path shown() {
		return shown;
	}

	public LeapPath.Path landing() {
		return landing;
	}

	public boolean flying() {
		return flying;
	}

	public void onUse(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return;
		String sword = sword(player.getMainHandItem());
		if (sword == null) return;
		watch.onUse(new LeapWatch.Use(sword, player.getYRot(), player.getXRot(), player.onGround(), player.isShiftKeyDown(),
				System.currentTimeMillis(), player.tickCount));
		aim = shown == null || !shown.landed() ? null : new Aim(shown.touch(), delay.ticks());
	}

	public void onMotion(int entity, Vec3 movement) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || entity != player.getId()) return;
		LeapWatch.Leap leap = watch.onMotion(movement.x, movement.y, movement.z, System.currentTimeMillis());
		if (leap == null) return;
		log.accept(leap);
		launchTicks = player.tickCount - leap.use().tick();
		if (!leap.clean() || !settings.get().isLeap()) return;
		flightAim = aim;
		flying = true;
		flightRing = null;
		flightPush = null;
		steady = true;
		landingPath = null;
		flightSword = leap.use().sword();
		flightTicks = 0;
	}

	public void onChat(String legacy) {
		if (text.onCooldown(legacy) && watch.onCooldown(System.currentTimeMillis())) flying = false;
	}

	private void save() {
		if (!loaded) return;
		String out = book.json();
		if (out.equals(saved)) return;
		saved = out;
		Path target = file;
		io.accept(() -> SmallFile.write(target, out));
	}

	public void onTick(Minecraft client) {
		LeapWatch.Leap leap = watch.confirmed(System.currentTimeMillis());
		if (leap != null && settings.get().isLeap()) {
			book = book.learn(leap.use().kind(), leap.sample());
			delay.add(leap, launchTicks);
			save();
		}
		LocalPlayer player = client.player;
		if (player == null) {
			flying = false;
			return;
		}
		if (!flying) return;
		flightTicks++;
		if (flightTicks >= LIFT_OFF_TICKS && player.onGround() && flightRing != null) {
			boolean keys = flightPush.airX() != 0 || flightPush.airZ() != 0;
			landingLog.accept(new Landing(flightAim, flightRing, player.position(), launchTicks, keys, steady));
		}
		if (flightTicks >= LIFT_OFF_TICKS && player.onGround() || flightTicks > LeapPath.MAX_TICKS || player.isInWater() || player.isInLava()) {
			flying = false;
		}
	}

	public void onWorldChange() {
		flying = false;
		watch.clear();
	}

	public void render() {
		shown = null;
		landing = null;
		WaypointSettings look = settings.get();
		if (!look.isLeap()) return;
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		if (player == null || player.getAbilities().flying || player.isPassenger() || player.isFallFlying() || player.isInWater()
				|| player.isInLava()) {
			return;
		}
		String sword = held(player);
		if (sword == null) return;
		Level level = player.level();
		float friction = LeapPath.modified(level.getBlockState(player.getBlockPosBelowThatAffectsMyMovement()).getBlock().getFriction(),
				(float) player.getAttributeValue(Attributes.FRICTION_MODIFIER));
		LeapPath.Body body = LeapPath.Body.of(player.getGravity(), (float) player.getAttributeValue(Attributes.AIR_DRAG_MODIFIER));
		LeapPath.Push push = push(player, friction);
		LeapPath.World world = world(player, level);
		int color = OPAQUE | look.leapRgb();
		if (flying && sword.equals(flightSword)) {
			if (landingPath == null || landingPlayer != player || landingTick != player.tickCount) {
				Vec3 at = player.position();
				Vec3 speed = player.getDeltaMovement();
				landingPath = LeapPath.simulate(new LeapPath.Start(new LeapPath.Point(at.x, at.y, at.z), speed.x, speed.y, speed.z, player.onGround(),
						friction), body, push, world, LeapPath.MAX_TICKS);
				landingPlayer = player;
				landingTick = player.tickCount;
				if (flightRing == null) {
					flightRing = landingPath.touch();
					flightPush = push;
				}
				if (push.airX() != flightPush.airX() || push.airZ() != flightPush.airZ()) steady = false;
			}
			landing = landingPath;
			if (landing.landed()) {
				Gizmos.circle(vec(landing.end()).add(0, RING_ABOVE, 0), RING,
						GizmoStyle.strokeAndFill(color, WIDTH, FILL_ALPHA | look.leapRgb()));
			}
		}
		float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		LeapBook.Launch launch = book.launch(LeapBook.kind(sword, player.isShiftKeyDown(), player.onGround()), player.getViewXRot(partial));
		if (launch == null) return;
		double[] speed = LeapWatch.velocity(launch, player.getViewYRot(partial));
		Vec3 now = player.getDeltaMovement();
		LeapPath.Point at = new LeapPath.Point(player.getX(), player.getY(), player.getZ());
		Arc key = new Arc(new LeapPath.Start(at, now.x, now.y, now.z, player.onGround(), friction),
				new LeapPath.Launch(delay.ticks(), speed[0], speed[1], speed[2]), body, push, player.tickCount);
		if (!key.equals(arc)) {
			arcPath = LeapPath.simulate(key.start(), key.launch(), body, push, world, LeapPath.MAX_TICKS);
			arc = key;
		}
		shown = arcPath;
		LeapPath.Path path = drawn(key, new LeapPath.Point(player.xo, player.yo, player.zo), partial, world);
		if (look.isLeapArc()) {
			List<LeapPath.Point> points = path.points();
			double radians = Math.toRadians(player.getYRot());
			double side = client.options.getCameraType().isFirstPerson() ? HAND_SIDE : 0;
			Vec3 hand = new Vec3(-Math.cos(radians) * side, 0, -Math.sin(radians) * side);
			int last = points.size() - 1;
			Vec3 from = player.getPosition(partial).add(hand);
			for (int i = 1; i <= last; i++) {
				Vec3 to = vec(points.get(i)).add(hand.scale(1 - (double) i / last));
				Gizmos.line(from, to, color, WIDTH);
				from = to;
			}
		}
		if (path.landed()) Gizmos.circle(vec(path.end()).add(0, RING_ABOVE, 0), RING, GizmoStyle.stroke(color, WIDTH));
	}

	private LeapPath.Path drawn(Arc exact, LeapPath.Point old, float partial, LeapPath.World world) {
		LeapPath.Start start = exact.start();
		LeapPath.Point at = LeapPath.glide(old, start.at(), partial, start.onGround(), world);
		if (at.equals(start.at())) return arcPath;
		return LeapPath.simulate(new LeapPath.Start(at, start.vx(), start.vy(), start.vz(), start.onGround(), start.groundFriction()),
				exact.launch(), exact.body(), exact.push(), world, LeapPath.MAX_TICKS);
	}

	private static LeapPath.Push push(LocalPlayer player, float friction) {
		LeapPath.Push push = LeapPath.Push.of(player.xxa, player.zza, player.getYRot(), player.isSprinting(), player.getSpeed(), friction);
		if (!player.input.keyPresses.jump()) return push;
		double power = player.getAttributeValue(Attributes.JUMP_STRENGTH) + player.getJumpBoostPower();
		return push.jumping(LeapPath.Jump.of(power, player.getYRot(), player.isSprinting()));
	}

	private static LeapPath.World world(LocalPlayer player, Level level) {
		var size = player.getDimensions(player.getPose());
		float frictionModifier = (float) player.getAttributeValue(Attributes.FRICTION_MODIFIER);
		boolean sneaking = player.isShiftKeyDown();
		double maxStep = player.maxUpStep();
		return new LeapPath.World() {
			@Override
			public double[] move(double x, double y, double z, double dx, double dy, double dz, boolean onGround) {
				if (y < level.getMinY() || !level.isLoaded(BlockPos.containing(x, y, z))) return null;
				Vec3 delta = new Vec3(dx, dy, dz);
				AABB box = size.makeBoundingBox(x, y, z);
				Vec3 moved = delta.lengthSqr() == 0 ? delta : Entity.collideBoundingBox(player, delta, box, level, List.of());
				boolean landed = dy < 0 && moved.y != dy;
				if ((landed || onGround) && (moved.x != dx || moved.z != dz)) moved = stepUp(box, delta, moved, landed);
				return new double[] {moved.x, moved.y, moved.z};
			}

			// Entity.collide's climb onto slabs and stairs, which collideBoundingBox leaves out
			// from the ground it also cuts a leap short: under a low ceiling you slide on instead of going up
			private Vec3 stepUp(AABB box, Vec3 delta, Vec3 moved, boolean landed) {
				double down = landed ? moved.y : 0;
				AABB grounded = box.move(0, down, 0);
				AABB reach = grounded.expandTowards(delta.x, maxStep, delta.z).expandTowards(0, landed ? 0 : -1.0E-5F, 0);
				double[] heights = Entity.collectAllColliders(player, level, reach).stream()
						.flatMapToDouble(shape -> shape.getCoords(Direction.Axis.Y).doubleStream())
						.map(y -> y - grounded.minY)
						.filter(height -> height >= 0 && height <= maxStep)
						.sorted()
						.toArray();
				for (double height : heights) {
					Vec3 step = Entity.collideBoundingBox(player, new Vec3(delta.x, height, delta.z), grounded, level, List.of());
					if (step.horizontalDistanceSqr() > moved.horizontalDistanceSqr()) return step.add(0, down, 0);
				}
				return moved;
			}

			@Override
			public boolean fluid(double x, double y, double z) {
				return !level.getFluidState(BlockPos.containing(x, y, z)).isEmpty();
			}

			@Override
			public float friction(LeapPath.Point at, LeapPath.Point before, float fallback) {
				BlockPos below = below(player, level, at, before);
				if (!level.isLoaded(below)) return fallback;
				return LeapPath.modified(level.getBlockState(below).getBlock().getFriction(), frictionModifier);
			}

			@Override
			public double[] backOff(double x, double y, double z, double dx, double dz) {
				if (!sneaking) return new double[] {dx, dz};
				AABB box = size.makeBoundingBox(x, y, z);
				double stepX = Math.signum(dx) * EDGE_STEP;
				double stepZ = Math.signum(dz) * EDGE_STEP;
				while (dx != 0 && canFall(box, dx, 0)) {
					if (Math.abs(dx) <= EDGE_STEP) {
						dx = 0;
						break;
					}
					dx -= stepX;
				}
				while (dz != 0 && canFall(box, 0, dz)) {
					if (Math.abs(dz) <= EDGE_STEP) {
						dz = 0;
						break;
					}
					dz -= stepZ;
				}
				while (dx != 0 && dz != 0 && canFall(box, dx, dz)) {
					dx = Math.abs(dx) <= EDGE_STEP ? 0 : dx - stepX;
					dz = Math.abs(dz) <= EDGE_STEP ? 0 : dz - stepZ;
				}
				return new double[] {dx, dz};
			}

			private boolean canFall(AABB box, double dx, double dz) {
				return level.noCollision(player, new AABB(box.minX + 1.0E-7 + dx, box.minY - maxStep - 1.0E-7, box.minZ + 1.0E-7 + dz,
						box.maxX - 1.0E-7 + dx, box.minY, box.maxZ - 1.0E-7 + dz));
			}
		};
	}

	// Entity.getOnPos for a spot ahead of you: at an edge the block that holds you isn't under your middle
	private static BlockPos below(LocalPlayer player, Level level, LeapPath.Point at, LeapPath.Point before) {
		BlockPos under = BlockPos.containing(at.x(), at.y() - ON_POS, at.z());
		BlockPos support = support(player, level, at, at);
		if (support == null) support = support(player, level, at, before);
		if (support == null) return under;
		BlockState state = level.getBlockState(support);
		return state.is(BlockTags.WALLS) || state.getBlock() instanceof FenceGateBlock ? support : support.atY(under.getY());
	}

	private static BlockPos support(LocalPlayer player, Level level, LeapPath.Point at, LeapPath.Point feet) {
		AABB box = player.getDimensions(player.getPose()).makeBoundingBox(feet.x(), at.y(), feet.z());
		AABB under = new AABB(box.minX, box.minY - 1.0E-6, box.minZ, box.maxX, box.minY, box.maxZ);
		BlockPos nearest = null;
		double least = Double.MAX_VALUE;
		for (BlockPos pos : (Iterable<BlockPos>) () -> new BlockCollisions<>(level, player, under, false, (p, shape) -> p.immutable())) {
			double distance = pos.distToCenterSqr(at.x(), at.y(), at.z());
			if (distance < least || distance == least && nearest.compareTo(pos) < 0) {
				nearest = pos;
				least = distance;
			}
		}
		return nearest;
	}

	private String held(LocalPlayer player) {
		ItemStack stack = player.getMainHandItem();
		if (stack != heldStack) {
			heldStack = stack;
			heldSword = sword(stack);
		}
		return heldSword;
	}

	private static String sword(ItemStack stack) {
		String id = GameText.skyblockId(stack);
		return id != null && SWORDS.contains(id) ? id : null;
	}

	private static Vec3 vec(LeapPath.Point point) {
		return new Vec3(point.x(), point.y(), point.z());
	}
}
