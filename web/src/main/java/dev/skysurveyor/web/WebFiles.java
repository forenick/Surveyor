package dev.skysurveyor.web;

import java.util.Collection;

import org.teavm.extension.spi.resources.ResourcesPolicy;

// runs inside the compiler: the mod's data files that go into the script. upgrades.json isn't one, the page has its own copy
public final class WebFiles implements ResourcesPolicy {
	@Override
	public String[] supplyResources(Collection<? extends String> availableClassNames) {
		return new String[] {"skysurveyor/calculator.txt", "skysurveyor/ladders.txt"};
	}
}
