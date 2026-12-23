package com.insmp.ims.core;

import com.insmp.ims.model.ChatLine;
import com.insmp.ims.nation.Nation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Client-side state: who has which nation, the open conversations and their messages.
 * All methods are called on the client thread.
 */
public final class ImsState {
	public static final String NATION_CHANNEL = "nation";
	public static final String DM_PREFIX = "dm:";
	private static final int MAX_HISTORY = 500;
	public static final String[] SOUND_STYLES = {"orb", "bell", "chime", "bass"};

	private final Map<String, Nation> roster = new HashMap<>();
	private final Map<String, String> canonicalNames = new HashMap<>();
	private final Set<String> online = new HashSet<>();
	private final Set<String> refreshingOnline = new HashSet<>();
	private final Map<String, List<ChatLine>> histories = new HashMap<>();
	private final LinkedHashMap<String, List<String>> dmNames = new LinkedHashMap<>();
	private final Map<String, Integer> unread = new HashMap<>();
	private final java.util.Deque<Notification> notifications = new java.util.ArrayDeque<>();

	private String selfName = "";
	private String selectedChannel = NATION_CHANNEL;
	private String lastDmPartner;
	private boolean screenOpen;
	private boolean notificationsMuted = false;
	private boolean soundEnabled = true;
	private String soundStyle = SOUND_STYLES[0];
	private int soundVolume = 100;
	private String theme = ImsTheme.DEFAULT_ID;
	private final Set<String> pinnedChannels = new HashSet<>();
	private final Set<String> mutedChannels = new HashSet<>();
	private final Map<String, String> customNames = new HashMap<>();
	private Runnable changeListener;
	private boolean loading;

	public void resetForNewServer() {
		roster.clear();
		canonicalNames.clear();
		online.clear();
		refreshingOnline.clear();
		unread.clear();
		notifications.clear();
		selfName = "";
		selectedChannel = NATION_CHANNEL;
		lastDmPartner = null;
		screenOpen = false;
	}

	/**
	 * Clears chats, pins, names and mutes when switching to another server.
	 */
	public void clearChatsForNewServer() {
		histories.clear();
		dmNames.clear();
		unread.clear();
		lastDmPartner = null;
		selectedChannel = NATION_CHANNEL;
		pinnedChannels.clear();
		customNames.clear();
		mutedChannels.clear();
	}

	public void setChangeListener(Runnable listener) {
		changeListener = listener;
	}

	private void changed() {
		if (!loading && changeListener != null) {
			changeListener.run();
		}
	}

	public void beginLoad() {
		loading = true;
	}

	public void endLoad() {
		loading = false;
	}

	public void putConversation(String key, List<String> participants, String customName, boolean pinned) {
		if (key == null || key.isEmpty() || participants == null || participants.isEmpty()) {
			return;
		}
		dmNames.put(key, new ArrayList<>(participants));
		String channel = DM_PREFIX + key;
		if (customName != null && !customName.isBlank()) {
			customNames.put(channel, customName);
		}
		if (pinned) {
			pinnedChannels.add(key);
		}
	}

	public void putLoadedLine(String channel, ChatLine line) {
		if (channel == null || line == null) {
			return;
		}
		if (!channel.equals(NATION_CHANNEL) && !channel.startsWith(DM_PREFIX)) {
			return;
		}
		if (channel.startsWith(DM_PREFIX) && !dmNames.containsKey(stripDmPrefix(channel))) {
			return;
		}
		List<ChatLine> lines = histories.computeIfAbsent(channel, ignored -> new ArrayList<>());
		lines.add(line);
		while (lines.size() > MAX_HISTORY) {
			lines.remove(0);
		}
	}

	public LinkedHashMap<String, List<String>> dmNamesForStorage() {
		return dmNames;
	}

	public Map<String, List<ChatLine>> historiesForStorage() {
		return histories;
	}

	public String customNameFor(String channel) {
		return channel == null ? null : customNames.get(channel);
	}

	public boolean pinnedRaw(String dmKey) {
		return pinnedChannels.contains(dmKey);
	}

	public void setNotificationsMutedNoSave(boolean value) {
		notificationsMuted = value;
	}

	public void setSoundEnabledNoSave(boolean value) {
		soundEnabled = value;
	}

	public String getTheme() {
		return theme;
	}

	public void setTheme(String id) {
		String next = ImsTheme.byId(id).id();
		if (!next.equals(theme)) {
			theme = next;
			changed();
		}
	}

	public void setThemeNoSave(String id) {
		theme = ImsTheme.byId(id).id();
	}

	public void setSelfName(String name) {
		if (name != null && !name.isBlank()) {
			selfName = name;
			canonicalNames.put(key(name), name);
		}
	}

	public String getSelfName() {
		return selfName;
	}

	public void beginRosterRefresh() {
		refreshingOnline.clear();
	}

	public void addOnlinePlayer(String name, Nation nation) {
		if (name == null || name.isBlank()) {
			return;
		}
		String key = key(name);
		canonicalNames.put(key, name);
		refreshingOnline.add(key);
		if (nation != null) {
			roster.put(key, nation);
		}
	}

	public void endRosterRefresh() {
		online.clear();
		online.addAll(refreshingOnline);
	}

	public void markOnline(String name) {
		if (name == null || name.isBlank()) {
			return;
		}
		String key = key(name);
		canonicalNames.putIfAbsent(key, name);
		online.add(key);
		refreshingOnline.add(key);
	}

	public void updateRoster(String name, Nation nation) {
		if (name == null || name.isBlank() || nation == null) {
			return;
		}
		String key = key(name);
		canonicalNames.put(key, name);
		roster.put(key, nation);
	}

	public Nation nationOf(String name) {
		if (name == null) {
			return null;
		}
		return roster.get(key(name));
	}

	public Nation ownNation() {
		if (selfName.isEmpty()) {
			return null;
		}
		return roster.get(key(selfName));
	}

	public String canonicalName(String name) {
		if (name == null) {
			return "";
		}
		return canonicalNames.getOrDefault(key(name), name);
	}

	/**
	 * Canonical names of online nation members other than the local player, sorted by name.
	 */
	public List<String> membersForNation(Nation nation) {
		if (nation == null) {
			return List.of();
		}
		String selfKey = key(selfName);
		List<String> members = new ArrayList<>();
		for (String key : online) {
			if (key.equals(selfKey)) {
				continue;
			}
			if (roster.get(key) == nation) {
				members.add(canonicalNames.getOrDefault(key, key));
			}
		}
		members.sort(String.CASE_INSENSITIVE_ORDER);
		return members;
	}

	public int onlineCountForNation(Nation nation) {
		if (nation == null) {
			return 0;
		}
		int count = 0;
		boolean selfCounted = false;
		String selfKey = key(selfName);
		for (String key : online) {
			if (roster.get(key) == nation) {
				count++;
				if (key.equals(selfKey)) {
					selfCounted = true;
				}
			}
		}
		if (!selfCounted && roster.get(selfKey) == nation) {
			count++;
		}
		return count;
	}

	public Set<String> knownNames() {
		Set<String> names = new LinkedHashSet<>();
		if (!selfName.isEmpty()) {
			names.add(selfName);
		}
		for (String key : online) {
			String name = canonicalNames.get(key);
			if (name != null) {
				names.add(name);
			}
		}
		for (List<String> participants : dmNames.values()) {
			names.addAll(participants);
		}
		return names;
	}

	public static String channelForDm(String playerName) {
		return DM_PREFIX + key(playerName);
	}

	public String getSelectedChannel() {
		if (!selectedChannel.equals(NATION_CHANNEL) && !dmNames.containsKey(stripDmPrefix(selectedChannel))) {
			selectedChannel = NATION_CHANNEL;
			unread.remove(NATION_CHANNEL);
		}
		return selectedChannel;
	}

	public void selectChannel(String channel) {
		if (channel == null) {
			return;
		}
		if (!channel.equals(NATION_CHANNEL) && !dmNames.containsKey(stripDmPrefix(channel))) {
			return;
		}
		selectedChannel = channel;
		unread.remove(channel);
		if (channel.startsWith(DM_PREFIX)) {
			List<String> participants = dmNames.get(stripDmPrefix(channel));
			if (participants != null && !participants.isEmpty()) {
				lastDmPartner = participants.get(0);
			}
		}
	}

	public String getLastDmPartner() {
		return lastDmPartner;
	}

	/**
	 * Names of online players other than the local player, sorted by name.
	 */
	public List<String> onlinePlayerNames() {
		String selfKey = key(selfName);
		List<String> names = new ArrayList<>();
		for (String rosterKey : online) {
			if (rosterKey.equals(selfKey)) {
				continue;
			}
			String name = canonicalNames.get(rosterKey);
			if (name != null && !name.isBlank()) {
				names.add(name);
			}
		}
		names.sort(String.CASE_INSENSITIVE_ORDER);
		return names;
	}

	/**
	 * Opens (or creates) a direct message conversation with the given player and selects it.
	 */
	public void openDm(String playerName) {
		if (playerName == null || playerName.isBlank()) {
			return;
		}
		String canonical = canonicalName(playerName);
		String dmKey = key(canonical);
		if (!dmNames.containsKey(dmKey)) {
			dmNames.put(dmKey, new ArrayList<>(List.of(canonical)));
		}
		lastDmPartner = canonical;
		selectChannel(DM_PREFIX + dmKey);
		changed();
	}

	/**
	 * Opens (or creates) a group conversation with the given players and selects it.
	 */
	public void openGroup(List<String> playerNames) {
		if (playerNames == null || playerNames.isEmpty()) {
			return;
		}
		List<String> canonicals = new ArrayList<>();
		for (String name : playerNames) {
			if (name == null || name.isBlank()) {
				continue;
			}
			String canonical = canonicalName(name);
			if (canonicals.stream().noneMatch(existing -> key(existing).equals(key(canonical)))) {
				canonicals.add(canonical);
			}
		}
		if (canonicals.isEmpty()) {
			return;
		}
		if (canonicals.size() == 1) {
			openDm(canonicals.get(0));
			return;
		}
		canonicals.sort(String.CASE_INSENSITIVE_ORDER);
		String key = canonicals.stream().map(n -> key(n)).reduce((a, b) -> a + "," + b).orElse("");
		if (!dmNames.containsKey(key)) {
			dmNames.put(key, new ArrayList<>(canonicals));
		}
		lastDmPartner = canonicals.get(0);
		selectChannel(DM_PREFIX + key);
		changed();
	}

	public void clearHistory(String channel) {
		if (channel == null) {
			return;
		}
		histories.remove(channel);
		unread.remove(channel);
		changed();
	}

	/**
	 * Title shown for a conversation: custom name, nation name, or participant names.
	 */
	public String channelTitle(String channel) {
		if (channel == null) {
			return "";
		}
		String custom = customNames.get(channel);
		if (custom != null && !custom.isBlank()) {
			return custom;
		}
		if (channel.equals(NATION_CHANNEL)) {
			Nation nation = ownNation();
			return nation == null ? "Nation" : nation.displayName();
		}
		List<String> participants = dmNames.get(stripDmPrefix(channel));
		if (participants == null || participants.isEmpty()) {
			return "?";
		}
		if (participants.size() == 1) {
			return participants.get(0);
		}
		if (participants.size() == 2) {
			return participants.get(0) + " and " + participants.get(1);
		}
		StringBuilder builder = new StringBuilder();
		for (int i = 0; i < participants.size(); i++) {
			if (i > 0) {
				builder.append(i == participants.size() - 1 ? " and " : ", ");
			}
			builder.append(participants.get(i));
		}
		return builder.toString();
	}

	public void renameChannel(String channel, String name) {
		if (channel == null) {
			return;
		}
		String trimmed = name == null ? "" : name.trim();
		if (trimmed.length() > 32) {
			trimmed = trimmed.substring(0, 32);
		}
		if (trimmed.isEmpty()) {
			customNames.remove(channel);
		} else {
			customNames.put(channel, trimmed);
		}
		changed();
	}

	public void deleteChannel(String channel) {
		if (channel == null || !channel.startsWith(DM_PREFIX)) {
			return;
		}
		String key = stripDmPrefix(channel);
		dmNames.remove(key);
		histories.remove(channel);
		unread.remove(channel);
		pinnedChannels.remove(key);
		customNames.remove(channel);
		if (selectedChannel.equals(channel)) {
			selectedChannel = NATION_CHANNEL;
		}
		if (lastDmPartner != null && key(lastDmPartner).equals(key)) {
			lastDmPartner = null;
		}
		changed();
	}

	public ChatLine lastMessage(String channel) {
		List<ChatLine> lines = histories.get(channel);
		if (lines == null || lines.isEmpty()) {
			return null;
		}
		return lines.get(lines.size() - 1);
	}

	public boolean isPinned(String channel) {
		if (channel == null) {
			return false;
		}
		return pinnedChannels.contains(stripDmPrefix(channel));
	}

	public void setPinned(String channel, boolean pinned) {
		if (channel == null) {
			return;
		}
		String key = stripDmPrefix(channel);
		if (pinned) {
			pinnedChannels.add(key);
		} else {
			pinnedChannels.remove(key);
		}
		changed();
	}

	public void togglePinned(String channel) {
		setPinned(channel, !isPinned(channel));
	}

	public boolean isNotificationsMuted() {
		return notificationsMuted;
	}

	public void setNotificationsMuted(boolean value) {
		notificationsMuted = value;
		changed();
	}

	public boolean isSoundEnabled() {
		return soundEnabled;
	}

	public void setSoundEnabled(boolean value) {
		soundEnabled = value;
		changed();
	}

	public static String normalizeSoundStyle(String id) {
		if (id != null) {
			for (String style : SOUND_STYLES) {
				if (style.equals(id)) {
					return style;
				}
			}
		}
		return SOUND_STYLES[0];
	}

	public static String soundStyleName(String id) {
		return switch (normalizeSoundStyle(id)) {
			case "bell" -> "Bell";
			case "chime" -> "Chime";
			case "bass" -> "Bass";
			default -> "Orb";
		};
	}

	public static String nextSoundStyle(String id) {
		String current = normalizeSoundStyle(id);
		for (int i = 0; i < SOUND_STYLES.length; i++) {
			if (SOUND_STYLES[i].equals(current)) {
				return SOUND_STYLES[(i + 1) % SOUND_STYLES.length];
			}
		}
		return SOUND_STYLES[0];
	}

	public String getSoundStyle() {
		return soundStyle;
	}

	public void setSoundStyle(String id) {
		String next = normalizeSoundStyle(id);
		if (!next.equals(soundStyle)) {
			soundStyle = next;
			changed();
		}
	}

	public void setSoundStyleNoSave(String id) {
		soundStyle = normalizeSoundStyle(id);
	}

	public int getSoundVolume() {
		return soundVolume;
	}

	public void setSoundVolume(int value) {
		int next = Math.max(0, Math.min(100, value));
		if (next != soundVolume) {
			soundVolume = next;
			changed();
		}
	}

	public void setSoundVolumeNoSave(int value) {
		soundVolume = Math.max(0, Math.min(100, value));
	}

	public boolean isChannelMuted(String channel) {
		return channel != null && mutedChannels.contains(channel);
	}

	public void setChannelMuted(String channel, boolean muted) {
		if (channel == null) {
			return;
		}
		if (muted) {
			mutedChannels.add(channel);
		} else {
			mutedChannels.remove(channel);
		}
		changed();
	}

	public void toggleChannelMuted(String channel) {
		setChannelMuted(channel, !isChannelMuted(channel));
	}

	public void setChannelMutedNoSave(String channel, boolean muted) {
		if (channel == null) {
			return;
		}
		if (muted) {
			mutedChannels.add(channel);
		} else {
			mutedChannels.remove(channel);
		}
	}

	public Set<String> mutedChannelsForStorage() {
		return mutedChannels;
	}

	/**
	 * Changes the members of a group conversation. Moves history, custom name and pin
	 * to the new channel key and returns the channel that holds the group now.
	 */
	public String updateGroupMembers(String channel, List<String> playerNames) {
		if (channel == null || !channel.startsWith(DM_PREFIX) || playerNames == null) {
			return channel;
		}
		String oldKey = stripDmPrefix(channel);
		if (!dmNames.containsKey(oldKey)) {
			return channel;
		}
		List<String> members = new ArrayList<>();
		for (String name : playerNames) {
			if (name == null || name.isBlank()) {
				continue;
			}
			String canonical = canonicalName(name.trim());
			if (members.stream().noneMatch(existing -> key(existing).equals(key(canonical)))) {
				members.add(canonical);
			}
		}
		if (members.isEmpty()) {
			return channel;
		}
		members.sort(String.CASE_INSENSITIVE_ORDER);
		String newKey = members.stream().map(ImsState::key).reduce((a, b) -> a + "," + b).orElse("");
		String newChannel = DM_PREFIX + newKey;
		if (newKey.equals(oldKey)) {
			dmNames.put(oldKey, new ArrayList<>(members));
			changed();
			return channel;
		}
		if (dmNames.containsKey(newKey)) {
			List<String> existing = dmNames.get(newKey);
			if (existing != null && existing.size() < members.size()) {
				members = new ArrayList<>(existing);
				newKey = members.stream().map(ImsState::key).reduce((a, b) -> a + "," + b).orElse("");
				newChannel = DM_PREFIX + newKey;
			}
		}
		List<ChatLine> moved = histories.remove(channel);
		if (moved != null) {
			List<ChatLine> target = histories.computeIfAbsent(newChannel, ignored -> new ArrayList<>());
			target.addAll(moved);
			if (target.size() > MAX_HISTORY) {
				target.subList(0, target.size() - MAX_HISTORY).clear();
			}
		}
		String custom = customNames.remove(channel);
		if (custom != null && !customNames.containsKey(newChannel)) {
			customNames.put(newChannel, custom);
		}
		if (pinnedChannels.remove(oldKey)) {
			pinnedChannels.add(newKey);
		}
		Integer oldUnread = unread.remove(channel);
		if (oldUnread != null) {
			unread.merge(newChannel, oldUnread, Integer::sum);
		}
		dmNames.remove(oldKey);
		if (!dmNames.containsKey(newKey)) {
			dmNames.put(newKey, new ArrayList<>(members));
		}
		if (selectedChannel.equals(channel)) {
			selectedChannel = newChannel;
			unread.remove(newChannel);
		}
		changed();
		return newChannel;
	}

	/**
	 * All known players for the New chat list, including offline contacts.
	 */
	public List<String> allPlayerNames() {
		Set<String> unique = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
		for (String rosterKey : online) {
			String name = canonicalNames.get(rosterKey);
			if (name != null && !name.isBlank() && !name.equalsIgnoreCase(selfName)) {
				unique.add(name);
			}
		}
		for (List<String> participants : dmNames.values()) {
			for (String participant : participants) {
				if (participant != null && !participant.isBlank() && !participant.equalsIgnoreCase(selfName)) {
					unique.add(participant);
				}
			}
		}
		return new ArrayList<>(unique);
	}

	public boolean isOnline(String name) {
		if (name == null || name.isBlank()) {
			return false;
		}
		return online.contains(key(name));
	}

	public String getDmName(String channel) {
		if (channel == null || !channel.startsWith(DM_PREFIX)) {
			return null;
		}
		List<String> participants = dmNames.get(stripDmPrefix(channel));
		if (participants == null || participants.size() != 1) {
			return null;
		}
		return participants.get(0);
	}

	/**
	 * Participants of a direct or group conversation. Empty for unknown channels.
	 */
	public List<String> getChannelParticipants(String channel) {
		if (channel == null || !channel.startsWith(DM_PREFIX)) {
			return List.of();
		}
		List<String> participants = dmNames.get(stripDmPrefix(channel));
		return participants == null ? List.of() : new ArrayList<>(participants);
	}

	/**
	 * Finds an existing group conversation that contains the given sender.
	 */
	public String findGroupChannelForSender(String sender) {
		if (sender == null || sender.isBlank()) {
			return null;
		}
		String senderKey = key(sender);
		for (Map.Entry<String, List<String>> entry : dmNames.entrySet()) {
			if (entry.getValue().size() < 2) {
				continue;
			}
			for (String participant : entry.getValue()) {
				if (key(participant).equals(senderKey)) {
					return DM_PREFIX + entry.getKey();
				}
			}
		}
		return null;
	}

	/**
	 * DM channel keys ordered from the oldest to the most recent conversation.
	 */
	public List<String> getDmChannels() {
		List<String> channels = new ArrayList<>();
		for (String key : dmNames.keySet()) {
			channels.add(DM_PREFIX + key);
		}
		channels.sort((a, b) -> {
			int pinnedOrder = Boolean.compare(isPinned(b), isPinned(a));
			if (pinnedOrder != 0) return pinnedOrder;
			int unreadOrder = Boolean.compare(unread(b) > 0, unread(a) > 0);
			if (unreadOrder != 0) return unreadOrder;
			ChatLine aLast = lastMessage(a);
			ChatLine bLast = lastMessage(b);
			return Long.compare(bLast == null ? 0 : bLast.timestamp(), aLast == null ? 0 : aLast.timestamp());
		});
		return channels;
	}

	public String lastMessageSnippet(String channel) {
		List<ChatLine> lines = histories.get(channel);
		if (lines == null || lines.isEmpty()) {
			return "";
		}
		String text = lines.get(lines.size() - 1).text().replace('\n', ' ');
		return text.length() > 24 ? text.substring(0, 23) + "..." : text;
	}

	/**
	 * Adds a nation chat line. Returns true when the player should get an overlay notification.
	 */
	public boolean addNationMessage(String sender, String text, boolean mine) {
		String shownSender = mine ? (selfName.isEmpty() ? "You" : selfName) : canonicalName(sender);
		return addLine(NATION_CHANNEL, ChatLine.LineKind.NATION, shownSender, text, mine);
	}

	/**
	 * Adds a direct message line and moves that conversation to the top of the DM list.
	 */
	public boolean addDirectMessage(String other, String text, boolean mine) {
		String canonical = canonicalName(other);
		String dmKey = key(canonical);
		List<String> existing = dmNames.get(dmKey);
		if (existing != null && !existing.isEmpty()) {
			canonical = existing.get(0);
		}
		dmNames.remove(dmKey);
		dmNames.put(dmKey, new ArrayList<>(List.of(canonical)));
		lastDmPartner = canonical;
		String channel = DM_PREFIX + dmKey;
		String shownSender = mine ? (selfName.isEmpty() ? "You" : selfName) : canonical;
		return addLine(channel, ChatLine.LineKind.DM, shownSender, text, mine);
	}

	/**
	 * Adds a message to an existing direct or group conversation.
	 */
	public boolean addChannelMessage(String channel, String sender, String text, boolean mine) {
		if (channel == null || !channel.startsWith(DM_PREFIX)) {
			channel = DM_PREFIX + key(sender == null ? "" : sender);
		}
		String shownSender = mine ? (selfName.isEmpty() ? "You" : selfName) : canonicalName(sender);
		return addLine(channel, ChatLine.LineKind.DM, shownSender, text, mine);
	}

	public void addSystem(String channel, String text) {
		if (channel == null || (!channel.equals(NATION_CHANNEL) && !dmNames.containsKey(stripDmPrefix(channel)))) {
			channel = NATION_CHANNEL;
		}
		addLine(channel, ChatLine.LineKind.SYSTEM, "", text, false);
	}

	/**
	 * Adds an error line. A repeated error with no new line after it is not added again.
	 */
	public void addError(String channel, String text) {
		if (channel == null || (!channel.equals(NATION_CHANNEL) && !dmNames.containsKey(stripDmPrefix(channel)))) {
			channel = NATION_CHANNEL;
		}
		String message = text == null ? "Something went wrong." : text;
		List<ChatLine> lines = histories.get(channel);
		if (lines != null && !lines.isEmpty()) {
			ChatLine last = lines.get(lines.size() - 1);
			if (last.kind() == ChatLine.LineKind.ERROR && last.text().equals(message)) {
				return;
			}
		}
		addLine(channel, ChatLine.LineKind.ERROR, "", message, false);
	}

	/**
	 * Removes one error line from a chat. Used by the dismiss button on error cards.
	 */
	public void dismissError(String channel, ChatLine line) {
		if (channel == null || line == null) {
			return;
		}
		List<ChatLine> lines = histories.get(channel);
		if (lines != null && lines.remove(line)) {
			changed();
		}
	}

	private boolean addLine(String channel, ChatLine.LineKind kind, String sender, String text, boolean mine) {
		List<ChatLine> lines = histories.computeIfAbsent(channel, ignored -> new ArrayList<>());
		lines.add(new ChatLine(System.currentTimeMillis(), kind, sender, text == null ? "" : text, mine));
		if (lines.size() > MAX_HISTORY) {
			lines.subList(0, lines.size() - MAX_HISTORY).clear();
		}

		boolean watching = screenOpen && channel.equals(selectedChannel);
		changed();
		if (kind != ChatLine.LineKind.SYSTEM && !mine && !watching) {
			unread.merge(channel, 1, Integer::sum);
			return true;
		}
		return false;
	}

	public List<ChatLine> messages(String channel) {
		List<ChatLine> lines = histories.get(channel);
		return lines == null ? Collections.emptyList() : Collections.unmodifiableList(lines);
	}

	public int unread(String channel) {
		return unread.getOrDefault(channel, 0);
	}

	public int totalUnread() {
		int total = 0;
		for (int value : unread.values()) {
			total += value;
		}
		return total;
	}

	public boolean isScreenOpen() {
		return screenOpen;
	}

	public void setScreenOpen(boolean open) {
		screenOpen = open;
		if (open) {
			unread.remove(getSelectedChannel());
		}
	}

	/**
	 * A short-lived notification shown when a message arrives while the Ims screen is closed.
	 */
	public record Notification(String sender, String message, long created, long expiry) {
	}

	public void addNotification(String sender, String message) {
		long now = System.currentTimeMillis();
		notifications.addLast(new Notification(sender == null ? "" : sender, message == null ? "" : message, now, now + 4000L));
		while (notifications.size() > 5) {
			notifications.removeFirst();
		}
	}

	public List<Notification> notifications() {
		return new ArrayList<>(notifications);
	}

	public void pruneNotifications() {
		long now = System.currentTimeMillis();
		while (!notifications.isEmpty() && notifications.peekFirst().expiry() < now) {
			notifications.removeFirst();
		}
	}

	private static String stripDmPrefix(String channel) {
		return channel.startsWith(DM_PREFIX) ? channel.substring(DM_PREFIX.length()) : channel;
	}

	private static String key(String name) {
		return name.toLowerCase(Locale.ROOT);
	}
}
