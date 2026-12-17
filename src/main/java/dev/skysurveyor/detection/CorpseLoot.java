package dev.skysurveyor.detection;

import java.util.List;

public record CorpseLoot(String type, boolean bonusDrop, List<ItemCount> items, long powder) {
}
