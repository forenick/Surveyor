package dev.skysurveyor.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Screenshot;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.leap.LeapPath;
import dev.skysurveyor.settings.WaypointSettings;

import static dev.skysurveyor.gametest.ShotKit.*;

final class LeapShots {
	private static final double TEST_ALONG = 1.6;
	private static final double TEST_LIFT = 0.7;
	private static final float TEST_PITCH = 0;
	private static final double LEAP_CLOSE = 0.05;

	static void run(ClientGameTestContext context, TestSingleplayerContext world) {
		setScale(context, 2);
		context.setScreen(() -> null);
		TestServerContext server = world.getServer();
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("gamemode creative @a");
		server.runCommand("fill -12 199 -6 12 199 30 minecraft:smooth_stone");
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:golden_sword[minecraft:custom_data={id:\"LEAPING_SWORD\"}]");
		leapStart(context, server, TEST_PITCH);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withWaypoints(s.waypoints().withLeap(true))));
		context.waitTicks(5);
		if (context.computeOnClient(mc -> Surveyor.LEAP.shown()) != null) throw new AssertionError("A leap arc before the first leap");
		worldShot(context, "leap-before-first-scale2");

		leap(context, server);
		context.waitFor(mc -> Surveyor.LEAP.landing() != null, 40);
		context.waitTicks(1);
		if (context.computeOnClient(mc -> Surveyor.LEAP.shown()) != null) throw new AssertionError("An aim arc before the leap was learned");
		worldShot(context, "leap-flying-scale2");
		land(context);
		if (context.computeOnClient(mc -> Surveyor.LEAP.book().samples("LEAPING_SWORD").size()) != 1) {
			throw new AssertionError("The first leap was not learned");
		}

		leapStart(context, server, TEST_PITCH);
		LeapPath.Point flat = predicted(context, "open floor");
		worldShot(context, "leap-arc-scale2");
		leap(context, server);
		close(flat, land(context), "open floor");

		leapStart(context, server, -50);
		leap(context, server);
		land(context);
		leapStart(context, server, -50);
		LeapPath.Point steep = predicted(context, "steep look");
		worldShot(context, "leap-arc-steep-scale2");
		leap(context, server);
		close(steep, land(context), "steep look");

		server.runCommand("fill -4 200 5 4 201 5 minecraft:stone_bricks");
		leapStart(context, server, TEST_PITCH);
		LeapPath.Point over = predicted(context, "over a wall");
		if (over.z() < 6.5) throw new AssertionError("The test leap doesn't clear the wall: " + over);
		worldShot(context, "leap-behind-wall-scale2");
		leap(context, server);
		close(over, land(context), "over a wall");

		server.runCommand("fill -4 200 5 4 207 5 minecraft:stone_bricks");
		leapStart(context, server, TEST_PITCH);
		LeapPath.Point wall = predicted(context, "into a wall");
		if (wall.z() > 5) throw new AssertionError("The test leap went through the wall: " + wall);
		worldShot(context, "leap-into-wall-scale2");
		leap(context, server);
		close(wall, land(context), "into a wall");

		server.runCommand("fill -4 200 5 4 207 5 minecraft:air");
		leapStart(context, server, TEST_PITCH);
		int learned = context.computeOnClient(mc -> Surveyor.LEAP.book().samples("LEAPING_SWORD").size());
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(1);
		server.runOnServer(s -> {
			var player = s.getPlayerList().getPlayers().getFirst();
			player.setDeltaMovement(TEST_ALONG, TEST_LIFT, 0);
			GametestCompat.sendVelocity(player);
		});
		context.waitFor(mc -> !mc.player.onGround(), 40);
		if (context.computeOnClient(mc -> Surveyor.LEAP.flying())) throw new AssertionError("A push from the side counted as a leap");
		land(context);
		context.waitTicks(15);
		if (context.computeOnClient(mc -> Surveyor.LEAP.book().samples("LEAPING_SWORD").size()) != learned) {
			throw new AssertionError("A push from the side was learned");
		}

		leapStart(context, server, TEST_PITCH);
		leap(context, server);
		context.waitFor(mc -> Surveyor.LEAP.flying() && Surveyor.LEAP.landing() != null && Surveyor.LEAP.shown() != null, 40);
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_pickaxe");
		context.waitFor(mc -> mc.player.getMainHandItem().is(Items.DIAMOND_PICKAXE), 40);
		context.waitTicks(1);
		if (context.computeOnClient(mc -> mc.player.onGround())) throw new AssertionError("Landed before the swap check");
		if (context.computeOnClient(mc -> Surveyor.LEAP.shown() != null || Surveyor.LEAP.landing() != null)) {
			throw new AssertionError("A leap arc without the sword in hand");
		}
		land(context);
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:golden_sword[minecraft:custom_data={id:\"LEAPING_SWORD\"}]");

		leapStart(context, server, TEST_PITCH);
		walkingLeap(context, server, "walking");
		for (int row = 1; row <= 3; row++) {
			server.runCommand("fill -4 200 " + row + " 4 200 3 minecraft:smooth_stone_slab");
			leapStart(context, server, TEST_PITCH);
			walkingLeap(context, server, "walking onto a slab at " + row);
			server.runCommand("fill -4 200 1 4 200 3 minecraft:air");
		}

		for (String floor : new String[] {"smooth_stone", "packed_ice"}) {
			server.runCommand("fill -12 199 -6 12 199 60 minecraft:" + floor);
			// a ceiling ahead that the leap bumps into, vanilla slides you under it instead
			for (int step = 0; step <= 1; step++) {
				String what = "under a low ceiling on " + floor + (step == 0 ? "" : " with a slab");
				server.runCommand("fill -4 202 2 4 204 60 minecraft:stone_bricks");
				if (step == 1) {
					server.runCommand("fill -4 202 2 4 202 60 minecraft:air");
					server.runCommand("fill -4 200 2 4 200 60 minecraft:smooth_stone_slab");
					server.runCommand("fill -4 202 2 4 202 60 minecraft:smooth_stone_slab[type=top]");
				}
				leapStart(context, server, TEST_PITCH);
				LeapPath.Point low = predicted(context, what);
				leap(context, server);
				close(low, land(context), what);
				server.runCommand("fill -4 200 2 4 204 60 minecraft:air");
			}
		}
		leapStart(context, server, TEST_PITCH);
		walkingLeap(context, server, "walking on ice");
		server.runCommand("fill -12 199 31 12 199 60 minecraft:air");

		// only the side of the player is on the ice, the middle hangs over air
		server.runCommand("fill -12 199 -6 12 199 30 minecraft:air");
		server.runCommand("fill 1 199 -6 1 199 40 minecraft:packed_ice");
		server.runCommand("tp @a 0.8 200 0.5 0 " + TEST_PITCH);
		context.waitTicks(15);
		LeapPath.Point ice = predicted(context, "side on ice");
		leap(context, server);
		close(ice, land(context), "side on ice");
		server.runCommand("fill 1 199 -6 1 199 40 minecraft:air");
		server.runCommand("fill -12 199 -6 12 199 30 minecraft:smooth_stone");

		leapStart(context, server, TEST_PITCH);
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(3);
		if (context.computeOnClient(mc -> Surveyor.LEAP.shown()) != null) throw new AssertionError("A sneak arc from a normal leap");
		leap(context, server);
		land(context);
		server.runCommand("fill -12 199 10 12 199 30 minecraft:air");
		server.runCommand("tp @a 0.5 200 0.8 0 " + TEST_PITCH);
		context.waitTicks(15);
		LeapPath.Point edge = predicted(context, "sneak at an edge");
		if (edge.y() < 200 || edge.z() > 10.31) throw new AssertionError("The sneak ring went over the edge: " + edge);
		leap(context, server);
		close(edge, land(context), "sneak at an edge");
		context.getInput().releaseKey(options -> options.keyShift);
		server.runCommand("fill -12 199 10 12 199 30 minecraft:smooth_stone");

		leapStart(context, server, TEST_PITCH);
		leap(context, server);
		context.waitFor(mc -> Surveyor.LEAP.landing() != null, 40);
		context.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() + 40));
		context.waitTicks(2);
		LeapPath.Point flight = landing(context, "mid air");
		LeapPath.Point aim = predicted(context, "mid air aim");
		if (Math.abs(aim.x() - flight.x()) < 2) throw new AssertionError("The mid air aim didn't follow the look: " + aim + ", " + flight);
		worldShot(context, "leap-mid-air-scale2");
		close(flight, land(context), "mid air");

		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withWaypoints(s.waypoints().withLeapArc(false).withLeapColor(0x55FF55))));
		leapStart(context, server, TEST_PITCH);
		predicted(context, "ring only");
		worldShot(context, "leap-ring-only-scale2");
		openSettings(context, "In a shaft");
		parkCursor(context);
		shot(context, "leap-settings-scale2");
		context.setScreen(() -> null);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withWaypoints(WaypointSettings.DEFAULTS.withLeap(true))));

		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withWaypoints(s.waypoints().withLeap(false))));
		leapStart(context, server, TEST_PITCH);
		if (context.computeOnClient(mc -> Surveyor.LEAP.shown()) != null) throw new AssertionError("A leap arc with the setting off");
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:air");
		server.runCommand("gamemode survival @a");
	}

	// takeScreenshot drops gizmos
	private static void worldShot(ClientGameTestContext context, String name) {
		CompletableFuture<Void> saved = context.computeOnClient(mc -> {
			CompletableFuture<Void> done = new CompletableFuture<>();
			Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), image -> {
				try (image) {
					Path folder = mc.gameDirectory.toPath().resolve(Screenshot.SCREENSHOT_DIR);
					Files.createDirectories(folder);
					image.writeToFile(folder.resolve(name + ".png"));
					done.complete(null);
				} catch (IOException e) {
					done.completeExceptionally(e);
				}
			});
			return done;
		});
		while (!saved.isDone()) context.waitTicks(1);
		saved.join();
	}

	private static void leapStart(ClientGameTestContext context, TestServerContext server,
			float pitch) {
		server.runCommand("tp @a 0.5 200 0.5 0 " + pitch);
		context.waitTicks(15);
	}

	private static void leap(ClientGameTestContext context, TestServerContext server) {
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(1);
		server.runOnServer(s -> {
			var player = s.getPlayerList().getPlayers().getFirst();
			player.setDeltaMovement(player.getLookAngle().scale(TEST_ALONG).add(0, TEST_LIFT, 0));
			GametestCompat.sendVelocity(player);
		});
	}

	private static void walkingLeap(ClientGameTestContext context, TestServerContext server, String what) {
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(5);
		LeapPath.Point aimed = predicted(context, what);
		startsAtThePlayer(context, what);
		leap(context, server);
		context.waitFor(mc -> Surveyor.LEAP.landing() != null, 40);
		LeapPath.Point ring = landing(context, what);
		context.waitFor(mc -> !mc.player.onGround(), 40);
		context.waitFor(mc -> mc.player.onGround(), 200);
		context.getInput().releaseKey(options -> options.keyUp);
		LeapPath.Point stopped = stop(context);
		context.waitTicks(10);
		close(ring, stopped, what + ", in the air");
		close(aimed, stopped, what + ", at the click");
	}

	// the last frame can be from the tick before
	private static void startsAtThePlayer(ClientGameTestContext context, String what) {
		double off = context.computeOnClient(mc -> {
			LeapPath.Point at = Surveyor.LEAP.shown().points().getFirst();
			Vec3 start = new Vec3(at.x(), at.y(), at.z());
			return Math.min(start.distanceTo(mc.player.position()), start.distanceTo(new Vec3(mc.player.xo, mc.player.yo, mc.player.zo)));
		});
		if (off > 1e-9) throw new AssertionError("The arc starts " + off + " blocks off the player, " + what);
	}

	private static LeapPath.Point predicted(ClientGameTestContext context, String what) {
		LeapPath.Path path = context.computeOnClient(mc -> Surveyor.LEAP.shown());
		if (path == null || !path.landed()) throw new AssertionError("No landing ring, " + what);
		return path.end();
	}

	private static LeapPath.Point landing(ClientGameTestContext context, String what) {
		LeapPath.Path path = context.computeOnClient(mc -> Surveyor.LEAP.landing());
		if (path == null || !path.landed()) throw new AssertionError("No landing mark, " + what);
		return path.end();
	}

	private static LeapPath.Point land(ClientGameTestContext context) {
		context.waitFor(mc -> !mc.player.onGround(), 40);
		context.waitFor(mc -> mc.player.onGround(), 200);
		return stop(context);
	}

	private static LeapPath.Point stop(ClientGameTestContext context) {
		context.waitFor(mc -> mc.player.getDeltaMovement().horizontalDistanceSqr() < 9.0E-6, 100);
		LeapPath.Point at = context.computeOnClient(mc -> new LeapPath.Point(mc.player.getX(), mc.player.getY(), mc.player.getZ()));
		context.waitTicks(10);
		return at;
	}

	private static void close(LeapPath.Point ring, LeapPath.Point landed, String what) {
		double off = Math.sqrt(Math.pow(ring.x() - landed.x(), 2) + Math.pow(ring.y() - landed.y(), 2) + Math.pow(ring.z() - landed.z(), 2));
		System.out.println("[leap] " + what + ": ring " + ring + ", landed " + landed + ", off " + off);
		if (off > LEAP_CLOSE) throw new AssertionError("Leap ring off by " + off + " blocks, " + what + ": ring " + ring + ", landed " + landed);
	}
}
