package com.insmp.ims.core;

import com.insmp.ims.nation.Nation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Selectable Ims themes. Each biome title is a theme that uses the title's colour
 * and shows the title's flag in the theme picker.
 */
public final class ImsTheme {
	public static final String DEFAULT_ID = "dark";
	private static final List<Theme> ALL;

	static {
		List<Theme> themes = new ArrayList<>();
		themes.add(new Theme("dark", "Dark", null, null, 1f));
		themes.add(new Theme("light", "Light", null, null, 1f));
		themes.add(new Theme("midnight", "Midnight", null, null, 1f));
		themes.add(new Theme("forest", "Forest", null, null, 1f));
		for (Nation nation : Nation.values()) {
			String flag = nation.name().toLowerCase(Locale.ROOT).replace(' ', '_');
			float aspect = nation == Nation.MEADOWS ? 1920f / 1024f : 1f;
			themes.add(new Theme("biome:" + flag, nation.displayName(), nation.color(), flag, aspect));
		}
		ALL = List.copyOf(themes);
	}

	private ImsTheme() {
	}

	public record Theme(String id, String name, Integer tint, String flag, float flagAspect) {
		public boolean hasTint() {
			return tint != null;
		}

		public boolean hasFlag() {
			return flag != null;
		}
	}

	public static List<Theme> all() {
		return ALL;
	}

	public static Theme byId(String id) {
		if (id != null) {
			for (Theme theme : ALL) {
				if (theme.id().equals(id)) {
					return theme;
				}
			}
		}
		return ALL.get(0);
	}

	public static int indexOf(String id) {
		Theme theme = byId(id);
		for (int i = 0; i < ALL.size(); i++) {
			if (ALL.get(i).id().equals(theme.id())) {
				return i;
			}
		}
		return 0;
	}
}
