package dev.skysurveyor.gametest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.settings.SettingsList;
import dev.skysurveyor.settings.WearSettings;
import dev.skysurveyor.wear.Gem;
import dev.skysurveyor.wear.Outfit;
import dev.skysurveyor.wear.Slot;
import dev.skysurveyor.wear.Wearable;

import static dev.skysurveyor.gametest.ShotKit.*;

final class WearShots {
	private static final int IN_A_ROW = 5;

	private WearShots() {}

	static void run(ClientGameTestContext context) {
		context.setScreen(() -> null);
		context.runOnClient(mc -> {
			mc.player.setYRot(0);
			mc.player.setXRot(5);
		});
		rows(context, "hats-front", 3.2, 180, Slot.HAT);
		rows(context, "backs-back", 4.2, 20, Slot.BACK);
		rows(context, "backs-front", 4.2, 180, Slot.BACK);
		rows(context, "pets", 3.2, 180, Slot.PET);
		rows(context, "around", 4.2, 180, Slot.AROUND);
		moods(context);
		own(context);
		for (int scale : SCALES) settings(context, scale);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withWear(WearSettings.DEFAULTS)));
		setScale(context, 2);
	}

	private static void rows(ClientGameTestContext context, String name, double away, float yaw, Slot slot) {
		List<Wearable> all = Wearable.in(slot);
		for (int from = 0; from < all.size(); from += IN_A_ROW) {
			List<Outfit> outfits = new ArrayList<>();
			for (Wearable w : all.subList(from, Math.min(all.size(), from + IN_A_ROW))) outfits.add(wearing(w, Gem.values()[outfits.size() * 2]));
			List<RemotePlayer> fakes = stand(context, outfits, away, yaw);
			context.waitTicks(8);
			context.takeScreenshot("wear-" + name + "-" + (from / IN_A_ROW + 1));
			leave(context, fakes);
		}
	}

	private static Outfit wearing(Wearable w, Gem gem) {
		return Outfit.of(w.slot == Slot.HAT ? w.id : "", w.slot == Slot.BACK ? w.id : "", w.slot == Slot.PET ? w.id : "", w.slot == Slot.AROUND ? w.id : "",
				w.slot == Slot.GROUND ? w.id : "", gem);
	}

	private static Outfit full(Gem gem) {
		return Outfit.of("gemcrown", "gemwings", "gemhog", "satellites", "gemgarden", gem);
	}

	private static List<RemotePlayer> stand(ClientGameTestContext context, List<Outfit> outfits, double away, float yaw) {
		List<RemotePlayer> fakes = new ArrayList<>();
		context.runOnClient(mc -> {
			Map<UUID, Outfit> worn = new HashMap<>();
			for (int i = 0; i < outfits.size(); i++) {
				UUID uuid = UUID.nameUUIDFromBytes(("wear" + i).getBytes());
				RemotePlayer fake = new RemotePlayer(mc.level, new GameProfile(uuid, "Wearer" + i));
				fake.setId(900_200 + i);
				fake.snapTo(mc.player.getX() + (outfits.size() - 1) * 0.9 - i * 1.8, mc.player.getY(), mc.player.getZ() + away, yaw, 0);
				fake.setYHeadRot(yaw);
				fake.setYBodyRot(yaw);
				mc.level.addEntity(fake);
				fakes.add(fake);
				worn.put(uuid, outfits.get(i));
			}
			Surveyor.WEAR.others(worn);
		});
		return fakes;
	}

	private static void leave(ClientGameTestContext context, List<RemotePlayer> fakes) {
		context.runOnClient(mc -> {
			for (RemotePlayer fake : fakes) mc.level.removeEntity(fake.getId(), Entity.RemovalReason.DISCARDED);
			Surveyor.WEAR.others(Map.of());
		});
	}

	// armour, sneaking, invisible, swimming, and the ground after standing still
	private static void moods(ClientGameTestContext context) {
		List<RemotePlayer> fakes = stand(context, List.of(full(Gem.RUBY), full(Gem.JADE), full(Gem.SAPPHIRE), full(Gem.TOPAZ),
				Outfit.of("goggles", "prospectorpack", "penguin", "", "compassrose", Gem.OPAL)), 5, 180);
		context.runOnClient(mc -> {
			fakes.get(0).setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
			fakes.get(0).setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
			fakes.get(1).setShiftKeyDown(true);
			fakes.get(1).setPose(Pose.CROUCHING);
			fakes.get(2).setInvisible(true);
			fakes.get(3).setPose(Pose.SWIMMING);
			fakes.get(4).setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.PLAYER_HEAD));
		});
		context.waitTicks(20);
		context.takeScreenshot("wear-moods");
		context.waitTicks(230);
		context.takeScreenshot("wear-moods-still");
		leave(context, fakes);
	}

	private static void own(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			Surveyor.SETTINGS.change(s -> s.withWear(new WearSettings("icecrown", "gemwings", "gemhog", "satellites", "gemgarden", Gem.AMETHYST)));
			mc.player.setXRot(20);
		});
		context.waitTicks(10);
		context.takeScreenshot("wear-own-first-person");
		context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.waitTicks(10);
		context.takeScreenshot("wear-own-back");
		context.waitTicks(230);
		context.takeScreenshot("wear-own-back-still");
		context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(5);
		context.takeScreenshot("wear-own-front");
		context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
		context.waitTicks(5);
		context.takeScreenshot("wear-own-inventory");
		context.setScreen(() -> null);
		context.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.player.setXRot(0);
		});
	}

	private static void settings(ClientGameTestContext context, int scale) {
		setScale(context, scale);
		openSettings(context, SettingsList.HAT);
		context.waitTicks(20);
		context.takeScreenshot("wear-settings-scale" + scale);
		openSettings(context, SettingsList.PET);
		context.waitTicks(20);
		context.takeScreenshot("wear-settings-pet-scale" + scale);
		context.setScreen(() -> null);
	}
}
