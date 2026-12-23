package com.insmp.ims.client;

import com.insmp.ims.core.ImsController;
import com.insmp.ims.core.ImsState;
import com.insmp.ims.core.ImsTheme;
import com.insmp.ims.model.ChatLine;
import com.insmp.ims.model.MessageFormat;
import com.insmp.ims.nation.Nation;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.resources.SkinManager;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Ims chat screen for Minecraft 1.21.11.
 */
public final class ImsScreen extends Screen {
	private int PANEL_BG = 0xCC000000;
	private int SIDEBAR_BG = 0x99000000;
	private int HEADER_BG = 0x66000000;
	private int BORDER = 0x40FFFFFF;
	private int SELECTED_BG = 0x40FFFFFF;
	private int HOVER_BG = 0x20FFFFFF;
	private int TEXT = 0xFFFFFFFF;
	private int MUTED = 0xFFAAAAAA;
	private int SYSTEM = 0xFFBBBBBB;
	private int UNREAD = 0xFFFF5555;
	private int ACCENT = 0xFFFFFFFF;

	private final ImsController controller;
	private final ImsState state;
	private EditBox input;
	private EditBox searchBox;
	private EditBox dmSearchBox;
	private Button sendButton;
	private int panelX;
	private int panelY;
	private int panelWidth;
	private int panelHeight;
	private int sidebarWidth;
	private int scrollOffset;
	private String lastChannel = "";
	private int lastHistorySize = -1;
	private boolean newChatOpen;
	private int newChatScroll;
	private final Set<String> newChatSelected = new HashSet<>();
	private boolean settingsOpen;
	private boolean themesOpen;
	private int themeScroll;
	private String searchText = "";
	private String dmSearchText = "";
	private boolean draggingPanel;
	private int dragOffsetX;
	private int dragOffsetY;
	private boolean resizingPanel;
	private int resizeStartW;
	private int resizeStartH;
	private int resizeStartX;
	private int resizeStartY;
	private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
	private String chatMenuChannel;
	private String pinAnimationChannel;
	private long pinAnimationStart;
	private String renameDialogChannel;
	private EditBox renameBox;
	private String confirmDeleteChannel;
	private float messageScroll;
	private float messageScrollTarget;
	private int messageMaxScroll;
	private long lastMessageScrollNanos;
	private int newChatScrollTarget;
	private float newChatScrollExact;
	private long lastNewChatScrollNanos;
	private int feedFilter;
	private String replyName;
	private String replyText;
	private ChatLine unreadMarkerLine;
	private String membersChannel;
	private EditBox addMemberBox;
	private boolean draggingVolume;

	public ImsScreen(ImsController controller) {
		super(Component.literal("Ims"));
		this.controller = controller;
		this.state = ImsClient.state();
		applyAppearance();
	}

	private void applyAppearance() {
		PANEL_BG = 0xCC000000; SIDEBAR_BG = 0x99000000; HEADER_BG = 0x66000000;
		BORDER = 0x40FFFFFF; SELECTED_BG = 0x40FFFFFF; HOVER_BG = 0x20FFFFFF;
		TEXT = 0xFFFFFFFF; MUTED = 0xFFAAAAAA; SYSTEM = 0xFFBBBBBB; UNREAD = 0xFFFF5555; ACCENT = 0xFFFFFFFF;
		String themeId = state.getTheme();
		if (themeId.equals("light")) {
			PANEL_BG = 0xF2EAE4D8; SIDEBAR_BG = 0xFFE0D7C9; HEADER_BG = 0xFFD2C7B6;
			BORDER = 0x80584E42; SELECTED_BG = 0x405B89B5; HOVER_BG = 0x203D668A;
			TEXT = 0xFF20272E; MUTED = 0xFF5E6871; SYSTEM = 0xFF515B64; ACCENT = 0xFF315F8C;
		} else if (themeId.equals("midnight")) {
			PANEL_BG = 0xF2131A2A; SIDEBAR_BG = 0xF20D1422; HEADER_BG = 0xFF1D2A42;
			BORDER = 0x80536D9A; SELECTED_BG = 0x405A7CAB; HOVER_BG = 0x205A7CAB;
			TEXT = 0xFFE9F0FF; MUTED = 0xFF9FB0CA; SYSTEM = 0xFFC2CEE0; ACCENT = 0xFF8BB8FF;
		} else if (themeId.equals("forest")) {
			PANEL_BG = 0xF2132019; SIDEBAR_BG = 0xF20D1912; HEADER_BG = 0xFF203327;
			BORDER = 0x80587B60; SELECTED_BG = 0x405D8F65; HOVER_BG = 0x203A6142;
			TEXT = 0xFFEAF5E9; MUTED = 0xFFA6B9A8; SYSTEM = 0xFFC5D7C7; ACCENT = 0xFF9AD5A1;
		} else {
			ImsTheme.Theme theme = ImsTheme.byId(themeId);
			if (theme.hasTint()) {
				int tint = theme.tint();
				ACCENT = 0xFF000000 | tint;
				BORDER = 0xA0000000 | tint;
				SELECTED_BG = 0x50000000 | tint;
				HOVER_BG = 0x28000000 | tint;
				HEADER_BG = blendColor(0xFF101010, tint, 0.28f);
				PANEL_BG = withAlpha(blendColor(0xFF101010, tint, 0.10f), 0xE6);
				SIDEBAR_BG = withAlpha(blendColor(0xFF080808, tint, 0.08f), 0xF0);
			}
		}
	}

	private static int withAlpha(int color, int alpha) {
		return (color & 0x00FFFFFF) | (alpha << 24);
	}

	private int blendColor(int base, int tint, float amount) {
		int r = (int) (((base >> 16) & 255) * (1 - amount) + ((tint >> 16) & 255) * amount);
		int g = (int) (((base >> 8) & 255) * (1 - amount) + ((tint >> 8) & 255) * amount);
		int b = (int) ((base & 255) * (1 - amount) + (tint & 255) * amount);
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	private int settingsSurfaceColor() {
		return PANEL_BG;
	}

	private void toggleSettings() {
		settingsOpen = !settingsOpen;
		themesOpen = false;
		newChatOpen = false;
		chatMenuChannel = null;
		confirmDeleteChannel = null;
		if (renameDialogChannel != null) {
			renameDialogChannel = null;
			if (renameBox != null) renameBox.setValue("");
		}
		if (membersChannel != null) {
			membersChannel = null;
			if (addMemberBox != null) addMemberBox.setValue("");
		}
		syncWidgetVisibility();
		updateHint();
	}

	private void syncWidgetVisibility() {
		if (input != null) { input.visible = !settingsOpen; input.active = !settingsOpen; }
		if (searchBox != null) { searchBox.visible = !settingsOpen && !newChatOpen; searchBox.active = searchBox.visible; }
		if (dmSearchBox != null) { dmSearchBox.visible = !settingsOpen && newChatOpen; dmSearchBox.active = dmSearchBox.visible; }
		if (renameBox != null) { renameBox.visible = renameDialogChannel != null && !settingsOpen; renameBox.active = renameBox.visible; }
		if (addMemberBox != null) { addMemberBox.visible = membersChannel != null && !settingsOpen; addMemberBox.active = addMemberBox.visible; }
		if (sendButton != null) sendButton.visible = !settingsOpen;
	}

	@Override
	protected void init() {
		String startChannel = state.getSelectedChannel();
		int startUnread = state.unread(startChannel);
		state.setScreenOpen(true);
		panelWidth = Math.min(360, width - 20);
		panelHeight = Math.min(220, height - 20);
		panelX = (width - panelWidth) / 2;
		panelY = (height - panelHeight) / 2;
		sidebarWidth = Math.min(142, Math.max(104, panelWidth / 4));

		int chatLeft = panelX + sidebarWidth + 10;
		int chatRight = panelX + panelWidth - 10;
		int inputY = panelY + panelHeight - 28;
		int sendWidth = 46;

		input = new EditBox(font, chatLeft, inputY, chatRight - chatLeft - sendWidth - 4, 18, Component.literal("Message"));
		input.setMaxLength(240);
		input.setResponder(value -> updateHint());
		addRenderableWidget(input);

		searchBox = new EditBox(font, chatLeft, searchBoxY(), chatRight - chatLeft, 16, Component.literal("Message"));
		searchBox.setHint(Component.literal("Search messages").withStyle(style -> style.withColor(MUTED)));
		searchBox.setResponder(value -> searchText = value.trim().toLowerCase());
		addRenderableWidget(searchBox);

		dmSearchBox = new EditBox(font, newChatX() + 4, newChatY() + 18, newChatW() - 8, 14, Component.literal("Search DMs"));
		dmSearchBox.setMaxLength(32);
		dmSearchBox.setHint(Component.literal("Search players").withStyle(style -> style.withColor(MUTED)));
		dmSearchBox.setResponder(value -> { dmSearchText = value.trim().toLowerCase(); resetNewChatScroll(); });
		dmSearchBox.visible = false;
		dmSearchBox.active = false;
		addRenderableWidget(dmSearchBox);

		renameBox = new EditBox(font, 0, 0, 100, 16, Component.literal("Chat name"));
		renameBox.setMaxLength(32);
		renameBox.setHint(Component.literal("Chat name").withStyle(style -> style.withColor(MUTED)));
		renameBox.visible = false;
		renameBox.active = false;
		addRenderableWidget(renameBox);

		addMemberBox = new EditBox(font, 0, 0, 100, 16, Component.literal("Player name"));
		addMemberBox.setMaxLength(16);
		addMemberBox.setHint(Component.literal("Add player").withStyle(style -> style.withColor(MUTED)));
		addMemberBox.visible = false;
		addMemberBox.active = false;
		addRenderableWidget(addMemberBox);

		sendButton = Button.builder(Component.literal("Send"), button -> submit())
				.bounds(chatRight - sendWidth, inputY, sendWidth, 20)
				.build();
		addRenderableWidget(sendButton);

		updateHint();
		resetMessageScroll();
		lastChannel = state.getSelectedChannel();
		lastHistorySize = state.messages(lastChannel).size();
		updateUnreadMarker(startChannel, startUnread);
		setFocused(input);
	}

	private int searchBoxY() {
		return panelY + 41;
	}

	private int chatTop() {
		return panelY + 60;
	}

	private int chatBottom() {
		return panelY + panelHeight - (replyName != null ? 50 : 36);
	}

	private void resetMessageScroll() {
		scrollOffset = 0;
		messageScroll = 0f;
		messageScrollTarget = 0f;
		lastMessageScrollNanos = 0L;
	}

	private void resetNewChatScroll() {
		newChatScroll = 0;
		newChatScrollTarget = 0;
		newChatScrollExact = 0f;
		lastNewChatScrollNanos = 0L;
	}

	private void openNewChatPicker() {
		newChatOpen = true;
		resetNewChatScroll();
		newChatSelected.clear();
		chatMenuChannel = null;
		confirmDeleteChannel = null;
		if (renameDialogChannel != null) {
			renameDialogChannel = null;
			if (renameBox != null) renameBox.setValue("");
		}
		updateHint();
		if (dmSearchBox != null) {
			dmSearchBox.setValue("");
			dmSearchBox.visible = true;
			dmSearchBox.active = true;
			setFocused(dmSearchBox);
		}
	}

	private void closeNewChatPicker() {
		newChatOpen = false;
		resetNewChatScroll();
		newChatSelected.clear();
		chatMenuChannel = null;
		syncWidgetVisibility();
		if (input != null && !settingsOpen) {
			setFocused(input);
		}
	}

	private void toggleNewChatPicker() {
		if (newChatOpen) {
			closeNewChatPicker();
		} else {
			openNewChatPicker();
		}
	}

	private void updateHint() {
		if (input == null) {
			return;
		}
		String hint = replyName != null ? "Reply to " + replyName : inputHint();
		input.setHint(Component.literal(hint).withStyle(style -> style.withColor(MUTED)));
	}

	private void clearReply() {
		replyName = null;
		replyText = null;
		updateHint();
	}

	private void updateUnreadMarker(String channel, int unreadCount) {
		unreadMarkerLine = null;
		if (channel == null || unreadCount <= 0) {
			return;
		}
		List<ChatLine> lines = state.messages(channel);
		int index = Math.max(0, lines.size() - unreadCount);
		if (index < lines.size()) {
			unreadMarkerLine = lines.get(index);
		}
	}

	private String inputHint() {
		String channel = state.getSelectedChannel();
		if (channel.equals(ImsState.NATION_CHANNEL)) {
			Nation nation = state.ownNation();
			return nation == null ? "Message nation" : "Message " + nation.displayName();
		}
		List<String> participants = state.getChannelParticipants(channel);
		if (participants.isEmpty()) {
			return "Message player";
		}
		return "Message " + state.channelTitle(channel);
	}

	private void submit() {
		if (input == null) {
			return;
		}
		String text = input.getValue().trim();
		if (text.isEmpty()) {
			return;
		}
		String outgoing = replyName != null
				? "> " + replyName + ": " + (replyText == null ? "" : replyText) + " — " + text
				: text;
		controller.sendFromUi(outgoing);
		input.setValue("");
		clearReply();
		resetMessageScroll();
		lastChannel = state.getSelectedChannel();
		lastHistorySize = state.messages(lastChannel).size();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (membersChannel != null) {
			if (key == InputConstants.KEY_ESCAPE) {
				closeMembersDialog();
				return true;
			}
			if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
				addMemberFromBox();
				return true;
			}
			return super.keyPressed(event);
		}
		if (renameDialogChannel != null) {
			if (key == InputConstants.KEY_ESCAPE) {
				closeRenameDialog();
				return true;
			}
			if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
				saveRenameDialog();
				return true;
			}
			return super.keyPressed(event);
		}
		if (confirmDeleteChannel != null) {
			if (key == InputConstants.KEY_ESCAPE) {
				confirmDeleteChannel = null;
				return true;
			}
			return super.keyPressed(event);
		}
		if (key == InputConstants.KEY_ESCAPE) {
			if (chatMenuChannel != null) {
				chatMenuChannel = null;
				return true;
			}
			if (newChatOpen) {
				closeNewChatPicker();
				return true;
			}
			if (themesOpen) {
				themesOpen = false;
				return true;
			}
			if (settingsOpen) {
				toggleSettings();
				return true;
			}
			return super.keyPressed(event);
		}
		if (key == InputConstants.KEY_TAB && !settingsOpen && !newChatOpen) {
			switchToNextChat();
			return true;
		}
		if (settingsOpen) return super.keyPressed(event);
		if (newChatOpen) return super.keyPressed(event);
		if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
			submit();
			return true;
		}
		return super.keyPressed(event);
	}

	private void selectChannel(String channel) {
		int unreadBefore = state.unread(channel);
		state.selectChannel(channel);
		updateUnreadMarker(channel, unreadBefore);
		resetMessageScroll();
		clearReply();
		lastChannel = state.getSelectedChannel();
		lastHistorySize = state.messages(lastChannel).size();
		chatMenuChannel = null;
		confirmDeleteChannel = null;
		if (renameDialogChannel != null) {
			closeRenameDialog();
		}
		if (membersChannel != null) {
			closeMembersDialog();
		}
		updateHint();
	}

	private void switchToNextChat() {
		List<String> order = new ArrayList<>();
		order.add(ImsState.NATION_CHANNEL);
		List<String> dms = state.getDmChannels();
		for (int i = dms.size() - 1; i >= 0; i--) {
			order.add(dms.get(i));
		}
		int current = order.indexOf(state.getSelectedChannel());
		selectChannel(order.get((current + 1) % order.size()));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		// Called before Screen.render draws widgets, so the input box and Send button stay on top.
		graphics.fill(0, 0, width, height, 0x40000000);
		renderPanel(graphics, mouseX, mouseY);
	}

	@Override
	public void tick() {
		super.tick();
		int chatLeft = panelX + sidebarWidth + 10;
		int chatRight = panelX + panelWidth - 10;
		int inputY = panelY + panelHeight - 28;
		int sendWidth = 46;
		if (input != null) {
			input.setX(chatLeft);
			input.setY(inputY);
			input.setWidth(chatRight - chatLeft - sendWidth - 4);
			input.visible = !settingsOpen;
			input.active = !settingsOpen;
		}
		if (searchBox != null) {
			searchBox.setX(chatLeft);
			searchBox.setY(searchBoxY());
			searchBox.setWidth(chatRight - chatLeft);
			searchBox.visible = !newChatOpen && !settingsOpen;
			searchBox.active = !newChatOpen && !settingsOpen;
		}
		if (dmSearchBox != null) {
			dmSearchBox.setX(newChatX() + 4);
			dmSearchBox.setY(newChatY() + 18);
			dmSearchBox.setWidth(newChatW() - 8);
			dmSearchBox.visible = newChatOpen && !settingsOpen;
			dmSearchBox.active = newChatOpen && !settingsOpen;
		}
		if (sendButton != null) {
			sendButton.setX(chatRight - sendWidth);
			sendButton.setY(inputY);
			sendButton.visible = !settingsOpen;
		}
		if (renameBox != null) {
			int[] b = renameDialogRect();
			renameBox.setX(b[0] + 10);
			renameBox.setY(b[1] + 22);
			renameBox.setWidth(b[2] - 20);
			renameBox.visible = renameDialogChannel != null && !settingsOpen;
			renameBox.active = renameBox.visible;
		}
		if (addMemberBox != null) {
			int[] box = membersBoxRect();
			addMemberBox.setX(box[0]);
			addMemberBox.setY(box[1]);
			addMemberBox.setWidth(box[2]);
			addMemberBox.visible = membersChannel != null && !settingsOpen;
			addMemberBox.active = addMemberBox.visible;
		}
		String channel = state.getSelectedChannel();
		int size = state.messages(channel).size();
		if (!channel.equals(lastChannel)) {
			lastChannel = channel;
			resetMessageScroll();
			lastHistorySize = size;
			updateHint();
		} else if (size != lastHistorySize) {
			lastHistorySize = size;
			if (messageScrollTarget > 0 || messageScroll > 0) {
				resetMessageScroll();
			}
		}
	}

	private int newChatX() {
		return panelX + sidebarWidth + 10;
	}

	private int newChatY() {
		return panelY + 48;
	}

	private int newChatW() {
		int chatRight = panelX + panelWidth - 10;
		return chatRight - newChatX();
	}

	private int newChatH() {
		int bottom = panelY + panelHeight - 36;
		return bottom - newChatY();
	}

	private boolean handleNewChatClick(double mouseX, double mouseY) {
		int x = newChatX();
		int y = newChatY();
		int w = newChatW();
		int h = newChatH();
		if (!isInside(mouseX, mouseY, x, y, w, h)) {
			return false;
		}
		int rowH = 14;
		List<String> players = filteredPlayerNames();
		int listTop = y + 36;
		int visible = Math.max(1, (h - 54) / rowH);
		int maxScroll = Math.max(0, players.size() - visible);
		newChatScrollTarget = Math.max(0, Math.min(newChatScrollTarget, maxScroll));
		newChatScroll = Math.max(0, Math.min(newChatScroll, maxScroll));
		int start = newChatScroll;
		for (int i = 0; i < visible && start + i < players.size(); i++) {
			int ry = listTop + i * rowH;
			if (isInside(mouseX, mouseY, x + 2, ry, w - 4, rowH)) {
				String name = players.get(start + i);
				if (newChatSelected.contains(name)) {
					newChatSelected.remove(name);
				} else {
					newChatSelected.add(name);
				}
				return true;
			}
		}
		int createY = y + h - 16;
		if (isInside(mouseX, mouseY, x + 2, createY, w - 4, 14) && !newChatSelected.isEmpty()) {
			if (newChatSelected.size() == 1) {
				state.openDm(new ArrayList<>(newChatSelected).get(0));
			} else {
				state.openGroup(new ArrayList<>(newChatSelected));
			}
			closeNewChatPicker();
			selectChannel(state.getSelectedChannel());
			return true;
		}
		return true;
	}

	private void renderNewChatDropdown(GuiGraphics graphics, int mouseX, int mouseY) {
		if (!newChatOpen) {
			return;
		}
		int x = newChatX();
		int y = newChatY();
		int w = newChatW();
		int h = newChatH();
		int x2 = x + w;
		int y2 = y + h;
		graphics.fill(x, y, x2, y2, SIDEBAR_BG);
		graphics.drawString(font, Component.literal("New chat").withStyle(style -> style.withBold(true).withColor(ACCENT)), x + 2, y + 4, ACCENT, false);
		int listTop = y + 36;
		int rowH = 14;
		List<String> players = filteredPlayerNames();
		int visible = Math.max(1, (h - 54) / rowH);
		int maxScroll = Math.max(0, players.size() - visible);
		animateNewChatScroll(maxScroll);
		int start = newChatScroll;
		if (players.isEmpty()) {
			graphics.drawString(font, Component.literal("No other players online").withStyle(style -> style.withColor(MUTED)), x + 6, listTop, MUTED, false);
			return;
		}
		for (int i = 0; i < visible && start + i < players.size(); i++) {
			int ry = listTop + i * rowH;
			String name = players.get(start + i);
			boolean hovered = isInside(mouseX, mouseY, x + 2, ry, w - 4, rowH);
			if (hovered) {
				graphics.fill(x + 2, ry, x + w - 2, ry + rowH, HOVER_BG);
			}
			boolean selected = newChatSelected.contains(name);
			graphics.fill(x + 4, ry + 3, x + 14, ry + 13, selected ? 0xFFFFFFFF : 0x40FFFFFF);
			if (selected) {
				graphics.drawString(font, Component.literal("x").withStyle(style -> style.withColor(0xFF000000)), x + 6, ry + 3, 0xFF000000, false);
			}
			try {
				SkinManager skinManager = Minecraft.getInstance().getSkinManager();
				PlayerSkin skin = skinManager.createLookup(new GameProfile(null, name), false).get();
				PlayerFaceRenderer.draw(graphics, skin, x + 18, ry + 1, 12);
			} catch (Exception ignored) {
			}
			graphics.drawString(font, Component.literal(name).withStyle(style -> style.withColor(TEXT)), x + 32, ry + 3, TEXT, false);
			int dotColor = state.isOnline(name) ? 0xFF55FF55 : 0xFF888888;
			graphics.fill(x + w - 8, ry + 5, x + w - 2, ry + 11, dotColor);
		}
		int createY = y + h - 16;
		int createColor = newChatSelected.isEmpty() ? MUTED : ACCENT;
		graphics.fill(x + 2, createY, x + w - 2, createY + 14, newChatSelected.isEmpty() ? 0x20FFFFFF : 0x40FFFFFF);
		String createLabel = newChatSelected.size() > 1 ? "Create group (" + newChatSelected.size() + ")" : "Create chat";
		graphics.drawString(font, Component.literal(createLabel).withStyle(style -> style.withColor(createColor)), x + 6, createY + 3, createColor, false);
		if (maxScroll > 0) {
			String hint = (start + 1) + "-" + Math.min(players.size(), start + visible) + "/" + players.size();
			graphics.drawString(font, Component.literal(hint).withStyle(style -> style.withColor(MUTED)), x + w - 2 - font.width(hint), y + 4, MUTED, false);
		}
	}

	private void animateNewChatScroll(int maxScroll) {
		newChatScrollTarget = Math.max(0, Math.min(newChatScrollTarget, maxScroll));
		long now = System.nanoTime();
		float dt = lastNewChatScrollNanos == 0L ? 0.016f : Math.min(0.1f, (now - lastNewChatScrollNanos) / 1_000_000_000f);
		lastNewChatScrollNanos = now;
		float diff = newChatScrollTarget - newChatScrollExact;
		if (Math.abs(diff) < 0.02f) {
			newChatScrollExact = newChatScrollTarget;
		} else {
			newChatScrollExact += diff * (1f - (float) Math.exp(-dt / 0.06f));
		}
		newChatScroll = Math.max(0, Math.min(Math.round(newChatScrollExact), maxScroll));
	}

	private void renderPanel(GuiGraphics graphics, int mouseX, int mouseY) {
		int x1 = panelX + panelWidth;
		int y1 = panelY + panelHeight;

		graphics.fill(panelX, panelY, x1, y1, PANEL_BG);
		if (!settingsOpen) graphics.fill(panelX, panelY, panelX + sidebarWidth, y1, SIDEBAR_BG);
		graphics.fill(panelX, panelY, x1, panelY + 26, HEADER_BG);
		graphics.fill(panelX, panelY, x1, panelY + 1, BORDER);
		graphics.fill(panelX, y1 - 1, x1, y1, BORDER);
		graphics.fill(panelX, panelY, panelX + 1, y1, BORDER);
		graphics.fill(x1 - 1, panelY, x1, y1, BORDER);
		if (!settingsOpen) graphics.fill(panelX + sidebarWidth, panelY, panelX + sidebarWidth + 1, y1, BORDER);

		graphics.drawString(font, Component.literal("Ims").withStyle(style -> style.withBold(true).withColor(ACCENT)), panelX + 10, panelY + 8, ACCENT, false);
		int titleX = settingsOpen ? panelX + 48 : panelX + sidebarWidth + 10;
		String header = fitText(settingsOpen ? "Settings" : headerText(), Math.max(0, x1 - (settingsOpen ? 70 : 32) - titleX));
		graphics.drawString(font, Component.literal(header).withStyle(style -> style.withColor(TEXT)), titleX, panelY + 8, TEXT, false);
		if (!settingsOpen && !newChatOpen && scrollOffset > 0) {
			int hintSpace = Math.max(0, x1 - 36 - titleX - font.width(header) - 8);
			String scrollHint = fitText("Scroll for older messages", hintSpace);
			if (!scrollHint.isEmpty()) {
				graphics.drawString(font, Component.literal(scrollHint).withStyle(style -> style.withColor(MUTED)), x1 - 34 - font.width(scrollHint), panelY + 8, MUTED, false);
			}
		}
		if (settingsOpen) {
			graphics.fill(panelX + 1, panelY + 26, x1 - 1, y1 - 1, settingsSurfaceColor());
			renderSettingsPanel(graphics, mouseX, mouseY);
			int bx = panelX + panelWidth - 62;
			graphics.fill(bx, panelY + 4, bx + 54, panelY + 22, SELECTED_BG);
			graphics.fill(bx, panelY + 4, bx + 54, panelY + 5, BORDER);
			graphics.fill(bx, panelY + 21, bx + 54, panelY + 22, BORDER);
			String back = "Back";
			graphics.drawString(font, Component.literal(back).withStyle(style -> style.withColor(ACCENT)), bx + (54 - font.width(back)) / 2, panelY + 9, ACCENT, false);
			return;
		}
		int gx = x1 - 30;
		boolean gearHovered = isInside(mouseX, mouseY, gx, panelY + 4, 20, 18);
		if (gearHovered) {
			graphics.fill(gx, panelY + 4, gx + 20, panelY + 22, HOVER_BG);
		}
		drawGear(graphics, gx + 2, panelY + 5, ACCENT, gearHovered ? 0xFF333333 : PANEL_BG);

		renderSidebar(graphics, mouseX, mouseY);
		if (newChatOpen) {
			renderNewChatDropdown(graphics, mouseX, mouseY);
		} else {
			renderMessages(graphics, mouseX, mouseY);
		}
		renderFilterTabs(graphics, mouseX, mouseY);
		renderReplyBar(graphics, mouseX, mouseY);
		graphics.fill(panelX + panelWidth - 12, panelY + panelHeight - 12, panelX + panelWidth, panelY + panelHeight, 0x80FFFFFF);
		if (chatMenuChannel != null) {
			renderChatMenu(graphics, mouseX, mouseY);
		}
		if (confirmDeleteChannel != null) {
			renderConfirmDelete(graphics, mouseX, mouseY);
		}
		if (renameDialogChannel != null) {
			renderRenameDialog(graphics, mouseX, mouseY);
		}
		if (membersChannel != null) {
			renderMembersDialog(graphics, mouseX, mouseY);
		}
	}

	private String headerText() {
		String channel = state.getSelectedChannel();
		if (channel.equals(ImsState.NATION_CHANNEL)) {
			Nation nation = state.ownNation();
			if (nation == null) {
				return "Nation: unknown title";
			}
			return nation.displayName();
		}
		return state.channelTitle(channel);
	}

	private void renderSidebar(GuiGraphics graphics, int mouseX, int mouseY) {
		int rowX = panelX + 6;
		int rowWidth = sidebarWidth - 12;
		int rowY = panelY + 36;
		int rowHeight = 32;

		if (feedFilter != 1) {
			boolean nationSelected = state.getSelectedChannel().equals(ImsState.NATION_CHANNEL);
			boolean nationHovered = isInside(mouseX, mouseY, rowX, rowY, rowWidth, rowHeight);
			if (nationSelected) {
				graphics.fill(rowX, rowY, rowX + rowWidth, rowY + rowHeight, SELECTED_BG);
			} else if (nationHovered) {
				graphics.fill(rowX, rowY, rowX + rowWidth, rowY + rowHeight, HOVER_BG);
			}
			Nation nation = state.ownNation();
			int nationColor = nation == null ? MUTED : (0xFF000000 | nation.color());
			String nationLabel = nation == null ? "Nation" : nation.displayName();
			graphics.drawString(font, Component.literal(nationLabel).withStyle(style -> style.withColor(nationColor)), rowX + 6, rowY + 7, nationColor, false);
			int unread = state.unread(ImsState.NATION_CHANNEL);
			int badgeW = 0;
			if (unread > 0) {
				badgeW = drawBadge(graphics, rowX + rowWidth - 6, rowY + 11, unread);
			}
			if (state.isChannelMuted(ImsState.NATION_CHANNEL)) {
				String mutedLabel = "Muted";
				int mx = rowX + rowWidth - 6 - badgeW - (badgeW > 0 ? 2 : 0) - font.width(mutedLabel);
				if (mx > rowX + 6 + font.width(nationLabel) + 2) {
					graphics.drawString(font, Component.literal(mutedLabel).withStyle(style -> style.withColor(MUTED)), mx, rowY + 12, MUTED, false);
				}
			}
			graphics.fill(rowX + 2, rowY + rowHeight + 3, rowX + rowWidth - 2, rowY + rowHeight + 4, BORDER);
			rowY += rowHeight + 8;
		}
		int plusX = rowX + rowWidth - 14;
		boolean plusHovered = isInside(mouseX, mouseY, plusX - 2, rowY - 3, 16, 15);
		graphics.fill(plusX, rowY - 2, plusX + 12, rowY + 10, plusHovered || newChatOpen ? SELECTED_BG : HOVER_BG);
		graphics.drawString(font, Component.literal("Chats").withStyle(style -> style.withColor(MUTED)), rowX + 2, rowY, MUTED, false);
		String toggle = newChatOpen ? "-" : "+";
		graphics.drawString(font, Component.literal(toggle).withStyle(style -> style.withColor(ACCENT)), plusX + (12 - font.width(toggle)) / 2, rowY - 1, ACCENT, false);
		rowY += 12;

		List<String> dmChannels = displayedDmChannels();
		for (String channel : dmChannels) {
			int[] rect = dmRowRect(channel);
			if (rect == null) {
				continue;
			}
			rowY = rect[1];
			List<String> participants = state.getChannelParticipants(channel);
			if (participants.isEmpty()) {
				continue;
			}
			String name = state.channelTitle(channel);
			boolean selected = state.getSelectedChannel().equals(channel);
			boolean hovered = isInside(mouseX, mouseY, rowX, rowY, rowWidth, rowHeight);
			if (selected) {
				graphics.fill(rowX, rowY, rowX + rowWidth, rowY + rowHeight, SELECTED_BG);
			} else if (hovered) {
				graphics.fill(rowX, rowY, rowX + rowWidth, rowY + rowHeight, HOVER_BG);
			}
			if (state.isPinned(channel)) {
				graphics.fill(rowX, rowY, rowX + 2, rowY + rowHeight, ACCENT);
			}
			int headX = rowX + 6;
			int heads = Math.min(participants.size(), 3);
			for (int h = 0; h < heads; h++) {
				try {
					SkinManager skinManager = Minecraft.getInstance().getSkinManager();
					PlayerSkin skin = skinManager.createLookup(new GameProfile(null, participants.get(h)), false).get();
					PlayerFaceRenderer.draw(graphics, skin, headX, rowY + 5, 12);
				} catch (Exception ignored) {
				}
				headX += 14;
			}
			if (participants.size() > heads) {
				String count = "+" + (participants.size() - heads);
				graphics.drawString(font, Component.literal(count).withStyle(style -> style.withColor(MUTED)), headX, rowY + 7, MUTED, false);
				headX += font.width(count) + 2;
			}
			int dotsX = rowX + rowWidth - 16;
			int[] pinArea = pinRect(rowX, rowY, rowWidth);
			int pinX = pinArea[0];
			int badgeW = 0;
			int dmUnread = state.unread(channel);
			if (dmUnread > 0) {
				badgeW = drawBadge(graphics, pinX - 2, rowY + 4, dmUnread);
			}
			int titleRight = pinX - 2 - (badgeW > 0 ? badgeW + 2 : 0);
			String shownName = fitText(name, titleRight - (headX + 2));
			graphics.drawString(font, Component.literal(shownName).withStyle(style -> style.withColor(TEXT)), headX + 2, rowY + 4, TEXT, false);
			String snippet = state.lastMessageSnippet(channel);
			int snippetRight = rowX + rowWidth - 4;
			if (state.isChannelMuted(channel)) {
				String mutedLabel = "Muted";
				int mx = snippetRight - font.width(mutedLabel);
				if (mx > rowX + 6 + 10) {
					graphics.drawString(font, Component.literal(mutedLabel).withStyle(style -> style.withColor(MUTED)), mx, rowY + 17, MUTED, false);
					snippetRight = mx - 3;
				}
			}
			if (!snippet.isEmpty()) {
				graphics.drawString(font, Component.literal(fitText(snippet, Math.max(0, snippetRight - (rowX + 6)))).withStyle(style -> style.withColor(MUTED)), rowX + 6, rowY + 17, MUTED, false);
			}
			boolean dotsHovered = isInside(mouseX, mouseY, dotsRect(rowX, rowY, rowWidth));
			boolean menuOpen = channel.equals(chatMenuChannel);
			if (dotsHovered || menuOpen) {
				graphics.fill(dotsX, rowY + 4, dotsX + 16, rowY + 17, HOVER_BG);
			}
			int dotsColor = dotsHovered || menuOpen ? ACCENT : MUTED;
			graphics.drawString(font, Component.literal("...").withStyle(style -> style.withColor(dotsColor)), dotsX + (16 - font.width("...")) / 2, rowY + 6, dotsColor, false);
			boolean pinHovered = isInside(mouseX, mouseY, pinArea);
			if (pinHovered) {
				graphics.fill(pinArea[0] - 1, pinArea[1] - 1, pinArea[0] + pinArea[2] + 1, pinArea[1] + pinArea[3] + 1, HOVER_BG);
			}
			drawPinIcon(graphics, pinX, pinArea[1], state.isPinned(channel), channel.equals(pinAnimationChannel) ? pinAnimationStart : 0L);
		}
	}

	private int dmRowsTop() {
		return panelY + 36 + (feedFilter == 1 ? 0 : 32 + 8) + 12;
	}

	private List<String> displayedDmChannels() {
		List<String> dmChannels = state.getDmChannels();
		int rowHeight = 32;
		int maxRows = Math.max(0, (panelY + panelHeight - dmRowsTop() - 24) / rowHeight);
		List<String> shown = new ArrayList<>();
		for (int i = 0; i < Math.min(dmChannels.size(), maxRows); i++) {
			shown.add(dmChannels.get(i));
		}
		return shown;
	}

	private int[] dmRowRect(String channel) {
		int index = displayedDmChannels().indexOf(channel);
		if (index < 0) {
			return null;
		}
		return new int[]{panelX + 6, dmRowsTop() + index * 32, sidebarWidth - 12, 32};
	}

	private static int[] dotsRect(int rowX, int rowY, int rowWidth) {
		return new int[]{rowX + rowWidth - 16, rowY + 4, 16, 13};
	}

	private static int[] pinRect(int rowX, int rowY, int rowWidth) {
		return new int[]{rowX + rowWidth - 27, rowY + 6, 10, 10};
	}

	private int drawBadge(GuiGraphics graphics, int rightX, int y, int count) {
		String label = count > 99 ? "99+" : String.valueOf(count);
		int w = font.width(label) + 6;
		int x = rightX - w;
		graphics.fill(x, y, x + w, y + 10, UNREAD);
		graphics.drawString(font, Component.literal(label).withStyle(style -> style.withColor(0xFFFFFFFF)), x + 3, y + 1, 0xFFFFFFFF, false);
		return w;
	}

	private static final int MENU_WIDTH = 112;

	private int[] chatMenuRect(String channel) {
		int[] row = dmRowRect(channel);
		if (row == null) {
			return null;
		}
		int x = row[0] + row[2] - MENU_WIDTH;
		int h = chatMenuLabels(channel).length * 14 + 4;
		int y = row[1] + row[3] + 2;
		if (y + h > panelY + panelHeight - 12) {
			y = row[1] - h - 2;
		}
		if (y < panelY + 28) {
			y = panelY + 28;
		}
		return new int[]{x, y, MENU_WIDTH, h};
	}

	private String[] chatMenuLabels(String channel) {
		String mute = state.isChannelMuted(channel) ? "Unmute chat" : "Mute chat";
		if (state.getChannelParticipants(channel).size() > 1) {
			return new String[]{state.isPinned(channel) ? "Unpin chat" : "Pin chat", "Clear conversation", "Rename chat", "Members", mute, "Delete chat"};
		}
		return new String[]{state.isPinned(channel) ? "Unpin chat" : "Pin chat", "Clear conversation", mute, "Delete chat"};
	}

	private int[] chatMenuItemRect(String channel, int index) {
		int[] r = chatMenuRect(channel);
		if (r == null) {
			return new int[]{0, 0, 0, 0};
		}
		return new int[]{r[0] + 2, r[1] + 2 + index * 14, r[2] - 4, 13};
	}

	private void renderChatMenu(GuiGraphics graphics, int mouseX, int mouseY) {
		int[] r = chatMenuRect(chatMenuChannel);
		if (r == null) {
			chatMenuChannel = null;
			return;
		}
		graphics.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], 0xF0000000 | (PANEL_BG & 0xFFFFFF));
		String[] labels = chatMenuLabels(chatMenuChannel);
		for (int i = 0; i < labels.length; i++) {
			int[] item = chatMenuItemRect(chatMenuChannel, i);
			if (isInside(mouseX, mouseY, item)) {
				graphics.fill(item[0], item[1], item[0] + item[2], item[1] + item[3], HOVER_BG);
			}
			int color = labels[i].equals("Delete chat") ? UNREAD : TEXT;
			graphics.drawString(font, Component.literal(labels[i]).withStyle(style -> style.withColor(color)), item[0] + 4, item[1] + 3, color, false);
		}
	}

	private int[] confirmBoxRect() {
		int w = Math.min(190, panelWidth - 24);
		int h = 66;
		return new int[]{panelX + (panelWidth - w) / 2, panelY + (panelHeight - h) / 2, w, h};
	}

	private int[] confirmDeleteRect() {
		int[] b = confirmBoxRect();
		return new int[]{b[0] + 14, b[1] + b[3] - 24, (b[2] - 36) / 2, 16};
	}

	private int[] confirmCancelRect() {
		int[] b = confirmBoxRect();
		int bw = (b[2] - 36) / 2;
		return new int[]{b[0] + 22 + bw, b[1] + b[3] - 24, bw, 16};
	}

	private void renderConfirmDelete(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0x99000000);
		int[] b = confirmBoxRect();
		graphics.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], PANEL_BG);
		String title = "Delete " + state.channelTitle(confirmDeleteChannel) + "?";
		String fittedTitle = fitBoldText(title, b[2] - 20);
		graphics.drawString(font, Component.literal(fittedTitle).withStyle(style -> style.withBold(true).withColor(TEXT)), b[0] + 10, b[1] + 8, TEXT, false);
		graphics.drawString(font, Component.literal("Messages will be removed.").withStyle(style -> style.withColor(MUTED)), b[0] + 10, b[1] + 22, MUTED, false);
		int[] del = confirmDeleteRect();
		int[] cancel = confirmCancelRect();
		if (isInside(mouseX, mouseY, del)) {
			graphics.fill(del[0], del[1], del[0] + del[2], del[1] + del[3], SELECTED_BG);
		} else {
			graphics.fill(del[0], del[1], del[0] + del[2], del[1] + del[3], HOVER_BG);
		}
		graphics.drawString(font, Component.literal("Delete").withStyle(style -> style.withColor(UNREAD)), del[0] + (del[2] - font.width("Delete")) / 2, del[1] + 4, UNREAD, false);
		if (isInside(mouseX, mouseY, cancel)) {
			graphics.fill(cancel[0], cancel[1], cancel[0] + cancel[2], cancel[1] + cancel[3], SELECTED_BG);
		} else {
			graphics.fill(cancel[0], cancel[1], cancel[0] + cancel[2], cancel[1] + cancel[3], HOVER_BG);
		}
		graphics.drawString(font, Component.literal("Cancel").withStyle(style -> style.withColor(ACCENT)), cancel[0] + (cancel[2] - font.width("Cancel")) / 2, cancel[1] + 4, ACCENT, false);
	}

	private static boolean isInside(double mouseX, double mouseY, int[] rect) {
		return isInside(mouseX, mouseY, rect[0], rect[1], rect[2], rect[3]);
	}

	private static final class WrappedLine {
		final ChatLine line;
		final FormattedCharSequence text;
		final boolean first;
		final boolean divider;

		WrappedLine(ChatLine line, FormattedCharSequence text, boolean first) {
			this(line, text, first, false);
		}

		WrappedLine(ChatLine line, FormattedCharSequence text, boolean first, boolean divider) {
			this.line = line;
			this.text = text;
			this.first = first;
			this.divider = divider;
		}
	}

	private List<WrappedLine> wrappedMessages(String channel, int textWidth) {
		List<WrappedLine> wrapped = new ArrayList<>();
		for (ChatLine line : state.messages(channel)) {
			if (!searchText.isEmpty() && !line.text().toLowerCase().contains(searchText) && !line.sender().toLowerCase().contains(searchText)) {
				continue;
			}
			if (line == unreadMarkerLine) {
				wrapped.add(new WrappedLine(null, null, false, true));
			}
			// Keep a small margin on the right free for the copy button.
			int reserved = line.kind() == ChatLine.LineKind.SYSTEM ? 14 : (line.kind() == ChatLine.LineKind.ERROR ? 20 : 28);
			int wrapWidth = Math.max(20, textWidth - reserved);
			List<FormattedCharSequence> parts = font.split(lineComponent(line), wrapWidth);
			for (int i = 0; i < parts.size(); i++) {
				wrapped.add(new WrappedLine(line, parts.get(i), i == 0));
			}
		}
		return wrapped;
	}

	private void animateMessageScroll() {
		long now = System.nanoTime();
		float dt = lastMessageScrollNanos == 0L ? 0.016f : Math.min(0.1f, (now - lastMessageScrollNanos) / 1_000_000_000f);
		lastMessageScrollNanos = now;
		float diff = messageScrollTarget - messageScroll;
		if (Math.abs(diff) < 0.01f) {
			messageScroll = messageScrollTarget;
		} else {
			messageScroll += diff * (1f - (float) Math.exp(-dt / 0.06f));
		}
		scrollOffset = Math.max(0, Math.round(messageScroll));
	}

	private void renderMessages(GuiGraphics graphics, int mouseX, int mouseY) {
		String channel = state.getSelectedChannel();
		int chatLeft = panelX + sidebarWidth + 10;
		int chatRight = panelX + panelWidth - 10;
		int top = chatTop();
		int bottom = chatBottom();
		int textWidth = chatRight - chatLeft;

		if (feedFilter == 1 && channel.equals(ImsState.NATION_CHANNEL)) {
			graphics.drawString(font, Component.literal("Select a chat on the left.").withStyle(style -> style.withColor(MUTED)), chatLeft, bottom - 14, MUTED, false);
			messageMaxScroll = 0;
			resetMessageScroll();
			return;
		}
		List<WrappedLine> wrapped = wrappedMessages(channel, textWidth);
		if (wrapped.isEmpty()) {
			String empty = channel.equals(ImsState.NATION_CHANNEL)
					? "No nation messages yet. Press Enter to send."
					: "No messages yet. Press Enter to send.";
			graphics.drawString(font, Component.literal(empty).withStyle(style -> style.withColor(MUTED)), chatLeft, bottom - 14, MUTED, false);
			messageMaxScroll = 0;
			resetMessageScroll();
			return;
		}

		int lineHeight = font.lineHeight + 2;
		int maxLines = Math.max(1, (bottom - top) / lineHeight);
		messageMaxScroll = Math.max(0, wrapped.size() - maxLines);
		messageScrollTarget = Math.max(0, Math.min(messageScrollTarget, messageMaxScroll));
		animateMessageScroll();
		int scroll = Math.max(0, Math.min(scrollOffset, messageMaxScroll));
		scrollOffset = scroll;
		int end = wrapped.size() - scroll;
		int start = Math.max(0, end - maxLines);

		int y = top;
		for (int i = start; i < end; i++) {
			WrappedLine wl = wrapped.get(i);
			if (wl.divider) {
				String label = "New messages";
				int lw = font.width(label);
				int lx = chatLeft + (chatRight - chatLeft - lw) / 2;
				int lineY = y + font.lineHeight / 2;
				graphics.fill(chatLeft, lineY, lx - 4, lineY + 1, UNREAD);
				graphics.fill(lx + lw + 4, lineY, chatRight, lineY + 1, UNREAD);
				graphics.drawString(font, Component.literal(label).withStyle(style -> style.withColor(UNREAD)), lx, y, UNREAD, false);
				y += lineHeight;
				continue;
			}
			int x = (wl.line.kind() == ChatLine.LineKind.SYSTEM) ? chatLeft : (wl.line.kind() == ChatLine.LineKind.ERROR ? chatLeft + 6 : chatLeft + 14);
			if (wl.line.kind() == ChatLine.LineKind.ERROR) {
				// One card for the whole error message, with no lines between wrapped rows.
				boolean firstRow = i == start || !sameError(wrapped.get(i - 1).line, wl.line);
				boolean lastRow = i == end - 1 || !sameError(wrapped.get(i + 1).line, wl.line);
				int cardTop = firstRow ? y - 2 : y;
				int cardBottom = y + lineHeight;
				graphics.fill(chatLeft, cardTop, chatRight, cardBottom, 0xC0100000);
				graphics.fill(chatLeft, cardTop, chatLeft + 1, cardBottom, 0xFFFF3333);
				graphics.fill(chatRight - 1, cardTop, chatRight, cardBottom, 0xFFFF3333);
				if (firstRow) {
					graphics.fill(chatLeft, cardTop, chatRight, cardTop + 1, 0xFFFF3333);
				}
				if (lastRow) {
					graphics.fill(chatLeft, cardBottom - 1, chatRight, cardBottom, 0xFFFF3333);
				}
			}
			graphics.drawString(font, wl.text, x, y, TEXT, false);
			if (wl.first && (wl.line.kind() == ChatLine.LineKind.NATION || wl.line.kind() == ChatLine.LineKind.DM)) {
				try {
					SkinManager skinManager = Minecraft.getInstance().getSkinManager();
					PlayerSkin skin = skinManager.createLookup(new GameProfile(null, wl.line.sender()), false).get();
					PlayerFaceRenderer.draw(graphics, skin, chatLeft, y, 12);
				} catch (Exception ignored) {
				}
			}
			if (wl.line.kind() == ChatLine.LineKind.ERROR && wl.first) {
				int[] dismiss = dismissErrorRect(chatRight, y);
				boolean dismissHovered = isInside(mouseX, mouseY, dismiss);
				if (dismissHovered) {
					graphics.fill(dismiss[0], dismiss[1], dismiss[0] + dismiss[2], dismiss[1] + dismiss[3], 0x60FF3333);
				}
				int dismissColor = dismissHovered ? 0xFFFFFFFF : 0xFFFF7777;
				graphics.drawString(font, Component.literal("x").withStyle(style -> style.withColor(dismissColor)), dismiss[0] + (dismiss[2] - font.width("x")) / 2, dismiss[1], dismissColor, false);
			} else if (wl.line.kind() != ChatLine.LineKind.ERROR && mouseX >= chatLeft && mouseX < chatRight && mouseY >= y - 2 && mouseY < y + lineHeight) {
				int[] copy = copyButtonRect(chatRight, y);
				boolean copyHovered = isInside(mouseX, mouseY, copy);
				graphics.fill(copy[0] - 2, copy[1], copy[0] + copy[2] + 2, copy[1] + copy[3], copyHovered ? SELECTED_BG : HOVER_BG);
				drawCopyIcon(graphics, copy[0], copy[1], copyHovered ? ACCENT : MUTED);
			}
			y += lineHeight;
		}

	}

	private static boolean sameError(ChatLine a, ChatLine b) {
		return a != null && b != null && a == b && a.kind() == ChatLine.LineKind.ERROR;
	}

	private static int[] copyButtonRect(int chatRight, int rowTop) {
		return new int[]{chatRight - 13, rowTop, 10, 10};
	}

	private static int[] dismissErrorRect(int chatRight, int rowTop) {
		return new int[]{chatRight - 13, rowTop, 10, 10};
	}

	private void drawCopyIcon(GuiGraphics graphics, int x, int y, int color) {
		int inner = 0xF0000000 | (PANEL_BG & 0xFFFFFF);
		graphics.fill(x, y, x + 7, y + 8, color);
		graphics.fill(x + 1, y + 1, x + 6, y + 7, inner);
		graphics.fill(x + 4, y + 2, x + 11, y + 10, color);
		graphics.fill(x + 5, y + 3, x + 10, y + 9, inner);
	}

	private void copyLine(ChatLine line) {
		String text = line.sender().isEmpty() ? line.text() : (line.sender() + ": " + line.text());
		Minecraft.getInstance().keyboardHandler.setClipboard(text);
	}

	private boolean dismissErrorAt(double mouseX, double mouseY) {
		String channel = state.getSelectedChannel();
		int chatLeft = panelX + sidebarWidth + 10;
		int chatRight = panelX + panelWidth - 10;
		int top = chatTop();
		int bottom = chatBottom();
		if (!isInside(mouseX, mouseY, chatLeft, top, chatRight - chatLeft, bottom - top)) {
			return false;
		}
		List<WrappedLine> wrapped = wrappedMessages(channel, chatRight - chatLeft);
		if (wrapped.isEmpty()) {
			return false;
		}
		int lineHeight = font.lineHeight + 2;
		int maxLines = Math.max(1, (bottom - top) / lineHeight);
		int maxScroll = Math.max(0, wrapped.size() - maxLines);
		int scroll = Math.max(0, Math.min(scrollOffset, maxScroll));
		int end = wrapped.size() - scroll;
		int start = Math.max(0, end - maxLines);
		int row = (int) ((mouseY - top) / lineHeight);
		int idx = start + row;
		if (idx < start || idx >= end || idx >= wrapped.size()) {
			return false;
		}
		WrappedLine wl = wrapped.get(idx);
		if (wl.divider) {
			return false;
		}
		int rowTop = top + row * lineHeight;
		if (wl.line.kind() == ChatLine.LineKind.ERROR && wl.first && isInside(mouseX, mouseY, dismissErrorRect(chatRight, rowTop))) {
			state.dismissError(channel, wl.line);
			return true;
		}
		return false;
	}

	private boolean copyButtonAt(double mouseX, double mouseY) {
		String channel = state.getSelectedChannel();
		int chatLeft = panelX + sidebarWidth + 10;
		int chatRight = panelX + panelWidth - 10;
		int top = chatTop();
		int bottom = chatBottom();
		if (!isInside(mouseX, mouseY, chatLeft, top, chatRight - chatLeft, bottom - top)) {
			return false;
		}
		List<WrappedLine> wrapped = wrappedMessages(channel, chatRight - chatLeft);
		if (wrapped.isEmpty()) {
			return false;
		}
		int lineHeight = font.lineHeight + 2;
		int maxLines = Math.max(1, (bottom - top) / lineHeight);
		int maxScroll = Math.max(0, wrapped.size() - maxLines);
		int scroll = Math.max(0, Math.min(scrollOffset, maxScroll));
		int end = wrapped.size() - scroll;
		int start = Math.max(0, end - maxLines);
		int row = (int) ((mouseY - top) / lineHeight);
		int idx = start + row;
		if (idx < start || idx >= end || idx >= wrapped.size()) {
			return false;
		}
		int rowTop = top + row * lineHeight;
		if (wrapped.get(idx).divider) {
			return false;
		}
		if (isInside(mouseX, mouseY, copyButtonRect(chatRight, rowTop))) {
			copyLine(wrapped.get(idx).line);
			return true;
		}
		return false;
	}

	private int[] renameDialogRect() {
		int w = Math.min(220, panelWidth - 24);
		int h = 78;
		return new int[]{panelX + (panelWidth - w) / 2, panelY + (panelHeight - h) / 2, w, h};
	}

	private int[] renameSaveRect() {
		int[] b = renameDialogRect();
		return new int[]{b[0] + 14, b[1] + b[3] - 24, (b[2] - 36) / 2, 16};
	}

	private int[] renameCancelRect() {
		int[] b = renameDialogRect();
		int bw = (b[2] - 36) / 2;
		return new int[]{b[0] + 22 + bw, b[1] + b[3] - 24, bw, 16};
	}

	private void openRenameDialog(String channel) {
		if (channel == null || state.getChannelParticipants(channel).size() <= 1) {
			return;
		}
		renameDialogChannel = channel;
		chatMenuChannel = null;
		confirmDeleteChannel = null;
		if (renameBox != null) {
			String current = state.customNameFor(channel);
			renameBox.setValue(current == null ? "" : current);
			renameBox.setHint(Component.literal(fitText(state.channelTitle(channel), renameDialogRect()[2] - 24)).withStyle(style -> style.withColor(MUTED)));
			int[] b = renameDialogRect();
			renameBox.setX(b[0] + 10);
			renameBox.setY(b[1] + 22);
			renameBox.setWidth(b[2] - 20);
			renameBox.visible = !settingsOpen;
			renameBox.active = renameBox.visible;
			setFocused(renameBox);
		}
	}

	private void closeRenameDialog() {
		renameDialogChannel = null;
		if (renameBox != null) {
			renameBox.setValue("");
			renameBox.visible = false;
			renameBox.active = false;
		}
		if (input != null && !settingsOpen) {
			setFocused(input);
		}
		updateHint();
	}

	private void saveRenameDialog() {
		if (renameDialogChannel == null) {
			return;
		}
		state.renameChannel(renameDialogChannel, renameBox == null ? "" : renameBox.getValue());
		closeRenameDialog();
	}

	private void renderRenameDialog(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0x99000000);
		int[] b = renameDialogRect();
		graphics.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], PANEL_BG);
		graphics.fill(b[0], b[1], b[0] + b[2], b[1] + 1, BORDER);
		graphics.fill(b[0], b[1] + b[3] - 1, b[0] + b[2], b[1] + b[3], BORDER);
		graphics.fill(b[0], b[1], b[0] + 1, b[1] + b[3], BORDER);
		graphics.fill(b[0] + b[2] - 1, b[1], b[0] + b[2], b[1] + b[3], BORDER);
		graphics.drawString(font, Component.literal("Rename chat").withStyle(style -> style.withBold(true).withColor(TEXT)), b[0] + 10, b[1] + 8, TEXT, false);
		int[] save = renameSaveRect();
		int[] cancel = renameCancelRect();
		if (isInside(mouseX, mouseY, save)) {
			graphics.fill(save[0], save[1], save[0] + save[2], save[1] + save[3], SELECTED_BG);
		} else {
			graphics.fill(save[0], save[1], save[0] + save[2], save[1] + save[3], HOVER_BG);
		}
		graphics.drawString(font, Component.literal("Save").withStyle(style -> style.withColor(ACCENT)), save[0] + (save[2] - font.width("Save")) / 2, save[1] + 4, ACCENT, false);
		if (isInside(mouseX, mouseY, cancel)) {
			graphics.fill(cancel[0], cancel[1], cancel[0] + cancel[2], cancel[1] + cancel[3], SELECTED_BG);
		} else {
			graphics.fill(cancel[0], cancel[1], cancel[0] + cancel[2], cancel[1] + cancel[3], HOVER_BG);
		}
		graphics.drawString(font, Component.literal("Cancel").withStyle(style -> style.withColor(ACCENT)), cancel[0] + (cancel[2] - font.width("Cancel")) / 2, cancel[1] + 4, ACCENT, false);
	}

	private Component lineComponent(ChatLine line) {
		String time = TIME_FORMAT.format(Instant.ofEpochMilli(line.timestamp()).atZone(ZoneId.systemDefault()).toLocalTime());
		if (line.kind() == ChatLine.LineKind.SYSTEM) {
			return Component.literal(time + " ").withStyle(style -> style.withColor(MUTED))
					.append(Component.literal("! " + line.text()).withStyle(style -> style.withColor(SYSTEM).withItalic(true)));
		}
		if (line.kind() == ChatLine.LineKind.ERROR) {
			return Component.literal("ERROR: ").withStyle(style -> style.withColor(0xFFFF5555).withBold(true))
					.append(Component.literal(line.text()).withStyle(style -> style.withColor(0xFFFF7777)));
		}
		int nameColor;
		if (line.kind() == ChatLine.LineKind.NATION) {
			Nation nation = state.ownNation();
			nameColor = nation == null ? ACCENT : (0xFF000000 | nation.color());
		} else {
			nameColor = line.mine() ? ACCENT : 0xFFFFD479;
		}
		String prefix = line.mine() ? line.sender() + " (you)" : line.sender();
		var component = Component.literal(time + " ").withStyle(style -> style.withColor(MUTED))
				.append(Component.literal(prefix + ": ").withStyle(style -> style.withColor(nameColor)))
				.append(Component.literal(line.text()).withStyle(style -> style.withColor(TEXT)));
		return component;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x();
		double my = event.y();
		if (membersChannel != null) {
			if (event.button() == 0) {
				if (isInside(mx, my, membersDoneRect()) || !isInside(mx, my, membersDialogRect())) {
					closeMembersDialog();
				} else if (isInside(mx, my, membersAddButtonRect())) {
					addMemberFromBox();
				} else {
					int[] b = membersDialogRect();
					List<String> members = state.getChannelParticipants(membersChannel);
					for (int i = 0; i < Math.min(members.size(), membersVisibleRows()); i++) {
						if (isInside(mx, my, membersRemoveRect(b, i))) {
							removeMember(members.get(i));
							break;
						}
					}
					if (addMemberBox != null && isInside(mx, my, addMemberBox.getX(), addMemberBox.getY(), addMemberBox.getWidth(), addMemberBox.getHeight())) {
						setFocused(addMemberBox);
						super.mouseClicked(event, doubleClick);
					}
				}
			}
			return true;
		}
		if (renameDialogChannel != null) {
			if (event.button() == 0) {
				if (isInside(mx, my, renameSaveRect())) {
					saveRenameDialog();
				} else if (isInside(mx, my, renameCancelRect()) || !isInside(mx, my, renameDialogRect())) {
					closeRenameDialog();
				} else if (renameBox != null && isInside(mx, my, renameBox.getX(), renameBox.getY(), renameBox.getWidth(), renameBox.getHeight())) {
					setFocused(renameBox);
					super.mouseClicked(event, doubleClick);
				}
			}
			return true;
		}
		if (confirmDeleteChannel != null) {
			if (event.button() == 0) {
				if (isInside(mx, my, confirmDeleteRect())) {
					state.deleteChannel(confirmDeleteChannel);
					confirmDeleteChannel = null;
					selectChannel(state.getSelectedChannel());
				} else {
					confirmDeleteChannel = null;
				}
			}
			return true;
		}
		if (chatMenuChannel != null && event.button() == 0) {
			String channel = chatMenuChannel;
			String[] actions = chatMenuLabels(channel);
			for (int i = 0; i < actions.length; i++) {
				if (!isInside(mx, my, chatMenuItemRect(channel, i))) continue;
				switch (actions[i]) {
					case "Pin chat", "Unpin chat" -> state.togglePinned(channel);
					case "Clear conversation" -> {
						state.clearHistory(channel);
						if (channel.equals(state.getSelectedChannel())) resetMessageScroll();
					}
					case "Rename chat" -> openRenameDialog(channel);
					case "Members" -> openMembersDialog(channel);
					case "Mute chat", "Unmute chat" -> state.toggleChannelMuted(channel);
					case "Delete chat" -> confirmDeleteChannel = channel;
				}
				chatMenuChannel = null;
				return true;
			}
			chatMenuChannel = null;
		}
		if (event.button() == 1) {
			if (feedFilter != 1 && isInside(mx, my, panelX + 6, panelY + 36, sidebarWidth - 12, 32)) {
				state.toggleChannelMuted(ImsState.NATION_CHANNEL);
				return true;
			}
			for (String channel : displayedDmChannels()) {
				int[] rect = dmRowRect(channel);
				if (rect != null && isInside(mx, my, rect)) {
					state.togglePinned(channel);
					return true;
				}
			}
			if (copyMessageAt(mx, my, false)) {
				return true;
			}
		}
		if (event.button() == 2 && copyMessageAt(mx, my, true)) return true;
		if (settingsOpen && handleSettingsClick(event.x(), event.y())) {
			return true;
		}
		if (!settingsOpen && event.button() == 0 && isInside(event.x(), event.y(), panelX + panelWidth - 30, panelY + 4, 20, 18)) {
			toggleSettings();
			return true;
		}
		if (!settingsOpen && event.button() == 0 && isChatsToggleAt(event.x(), event.y())) {
			toggleNewChatPicker();
			return true;
		}
		if (newChatOpen && dmSearchBox != null && isInside(event.x(), event.y(), dmSearchBox.getX(), dmSearchBox.getY(), dmSearchBox.getWidth(), dmSearchBox.getHeight())) {
			return super.mouseClicked(event, doubleClick);
		}
		if (newChatOpen) {
			if (handleNewChatClick(event.x(), event.y())) {
				return true;
			}
			int x = newChatX();
			int y = newChatY();
			int w = newChatW();
			int h = newChatH();
			if (!isInside(event.x(), event.y(), x, y, w, h)) {
				closeNewChatPicker();
			}
		}
		if (!settingsOpen && event.button() == 0) {
			for (int i = 0; i < 2; i++) {
				if (isInside(event.x(), event.y(), filterTabRect(i))) {
					setFeedFilter(i);
					return true;
				}
			}
		}
		if (!settingsOpen && !newChatOpen && replyName != null && event.button() == 0 && isInside(event.x(), event.y(), replyClearRect())) {
			clearReply();
			return true;
		}
		if (!settingsOpen && !newChatOpen && event.button() == 0 && dismissErrorAt(event.x(), event.y())) {
			return true;
		}
		if (!settingsOpen && !newChatOpen && event.button() == 0 && copyButtonAt(event.x(), event.y())) {
			return true;
		}
		if (event.button() == 0) {
			if (isInside(event.x(), event.y(), panelX, panelY, panelWidth, 26) && !isInside(event.x(), event.y(), panelX + panelWidth - 62, panelY + 4, 54, 18)) {
				draggingPanel = true;
				dragOffsetX = (int) event.x() - panelX;
				dragOffsetY = (int) event.y() - panelY;
				return true;
			}
			if (isInside(event.x(), event.y(), panelX + panelWidth - 12, panelY + panelHeight - 12, 12, 12)) {
				resizingPanel = true;
				resizeStartW = panelWidth;
				resizeStartH = panelHeight;
				resizeStartX = (int) event.x();
				resizeStartY = (int) event.y();
				return true;
			}
			if (handleSidebarClick(event.x(), event.y())) {
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (draggingVolume) {
			updateVolumeFromMouse(event.x());
			return true;
		}
		if (draggingPanel) {
			panelX = (int) event.x() - dragOffsetX;
			panelY = (int) event.y() - dragOffsetY;
			panelX = Math.max(0, Math.min(panelX, width - panelWidth));
			panelY = Math.max(0, Math.min(panelY, height - panelHeight));
			return true;
		}
		if (resizingPanel) {
			panelWidth = Math.max(260, Math.min(width - panelX, resizeStartW + (int) event.x() - resizeStartX));
			panelHeight = Math.max(180, Math.min(height - panelY, resizeStartH + (int) event.y() - resizeStartY));
			sidebarWidth = Math.min(142, Math.max(104, panelWidth / 4));
			return true;
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		draggingVolume = false;
		draggingPanel = false;
		resizingPanel = false;
		return super.mouseReleased(event);
	}

	private boolean handleSettingsClick(double mouseX, double mouseY) {
		if (themesOpen) {
			int index = themeIndexAt(mouseX, mouseY);
			if (index >= 0) {
				state.setTheme(ImsTheme.all().get(index).id());
				applyAppearance();
				themesOpen = false;
			} else if (!isInside(mouseX, mouseY, themePickerRect())) {
				themesOpen = false;
			}
			return true;
		}
		if (isInside(mouseX, mouseY, panelX + panelWidth - 62, panelY + 4, 54, 18)) {
			toggleSettings();
			return true;
		}
		int sx = panelX + 16;
		int sy = panelY + 38;
		if (isInside(mouseX, mouseY, sx, sy + 14, panelWidth - 32, 18)) {
			state.setNotificationsMuted(!state.isNotificationsMuted());
			return true;
		}
		if (isInside(mouseX, mouseY, sx, sy + 34, panelWidth - 32, 18)) {
			state.setSoundEnabled(!state.isSoundEnabled());
			return true;
		}
		if (isInside(mouseX, mouseY, sx, sy + 54, panelWidth - 32, 18)) {
			state.setSoundStyle(ImsState.nextSoundStyle(state.getSoundStyle()));
			return true;
		}
		if (isInside(mouseX, mouseY, volumeRowRect())) {
			draggingVolume = true;
			updateVolumeFromMouse(mouseX);
			return true;
		}
		if (isInside(mouseX, mouseY, sx, sy + 114, Math.min(200, panelWidth - 32), 20)) {
			themesOpen = true;
			themeScroll = Math.max(0, ImsTheme.indexOf(state.getTheme()) - 1);
			return true;
		}
		return true;
	}

	private boolean handleSidebarClick(double mouseX, double mouseY) {
		int rowX = panelX + 6;
		int rowWidth = sidebarWidth - 12;
		int rowY = panelY + 36;
		int rowHeight = 32;

		if (feedFilter != 1 && isInside(mouseX, mouseY, rowX, rowY, rowWidth, rowHeight)) {
			selectChannel(ImsState.NATION_CHANNEL);
			return true;
		}

		if (isChatsToggleAt(mouseX, mouseY)) {
			toggleNewChatPicker();
			return true;
		}
		for (String channel : displayedDmChannels()) {
			int[] rect = dmRowRect(channel);
			if (rect == null) {
				continue;
			}
			if (isInside(mouseX, mouseY, dotsRect(rect[0], rect[1], rect[2]))) {
				chatMenuChannel = channel;
				return true;
			}
			if (isInside(mouseX, mouseY, pinRect(rect[0], rect[1], rect[2]))) {
				state.togglePinned(channel);
				pinAnimationChannel = channel;
				pinAnimationStart = System.currentTimeMillis();
				return true;
			}
			if (isInside(mouseX, mouseY, rect)) {
				selectChannel(channel);
				return true;
			}
		}
		return false;
	}

	private boolean isChatsToggleAt(double mouseX, double mouseY) {
		int rowX = panelX + 6;
		int rowWidth = sidebarWidth - 12;
		int headingY = panelY + 36 + (feedFilter == 1 ? 0 : 32 + 8);
		return isInside(mouseX, mouseY, rowX + rowWidth - 16, headingY - 3, 18, 15)
				|| isInside(mouseX, mouseY, rowX, headingY - 3, rowWidth - 18, 15);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (settingsOpen && themesOpen) {
			themeScroll += scrollY > 0 ? 1 : -1;
			themeScroll = Math.max(0, Math.min(themeScroll, themeMaxScroll()));
			return true;
		}
		if (newChatOpen) {
			int x = newChatX();
			int y = newChatY();
			int w = newChatW();
			int h = newChatH();
			if (isInside(mouseX, mouseY, x, y, w, h)) {
				List<String> players = filteredPlayerNames();
				int rowH = 14;
				int visible = Math.max(1, (h - 54) / rowH);
				int maxScroll = Math.max(0, players.size() - visible);
				newChatScrollTarget = Math.max(0, Math.min(newChatScrollTarget + (scrollY > 0 ? 3 : -3), maxScroll));
				return true;
			}
		}
		int chatLeft = panelX + sidebarWidth;
		if (isInside(mouseX, mouseY, chatLeft, panelY + 26, panelWidth - sidebarWidth, panelHeight - 60)) {
			messageScrollTarget = Math.max(0, Math.min(messageScrollTarget + (scrollY > 0 ? 3 : -3), messageMaxScroll));
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public void removed() {
		state.setScreenOpen(false);
		super.removed();
	}

	@Override
	public void onClose() {
		super.onClose();
	}

	private boolean copyMessageAt(double mouseX, double mouseY, boolean reply) {
		String channel = state.getSelectedChannel();
		int chatLeft = panelX + sidebarWidth + 10;
		int chatRight = panelX + panelWidth - 10;
		int top = chatTop();
		int bottom = chatBottom();
		if (!isInside(mouseX, mouseY, chatLeft, top, chatRight - chatLeft, bottom - top)) {
			return false;
		}
		List<WrappedLine> wrapped = wrappedMessages(channel, chatRight - chatLeft);
		if (wrapped.isEmpty()) {
			return false;
		}
		int lineHeight = font.lineHeight + 2;
		int maxLines = Math.max(1, (bottom - top) / lineHeight);
		int maxScroll = Math.max(0, wrapped.size() - maxLines);
		int scroll = Math.max(0, Math.min(scrollOffset, maxScroll));
		int end = wrapped.size() - scroll;
		int start = Math.max(0, end - maxLines);
		int row = (int) ((mouseY - top) / lineHeight);
		int idx = start + row;
		if (idx < start || idx >= end || idx >= wrapped.size()) {
			return false;
		}
		if (wrapped.get(idx).divider) {
			return false;
		}
		ChatLine line = wrapped.get(idx).line;
		if (reply) {
			replyName = line.sender().isBlank() ? "Error" : line.sender();
			replyText = line.text();
			updateHint();
			if (input != null) {
				setFocused(input);
			}
		} else {
			copyLine(line);
		}
		return true;
	}

	private static final int THEME_ROW_HEIGHT = 34;

	private int[] volumeRowRect() {
		return new int[]{panelX + 16, panelY + 38 + 74, Math.min(200, panelWidth - 32), 20};
	}

	private int[] volumeTrackRect() {
		int[] r = volumeRowRect();
		int trackX = r[0] + 88;
		int trackW = Math.max(20, r[2] - 94);
		return new int[]{trackX, r[1] + 8, trackW, 4};
	}

	private void updateVolumeFromMouse(double mouseX) {
		int[] track = volumeTrackRect();
		float fraction = (float) ((mouseX - track[0]) / (double) track[2]);
		fraction = Math.max(0f, Math.min(1f, fraction));
		state.setSoundVolume(Math.round(fraction * 10f) * 10);
	}

	private int[] filterTabRect(int index) {
		int left = panelX + sidebarWidth + 10;
		int right = panelX + panelWidth - 10;
		int w = Math.max(1, (right - left) / 2);
		int x = left + index * w;
		int width = index == 1 ? (right - x) : w - 2;
		return new int[]{x, panelY + 27, width, 12};
	}

	private void setFeedFilter(int filter) {
		feedFilter = filter;
		if (newChatOpen) {
			closeNewChatPicker();
		}
		if (filter == 1 && state.getSelectedChannel().equals(ImsState.NATION_CHANNEL)) {
			List<String> chats = state.getDmChannels();
			if (!chats.isEmpty()) {
				selectChannel(chats.get(0));
			}
		}
	}

	private void renderFilterTabs(GuiGraphics graphics, int mouseX, int mouseY) {
		String[] labels = {"All", "DMs"};
		for (int i = 0; i < labels.length; i++) {
			int[] r = filterTabRect(i);
			boolean active = feedFilter == i;
			boolean hovered = isInside(mouseX, mouseY, r);
			graphics.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], active ? SELECTED_BG : (hovered ? HOVER_BG : HEADER_BG));
			if (active) {
				graphics.fill(r[0], r[1] + r[3] - 1, r[0] + r[2], r[1] + r[3], ACCENT);
			}
			int color = active ? ACCENT : MUTED;
			String label = fitText(labels[i], r[2] - 4);
			graphics.drawString(font, Component.literal(label).withStyle(style -> style.withColor(color)), r[0] + (r[2] - font.width(label)) / 2, r[1] + 2, color, false);
		}
	}

	private int[] replyBarRect() {
		int left = panelX + sidebarWidth + 10;
		int right = panelX + panelWidth - 10;
		return new int[]{left, panelY + panelHeight - 44, right - left, 12};
	}

	private int[] replyClearRect() {
		int[] b = replyBarRect();
		return new int[]{b[0] + b[2] - 12, b[1], 10, 12};
	}

	private void renderReplyBar(GuiGraphics graphics, int mouseX, int mouseY) {
		if (replyName == null || settingsOpen || newChatOpen) {
			return;
		}
		int[] b = replyBarRect();
		graphics.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], HOVER_BG);
		String label = "Replying to " + replyName + ": " + (replyText == null ? "" : replyText);
		graphics.drawString(font, Component.literal(fitText(label, b[2] - 18)).withStyle(style -> style.withColor(MUTED)), b[0] + 4, b[1] + 2, MUTED, false);
		int[] clear = replyClearRect();
		boolean hovered = isInside(mouseX, mouseY, clear);
		if (hovered) {
			graphics.fill(clear[0], clear[1], clear[0] + clear[2], clear[1] + clear[3], SELECTED_BG);
		}
		int color = hovered ? ACCENT : MUTED;
		graphics.drawString(font, Component.literal("x").withStyle(style -> style.withColor(color)), clear[0] + (clear[2] - font.width("x")) / 2, clear[1] + 2, color, false);
	}

	private int[] membersDialogRect() {
		int w = Math.min(240, panelWidth - 24);
		int h = Math.min(170, panelHeight - 16);
		return new int[]{panelX + (panelWidth - w) / 2, panelY + (panelHeight - h) / 2, w, h};
	}

	private int membersVisibleRows() {
		int[] b = membersDialogRect();
		int listTop = b[1] + 22;
		int listBottom = b[1] + b[3] - 52;
		return Math.max(1, (listBottom - listTop) / 13);
	}

	private int[] membersAddRowRect() {
		int[] b = membersDialogRect();
		return new int[]{b[0] + 10, b[1] + b[3] - 46, b[2] - 20, 16};
	}

	private int[] membersAddButtonRect() {
		int[] row = membersAddRowRect();
		return new int[]{row[0] + row[2] - 38, row[1], 38, 16};
	}

	private int[] membersBoxRect() {
		int[] row = membersAddRowRect();
		int[] add = membersAddButtonRect();
		return new int[]{row[0], row[1], Math.max(20, add[0] - row[0] - 4), 16};
	}

	private int[] membersDoneRect() {
		int[] b = membersDialogRect();
		return new int[]{b[0] + (b[2] - 60) / 2, b[1] + b[3] - 24, 60, 16};
	}

	private int[] membersRemoveRect(int[] b, int row) {
		int listTop = b[1] + 22;
		return new int[]{b[0] + b[2] - 24, listTop + row * 13, 12, 11};
	}

	private void openMembersDialog(String channel) {
		if (channel == null || state.getChannelParticipants(channel).size() <= 1) {
			return;
		}
		membersChannel = channel;
		chatMenuChannel = null;
		confirmDeleteChannel = null;
		if (renameDialogChannel != null) {
			closeRenameDialog();
		}
		if (addMemberBox != null) {
			addMemberBox.setValue("");
			int[] box = membersBoxRect();
			addMemberBox.setX(box[0]);
			addMemberBox.setY(box[1]);
			addMemberBox.setWidth(box[2]);
			addMemberBox.visible = !settingsOpen;
			addMemberBox.active = addMemberBox.visible;
			setFocused(addMemberBox);
		}
	}

	private void closeMembersDialog() {
		membersChannel = null;
		if (addMemberBox != null) {
			addMemberBox.setValue("");
			addMemberBox.visible = false;
			addMemberBox.active = false;
		}
		if (input != null && !settingsOpen) {
			setFocused(input);
		}
		updateHint();
	}

	private void addMemberFromBox() {
		if (membersChannel == null || addMemberBox == null) {
			return;
		}
		String name = addMemberBox.getValue().trim();
		if (!MessageFormat.isUsername(name) || name.equalsIgnoreCase(state.getSelfName())) {
			return;
		}
		List<String> members = state.getChannelParticipants(membersChannel);
		if (members.stream().anyMatch(member -> member.equalsIgnoreCase(name))) {
			return;
		}
		members.add(state.canonicalName(name));
		applyGroupMembers(members);
		addMemberBox.setValue("");
		setFocused(addMemberBox);
	}

	private void removeMember(String member) {
		if (membersChannel == null) {
			return;
		}
		List<String> members = state.getChannelParticipants(membersChannel);
		if (members.size() <= 1) {
			return;
		}
		members.removeIf(existing -> existing.equalsIgnoreCase(member));
		if (members.isEmpty()) {
			return;
		}
		applyGroupMembers(members);
	}

	private void applyGroupMembers(List<String> members) {
		String oldChannel = membersChannel;
		boolean wasSelected = oldChannel != null && oldChannel.equals(state.getSelectedChannel());
		String updated = state.updateGroupMembers(oldChannel, members);
		membersChannel = updated;
		if (wasSelected) {
			lastChannel = updated;
			resetMessageScroll();
			lastHistorySize = state.messages(updated).size();
		}
		updateHint();
	}

	private void renderMembersDialog(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0x99000000);
		int[] b = membersDialogRect();
		graphics.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], PANEL_BG);
		graphics.fill(b[0], b[1], b[0] + b[2], b[1] + 1, BORDER);
		graphics.fill(b[0], b[1] + b[3] - 1, b[0] + b[2], b[1] + b[3], BORDER);
		graphics.fill(b[0], b[1], b[0] + 1, b[1] + b[3], BORDER);
		graphics.fill(b[0] + b[2] - 1, b[1], b[0] + b[2], b[1] + b[3], BORDER);
		graphics.drawString(font, Component.literal("Group members").withStyle(style -> style.withBold(true).withColor(TEXT)), b[0] + 10, b[1] + 8, TEXT, false);
		List<String> members = state.getChannelParticipants(membersChannel);
		int listTop = b[1] + 22;
		int visible = membersVisibleRows();
		for (int i = 0; i < Math.min(members.size(), visible); i++) {
			int ry = listTop + i * 13;
			String name = fitText(members.get(i), b[2] - 52);
			graphics.drawString(font, Component.literal(name).withStyle(style -> style.withColor(TEXT)), b[0] + 10, ry + 1, TEXT, false);
			int[] remove = membersRemoveRect(b, i);
			boolean hovered = members.size() > 1 && isInside(mouseX, mouseY, remove);
			if (hovered) {
				graphics.fill(remove[0], remove[1], remove[0] + remove[2], remove[1] + remove[3], 0x60FF3333);
			}
			int color = members.size() > 1 ? (hovered ? 0xFFFFFFFF : UNREAD) : MUTED;
			graphics.drawString(font, Component.literal("x").withStyle(style -> style.withColor(color)), remove[0] + (remove[2] - font.width("x")) / 2, remove[1], color, false);
		}
		if (members.size() > visible) {
			String more = "+" + (members.size() - visible) + " more";
			graphics.drawString(font, Component.literal(more).withStyle(style -> style.withColor(MUTED)), b[0] + 10, listTop + visible * 13, MUTED, false);
		}
		int[] add = membersAddButtonRect();
		boolean addHovered = isInside(mouseX, mouseY, add);
		graphics.fill(add[0], add[1], add[0] + add[2], add[1] + add[3], addHovered ? SELECTED_BG : HOVER_BG);
		graphics.drawString(font, Component.literal("Add").withStyle(style -> style.withColor(ACCENT)), add[0] + (add[2] - font.width("Add")) / 2, add[1] + 4, ACCENT, false);
		int[] done = membersDoneRect();
		boolean doneHovered = isInside(mouseX, mouseY, done);
		graphics.fill(done[0], done[1], done[0] + done[2], done[1] + done[3], doneHovered ? SELECTED_BG : HOVER_BG);
		graphics.drawString(font, Component.literal("Done").withStyle(style -> style.withColor(ACCENT)), done[0] + (done[2] - font.width("Done")) / 2, done[1] + 4, ACCENT, false);
	}

	private void renderSettingsPanel(GuiGraphics graphics, int mouseX, int mouseY) {
		int sx = panelX + 16;
		int sy = panelY + 38;
		graphics.drawString(font, Component.literal("Messages").withStyle(style -> style.withBold(true).withColor(TEXT)), sx, sy, TEXT, false);
		graphics.drawString(font, Component.literal("Notifications   " + (state.isNotificationsMuted() ? "Muted" : "On")).withStyle(style -> style.withColor(TEXT)), sx + 6, sy + 18, TEXT, false);
		graphics.drawString(font, Component.literal("Message sound   " + (state.isSoundEnabled() ? "On" : "Off")).withStyle(style -> style.withColor(TEXT)), sx + 6, sy + 38, TEXT, false);
		graphics.drawString(font, Component.literal("Sound style   " + ImsState.soundStyleName(state.getSoundStyle()) + "  >").withStyle(style -> style.withColor(TEXT)), sx + 6, sy + 58, TEXT, false);
		int[] volRow = volumeRowRect();
		boolean volHover = isInside(mouseX, mouseY, volRow);
		if (volHover || draggingVolume) {
			graphics.fill(volRow[0], volRow[1], volRow[0] + volRow[2], volRow[1] + volRow[3], HOVER_BG);
		}
		graphics.drawString(font, Component.literal("Volume  " + state.getSoundVolume() + "%").withStyle(style -> style.withColor(TEXT)), sx + 6, volRow[1] + 6, TEXT, false);
		int[] track = volumeTrackRect();
		graphics.fill(track[0], track[1], track[0] + track[2], track[1] + track[3], 0x40FFFFFF);
		int filled = Math.round(track[2] * state.getSoundVolume() / 100f);
		graphics.fill(track[0], track[1], track[0] + filled, track[1] + track[3], ACCENT);
		int knobX = track[0] + Math.max(0, Math.min(track[2], filled));
		graphics.fill(knobX - 1, track[1] - 2, knobX + 1, track[1] + track[3] + 2, TEXT);
		graphics.drawString(font, Component.literal("Appearance").withStyle(style -> style.withBold(true).withColor(TEXT)), sx, sy + 100, TEXT, false);
		int themeBoxW = Math.min(200, panelWidth - 32);
		boolean themeHovered = isInside(mouseX, mouseY, sx, sy + 114, themeBoxW, 20);
		graphics.fill(sx, sy + 114, sx + themeBoxW, sy + 134, themeHovered || themesOpen ? SELECTED_BG : HOVER_BG);
		ImsTheme.Theme currentTheme = ImsTheme.byId(state.getTheme());
		String themeLabel = "Theme   " + currentTheme.name() + "  >";
		graphics.drawString(font, Component.literal(fitText(themeLabel, themeBoxW - 12)).withStyle(style -> style.withColor(ACCENT)), sx + 6, sy + 120, ACCENT, false);
		if (themesOpen) {
			renderThemePicker(graphics, mouseX, mouseY);
		}
	}

	private int[] themePickerRect() {
		int w = Math.min(260, panelWidth - 24);
		int h = Math.min(260, panelHeight - 20);
		return new int[]{panelX + (panelWidth - w) / 2, panelY + (panelHeight - h) / 2, w, h};
	}

	private int themeListTop() {
		return themePickerRect()[1] + 22;
	}

	private int themeVisibleRows() {
		int[] r = themePickerRect();
		return Math.max(1, (r[3] - 44) / THEME_ROW_HEIGHT);
	}

	private int themeMaxScroll() {
		return Math.max(0, ImsTheme.all().size() - themeVisibleRows());
	}

	private int themeIndexAt(double mouseX, double mouseY) {
		int[] r = themePickerRect();
		int listH = themeVisibleRows() * THEME_ROW_HEIGHT;
		if (!isInside(mouseX, mouseY, r[0] + 4, themeListTop(), r[2] - 8, listH)) {
			return -1;
		}
		int row = (int) ((mouseY - themeListTop()) / THEME_ROW_HEIGHT);
		int index = themeScroll + row;
		return index >= 0 && index < ImsTheme.all().size() ? index : -1;
	}

	private int themeTileAccent(ImsTheme.Theme theme) {
		if (theme.hasTint()) {
			return 0xFF000000 | theme.tint();
		}
		return switch (theme.id()) {
			case "light" -> 0xFF315F8C;
			case "midnight" -> 0xFF8BB8FF;
			case "forest" -> 0xFF9AD5A1;
			default -> 0xFFFFFFFF;
		};
	}

	private int themeTileBackground(ImsTheme.Theme theme) {
		if (theme.hasTint()) {
			return blendColor(0xFF141414, theme.tint(), 0.18f);
		}
		return switch (theme.id()) {
			case "light" -> 0xFFEAE4D8;
			case "midnight" -> 0xFF131A2A;
			case "forest" -> 0xFF132019;
			default -> 0xFF1A1A1A;
		};
	}

	private void renderThemePicker(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0x99000000);
		int[] r = themePickerRect();
		int x2 = r[0] + r[2];
		int y2 = r[1] + r[3];
		graphics.fill(r[0], r[1], x2, y2, PANEL_BG);
		graphics.fill(r[0], r[1], x2, r[1] + 1, BORDER);
		graphics.fill(r[0], y2 - 1, x2, y2, BORDER);
		graphics.fill(r[0], r[1], r[0] + 1, y2, BORDER);
		graphics.fill(x2 - 1, r[1], x2, y2, BORDER);
		graphics.drawString(font, Component.literal("Theme").withStyle(style -> style.withBold(true).withColor(ACCENT)), r[0] + 8, r[1] + 7, ACCENT, false);
		List<ImsTheme.Theme> themes = ImsTheme.all();
		int visible = themeVisibleRows();
		themeScroll = Math.max(0, Math.min(themeScroll, themeMaxScroll()));
		int listTop = themeListTop();
		String selectedId = state.getTheme();
		int left = r[0] + 4;
		int right = x2 - 4;
		for (int i = 0; i < visible && themeScroll + i < themes.size(); i++) {
			int y = listTop + i * THEME_ROW_HEIGHT;
			int tileBottom = y + THEME_ROW_HEIGHT - 1;
			ImsTheme.Theme theme = themes.get(themeScroll + i);
			boolean selected = theme.id().equals(selectedId);
			boolean hovered = isInside(mouseX, mouseY, left, y, right - left, THEME_ROW_HEIGHT - 1);
			graphics.fill(left, y, right, tileBottom, themeTileBackground(theme));
			if (theme.hasFlag()) {
				Identifier flagId = Identifier.fromNamespaceAndPath(ImsClient.MOD_ID, "textures/flags/" + theme.flag() + ".png");
				int flagW = Math.max(1, Math.round((THEME_ROW_HEIGHT - 1) * theme.flagAspect()));
				for (int fx = left; fx < right; fx += flagW) {
					int piece = Math.min(flagW, right - fx);
					graphics.blit(flagId, fx, y, fx + piece, tileBottom, 0f, piece / (float) flagW, 0f, 1f);
				}
				graphics.fill(left, y, right, tileBottom, hovered || selected ? 0x55000000 : 0x88000000);
			}
			int accent = themeTileAccent(theme);
			graphics.fill(left, y, left + 3, tileBottom, accent);
			int textX = left + 8;
			int textRight = right - (selected ? 52 : 8);
			graphics.drawString(font, Component.literal(fitText(theme.name(), textRight - textX)).withStyle(style -> style.withColor(accent)), textX, y + 12, accent, false);
			if (selected) {
				graphics.fill(left, y, right, y + 1, ACCENT);
				graphics.fill(left, tileBottom - 1, right, tileBottom, ACCENT);
				graphics.fill(left, y, left + 1, tileBottom, ACCENT);
				graphics.fill(right - 1, y, right, tileBottom, ACCENT);
				String mark = "Selected";
				graphics.drawString(font, Component.literal(mark).withStyle(style -> style.withColor(ACCENT)), right - 6 - font.width(mark), y + 12, ACCENT, false);
			} else if (hovered) {
				graphics.fill(left, y, right, y + 1, BORDER);
				graphics.fill(left, tileBottom - 1, right, tileBottom, BORDER);
			}
		}
		String hint = themeMaxScroll() > 0
				? (themeScroll + 1) + "-" + Math.min(themes.size(), themeScroll + visible) + " of " + themes.size() + " (scroll)"
				: "Click a theme to use it";
		graphics.drawString(font, Component.literal(fitText(hint, r[2] - 16)).withStyle(style -> style.withColor(MUTED)), r[0] + 8, y2 - 14, MUTED, false);
	}

	private String fitText(String value, int maxWidth) {
		if (value == null || maxWidth <= 0) return "";
		if (font.width(value) <= maxWidth) return value;
		String suffix = "...";
		String prefix = value;
		while (!prefix.isEmpty() && font.width(prefix + suffix) > maxWidth) prefix = prefix.substring(0, prefix.length() - 1);
		return prefix.isEmpty() ? "" : prefix + suffix;
	}

	private String fitBoldText(String value, int maxWidth) {
		if (value == null || maxWidth <= 0) return "";
		String suffix = "...";
		String prefix = value;
		while (!prefix.isEmpty() && font.width(Component.literal(prefix + suffix).withStyle(style -> style.withBold(true))) > maxWidth) {
			prefix = prefix.substring(0, prefix.length() - 1);
		}
		String result = prefix.isEmpty() ? "" : prefix + suffix;
		if (font.width(Component.literal(value).withStyle(style -> style.withBold(true))) <= maxWidth) return value;
		return result;
	}

	private void drawGear(GuiGraphics graphics, int x, int y, int color, int hole) {
		// 16x16 pixel gear, centered in the button area.
		graphics.fill(x + 6, y, x + 10, y + 3, color);
		graphics.fill(x + 6, y + 13, x + 10, y + 16, color);
		graphics.fill(x, y + 6, x + 3, y + 10, color);
		graphics.fill(x + 13, y + 6, x + 16, y + 10, color);
		graphics.fill(x + 2, y + 2, x + 5, y + 5, color);
		graphics.fill(x + 11, y + 2, x + 14, y + 5, color);
		graphics.fill(x + 2, y + 11, x + 5, y + 14, color);
		graphics.fill(x + 11, y + 11, x + 14, y + 14, color);
		graphics.fill(x + 5, y + 3, x + 11, y + 13, color);
		graphics.fill(x + 3, y + 5, x + 13, y + 11, color);
		graphics.fill(x + 6, y + 6, x + 10, y + 10, hole);
	}

	private void drawPinIcon(GuiGraphics graphics, int x, int y, boolean pinned, long animationStart) {
		int[] head = {10, 0, 16, 6, 14, 8, 12, 8, 10, 10, 8, 12, 2, 6, 4, 4, 6, 4, 8, 2};
		int[] center = {9, 3, 11, 3, 13, 5, 13, 6, 11, 6, 9, 8, 6, 6, 8, 4};
		int[] shaft = {0, 13, 2, 11, 7, 6, 9, 8, 4, 13, 2, 15};
		int size = 10;
		int dy = 0;
		long elapsed = animationStart == 0 ? 999 : System.currentTimeMillis() - animationStart;
		if (elapsed < 65) dy = -1;
		else if (elapsed < 125) dy = 1;
		for (int yy = 0; yy < size; yy++) {
			for (int xx = 0; xx < size; xx++) {
				double px = (xx + 0.5) * 16.0 / size, py = (yy + 0.5) * 16.0 / size;
				boolean headPixel = inPolygon(px, py, head);
				boolean centerPixel = inPolygon(px, py, center);
				boolean shaftPixel = inPolygon(px, py, shaft);
				if ((headPixel && !centerPixel) || shaftPixel) {
					graphics.fill(x + xx, y + yy + dy, x + xx + 1, y + yy + dy + 1, ACCENT);
				} else if (pinned && centerPixel) {
					graphics.fill(x + xx, y + yy + dy, x + xx + 1, y + yy + dy + 1, 0xFFFFFFFF);
				}
			}
		}
	}

	private static boolean inPolygon(double x, double y, int[] points) {
		boolean inside = false;
		for (int i = 0, j = points.length - 2; i < points.length; j = i, i += 2) {
			double xi = points[i], yi = points[i + 1], xj = points[j], yj = points[j + 1];
			if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside;
		}
		return inside;
	}

	private List<String> filteredPlayerNames() {
		List<String> players = state.allPlayerNames();
		if (dmSearchText.isEmpty()) return players;
		return players.stream().filter(name -> name.toLowerCase().contains(dmSearchText)).toList();
	}

	private static boolean isInside(double mouseX, double mouseY, int x, int y, int width, int height) {
		return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}
}
