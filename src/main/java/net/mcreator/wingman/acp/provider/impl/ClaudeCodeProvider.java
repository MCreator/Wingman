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

package net.mcreator.wingman.acp.provider.impl;

import net.mcreator.wingman.acp.provider.AgentCommand;
import net.mcreator.wingman.acp.provider.StdioAcpProvider;
import net.mcreator.wingman.util.ExecutableFinder;

public final class ClaudeCodeProvider extends StdioAcpProvider {

	public ClaudeCodeProvider() {
		super("claude-code", "Claude Code", "Anthropic's Claude via the claude-agent-acp adapter", "claude auth login");
	}

	@Override public AgentCommand command() {
		// The adapter was published as claude-code-acp before it was renamed, older installs only have that command
		boolean legacyOnly = ExecutableFinder.find("claude-agent-acp").isEmpty() && ExecutableFinder.find(
				"claude-code-acp").isPresent();
		return command(legacyOnly ? "claude-code-acp" : "claude-agent-acp");
	}

}
