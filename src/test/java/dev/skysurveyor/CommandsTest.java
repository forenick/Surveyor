package dev.skysurveyor;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import com.mojang.brigadier.tree.CommandNode;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CommandsTest {
	private static Set<String> paths(String root) {
		Set<String> out = new TreeSet<>();
		walk(Commands.tree(root).build(), "", out);
		return out;
	}

	private static void walk(CommandNode<FabricClientCommandSource> node, String path, Set<String> out) {
		if (node.getCommand() != null) out.add(path);
		for (CommandNode<FabricClientCommandSource> child : node.getChildren()) walk(child, (path + " " + child.getName()).strip(), out);
	}

	@Test
	void everyCommandIsThere() {
		assertEquals(new TreeSet<>(List.of("", "journal", "settings", "hud", "log start", "log start extra", "log stop", "record start",
				"record start extra", "record stop", "debug log", "debug reload", "debug gear", "report", "bug", "calc", "new", "session new",
				"session end", "session pause", "mark note")), paths("sv"));
	}

	@Test
	void everyNameHasTheSameCommands() {
		for (String name : Commands.NAMES) assertEquals(paths("sv"), paths(name), name);
	}
}
