package dev.skysurveyor.card;

import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.User;

import dev.skysurveyor.settings.LiveSettings;

public final class LiveOwnRank {
	private record Seen(String rank, String uuid) {
	}

	private final LiveSettings settings;
	private volatile Seen seen;

	public LiveOwnRank(LiveSettings settings) {
		this.settings = settings;
	}

	public void onChat(String legacy) {
		User user = Minecraft.getInstance().getUser();
		String rank = OwnRank.find(legacy, user.getName());
		if (rank == null) return;
		String uuid = user.getProfileId().toString();
		seen = new Seen(rank, uuid);
		// a badges section that could not be read is not saved over, the rank then only stays in memory
		if (!settings.badgesReadCleanly() || rank.equals(settings.get().badges().ownRank(uuid))) return;
		settings.change(s -> s.withBadges(s.badges().withOwnRank(rank, uuid)));
	}

	public String of(UUID player) {
		String uuid = player.toString();
		Seen last = seen;
		if (last != null && last.uuid().equals(uuid)) return last.rank();
		return settings.get().badges().ownRank(uuid);
	}
}
