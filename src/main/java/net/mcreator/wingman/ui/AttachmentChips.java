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

import net.mcreator.ui.component.util.ComponentUtils;
import net.mcreator.ui.init.L10N;
import net.mcreator.ui.init.UIRES;
import net.mcreator.util.StringUtils;
import net.mcreator.util.image.ImageUtils;
import net.mcreator.wingman.data.Attachment;

import javax.annotation.Nullable;
import javax.swing.*;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.Consumer;

/**
 * Row of chips of the attachments of a message, wrapping to more rows when the chips do not fit the width
 */
final class AttachmentChips extends JPanel {

	private static final int GAP = 4;
	private static final int ARC = 8;

	private static final int NAME_MAX_LENGTH = 28;

	// Thumbnails are cropped to a square of this size, so chips are the same size for any image
	private static final int THUMBNAIL_SIZE = 16;
	private static final Dimension IMAGE_PREVIEW_SIZE = new Dimension(800, 560);
	private static final Dimension SNIPPET_PREVIEW_SIZE = new Dimension(640, 400);

	// Translucent, so the chips fit both the composer and the filled bubble of a user message
	private static final Color CHIP_BACKGROUND = new Color(128, 128, 128, 50);

	AttachmentChips() {
		super(new WrapLayout());
		setOpaque(false);
		// The height depends on the width the chips wrap at, which is only known once the row is laid out
		addComponentListener(new ComponentAdapter() {
			@Override public void componentResized(ComponentEvent e) {
				revalidate();
			}
		});
	}

	/**
	 * @param onOpen   Called when a chip is clicked
	 * @param onRemove Called when the remove button of a chip is clicked, null for chips that can not be removed
	 */
	void setAttachments(List<Attachment> attachments, Consumer<Attachment> onOpen,
			@Nullable Consumer<Attachment> onRemove) {
		removeAll();
		for (Attachment attachment : attachments) {
			add(chip(attachment, onOpen, onRemove));
		}
		revalidate();
		repaint();
	}

	private static JComponent chip(Attachment attachment, Consumer<Attachment> onOpen,
			@Nullable Consumer<Attachment> onRemove) {
		JPanel chip = new JPanel(new BorderLayout(2, 0)) {
			@Override protected void paintComponent(Graphics graphics) {
				Graphics2D g2 = (Graphics2D) graphics.create();
				g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g2.setColor(CHIP_BACKGROUND);
				g2.fillRoundRect(0, 0, getWidth(), getHeight(), ARC, ARC);
				g2.dispose();
				super.paintComponent(graphics);
			}
		};
		chip.setOpaque(false);
		chip.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, onRemove != null ? 2 : 6));

		JLabel label = new JLabel(StringUtils.abbreviateString(attachment.name(), NAME_MAX_LENGTH));
		label.setToolTipText(attachment.name());
		label.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		ComponentUtils.deriveFont(label, 12);
		BufferedImage image = attachment.readImage();
		if (image != null) {
			label.setIcon(new ImageIcon(thumbnail(image)));
		}
		label.addMouseListener(new MouseAdapter() {
			@Override public void mouseClicked(MouseEvent e) {
				if (SwingUtilities.isLeftMouseButton(e)) {
					onOpen.accept(attachment);
				}
			}
		});
		chip.add(label, BorderLayout.CENTER);

		if (onRemove != null) {
			JButton removeButton = new JButton(UIRES.get("close_small"));
			removeButton.setToolTipText(L10N.t("wingman.attachment.remove"));
			removeButton.putClientProperty("JButton.buttonType", "borderless");
			removeButton.setMargin(new Insets(0, 0, 0, 0));
			removeButton.setFocusable(false);
			removeButton.addActionListener(_ -> onRemove.accept(attachment));
			chip.add(removeButton, BorderLayout.EAST);
		}
		return chip;
	}

	/**
	 * Shows the content of the attachment in a dialog
	 *
	 * @param offerInsert If true, a snippet can be turned back to text of the message
	 * @return true if the user chose to insert the snippet as text
	 */
	static boolean showPreview(Component parent, Attachment attachment, boolean offerInsert) {
		boolean insertable = offerInsert && attachment.kind() == Attachment.Kind.SNIPPET;
		JComponent content;
		if (attachment.kind() == Attachment.Kind.IMAGE) {
			BufferedImage image = attachment.readImage();
			if (image == null) {
				return false;
			}
			content = new JLabel(new ImageIcon(fit(image, IMAGE_PREVIEW_SIZE)));
		} else {
			JTextArea text = new JTextArea(attachment.data());
			text.setEditable(false);
			text.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
			text.setCaretPosition(0);
			JScrollPane scroll = new JScrollPane(text);
			scroll.setPreferredSize(SNIPPET_PREVIEW_SIZE);
			content = scroll;
		}

		String close = L10N.t("wingman.attachment.close");
		Object[] options = insertable ? new Object[] { L10N.t("wingman.attachment.insert_as_text"), close } :
				new Object[] { close };
		int choice = JOptionPane.showOptionDialog(SwingUtilities.getWindowAncestor(parent), content, attachment.name(),
				JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, close);
		return insertable && choice == 0;
	}

	// Square thumbnail of the center of the image
	private static Image thumbnail(BufferedImage image) {
		int side = Math.min(image.getWidth(), image.getHeight());
		BufferedImage center = image.getSubimage((image.getWidth() - side) / 2, (image.getHeight() - side) / 2, side,
				side);
		return ImageUtils.resizeAA(center, THUMBNAIL_SIZE);
	}

	// Scales the image down to fit the given size, keeping its aspect ratio. Smaller images are not scaled up
	private static Image fit(BufferedImage image, Dimension size) {
		double scale = Math.min(1,
				Math.min(size.width / (double) image.getWidth(), size.height / (double) image.getHeight()));
		if (scale == 1) {
			return image;
		}
		return ImageUtils.resizeAA(image, Math.max(1, (int) Math.round(image.getWidth() * scale)),
				Math.max(1, (int) Math.round(image.getHeight() * scale)));
	}

	private static final class WrapLayout implements LayoutManager {

		@Override public void addLayoutComponent(String name, Component component) {
		}

		@Override public void removeLayoutComponent(Component component) {
		}

		@Override public Dimension preferredLayoutSize(Container parent) {
			return arrange(parent, false);
		}

		@Override public Dimension minimumLayoutSize(Container parent) {
			return arrange(parent, false);
		}

		@Override public void layoutContainer(Container parent) {
			arrange(parent, true);
		}

		/**
		 * @param apply If true, the components are placed, otherwise only the size they need is computed
		 * @return The size the components need when wrapped at the current width of the parent
		 */
		private static Dimension arrange(Container parent, boolean apply) {
			synchronized (parent.getTreeLock()) {
				Insets insets = parent.getInsets();
				// Before the parent is laid out for the first time, its width is not known and nothing is wrapped
				int available = parent.getWidth() > 0 ?
						Math.max(1, parent.getWidth() - insets.left - insets.right) :
						Integer.MAX_VALUE;
				int x = 0, y = 0, rowHeight = 0, width = 0;
				for (Component component : parent.getComponents()) {
					if (!component.isVisible())
						continue;
					Dimension size = component.getPreferredSize();
					int componentWidth = Math.min(size.width, available);
					if (x > 0 && x + componentWidth > available) {
						x = 0;
						y += rowHeight + GAP;
						rowHeight = 0;
					}
					if (apply) {
						component.setBounds(insets.left + x, insets.top + y, componentWidth, size.height);
					}
					width = Math.max(width, x + componentWidth);
					x += componentWidth + GAP;
					rowHeight = Math.max(rowHeight, size.height);
				}
				return new Dimension(width + insets.left + insets.right, y + rowHeight + insets.top + insets.bottom);
			}
		}

	}

}
