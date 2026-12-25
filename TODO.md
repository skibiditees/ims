# Ims - change list

## Done in source (waiting for build and in-game check)
1. Header title moved into the chat area, no longer crosses the sidebar border.
2. Chat titles show player names: `x and z`, or `x, y and z`. Long names are cut with `...`.
   - No more "Group chat with N members" or "Group (N)" in headers or the sidebar.
3. `...` button at the right end of each chat row, vertically centered.
   - Opens Pin/Unpin, Clear conversation, Rename chat (groups only), Delete chat.
   - Rename uses a dedicated dialog with a text box and Save / Cancel buttons. Enter saves, Esc cancels.
   - Delete asks for confirmation first (Delete / Cancel).
4. Chats, messages (with times), custom names, pins and settings are saved in the game folder:
   `config/ims/chats.dat`. They load on game start.
5. "Find / New chat" button removed. Use `+` next to Chats.
6. Message timestamps (HH:mm) shown at the start of each message.
7. Unread count badge (red box with white number) on chats and the nation row.
8. Esc closes confirm box, menu, rename, picker, settings, or the Ims panel.
9. Tab switches to the next chat.
10. Appearance themes are global Settings options. Keep per-conversation controls out of global Settings.
11. Added a divider below the nation row.
12. Delete confirmation title now measures bold text before clipping to the dialog width.
13. Rename is only activated for group chats; individual DMs cannot be renamed.
14. Pinned chats sort first, unread chats follow, then chats sort by most recent activity.
15. Middle-click a message to insert a quote in the composer; right-click still copies the message.
16. Ims validation errors and known offline whisper errors render in a red outlined error card. Direct sends to players absent from the live roster are stopped locally.
17. Incoming-message notification banners and notification/sound settings already exist.
18. Moved pin, clear conversation, group rename, and delete into each chat's three-dot menu. Global Settings now keeps only app-wide notification, sound, and appearance controls.
19. Added a separate clickable pixel pushpin beside each chat's three-dot menu. It toggles pin state with hollow/filled center and a brief pop animation.
20. Group rename now opens a dedicated dialog (text box, Save, Cancel). It no longer uses the message box.
21. Message list and New chat player list scroll with smooth eased animation.
22. A small copy icon appears on the hovered message row. Click it to copy the message.
23. Failed-whisper detection matches more server error text (not online, offline, not found, no such player, cannot/can't send, unable to send, failed to send, was not sent, whisper failed, cannot whisper, does not exist, not accepting messages, messages disabled, ignoring you).
24. New chat picker always opens at the top of the player list. Changing the search text also resets it to the top.
25. Repeated identical errors are not added again when the same error is the last line in that chat. The error sound still plays.
26. Error cards no longer draw a player face (head icon).
27. Pin icon is smaller (10 px) and sits on the first line beside the three-dot button. The chat name is clipped before the pin. The message preview line now uses the full row width and is no longer covered by the pin.
28. Error cards draw one border around the whole error message. No red divider line between wrapped rows.
29. Each error card has a small `x` button at its top right. Click it to dismiss that error.
30. In-chat filter tabs (`All`, `DMs`) above the search box. `DMs` hides the nation row and shows the chat list.
31. Reply preview bar above the message box shows the quoted sender and text, with an `x` to clear it. Middle-click a message to set it; the quote is still added to the sent message.
32. Unread marker: opening a chat with unread messages shows a `New messages` divider before the first unread message.
33. Group member management: group chat menu has `Members`. The dialog lists members, lets you remove a member with `x`, and add a player with the text box and `Add` button. `Done` or Esc closes it. Removing down to one member turns the group into a direct chat.
34. Settings now has a `Sound style` option (Orb, Bell, Chime, Bass) and a `Volume` slider (0-100%).
35. Per-chat mute: `Mute chat` / `Unmute chat` in the chat menu. Right-click the nation row to mute or unmute the nation chat. Muted chats show `Muted` and do not show banners or play the message sound. Groups of 5+ saved in the group member dialog stay available.
36. Chats are stored per server: `config/ims/servers/<server>/chats.dat`. The old `chats.dat` is copied to the first server joined after this update.
37. Server chat folders ignore the port: different ports of the same server share one chat history. All old port-named folders for that server are merged into one file.
38. Version changed to 1.1.

## Not wanted
- Saving window size or position changes. Do not add.
- Delivery/read status marks on messages (green check or red `!`). Removed on request; do not add back.

## Pending
(none)

The light-mode readability item is obsolete because light mode was removed. The theme picker scroll item is obsolete for the same reason. Do not restore themes unless requested.
