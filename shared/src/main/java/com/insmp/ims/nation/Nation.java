package com.insmp.ims.nation;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The nations used on INsmp. Titles are read from text in square brackets.
 */
public enum Nation {
	SAVANNA("Savanna", 0xE0A040),
	CHERRY("Cherry", 0xE58FB0),
	TAIGA("Taiga", 0x5FBF6A),
	SNOW("Snow", 0xCFE8FF),
	FOREST("Forest", 0x4A6CFF),
	MUSHROOM("Mushroom", 0x9E8B8B),
	DARK_FOREST("Dark Forest", 0x8B5A2B),
	PLAINS("Plains", 0x9CCC65),
	JUNGLE("Jungle", 0x2E8B57),
	SWAMP("Swamp", 0x4F6B3A),
	DESERT("Desert", 0xE6C36A),
	MESA("Mesa", 0xC06A3A),
	MEADOWS("Meadows", 0xB8D88A);

	private static final Pattern BRACKETS = Pattern.compile("\\[([^\\]]{1,32})\\]");

	private final String displayName;
	private final int color;

	Nation(String displayName, int color) {
		this.displayName = displayName;
		this.color = color;
	}

	public String displayName() {
		return displayName;
	}

	public int color() {
		return color;
	}

	public static Nation fromToken(String token) {
		if (token == null) {
			return null;
		}
		String cleaned = token.replaceAll("[\\u00a7.]", "").replace('\u00a0', ' ').trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
		for (Nation nation : values()) {
			if (nation.displayName.toLowerCase(Locale.ROOT).equals(cleaned)) {
				return nation;
			}
		}
		return null;
	}

	/**
	 * Finds the first known nation title in square brackets, for example "[Forest] Steve".
	 */
	public static Nation findInBrackets(String text) {
		if (text == null || text.isEmpty()) {
			return null;
		}
		Matcher matcher = BRACKETS.matcher(text);
		while (matcher.find()) {
			Nation nation = fromToken(matcher.group(1));
			if (nation != null) {
				return nation;
			}
		}
		return null;
	}
}
