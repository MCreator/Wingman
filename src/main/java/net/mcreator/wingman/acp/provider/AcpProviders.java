/*
 * MCreator (https://mcreator.net/)
 * Copyright (C) 2012-2020, Pylo
 * Copyright (C) 2020-2026, Pylo, opensource contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package net.mcreator.wingman.acp.provider;

import net.mcreator.wingman.acp.provider.impl.*;
import net.mcreator.wingman.preferences.WingmanPreferences;

import java.util.List;
import java.util.Optional;

public final class AcpProviders {

	public static final AcpProvider CUSTOM = new CustomAcpProvider();

	public static final List<AcpProvider> ALL = List.of(
			//@formatter:off
			new CursorProvider(),
			new GitHubCopilotProvider(),
			new ClaudeCodeProvider(),
			new CodexProvider(),
			new OpenCodeProvider(),
			new GeminiProvider(),
			new GooseProvider(),
			new QwenCodeProvider(),
			CUSTOM
			//@formatter:on
	);

	public static Optional<AcpProvider> byId(String id) {
		return ALL.stream().filter(provider -> provider.id().equals(id)).findFirst();
	}

	/**
	 * @return The provider chosen in the preferences. If none is chosen yet, the first provider found installed
	 * is chosen and stored, falling back to the custom provider when no known agent is installed.
	 */
	public static AcpProvider selected() {
		Optional<AcpProvider> chosen = byId(WingmanPreferences.get().provider.get());
		if (chosen.isPresent())
			return chosen.get();

		AcpProvider detected = ALL.stream().filter(provider -> provider != CUSTOM)
				.filter(provider -> provider instanceof StdioAcpProvider stdio && stdio.installedExecutable()
						.isPresent()).findFirst().orElse(CUSTOM);
		WingmanPreferences.get().provider.set(detected.id());
		return detected;
	}

}
