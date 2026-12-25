package com.insmp.ims.client;

import com.insmp.ims.core.ImsController;
import com.insmp.ims.core.ImsPlatform;
import com.insmp.ims.core.ImsState;
import com.insmp.ims.core.ImsStorage;
import com.insmp.ims.nation.Nation;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.scores.PlayerTeam;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Client entrypoint for Minecraft 26.3.
 */
public final class ImsClient implements ClientModInitializer {
	public static final String MOD_ID = "ims";
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "general"));
	private static final ImsState STATE = new ImsState();
	private static KeyMapping openKey;
	private static ImsController controller;
	private static ClientPacketListener lastConnection;
	private static int refreshTimer;
	private static boolean pendingOpen;
	private static boolean sending;
	private static Path configDir;
	private static Path dataFile;

	@Override
	public void onInitializeClient() {
		configDir = FabricLoader.getInstance().getConfigDir().resolve("ims");
		dataFile = configDir.resolve("chats.dat");
		ImsStorage.load(dataFile, STATE);
		STATE.setChangeListener(() -> ImsStorage.save(dataFile, STATE));

		openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.ims.open",
				InputConstants.Type.KEYBOARD,
				InputConstants.KEY_N,
				CATEGORY
		));

		ImsPlatform platform = new ImsPlatform() {
			@Override
			public void sendCommand(String command) {
				Minecraft minecraft = Minecraft.getInstance();
				if (minecraft.getConnection() != null) {
					sending = true;
					try {
						minecraft.getConnection().sendCommand(command);
					} finally {
						sending = false;
					}
				}
			}

			@Override
			public void sendOverlay(String text) {
				Minecraft minecraft = Minecraft.getInstance();
				if (minecraft.player != null) {
					minecraft.player.sendOverlayMessage(Component.literal(text).withStyle(ChatFormatting.AQUA));
				}
			}

			@Override
			public void notify(String sender, String message) {
				STATE.addNotification(sender, message);
			}

			@Override
			public void playSound() {
				Minecraft minecraft = Minecraft.getInstance();
				float volume = STATE.getSoundVolume() / 100f;
				if (minecraft.getSoundManager() == null || volume <= 0f) {
					return;
				}
				var sound = switch (ImsState.normalizeSoundStyle(STATE.getSoundStyle())) {
					case "bell" -> SoundEvents.NOTE_BLOCK_BELL.value();
					case "chime" -> SoundEvents.NOTE_BLOCK_CHIME.value();
					case "bass" -> SoundEvents.NOTE_BLOCK_BASS.value();
					default -> SoundEvents.EXPERIENCE_ORB_PICKUP;
				};
				minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0F, volume));
			}

			@Override
			public void playErrorSound() {
				Minecraft minecraft = Minecraft.getInstance();
				if (minecraft.getSoundManager() != null) {
					minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6F));
				}
			}

			@Override
			public void openIms() {
				// Do not open during command handling: the vanilla chat screen closes itself after sending.
				pendingOpen = true;
			}
		};
		controller = new ImsController(STATE, platform);

		ClientSendMessageEvents.ALLOW_COMMAND.register(command -> {
			if (sending) {
				return true;
			}
			prepare();
			return controller.handleOutgoingCommand(command);
		});

		ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
			if (overlay) {
				return true;
			}
			return controller.handleIncomingGame(message.getString(), false);
		});

		ClientReceiveMessageEvents.ALLOW_CHAT.register((message, signedMessage, sender, params, timestamp) -> {
			String text = message.getString();
			// Keep whispers out of public chat and route them to Ims.
			if (controller.handleIncomingGame(text, false) == false) {
				return false;
			}
			if (sender != null) {
				controller.handleIncomingChat(sender.name(), text);
			}
			return true;
		});

		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "notification"), (graphics, deltaTracker) -> renderNotifications(graphics));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.gui.screen() == null) {
				while (openKey.consumeClick()) {
					if (client.player != null) {
						openScreen();
					}
				}
			} else {
				// Discard presses made inside a screen so the key does not reopen Ims after closing it.
				while (openKey.consumeClick()) {
				}
			}

			if (pendingOpen) {
				pendingOpen = false;
				if (client.player != null && client.gui.screen() == null) {
					openScreen();
				}
			}

			ClientPacketListener connection = client.getConnection();
			if (connection != lastConnection) {
				lastConnection = connection;
				STATE.resetForNewServer();
				refreshTimer = 0;
				if (connection != null) {
					loadServerData(connection, client);
				}
			}
			if (connection == null || client.player == null) {
				return;
			}

			if (refreshTimer-- <= 0) {
				refreshTimer = 10;
				refreshRoster(client, connection);
			}
		});
	}

	/**
	 * Loads the chat file for the server that was just joined. Chats are kept per server.
	 */
	private static void loadServerData(ClientPacketListener connection, Minecraft minecraft) {
		String key;
		if (minecraft.getSingleplayerServer() != null) {
			key = "singleplayer";
		} else {
			String raw = "unknown";
			try {
				java.net.SocketAddress address = connection.getConnection().getRemoteAddress();
				if (address instanceof java.net.InetSocketAddress inet) {
					// Drop the port so all ports of the same server use one chat history.
					raw = inet.getAddress() != null ? inet.getAddress().getHostAddress() : inet.getHostString();
				} else if (address != null) {
					raw = address.toString();
				}
			} catch (Exception ignored) {
			}
			key = raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
			if (key.length() > 64) {
				key = key.substring(0, 64);
			}
		}
		Path serversDir = configDir.resolve("servers");
		Path serverFile = serversDir.resolve(key).resolve("chats.dat");
		STATE.clearChatsForNewServer();
		List<Path> oldFiles = findOldServerFiles(serversDir, key);
		if (Files.isRegularFile(serverFile) || !oldFiles.isEmpty()) {
			// Load the old port folders and the current file as one chat history.
			List<Path> files = new java.util.ArrayList<>(oldFiles);
			if (Files.isRegularFile(serverFile)) {
				files.add(serverFile);
			}
			ImsStorage.loadMerged(files, STATE);
			dataFile = serverFile;
			if (!oldFiles.isEmpty()) {
				ImsStorage.save(serverFile, STATE);
			}
		} else {
			Path legacy = configDir.resolve("chats.dat");
			if (Files.isRegularFile(legacy) && !Files.isDirectory(serversDir)) {
				// First run with per-server files: move the old single file into this server's folder.
				ImsStorage.load(legacy, STATE);
				dataFile = serverFile;
				ImsStorage.save(serverFile, STATE);
			} else {
				dataFile = serverFile;
			}
		}
	}

	/**
	 * Finds all chat files saved by an older Ims version that used the address with the port.
	 * They are returned from the oldest to the newest so the newest settings win.
	 */
	private static List<Path> findOldServerFiles(Path serversDir, String key) {
		List<Path> found = new java.util.ArrayList<>();
		if (!Files.isDirectory(serversDir)) {
			return found;
		}
		try (java.util.stream.Stream<Path> dirs = Files.list(serversDir)) {
			for (Path dir : (Iterable<Path>) dirs::iterator) {
				String name = dir.getFileName().toString();
				if (!Files.isDirectory(dir) || !name.contains(key) || !name.matches(".*_\\d+")) {
					continue;
				}
				Path file = dir.resolve("chats.dat");
				if (Files.isRegularFile(file)) {
					found.add(file);
				}
			}
		} catch (Exception ignored) {
		}
		found.sort((a, b) -> {
			try {
				return Long.compare(Files.getLastModifiedTime(a).toMillis(), Files.getLastModifiedTime(b).toMillis());
			} catch (Exception ignored) {
				return 0;
			}
		});
		return found;
	}

	private static void prepare() {
		Minecraft minecraft = Minecraft.getInstance();
		ClientPacketListener connection = minecraft.getConnection();
		if (connection != null && minecraft.player != null) {
			refreshRoster(minecraft, connection);
		}
	}

	private static void renderNotifications(GuiGraphicsExtractor graphics) {
		STATE.pruneNotifications();
		List<ImsState.Notification> list = STATE.notifications();
		if (list.isEmpty()) {
			return;
		}
		ImsState.Notification n = list.get(list.size() - 1);
		Minecraft mc = Minecraft.getInstance();
		int screenW = mc.getWindow().getGuiScaledWidth();
		long now = System.currentTimeMillis();
		long age = now - n.created();
		long dur = n.expiry() - n.created();
		float slide;
		int anim = 200;
		if (age < anim) {
			slide = age / (float) anim;
		} else if (age > dur - anim) {
			slide = (dur - age) / (float) anim;
		} else {
			slide = 1f;
		}
		if (slide < 0f) {
			slide = 0f;
		}
		if (slide > 1f) {
			slide = 1f;
		}
		int bw = 220;
		int bh = 30;
		int x = (screenW - bw) / 2;
		int baseY = 6;
		int y = (int) (baseY - (1f - slide) * (bh + 10));
		graphics.fill(x, y, x + bw, y + bh, 0xDD101010);
		graphics.fill(x, y, x + bw, y + 1, 0xFFFFFFFF);
		graphics.fill(x, y + bh - 1, x + bw, y + bh, 0xFFFFFFFF);
		graphics.fill(x, y, x + 1, y + bh, 0xFFFFFFFF);
		graphics.fill(x + bw - 1, y, x + bw, y + bh, 0xFFFFFFFF);
		try {
			PlayerFaceExtractor.extractRenderState(graphics, ResolvableProfile.createUnresolved(n.sender()), x + 4, y + 4, 22);
		} catch (Exception ignored) {
		}
		String title = "Message from " + (n.sender().isEmpty() ? "Unknown" : n.sender());
		graphics.text(mc.font, Component.literal(title).withStyle(style -> style.withColor(0xFFFFFFFF)), x + 30, y + 4, 0xFFFFFFFF);
		String msg = n.message();
		if (msg.length() > 32) {
			msg = msg.substring(0, 31) + "...";
		}
		graphics.text(mc.font, Component.literal(msg).withStyle(style -> style.withColor(0xFFCCCCCC)), x + 30, y + 14, 0xFFCCCCCC);
	}

	static void openScreen() {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null) {
			return;
		}
		prepare();
		if (!(minecraft.gui.screen() instanceof ImsScreen)) {
			minecraft.setScreenAndShow(new ImsScreen(controller));
		}
	}

	private static void refreshRoster(Minecraft minecraft, ClientPacketListener connection) {
		STATE.setSelfName(minecraft.player.getGameProfile().name());
		STATE.beginRosterRefresh();
		for (PlayerInfo info : connection.getListedOnlinePlayers()) {
			String name = info.getProfile().name();
			StringBuilder text = new StringBuilder();
			Component displayName = info.getTabListDisplayName();
			if (displayName != null) {
				text.append(displayName.getString()).append(' ');
			}
			PlayerTeam team = info.getTeam();
			if (team != null) {
				Component prefix = team.getPlayerPrefix();
				Component suffix = team.getPlayerSuffix();
				if (prefix != null) {
					text.append(prefix.getString()).append(' ');
				}
				if (suffix != null) {
					text.append(suffix.getString());
				}
			}
			Nation nation = Nation.findInBrackets(text.toString());
			STATE.addOnlinePlayer(name, nation);
		}
		STATE.endRosterRefresh();

		if (STATE.ownNation() == null) {
			Nation own = Nation.findInBrackets(minecraft.player.getDisplayName().getString());
			if (own != null) {
				STATE.updateRoster(minecraft.player.getGameProfile().name(), own);
			}
		}
	}

	static ImsState state() {
		return STATE;
	}

	static ImsController controller() {
		return controller;
	}
}
