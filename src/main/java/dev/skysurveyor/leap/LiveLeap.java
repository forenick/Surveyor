package dev.skysurveyor.leap;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.SmallFile;

// depth tested, hard rule
public final class LiveLeap {
	private static final String FILE = "leaps.json";
	private static final Set<String> SWORDS = Set.of("LEAPING_SWORD", "SILK_EDGE_SWORD");
	private static final int COLOR = 0xFFFFFF55;
	private static final float WIDTH = 2.5f;
	private static final float RING = 0.5f;
	private static final double RING_ABOVE = 0.02;
	private static final int LIFT_OFF_TICKS = 2;
	private static final double HAND_SIDE = 0.35;

	private final BooleanSupplier on;
	private final Consumer<LeapWatch.Leap> log;
	private final LeapWatch watch = new LeapWatch();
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

	public LiveLeap(BooleanSupplier on, Consumer<LeapWatch.Leap> log) {
		this.on = on;
		this.log = log;
	}

	public void start(Path folder, Consumer<Runnable> io) {
		this.file = folder.resolve(FILE);
		this.io = io;
		io.accept(() -> {
			LeapBook read = SmallFile.read(file, LeapBook::read, LeapBook.EMPTY, "learned leaps");
			// broken file, never save over
			if (read == null) return;
			Minecraft.getInstance().execute(() -> Guard.run("leaps load", () -> {
				LeapBook merged = read;
				for (String sword : SWORDS) {
					for (LeapBook.Sample sample : book.samples(sword)) merged = merged.learn(sword, sample);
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

	public boolean flying() {
		return flying;
	}

	public void onUse(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return;
		String sword = sword(player.getMainHandItem());
		if (sword == null) return;
		watch.onUse(new LeapWatch.Use(sword, player.getYRot(), player.getXRot(), player.onGround(), System.currentTimeMillis()));
	}

	public void onMotion(int entity, Vec3 movement) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || entity != player.getId()) return;
		LeapWatch.Leap leap = watch.onMotion(movement.x, movement.y, movement.z, System.currentTimeMillis());
		if (leap == null) return;
		log.accept(leap);
		if (!leap.clean() || !on.getAsBoolean()) return;
		flying = true;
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
		if (leap != null && on.getAsBoolean()) {
			book = book.learn(leap.use().sword(), leap.sample());
			save();
		}
		LocalPlayer player = client.player;
		if (player == null) {
			flying = false;
			return;
		}
		if (!flying) return;
		flightTicks++;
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
		if (!on.getAsBoolean()) return;
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		if (player == null || player.getAbilities().flying || player.isPassenger() || player.isFallFlying() || player.isInWater()
				|| player.isInLava()) {
			return;
		}
		String sword = held(player);
		if (sword == null || flying && !sword.equals(flightSword)) return;
		Level level = player.level();
		float friction = LeapPath.modified(level.getBlockState(player.getBlockPosBelowThatAffectsMyMovement()).getBlock().getFriction(),
				(float) player.getAttributeValue(Attributes.FRICTION_MODIFIER));
		LeapPath.Start start;
		float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		if (flying) {
			Vec3 at = player.position();
			Vec3 speed = player.getDeltaMovement();
			start = new LeapPath.Start(new LeapPath.Point(at.x, at.y, at.z), speed.x, speed.y, speed.z, player.onGround(), friction);
		} else {
			LeapBook.Launch launch = book.launch(sword, player.getViewXRot(partial));
			if (launch == null) return;
			double[] speed = LeapWatch.velocity(launch, player.getViewYRot(partial));
			Vec3 at = player.getPosition(partial);
			start = new LeapPath.Start(new LeapPath.Point(at.x, at.y, at.z), speed[0], speed[1], speed[2], player.onGround(), friction);
		}
		LeapPath.Body body = LeapPath.Body.of(player.getGravity(), (float) player.getAttributeValue(Attributes.AIR_DRAG_MODIFIER));
		LeapPath.Push push = LeapPath.Push.of(player.xxa, player.zza, player.getYRot(), player.isSprinting(), player.getSpeed(), friction);
		LeapPath.Path path = LeapPath.simulate(start, body, push, world(player, level), LeapPath.MAX_TICKS);
		shown = path;
		List<LeapPath.Point> points = path.points();
		double radians = Math.toRadians(player.getYRot());
		double side = client.options.getCameraType().isFirstPerson() ? HAND_SIDE : 0;
		Vec3 hand = new Vec3(-Math.cos(radians) * side, 0, -Math.sin(radians) * side);
		int last = points.size() - 1;
		Vec3 from = player.getPosition(partial).add(hand);
		for (int i = 1; i <= last; i++) {
			Vec3 to = vec(points.get(i)).add(hand.scale(1 - (double) i / last));
			Gizmos.line(from, to, COLOR, WIDTH);
			from = to;
		}
		if (path.landed()) Gizmos.circle(vec(path.end()).add(0, RING_ABOVE, 0), RING, GizmoStyle.stroke(COLOR, WIDTH));
	}

	private static LeapPath.World world(LocalPlayer player, Level level) {
		var size = player.getDimensions(player.getPose());
		return new LeapPath.World() {
			@Override
			public double[] move(double x, double y, double z, double dx, double dy, double dz) {
				if (y < level.getMinY() || !level.isLoaded(BlockPos.containing(x, y, z))) return null;
				Vec3 delta = new Vec3(dx, dy, dz);
				AABB box = size.makeBoundingBox(x, y, z);
				Vec3 moved = delta.lengthSqr() == 0 ? delta : Entity.collideBoundingBox(player, delta, box, level, List.of());
				return new double[] {moved.x, moved.y, moved.z};
			}

			@Override
			public boolean fluid(double x, double y, double z) {
				return !level.getFluidState(BlockPos.containing(x, y, z)).isEmpty();
			}
		};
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
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		String id = data == null ? null : data.copyTag().getString("id").orElse(null);
		return id != null && SWORDS.contains(id) ? id : null;
	}

	private static Vec3 vec(LeapPath.Point point) {
		return new Vec3(point.x(), point.y(), point.z());
	}
}
