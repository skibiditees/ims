package com.insmp.ims.core;

public interface ImsPlatform {
	/**
	 * Sends a command to the server. The command has no leading slash.
	 */
	void sendCommand(String command);

	/**
	 * Shows a short message above the hot bar.
	 */
	void sendOverlay(String text);

	/**
	 * Records a notification banner for a message that arrived while the Ims screen was closed.
	 */
	void notify(String sender, String message);

	/**
	 * Plays the new-message sound when it is enabled.
	 */
	void playSound();

	/**
	 * Plays a short sound when an error is shown. It also plays for a repeated error.
	 */
	void playErrorSound();

	/**
	 * Opens the Ims screen when it is not open.
	 */
	void openIms();
}
