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

package net.mcreator.wingman.data;

import javax.annotation.Nullable;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Base64;

/**
 * Something the user attached to a message, as it is stored in the history of the conversation.
 *
 * @param name Name shown to the user and given to the agent
 * @param data Text of a snippet, or the base64 encoded image file. Large images are stored as a smaller preview,
 *             see {@link PendingAttachment}
 */
public record Attachment(Kind kind, String name, String data) {

	public enum Kind {
		IMAGE, SNIPPET
	}

	public static Attachment snippet(String name, String text) {
		return new Attachment(Kind.SNIPPET, name, text);
	}

	/**
	 * @param imageFile Contents of the image file, in a format ImageIO reads
	 */
	public static Attachment image(String name, byte[] imageFile) {
		return new Attachment(Kind.IMAGE, name, Base64.getEncoder().encodeToString(imageFile));
	}

	/**
	 * @return Contents of the stored image file
	 * @throws IllegalArgumentException if the stored data is not valid, e.g. the history file was edited
	 */
	public byte[] imageFile() {
		return Base64.getDecoder().decode(data);
	}

	/**
	 * @return The stored image, null if this is not an image or it can not be read
	 */
	@Nullable public BufferedImage readImage() {
		if (kind != Kind.IMAGE || data == null)
			return null;
		try {
			return ImageIO.read(new ByteArrayInputStream(imageFile()));
		} catch (IOException | IllegalArgumentException e) {
			return null;
		}
	}

}
