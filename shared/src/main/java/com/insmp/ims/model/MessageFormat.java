package com.insmp.ims.model;

import java.util.Collection;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Parsing and formatting of Ims messages and vanilla private-message commands.
 */
public final class MessageFormat {
	public static final String TAG = "[Ims]";
	public static final String TAG_PREFIX = TAG + " ";
	public static final int MAX_MESSAGE_LENGTH = 200;

	private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_]{1,16}");

	private MessageFormat() {
	}

	public record ParsedCommand(String target, String message, boolean reply) {
	}

	public record Whisper(boolean outgoing, String other, String content) {
	}

	public static String encodeNation(String message) {
		return TAG_PREFIX + message;
	}

	/**
	 * Returns the message without the Ims tag, or null when the text has no tag.
	 */
	public static String decodeNation(String content) {
		if (content == null) {
			return null;
		}
		if (content.startsWith(TAG_PREFIX)) {
			return content.substring(TAG_PREFIX.length());
		}
		if (content.equals(TAG)) {
			return "";
		}
		return null;
	}

	public static boolean isUsername(String value) {
		return value != null && USERNAME.matcher(value).matches();
	}

	/**
	 * Parses /msg, /tell, /w, /whisper, /dm, /r and /reply. Returns null for all other commands.
	 * The input may have a leading slash.
	 */
	public static ParsedCommand parseCommand(String raw) {
		if (raw == null) {
			return null;
		}
		String value = raw.trim();
		if (value.startsWith("/")) {
			value = value.substring(1).trim();
		}
		if (value.isEmpty()) {
			return null;
		}

		int split = firstWhitespace(value);
		String name = (split < 0 ? value : value.substring(0, split)).toLowerCase(Locale.ROOT);
		int namespace = name.lastIndexOf(':');
		if (namespace >= 0) {
			name = name.substring(namespace + 1);
		}
		String rest = split < 0 ? "" : value.substring(split).trim();

		if (name.equals("msg") || name.equals("tell") || name.equals("w") || name.equals("whisper") || name.equals("dm")) {
			if (rest.isEmpty()) {
				return null;
			}
			int targetEnd = firstWhitespace(rest);
			if (targetEnd < 0) {
				return null;
			}
			String target = rest.substring(0, targetEnd);
			String message = rest.substring(targetEnd).trim();
			if (!isUsername(target) || message.isEmpty()) {
				return null;
			}
			return new ParsedCommand(target, message, false);
		}

		if (name.equals("r") || name.equals("reply")) {
			if (rest.isEmpty()) {
				return null;
			}
			return new ParsedCommand(null, rest, true);
		}

		return null;
	}

	private static int firstWhitespace(String value) {
		for (int i = 0; i < value.length(); i++) {
			if (Character.isWhitespace(value.charAt(i))) {
				return i;
			}
		}
		return -1;
	}

	/**
	 * Parses vanilla and common server whisper lines.
	 * Example: "Steve whispers to you: hello" or "You whisper to Steve: hello".
	 */
	public static Whisper parseWhisper(String text, String selfName, Collection<String> knownNames) {
		if (text == null || text.isEmpty()) {
			return null;
		}
		String value = text.trim();

		String incomingMarker = " whispers to you: ";
		int incoming = value.indexOf(incomingMarker);
		if (incoming > 0) {
			String other = extractName(value.substring(0, incoming), knownNames);
			if (other != null) {
				return new Whisper(false, other, value.substring(incoming + incomingMarker.length()).trim());
			}
		}

		String outgoingPrefix = "You whisper to ";
		if (value.startsWith(outgoingPrefix)) {
			int contentStart = value.indexOf(": ", outgoingPrefix.length());
			if (contentStart > 0) {
				String targetPart = value.substring(outgoingPrefix.length(), contentStart).trim();
				String other = extractName(targetPart, knownNames);
				if (other != null) {
					if (other.equalsIgnoreCase("yourself") && selfName != null && !selfName.isEmpty()) {
						other = selfName;
					}
					return new Whisper(true, other, value.substring(contentStart + 2).trim());
				}
			}
		}

		// Common plugin formats: "[Steve -> you]: hello" and "Steve -> you: hello"
		String arrowIncoming = " -> you";
		int arrow = value.indexOf(arrowIncoming);
		if (arrow > 0) {
			int contentStart = value.indexOf(": ", arrow);
			if (contentStart > 0) {
				String other = extractName(value.substring(0, arrow), knownNames);
				if (other != null) {
					return new Whisper(false, other, value.substring(contentStart + 2).trim());
				}
			}
		}

		// "From Steve: hello" is only accepted when Steve is an online player we know.
		if (value.startsWith("From ")) {
			int contentStart = value.indexOf(": ", 5);
			if (contentStart > 0) {
				String name = extractName(value.substring(5, contentStart), knownNames);
				if (name != null && matchesKnownName(name, knownNames)) {
					return new Whisper(false, name, value.substring(contentStart + 2).trim());
				}
			}
		}

		// "Steve whispers: hello" is also only accepted for a known online player.
		int simple = value.indexOf(" whispers: ");
		if (simple > 0) {
			String name = extractName(value.substring(0, simple), knownNames);
			if (name != null && matchesKnownName(name, knownNames)) {
				return new Whisper(false, name, value.substring(simple + " whispers: ".length()).trim());
			}
		}

		return null;
	}

	private static boolean matchesKnownName(String name, Collection<String> knownNames) {
		if (knownNames == null) {
			return false;
		}
		for (String known : knownNames) {
			if (known != null && known.equalsIgnoreCase(name)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Takes the last name-like token from a piece of text. Nation titles in front of the name are skipped.
	 */
	private static String extractName(String raw, Collection<String> knownNames) {
		if (raw == null) {
			return null;
		}
		String cleaned = raw.replaceAll("[\\u00a7.]", "").trim();
		if (cleaned.isEmpty()) {
			return null;
		}
		String[] tokens = cleaned.split("\\s+");
		for (int i = tokens.length - 1; i >= 0; i--) {
			String token = tokens[i].replaceAll("[\\[\\]()<>:,]", "");
			if (token.isEmpty()) {
				continue;
			}
			if (knownNames != null) {
				for (String known : knownNames) {
					if (known != null && known.equalsIgnoreCase(token)) {
						return known;
					}
				}
			}
			if (isUsername(token)) {
				return token;
			}
			return null;
		}
		return null;
	}
}
