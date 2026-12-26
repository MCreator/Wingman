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

import com.agentclientprotocol.sdk.client.transport.AgentParameters;
import com.agentclientprotocol.sdk.client.transport.StdioAcpClientTransport;
import com.agentclientprotocol.sdk.json.jackson3.Jackson3AcpJsonMapper;
import com.agentclientprotocol.sdk.spec.AcpClientTransport;
import com.agentclientprotocol.sdk.spec.AcpSchema;
import net.mcreator.io.OS;
import net.mcreator.ui.init.L10N;
import net.mcreator.wingman.util.ExecutableFinder;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.type.TypeFactory;

import javax.annotation.Nullable;
import java.nio.file.Path;
import java.util.*;

public abstract class StdioAcpProvider extends AcpProvider {

	private static final Logger LOG = LogManager.getLogger(StdioAcpProvider.class);

	protected StdioAcpProvider(String id, String name, String description, @Nullable String loginCommand) {
		super(id, name, description, loginCommand);
	}

	public abstract AgentCommand command();

	public Optional<Path> installedExecutable() {
		return command().resolveExecutable();
	}

	@Override public AcpClientTransport transport() {
		AgentCommand command = command();
		Path executable = command.resolveExecutable()
				.orElseThrow(() -> new IllegalStateException(L10N.t("wingman.provider.not_installed.message", name())));

		List<String> commandLine = new ArrayList<>();
		String fileName = executable.getFileName().toString().toLowerCase(Locale.ROOT);
		if (OS.getOS() == OS.WINDOWS && (fileName.endsWith(".cmd") || fileName.endsWith(".bat"))) {
			// Batch scripts, e.g. the shims of npm installed tools, need the command interpreter. With /s, it runs
			// what is inside the outer quotes as is, so the script and its arguments can be quoted on their own
			commandLine.add("cmd.exe");
			commandLine.add("/s");
			commandLine.add("/c");
			StringJoiner script = new StringJoiner(" ", "\"", "\"");
			script.add(quoteForCmd(executable.toString()));
			command.args().forEach(arg -> script.add(quoteForCmd(arg)));
			commandLine.add(script.toString());
		} else {
			commandLine.add(executable.toString());
			commandLine.addAll(command.args());
		}

		// The SDK passes only a few environment variables to the agent by default, but agents expect the whole
		// environment like in a shell (e.g., for tokens or proxies), with PATH covering the tools Wingman finds
		Map<String, String> environment = new HashMap<>(System.getenv());
		environment.put("PATH", ExecutableFinder.searchPathVariable());

		LOG.info("Starting agent {}: {}", name(), commandLine);
		AgentParameters parameters = AgentParameters.builder(commandLine.getFirst())
				.args(commandLine.subList(1, commandLine.size())).env(environment).build();
		// Jackson is provided by MCreator, so it can not see the ACP classes of this plugin when it resolves
		// them by name (deduction-based polymorphic types), unless told which class loader defines them
		JsonMapper jsonMapper = Jackson3AcpJsonMapper.defaultJsonMapper().rebuild().typeFactory(
				TypeFactory.createDefaultInstance().withClassLoader(AcpSchema.class.getClassLoader())).build();
		StdioAcpClientTransport transport = new StdioAcpClientTransport(parameters,
				new Jackson3AcpJsonMapper(jsonMapper));
		transport.setStdErrorHandler(line -> LOG.debug("[{}] {}", id(), line));
		transport.setExceptionHandler(e -> LOG.warn("ACP transport error", e));
		return transport;
	}

	// Quotes a part of a command line of the Windows command interpreter if it would be split or interpreted otherwise
	private static String quoteForCmd(String part) {
		return part.isEmpty() || part.chars().anyMatch(c -> Character.isWhitespace(c) || "&|<>^()".indexOf(c) >= 0) ?
				'"' + part + '"' :
				part;
	}

	protected static AgentCommand command(String executable, String... args) {
		return new AgentCommand(executable, List.of(args));
	}

}
