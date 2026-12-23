# Ims

Client-side Fabric mod for INsmp nation chat and direct messages.

## Files

- `dist/ims-1.21.11-1.0.0.jar` - Minecraft 1.21.11, Java 21, Fabric API 0.141.7+1.21.11
- `dist/ims-26.3-1.0.0.jar` - Minecraft 26.3, Java 25, Fabric API 0.169.0+26.3

Both need Fabric Loader 0.20.1 or newer and Fabric API. Do not install both at once.

## How to use

1. Join INsmp with a `[Nation]` title, for example `[Forest]`.
2. Press `N` to open Ims. The key can be changed in Options > Controls > Ims.
3. The top row is your nation chat. Type a message and press Enter.
4. Type `/msg <player> <message>` in normal chat to open a private conversation in Ims. `/tell`, `/w`, `/whisper`, `/dm`, `/reply` and `/r` also go to Ims.
5. Click `+` beside `Chats` to open a searchable player list. Check one or more players, then click `Create chat` or `Create group`. One player opens a direct chat; more than one opens a group chat.
6. Click a conversation in the left list to read or reply to it.
7. Messages show each sender's skin head and name. Middle-click a message to set a reply quote; a reply bar appears above the message box with an `x` to clear it. Right-click a message to copy it, or click the copy icon that appears at the right of the message row on hover.
8. Use a chat's `...` menu to pin, clear, rename (group chats only), manage members (groups), mute, or delete it. Pinned chats appear first, then chats with unread messages, then the most recently active chats. Rename opens a small dialog with Save and Cancel. Right-click the nation row to mute or unmute the nation chat.
9. Click the gear icon for settings: mute notifications, message sound, sound style (Orb, Bell, Chime, Bass), volume slider, and theme.
10. Use the tabs above the search box to switch the view between `All`, `Nation`, and `DMs`. Use the search box to filter the current chat. Scroll the message list and the player list with smooth scrolling. Opening a chat with unread messages shows a `New messages` divider.
10a. Chats are saved per server in `config/ims/servers/<server>/chats.dat`. The old single `config/ims/chats.dat` is copied to the first server you join.
11. Drag the title bar to move the window. Drag the bottom-right corner to resize it.
12. When Ims is closed, new messages show a short sliding notice with the sender's skin head. Press `N` to read them. Notifications and their sound can be toggled in Settings. Muted chats do not show banners or play the message sound.
13. Errors appear in a red outlined message card with one border around the whole error text, no head icon, and no divider between wrapped lines. The same error is not added again when it is already the last line in that chat; only the error sound plays. Failed-whisper detection also matches common server error text such as not found, cannot send, unable to send, was not sent, whisper failed, messages disabled, and ignoring you.

## Nations

The mod reads the first known title in square brackets from the player list display name, team prefix/suffix, public chat, and your own display name.

Known titles: Savanna, Cherry, Taiga, Snow, Forest, Mushroom, Dark Forest, Plains, Jungle, Swamp, Desert, Mesa, Meadows.

Names are matched without case sensitivity. If your title is not found, Ims shows `Nation: unknown title` and will not send nation messages.

## Privacy

A nation message is sent as one private vanilla `/msg` to each online player whose title matches your nation. Nothing is sent to public chat and no player from another nation is added as a recipient. The server and its staff can still see `/msg` commands, as with any vanilla private message.

Players without Ims get a normal private message with an `[Ims]` prefix. If someone from another nation sends a message with an `[Ims]` prefix, Ims puts it in Direct Messages, not in your nation chat.

## Build

Uses Gradle 9.8.2 and Java 25 to run Gradle.

```bash
./gradlew build
```

The jars are written to `v1_21_11/build/libs/` and `v26_3/build/libs/`. Shared code is in `shared/src/main/java`; the small version layers are in `v1_21_11` and `v26_3`.

## Current progress and handoff

### Done

- `Find / New chat` has a searchable player field. The field is not part of the player list.
- The local player is excluded from the recipient list. Group conversations appear in the sidebar.
- Sidebar rows show separate, clipped name and message-preview lines.
- The nation header shows only the nation name. Settings is a separate Ims page with the same translucent panel as the inbox.
- Global Settings contains notification/sound toggles and appearance/theme choices. Per-conversation pin, clear, rename (groups), and delete actions live in the conversation's three-dot menu.
- The sidebar heading is `Chats`, with a small `+` button that opens `Find / New chat`.
- The `Type /msg in chat` empty-sidebar hint is removed.
- The header settings gear uses a pixel drawing inside its click area. A custom SVG gear is still being designed for review and has not been integrated.
- The nation row has a divider below it. Delete confirmation titles are fitted using bold-text width so they stay within the dialog.
- Rename is now offered only for group conversations; individual chats cannot be renamed.
- Unread chats sort below pinned chats and above other conversations.
- Middle-clicking a message inserts a quoted reply in the composer. Right-click copying remains available.
- Each conversation row has a clickable pixel pushpin beside its three-dot menu. It toggles the saved pin state, shows a hollow/filled center, and pops briefly on click.
- Notification banners were already implemented for messages received while Ims is closed; Settings already had notification and sound toggles.
- Offline sends and other Ims validation failures appear in a red outlined error card.

### Still to check in-game

- Open Settings and check the gear, Back button, and controls.
- Open `Chats` and the `+` button, then check the player picker and search field.
- Check an empty conversation list and confirm no old hint is shown.
- Confirm rename is available only for group conversations and the delete title fits on narrow screens.

### Added after the UI polish pass

- Filter tabs `All`, `Nation`, `DMs` above the search box.
- Reply preview bar above the message box with a clear `x`.
- `New messages` divider when opening a chat with unread messages.
- Group `Members` dialog to add or remove group members.
- Settings: `Sound style` (Orb, Bell, Chime, Bass) and a `Volume` slider.
- Per-chat mute (`Mute chat` / `Unmute chat`); right-click the nation row to mute the nation chat.
- Chats are saved per server under `config/ims/servers/<server>/chats.dat`.

### Remaining work

- Build both version JARs and check the new features in-game.
- Check whether server-specific whisper rejection text needs additional matching for the red error cards.

Group messages are sent as individual vanilla `/msg` whispers. A recipient sees them in their Ims inbox; they only appear in that recipient's group view if they have opened a matching group conversation.
