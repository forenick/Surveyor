package dev.skysurveyor.calc;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.data.Patches;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.settings.MoneySettings;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

// prints what the guide would show on nicks own journal. checks nothing, it moves w/ every shaft he plays
class LearnerNickTest {
	@Test
	void printNicksNumbers() throws IOException {
		NickFiles files = NickFiles.load();
		assumeTrue(files != null, "no journal at " + NickFiles.FOLDER);
		for (StatsRange range : List.of(StatsRange.LAST_5_SESSIONS, StatsRange.SINCE_PATCH, StatsRange.ALL_TIME)) {
			YourNumbers numbers = Learner.learn(new Learner.Input(range.sessions(files.sessions(), System.currentTimeMillis()),
					e -> files.value(e, MoneySettings.DEFAULTS), e -> files.outside(e, MoneySettings.DEFAULTS), Map.of(),
					Patches.defaults().newest().startMillis(), TextPatterns.defaults()), GameData.defaults());
			System.out.println("== " + range.displayName() + ", spawn gem " + numbers.spawnGem());
			for (NumberId id : NumberId.values()) {
				YourNumbers.Num num = numbers.num(id);
				System.out.printf("  %-30s %10s  %-10s %s%n", id.displayName(), id.format(num.value()), num.source(),
						num.basis() == 0 ? "" : num.basis() + " " + num.basisText());
			}
		}
	}
}
