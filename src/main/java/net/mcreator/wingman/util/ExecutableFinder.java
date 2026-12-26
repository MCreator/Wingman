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

package net.mcreator.wingman.util;

import net.mcreator.io.OS;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Locates executables on this device the way a shell would, so it can be checked whether a tool is installed
 * before trying to start it.
 */
public final class ExecutableFinder {

	private static final Logger LOG = LogManager.getLogger(ExecutableFinder.class);

	private static final List<String> WINDOWS_EXTENSIONS = List.of(".exe", ".cmd", ".bat", ".com");

	// Common locations of user-installed tools that are often missing from PATH of applications started from a launcher
	private static final List<String> EXTRA_UNIX_DIRECTORIES = List.of("/usr/local/bin", "/opt/homebrew/bin",
			System.getProperty("user.home") + "/.local/bin");

	// Line printed before PATH by the shell, as the profile of the user may print text of its own
	private static final String SHELL_PATH_MARKER = "__WINGMAN_PATH__";

	// PATH of the shell of the user, resolved on first use. Applications started from a launcher (always the case on
	// macOS) do not get the PATH the shell profile sets up, which is where version managers (nvm, fnm, volta, ...) and
	// installers of the agents add their tools, and often node needed to run them
	private static final class ShellPath {

		private static final List<Path> DIRECTORIES = read();

		private static List<Path> read() {
			String shell = System.getenv("SHELL");
			if (OS.getOS() == OS.WINDOWS || shell == null || shell.isBlank())
				return List.of();

			Path output = null;
			try {
				output = Files.createTempFile("wingman-path", ".txt");
				// Interactive login shell, so the profile and the rc file are both loaded like in a terminal. The
				// output goes to a file, so a profile printing a lot or never finishing can not block reading it
				Process process = new ProcessBuilder(shell, "-ilc",
						"echo " + SHELL_PATH_MARKER + "; printenv PATH").redirectInput(new File("/dev/null"))
						.redirectOutput(output.toFile()).redirectError(ProcessBuilder.Redirect.DISCARD).start();
				if (!process.waitFor(5, TimeUnit.SECONDS)) {
					process.destroyForcibly();
					LOG.warn("Shell {} did not report its PATH in time", shell);
					return List.of();
				}

				List<String> lines = Files.readAllLines(output);
				int marker = lines.lastIndexOf(SHELL_PATH_MARKER);
				if (marker < 0 || marker + 1 >= lines.size())
					return List.of();

				List<Path> directories = new ArrayList<>();
				for (String entry : lines.get(marker + 1).split(File.pathSeparator)) {
					if (!entry.isBlank())
						toPath(entry.trim()).ifPresent(directories::add);
				}
				return directories;
			} catch (IOException e) {
				LOG.warn("Failed to read PATH of shell {}", shell, e);
				return List.of();
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				return List.of();
			} finally {
				if (output != null)
					output.toFile().delete();
			}
		}

	}

	// PATH of this process, with PATH of the shell of the user and a few common tool locations added
	private static List<Path> searchPath() {
		List<Path> directories = new ArrayList<>();
		String path = System.getenv("PATH");
		if (path != null) {
			for (String entry : path.split(File.pathSeparator)) {
				if (!entry.isBlank())
					toPath(entry).ifPresent(directories::add);
			}
		}
		if (OS.getOS() != OS.WINDOWS) {
			for (Path directory : ShellPath.DIRECTORIES) {
				if (!directories.contains(directory))
					directories.add(directory);
			}
			for (String extra : EXTRA_UNIX_DIRECTORIES) {
				Path directory = Path.of(extra);
				if (!directories.contains(directory) && Files.isDirectory(directory))
					directories.add(directory);
			}
		}
		return directories;
	}

	public static String searchPathVariable() {
		return searchPath().stream().map(Path::toString).collect(Collectors.joining(File.pathSeparator));
	}

	/**
	 * Finds an executable by name in the search path, or checks the given path directly. On Windows, the usual
	 * extensions of executables and scripts are tried too.
	 */
	public static Optional<Path> find(String executable) {
		if (executable == null || executable.isBlank())
			return Optional.empty();

		Optional<Path> given = toPath(executable.trim());
		if (given.isEmpty())
			return Optional.empty();

		Path path = given.get();
		if (path.getParent() != null)
			return findIn(path.getParent(), path.getFileName().toString());

		for (Path directory : searchPath()) {
			Optional<Path> found = findIn(directory, executable.trim());
			if (found.isPresent())
				return found;
		}
		return Optional.empty();
	}

	private static Optional<Path> findIn(Path directory, String name) {
		List<String> candidates = new ArrayList<>();
		if (OS.getOS() == OS.WINDOWS) {
			// A bare name can not be started on Windows unless it already has an extension
			if (name.contains("."))
				candidates.add(name);
			WINDOWS_EXTENSIONS.forEach(extension -> candidates.add(name + extension));
		} else {
			candidates.add(name);
		}

		for (String candidate : candidates) {
			Path file = directory.resolve(candidate);
			if (Files.isRegularFile(file) && (OS.getOS() == OS.WINDOWS || Files.isExecutable(file)))
				return Optional.of(file);
		}
		return Optional.empty();
	}

	private static Optional<Path> toPath(String path) {
		try {
			return Optional.of(Path.of(path));
		} catch (InvalidPathException e) {
			return Optional.empty();
		}
	}

}
