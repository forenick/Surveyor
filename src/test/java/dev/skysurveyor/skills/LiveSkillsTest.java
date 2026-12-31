package dev.skysurveyor.skills;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.settings.LiveSettings;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LiveSkillsTest {
	@Test
	void powderIsBackAfterARestart(@TempDir Path dir) {
		LiveSettings settings = new LiveSettings();
		settings.start(dir, Runnable::run);
		LiveSkills skills = new LiveSkills(settings, null);
		skills.start(dir, Runnable::run);
		skills.onTab(tab("55,093,485"), 10_000, 1L, null);
		skills.onTab(tab("55,093,985"), 11_000, 1L, null);
		skills.onWorldChange();
		LiveSkills next = new LiveSkills(settings, null);
		next.start(dir, Runnable::run);
		assertEquals(new Powder(0, 0, 500), next.sessionPowder(1L));
		next.onTab(tab("55,093,995"), 12_000, null, null);
		assertEquals(new Powder(0, 0, 510), next.powderSince(0));
	}

	private static List<String> tab(String glacite) {
		return List.of("§9§lPowders:", "§r Mithril: §21,293,539", "§r Gemstone: §d7,209,192", "§r Glacite: §b" + glacite, "");
	}

	@Test
	void xpTheFileWasBusyForGoesInOnQuit(@TempDir Path dir) throws Exception {
		LiveSettings settings = new LiveSettings();
		settings.start(dir, Runnable::run);
		LiveSkills skills = new LiveSkills(settings, null);
		skills.start(dir, Runnable::run);
		Path busy = Files.createDirectory(dir.resolve(XpGain.FILE));
		skills.onActionBar("§3+13.3 Mining (509,687,060/0)", 10_000, 1L, null);
		skills.onActionBar("§3+13.3 Mining (509,687,360/0)", 11_000, 1L, null);
		skills.onWorldChange();
		assertEquals(1, skills.unwrittenLines());
		Files.delete(busy);
		skills.close();
		assertEquals(0, skills.unwrittenLines());
		assertEquals(1, Files.readAllLines(busy).size());
	}
}
