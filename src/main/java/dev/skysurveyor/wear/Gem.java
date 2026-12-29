package dev.skysurveyor.wear;

import java.util.Locale;

import com.google.gson.annotations.SerializedName;

public enum Gem {
	@SerializedName("amethyst")
	AMETHYST("Amethyst", 0xA457E6),
	@SerializedName("ruby")
	RUBY("Ruby", 0xE8403C),
	@SerializedName("amber")
	AMBER("Amber", 0xF08A24),
	@SerializedName("topaz")
	TOPAZ("Topaz", 0xF2CF35),
	@SerializedName("jade")
	JADE("Jade", 0x45C95A),
	@SerializedName("peridot")
	PERIDOT("Peridot", 0xA4CF2C),
	@SerializedName("aquamarine")
	AQUAMARINE("Aquamarine", 0x38C7D6),
	@SerializedName("sapphire")
	SAPPHIRE("Sapphire", 0x3D7BF0),
	@SerializedName("jasper")
	JASPER("Jasper", 0xF06BC0),
	@SerializedName("opal")
	OPAL("Opal", 0xE6EEF8),
	@SerializedName("citrine")
	CITRINE("Citrine", 0xB8783A),
	@SerializedName("onyx")
	ONYX("Onyx", 0x5A5866);

	public final String text;
	public final int rgb;

	Gem(String text, int rgb) {
		this.text = text;
		this.rgb = rgb;
	}

	String id() {
		return name().toLowerCase(Locale.ROOT);
	}
}
