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

package net.mcreator.wingman.ui;

import net.mcreator.util.image.ImageUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.annotation.Nullable;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.InputEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/**
 * Transfer handler of the message input that turns pasted or dropped images, image files, and long text into
 * attachments. Everything else is handled by the transfer handler the input had before.
 */
final class AttachmentTransferHandler extends TransferHandler {

	private static final Logger LOG = LogManager.getLogger(AttachmentTransferHandler.class);

	@Nullable private final TransferHandler delegate;
	private final BiConsumer<String, BufferedImage> imageTarget;
	private final Predicate<String> textTarget;

	/**
	 * @param delegate    Transfer handler of the text input this handler replaces
	 * @param imageTarget Called with an image to attach and its name, the name is null if the image has none
	 * @param textTarget  Called with pasted text, returns true if it took the text as an attachment
	 */
	AttachmentTransferHandler(@Nullable TransferHandler delegate, BiConsumer<String, BufferedImage> imageTarget,
			Predicate<String> textTarget) {
		this.delegate = delegate;
		this.imageTarget = imageTarget;
		this.textTarget = textTarget;
	}

	@Override public boolean canImport(TransferSupport support) {
		return support.isDataFlavorSupported(DataFlavor.javaFileListFlavor) || support.isDataFlavorSupported(
				DataFlavor.imageFlavor) || (delegate != null && delegate.canImport(support));
	}

	@Override public boolean importData(TransferSupport support) {
		Transferable transferable = support.getTransferable();
		try {
			if (transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
				// Files are only read, a move would let the application they are dragged from delete them
				if (support.isDrop()) {
					support.setDropAction(COPY);
				}
				boolean attached = false;
				for (Object entry : (List<?>) transferable.getTransferData(DataFlavor.javaFileListFlavor)) {
					BufferedImage image = entry instanceof File file && file.isFile() ? ImageIO.read(file) : null;
					if (image != null) {
						imageTarget.accept(((File) entry).getName(), image);
						attached = true;
					}
				}
				if (attached) {
					return true;
				}
			}
			// Text is checked before images, as some applications offer an image rendering of the copied text too
			if (transferable.isDataFlavorSupported(DataFlavor.stringFlavor)) {
				// Dropped text may be a selection moved inside the input, which the text handler has to see
				if (!support.isDrop() && transferable.getTransferData(DataFlavor.stringFlavor) instanceof String text
						&& textTarget.test(text)) {
					return true;
				}
			} else if (transferable.isDataFlavorSupported(DataFlavor.imageFlavor)) {
				if (transferable.getTransferData(DataFlavor.imageFlavor) instanceof Image image) {
					imageTarget.accept(null, ImageUtils.toBufferedImage(image));
					return true;
				}
			}
		} catch (UnsupportedFlavorException | IOException | RuntimeException e) {
			LOG.warn("Failed to attach the pasted content", e);
		}
		return delegate != null && delegate.canImport(support) && delegate.importData(support);
	}

	// Copying, cutting and dragging text out of the input is left to the transfer handler of the input

	@Override public int getSourceActions(JComponent component) {
		return delegate != null ? delegate.getSourceActions(component) : NONE;
	}

	@Override public void exportToClipboard(JComponent component, Clipboard clipboard, int action) {
		if (delegate != null) {
			delegate.exportToClipboard(component, clipboard, action);
		}
	}

	@Override public void exportAsDrag(JComponent component, InputEvent event, int action) {
		if (delegate != null) {
			delegate.exportAsDrag(component, event, action);
		}
	}

}
