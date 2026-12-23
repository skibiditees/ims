package com.insmp.ims.core;

import com.insmp.ims.model.MessageFormat;
import com.insmp.ims.nation.Nation;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Shared chat logic. It does not depend on a Minecraft version.
 */
public final class ImsController {
	private static final int MAX_PENDING_ECHOES = 128;

	private final ImsState state;
	private final ImsPlatform platform;
	private final Deque<PendingEcho> pendingEchoes = new ArrayDeque<>();
	private static final long WHISPER_DEDUP_MS = 100L;
	private final Map<String, Long> handledWhispers = new HashMap<>();
	private static final String[] FAILED_WHISPER_PATTERNS = {
			"not online", "is offline", "are offline", "player not found", "unknown player",
			"no such player", "cannot message", "can't message", "cannot send", "can't send",
			"unable to send", "failed to send", "was not sent", "has not been sent",
			"whisper failed", "cannot whisper", "can't whisper", "does not exist", "doesn't exist",
			"could not find player", "could not find the player", "not accepting messages",
			"messages are disabled", "private messages are disabled", "has messages disabled",
			"is ignoring you"
	};

	public ImsController(ImsState state, ImsPlatform platform) {
		this.state = state;
		this.platform = platform;
	}

	private record PendingEcho(String targetLower, String content) {
	}

	/**
	 * Handles commands typed in vanilla chat. Returns false when Ims took over the command.
	 */
	public boolean handleOutgoingCommand(String rawCommand) {
		MessageFormat.ParsedCommand parsed = MessageFormat.parseCommand(rawCommand);
		if (parsed == null) {
			return true;
		}

		if (parsed.reply()) {
			String target = state.getLastDmPartner();
			if (target == null || target.isBlank()) {
				state.selectChannel(ImsState.NATION_CHANNEL);
				reportError(ImsState.NATION_CHANNEL, "No DM to reply to yet. Use /msg <player> <message> first.");
				platform.sendOverlay("Ims: no DM to reply to yet.");
				platform.openIms();
				return false;
			}
			sendDirect(target, parsed.message(), true);
			return false;
		}

		sendDirect(parsed.target(), parsed.message(), true);
		return false;
	}

	/**
	 * Sends a message in the channel selected in the Ims screen.
	 */
	public void sendFromUi(String rawText) {
		if (rawText == null) {
			return;
		}
		String message = rawText.trim();
		if (message.isEmpty()) {
			return;
		}
		if (message.length() > MessageFormat.MAX_MESSAGE_LENGTH) {
			reportError(state.getSelectedChannel(), "Message is too long (max " + MessageFormat.MAX_MESSAGE_LENGTH + " characters).");
			return;
		}

		String channel = state.getSelectedChannel();
		if (channel.equals(ImsState.NATION_CHANNEL)) {
			sendNation(message, false);
		} else {
			List<String> participants = state.getChannelParticipants(channel);
			if (participants.isEmpty()) {
				state.selectChannel(ImsState.NATION_CHANNEL);
				reportError(ImsState.NATION_CHANNEL, "That conversation is no longer open.");
			} else if (participants.size() == 1) {
				sendDirect(participants.get(0), message, false);
			} else {
				sendGroup(channel, participants, message, false);
			}
		}
	}

	private void sendNation(String message, boolean openScreen) {
		Nation nation = state.ownNation();
		if (nation == null) {
			state.selectChannel(ImsState.NATION_CHANNEL);
			reportError(ImsState.NATION_CHANNEL, "Nation unknown. Your [Nation] title was not found in the player list.");
			if (openScreen) {
				platform.openIms();
			}
			return;
		}

		List<String> members = state.membersForNation(nation);
		if (members.isEmpty()) {
			state.selectChannel(ImsState.NATION_CHANNEL);
			reportError(ImsState.NATION_CHANNEL, "No other " + nation.displayName() + " members are online.");
			if (openScreen) {
				platform.openIms();
			}
			return;
		}

		String wireMessage = MessageFormat.encodeNation(message);
		for (String member : members) {
			platform.sendCommand("minecraft:msg " + member + " " + wireMessage);
			addPendingEcho(member, wireMessage);
		}
		state.addNationMessage(state.getSelfName(), message, true);
		state.selectChannel(ImsState.NATION_CHANNEL);
		if (openScreen) {
			platform.openIms();
		}
	}

	private void sendDirect(String target, String rawMessage, boolean openScreen) {
		String message = rawMessage == null ? "" : rawMessage.trim();
		if (message.isEmpty()) {
			return;
		}
		if (!MessageFormat.isUsername(target)) {
			reportError(state.getSelectedChannel(), "Invalid player name: " + target);
			if (openScreen) {
				platform.openIms();
			}
			return;
		}
		if (message.length() > MessageFormat.MAX_MESSAGE_LENGTH) {
			reportError(state.getSelectedChannel(), "Message is too long (max " + MessageFormat.MAX_MESSAGE_LENGTH + " characters).");
			if (openScreen) {
				platform.openIms();
			}
			return;
		}

		String canonical = state.canonicalName(target);
		String channel = ImsState.channelForDm(canonical);
		if (!state.isOnline(canonical)) {
			reportError(channel, canonical + " is offline. Your message was not sent.");
			state.selectChannel(channel);
			if (openScreen) platform.openIms();
			return;
		}
		platform.sendCommand("minecraft:msg " + canonical + " " + message);
		addPendingEcho(canonical, message);
		state.addDirectMessage(canonical, message, true);
		state.selectChannel(ImsState.channelForDm(canonical));
		if (openScreen) {
			platform.openIms();
		}
	}

	private void sendGroup(String channel, List<String> participants, String rawMessage, boolean openScreen) {
		String message = rawMessage == null ? "" : rawMessage.trim();
		if (message.isEmpty()) {
			return;
		}
		String self = state.getSelfName();
		for (String participant : participants) {
			if (participant == null || participant.equalsIgnoreCase(self)) {
				continue;
			}
			if (!state.isOnline(participant)) {
				reportError(channel, participant + " is offline. Your message was not sent to them.");
				continue;
			}
			platform.sendCommand("minecraft:msg " + participant + " " + message);
			addPendingEcho(participant, message);
		}
		state.addChannelMessage(channel, self, message, true);
		state.selectChannel(channel);
		if (openScreen) {
			platform.openIms();
		}
	}

	/**
	 * Handles a system message received from the server. Returns false when Ims displayed it instead.
	 */
	public boolean handleIncomingGame(String rawText, boolean overlay) {
		if (overlay || rawText == null || rawText.isEmpty()) {
			return true;
		}
		String lowerText = rawText.toLowerCase(Locale.ROOT);
		if (isFailedWhisper(lowerText)) {
			String channel = state.getSelectedChannel();
			reportError(channel, rawText.replaceAll("§.", ""));
			return false;
		}

		MessageFormat.Whisper whisper = MessageFormat.parseWhisper(rawText, state.getSelfName(), state.knownNames());
		if (whisper == null) {
			return true;
		}

		long now = System.currentTimeMillis();
		pruneHandledWhispers(now);
		String signature = (whisper.outgoing() ? "out:" : "in:") + whisper.other().toLowerCase(Locale.ROOT) + "\u0000" + whisper.content();

		if (whisper.outgoing()) {
			String decoded = MessageFormat.decodeNation(whisper.content());
			if (decoded != null) {
				// Nation messages are added locally once when they are sent.
				removePendingEcho(whisper.other(), whisper.content());
				markHandled(signature, now);
				return false;
			}
			if (removePendingEcho(whisper.other(), whisper.content())) {
				// Direct messages are added locally once when they are sent.
				markHandled(signature, now);
				return false;
			}
			// Echo of a /msg command that Ims did not send itself. Still show it in Ims.
			if (alreadyHandled(signature, now)) {
				return false;
			}
			markHandled(signature, now);
			state.addDirectMessage(whisper.other(), whisper.content(), true);
			return false;
		}

		if (alreadyHandled(signature, now)) {
			return false;
		}
		markHandled(signature, now);

		String other = whisper.other();
		String decoded = MessageFormat.decodeNation(whisper.content());
		Nation ownNation = state.ownNation();
		Nation senderNation = state.nationOf(other);

		if (decoded != null && ownNation != null && senderNation == ownNation) {
			boolean notify = state.addNationMessage(other, decoded, false);
			if (notify && !state.isNotificationsMuted() && !state.isChannelMuted(ImsState.NATION_CHANNEL)) {
				platform.notify(other, decoded);
				if (state.isSoundEnabled()) {
					platform.playSound();
				}
			}
		} else {
			// Plain direct messages, or tagged messages from someone outside your nation.
			String content = decoded != null ? decoded : whisper.content();
			String groupChannel = state.findGroupChannelForSender(other);
			boolean notify;
			String channel;
			if (groupChannel != null) {
				channel = groupChannel;
				notify = state.addChannelMessage(groupChannel, other, content, false);
			} else {
				channel = ImsState.channelForDm(other);
				notify = state.addDirectMessage(other, content, false);
			}
			if (notify && !state.isNotificationsMuted() && !state.isChannelMuted(channel)) {
				platform.notify(other, content);
				if (state.isSoundEnabled()) {
					platform.playSound();
				}
			}
		}
		return false;
	}

	/**
	 * Reads the nation title from a public chat line. Public chat is never canceled.
	 */
	public void handleIncomingChat(String senderName, String messageText) {
		if (senderName == null || senderName.isBlank()) {
			return;
		}
		state.markOnline(senderName);
		// Only the server-rendered part before the sender name is a title.
		// The message body may contain text like "[Forest]" and must not change nations.
		String titlePrefix = prefixBeforeName(messageText, senderName);
		if (titlePrefix == null) {
			return;
		}
		Nation nation = Nation.findInBrackets(titlePrefix);
		if (nation != null) {
			state.updateRoster(senderName, nation);
		}
	}

	private static String prefixBeforeName(String text, String name) {
		if (text == null || name == null || name.isEmpty()) {
			return null;
		}
		int from = 0;
		while (from <= text.length() - name.length()) {
			int index = text.indexOf(name, from);
			if (index < 0) {
				return null;
			}
			int end = index + name.length();
			boolean startOk = index == 0 || !isNameChar(text.charAt(index - 1));
			boolean endOk = end == text.length() || !isNameChar(text.charAt(end));
			if (startOk && endOk) {
				return text.substring(0, index);
			}
			from = index + 1;
		}
		return null;
	}

	private static boolean isNameChar(char value) {
		return Character.isLetterOrDigit(value) || value == '_';
	}

	/**
	 * Shows an error line and plays the error sound. A repeated error is not added again.
	 */
	private void reportError(String channel, String text) {
		state.addError(channel, text);
		platform.playErrorSound();
	}

	private static boolean isFailedWhisper(String lowerText) {
		for (String pattern : FAILED_WHISPER_PATTERNS) {
			if (lowerText.contains(pattern)) {
				return true;
			}
		}
		return false;
	}

	private boolean alreadyHandled(String signature, long now) {
		Long previous = handledWhispers.get(signature);
		return previous != null && now - previous <= WHISPER_DEDUP_MS;
	}

	private void markHandled(String signature, long now) {
		handledWhispers.put(signature, now);
	}

	private void pruneHandledWhispers(long now) {
		java.util.Iterator<java.util.Map.Entry<String, Long>> iterator = handledWhispers.entrySet().iterator();
		while (iterator.hasNext()) {
			if (now - iterator.next().getValue() > WHISPER_DEDUP_MS) {
				iterator.remove();
			}
		}
	}

	private void addPendingEcho(String target, String content) {
		pendingEchoes.addLast(new PendingEcho(key(target), content));
		while (pendingEchoes.size() > MAX_PENDING_ECHOES) {
			pendingEchoes.removeFirst();
		}
	}

	private boolean removePendingEcho(String target, String content) {
		String targetLower = key(target);
		for (PendingEcho pending : pendingEchoes) {
			if (pending.targetLower().equals(targetLower) && pending.content().equals(content)) {
				pendingEchoes.remove(pending);
				return true;
			}
		}
		return false;
	}

	private static String key(String value) {
		return value == null ? "" : value.toLowerCase(Locale.ROOT);
	}
}
