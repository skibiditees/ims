package com.insmp.ims.model;

public record ChatLine(long timestamp, LineKind kind, String sender, String text, boolean mine) {

	public enum LineKind {
		NATION,
		DM,
		SYSTEM,
		ERROR
	}
}
