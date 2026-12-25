package com.insmp.ims.core;

import com.insmp.ims.model.ChatLine;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Saves and loads chats and messages as a small text file in the game config folder.
 */
public final class ImsStorage {
	private static final String HEADER = "ims-chats-v1";

	private ImsStorage() {
	}

	public static void load(Path file, ImsState state) {
		if (file == null) {
			return;
		}
		loadMerged(List.of(file), state);
	}

	/**
	 * Loads one or more chat files into the state as one chat history. Messages from all
	 * files are combined, sorted by time and added only once. Settings come from the last file.
	 */
	public static void loadMerged(List<Path> files, ImsState state) {
		List<String[]> lines = new ArrayList<>();
		for (Path file : files) {
			read(file, lines);
		}
		state.beginLoad();
		try {
			for (String[] parts : lines) {
				if (parts[0].equals("S") && parts.length >= 3) {
					state.setNotificationsMutedNoSave("1".equals(parts[1]));
					state.setSoundEnabledNoSave("1".equals(parts[2]));
					if (parts.length >= 4) {
						state.setThemeNoSave(parts[3]);
					}
					if (parts.length >= 5) {
						state.setSoundStyleNoSave(parts[4]);
					}
					if (parts.length >= 6) {
						try {
							state.setSoundVolumeNoSave(Integer.parseInt(parts[5]));
						} catch (NumberFormatException ignored) {
						}
					}
				} else if (parts[0].equals("T") && parts.length >= 2) {
					state.setChannelMutedNoSave(parts[1], true);
				} else if (parts[0].equals("C") && parts.length >= 4) {
					List<String> participants = new ArrayList<>();
					for (int i = 4; i < parts.length; i++) {
						if (!parts[i].isEmpty()) {
							participants.add(parts[i]);
						}
					}
					state.putConversation(parts[1], participants, parts[2], "1".equals(parts[3]));
				}
			}
			List<Message> messages = new ArrayList<>();
			for (String[] parts : lines) {
				if (parts[0].equals("M") && parts.length >= 6) {
					long timestamp;
					try {
						timestamp = Long.parseLong(parts[2]);
					} catch (NumberFormatException e) {
						timestamp = System.currentTimeMillis();
					}
					ChatLine.LineKind kind;
					try {
						kind = ChatLine.LineKind.valueOf(parts[3]);
					} catch (IllegalArgumentException e) {
						kind = ChatLine.LineKind.DM;
					}
					String text = parts.length >= 7 ? parts[6] : "";
					messages.add(new Message(parts[1], new ChatLine(timestamp, kind, parts[5], text, "1".equals(parts[4]))));
				}
			}
			messages.sort((a, b) -> Long.compare(a.line().timestamp(), b.line().timestamp()));
			java.util.Set<String> seen = new java.util.HashSet<>();
			for (Message message : messages) {
				ChatLine line = message.line();
				String id = message.channel() + "\t" + line.timestamp() + "\t" + line.kind() + "\t" + line.mine() + "\t" + line.sender() + "\t" + line.text();
				if (!seen.add(id)) {
					continue;
				}
				state.putLoadedLine(message.channel(), line);
			}
		} finally {
			state.endLoad();
		}
	}

	private record Message(String channel, ChatLine line) {
	}

	private static void read(Path file, List<String[]> out) {
		if (file == null || !Files.isRegularFile(file)) {
			return;
		}
		try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			String header = reader.readLine();
			if (!HEADER.equals(header)) {
				return;
			}
			String line;
			while ((line = reader.readLine()) != null) {
				if (line.isEmpty()) {
					continue;
				}
				String[] parts = line.split("\t", -1);
				for (int i = 0; i < parts.length; i++) {
					parts[i] = unescape(parts[i]);
				}
				out.add(parts);
			}
		} catch (IOException | RuntimeException ignored) {
			// Keep the lines read so far.
		}
	}

	public static void save(Path file, ImsState state) {
		if (file == null) {
			return;
		}
		try {
			Path parent = file.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			Path temp = file.resolveSibling(file.getFileName() + ".tmp");
			try (BufferedWriter writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
				writer.write(HEADER);
				writer.newLine();
				writer.write(line("S", state.isNotificationsMuted() ? "1" : "0", state.isSoundEnabled() ? "1" : "0", state.getTheme(), state.getSoundStyle(), String.valueOf(state.getSoundVolume())));
				writer.newLine();
				for (String channel : state.mutedChannelsForStorage()) {
					writer.write(line("T", channel));
					writer.newLine();
				}
				for (Map.Entry<String, List<String>> entry : state.dmNamesForStorage().entrySet()) {
					String key = entry.getKey();
					String channel = ImsState.DM_PREFIX + key;
					List<String> fields = new ArrayList<>();
					fields.add("C");
					fields.add(key);
					String custom = state.customNameFor(channel);
					fields.add(custom == null ? "" : custom);
					fields.add(state.pinnedRaw(key) ? "1" : "0");
					fields.addAll(entry.getValue());
					writer.write(line(fields.toArray(new String[0])));
					writer.newLine();
				}
				for (Map.Entry<String, List<ChatLine>> entry : state.historiesForStorage().entrySet()) {
					for (ChatLine chatLine : entry.getValue()) {
						writer.write(line(
								"M",
								entry.getKey(),
								String.valueOf(chatLine.timestamp()),
								chatLine.kind().name(),
								chatLine.mine() ? "1" : "0",
								chatLine.sender(),
								chatLine.text()));
						writer.newLine();
					}
				}
			}
			Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException ignored) {
			// Saving is best effort and must never break chat.
		}
	}

	private static String line(String... fields) {
		StringBuilder builder = new StringBuilder();
		for (int i = 0; i < fields.length; i++) {
			if (i > 0) {
				builder.append('\t');
			}
			builder.append(escape(fields[i]));
		}
		return builder.toString();
	}

	private static String escape(String value) {
		if (value == null) {
			return "";
		}
		StringBuilder builder = new StringBuilder(value.length());
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			switch (c) {
				case '\\' -> builder.append("\\\\");
				case '\t' -> builder.append("\\t");
				case '\n' -> builder.append("\\n");
				case '\r' -> builder.append("\\r");
				default -> builder.append(c);
			}
		}
		return builder.toString();
	}

	private static String unescape(String value) {
		if (value == null || value.indexOf('\\') < 0) {
			return value == null ? "" : value;
		}
		StringBuilder builder = new StringBuilder(value.length());
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			if (c == '\\' && i + 1 < value.length()) {
				char next = value.charAt(++i);
				switch (next) {
					case '\\' -> builder.append('\\');
					case 't' -> builder.append('\t');
					case 'n' -> builder.append('\n');
					case 'r' -> builder.append('\r');
					default -> builder.append(next);
				}
			} else {
				builder.append(c);
			}
		}
		return builder.toString();
	}
}
