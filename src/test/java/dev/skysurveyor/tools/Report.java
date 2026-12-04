package dev.skysurveyor.tools;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.report.ReportAgain;
import dev.skysurveyor.report.ReportText;
import dev.skysurveyor.settings.LiveSettings;

// dev tool, not in the jar. ./gradlew report --args="<message.txt or any file w/ the pasted report>"
public final class Report {
	private Report() {
	}

	public static void main(String[] args) throws IOException {
		if (args.length == 0) {
			System.err.println("Give the file w/ the report: ./gradlew report --args=\"message.txt\"");
			System.exit(1);
		}
		Path file = find(args[0]);
		if (file == null) {
			System.err.println("No such file: " + args[0]);
			System.exit(1);
		}
		ReportText.Parsed report = ReportText.parse(Files.readString(file, StandardCharsets.UTF_8));
		if (report == null) {
			System.err.println("No Surveyor report in " + file);
			System.exit(1);
		}
		print(report);
	}

	// gradle runs in Surveyor/, a path from the project folder works too
	private static Path find(String name) {
		for (Path path : List.of(Path.of(name), Path.of("..").resolve(name))) {
			if (Files.isRegularFile(path)) return path;
		}
		return null;
	}

	static void print(ReportText.Parsed report) {
		System.out.println("Report " + report.id() + ", schema " + report.schema() + (report.schema() > ReportText.SCHEMA
				? " (newer than this reader, " + ReportText.SCHEMA + ")" : ""));
		report.head().forEach((key, value) -> System.out.println(key + ": " + value));
		System.out.println("Whole: " + (report.whole() ? "yes" : "no, the paste was cut off") + ", " + report.parts().size() + " parts ("
				+ String.join(", ", report.parts().keySet()) + ")");
		if (!report.broken().isEmpty()) System.out.println("Parts that didn't decode: " + String.join(", ", report.broken()));
		if (!report.dropped().isEmpty()) System.out.println("Left out for size: " + String.join(", ", report.dropped()));
		System.out.println("Sections: " + String.join(", ", report.sections().stream().map(s -> s.title().endsWith(")") ? s.title() : s.title() + " (" + s.lines().size() + ")").toList()));

		ReportText.Section checks = report.section("Checks");
		if (checks != null) {
			System.out.println();
			System.out.println("== Checks ==");
			checks.lines().forEach(System.out::println);
		}

		System.out.println();
		System.out.println("== Again w/ our code ==");
		ReportAgain.Result again = ReportAgain.of(report);
		if (!again.missing().isEmpty()) {
			System.out.println("Can't, parts missing: " + String.join(", ", again.missing()));
		} else if (again.session() == null) {
			again.diff().forEach(line -> System.out.println("  " + line));
		} else {
			// config.json's own names, not the enums
			com.google.gson.JsonObject money = LiveSettings.toJson(again.settings()).getAsJsonObject("money");
			System.out.println("Session " + again.session().id() + ", " + again.session().shafts() + " shafts. Sell " + money.get("sellPrice")
					+ ", gem tier " + money.get("gemTier") + ", tax " + money.get("bazaarTax") + "%, old shafts " + money.get("oldShafts")
					+ (again.settings().money().isIronman() ? ", Ironman" : ""));
			if (again.diff().isEmpty()) {
				System.out.println("  same as shown: the screens show what the data says. A wrong number is in the data (detection) or the model");
			} else {
				String made = report.head("Made");
				System.out.println("  differs from what the player saw" + (made == null ? "" : " (made w/ " + made + ")") + ":");
				again.diff().forEach(line -> System.out.println("    " + line));
				System.out.println("  same version as ours = live state (cache, threading, HUD). older = changed or fixed since");
			}
			if (!again.unpriced().isEmpty()) {
				System.out.println("  no price:");
				again.unpriced().forEach(line -> System.out.println("    " + line));
			}
		}

		for (String title : List.of("Gear", "Settings not at default", "Errors", "Game", "Versions")) {
			ReportText.Section section = report.section(title);
			if (section == null) continue;
			System.out.println();
			System.out.println("== " + title + " ==");
			section.lines().forEach(System.out::println);
		}
		for (Map.Entry<String, String> part : report.parts().entrySet()) {
			if (part.getKey().equals("patterns")) {
				System.out.println();
				System.out.println("== Pattern overrides (the numbers above used ours) ==");
				System.out.println(part.getValue());
			}
		}
	}
}
