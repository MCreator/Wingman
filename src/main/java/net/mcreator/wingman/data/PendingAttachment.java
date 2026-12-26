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

import net.mcreator.util.image.ImageUtils;

import javax.annotation.Nullable;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Attachment of a message that is being composed or sent. The history keeps images that are small as they are,
 * and only a preview of the larger ones, so the conversation files stay small. The agent always gets the full image,
 * which is kept in memory until the message is sent.
 *
 * @param stored    The attachment as it is kept in the history
 * @param fullImage PNG file of the image in full size, null if the stored attachment is not a preview
 */
public record PendingAttachment(Attachment stored, @Nullable byte[] fullImage) {

	// Images with a PNG file up to this size are stored as they are
	private static final int ORIGINAL_MAX_BYTES = 100 * 1024;

	// Length of the longer side of the preview stored of larger images, and its quality when it has to be a JPEG
	private static final int PREVIEW_MAX_SIZE = 512;
	private static final float PREVIEW_QUALITY = 0.8f;

	public static PendingAttachment snippet(String name, String text) {
		return new PendingAttachment(Attachment.snippet(name, text), null);
	}

	public static PendingAttachment image(String name, BufferedImage image) throws IOException {
		ByteArrayOutputStream png = new ByteArrayOutputStream();
		if (!ImageIO.write(image, "png", png))
			throw new IOException("The image can not be written as PNG");

		if (png.size() > ORIGINAL_MAX_BYTES)
			return new PendingAttachment(Attachment.image(name, previewFile(image)), png.toByteArray());
		return new PendingAttachment(Attachment.image(name, png.toByteArray()), null);
	}

	/**
	 * @return PNG file of the image in full size
	 */
	public byte[] fullImageFile() {
		return fullImage != null ? fullImage : stored.imageFile();
	}

	private static byte[] previewFile(BufferedImage image) throws IOException {
		double scale = Math.min(1, PREVIEW_MAX_SIZE / (double) Math.max(image.getWidth(), image.getHeight()));
		int width = Math.max(1, (int) Math.round(image.getWidth() * scale));
		int height = Math.max(1, (int) Math.round(image.getHeight() * scale));

		Image scaled = scale < 1 ? ImageUtils.resizeAA(image, width, height) : image;

		// PNG is lossless and keeps transparency, so it is preferred when the preview is small enough as one. This is
		// the case for images with flat colors, like textures and screenshots of the interface
		ByteArrayOutputStream png = new ByteArrayOutputStream();
		if (ImageIO.write(ImageUtils.toBufferedImage(scaled), "png", png) && png.size() <= ORIGINAL_MAX_BYTES)
			return png.toByteArray();

		// JPEG has no transparency, so the image is drawn over a white background
		BufferedImage preview = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D g2 = preview.createGraphics();
		g2.setColor(Color.WHITE);
		g2.fillRect(0, 0, width, height);
		g2.drawImage(scaled, 0, 0, null);
		g2.dispose();

		ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
		ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
		try (ImageOutputStream output = ImageIO.createImageOutputStream(jpeg)) {
			ImageWriteParam param = writer.getDefaultWriteParam();
			param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
			param.setCompressionQuality(PREVIEW_QUALITY);
			writer.setOutput(output);
			writer.write(null, new IIOImage(preview, null, null), param);
		} finally {
			writer.dispose();
		}
		return jpeg.toByteArray();
	}

}
