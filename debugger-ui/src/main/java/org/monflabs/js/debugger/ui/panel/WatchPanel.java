/*
 * Copyright (c) 2026, Philippe Riand. All rights reserved.
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 * This code is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License version 2 only, as
 * published by the Free Software Foundation.  Philippe Riand designates this
 * particular file as subject to the "Classpath" exception as provided
 * in the LICENSE file that accompanied this code.
 *
 * This code is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE.  See the GNU General Public License
 * version 2 for more details (a copy is included in the LICENSE file that
 * accompanied this code).
 *
 * You should have received a copy of the GNU General Public License version
 * 2 along with this work; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin St, Fifth Floor, Boston, MA 02110-1301 USA.
 */

package org.monflabs.js.debugger.ui.panel;

import java.awt.BorderLayout;
import java.awt.Insets;
import java.awt.Component;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;

/**
 * Watch expressions, re-evaluated at every pause, like Chrome's Watch pane.
 * Add with the {@code +} in the section title; a context menu adds, edits and
 * removes them. Each row shows the expression and its latest value.
 */
final class WatchPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    private final transient JButton addButton = new JButton("+");
    private final DefaultListModel<String> model = new DefaultListModel<>();
    private final transient JList<String> list = new JList<>(model);
    private final transient Map<String, String> values = new LinkedHashMap<>();
    private final transient Consumer<String> onAdd;
    private final transient Consumer<String> onRemove;

    WatchPanel(final Consumer<String> onAdd, final Consumer<String> onRemove) {
        super(new BorderLayout());
        this.onAdd = onAdd;
        this.onRemove = onRemove;
        list.setCellRenderer(new Renderer());
        list.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(final MouseEvent e) {
                maybePopup(e);
            }

            @Override
            public void mouseReleased(final MouseEvent e) {
                maybePopup(e);
            }
        });

        addButton.setToolTipText("Add a watch expression");
        addButton.setMargin(new Insets(0, 5, 0, 5));
        addButton.setFocusable(false);
        addButton.addActionListener(a -> promptAdd());
        add(new JScrollPane(list), BorderLayout.CENTER);
    }

    /** The compact add-watch button, for the host to place in the section title. */
    JButton addButton() {
        return addButton;
    }

    private void promptAdd() {
        final String expr = JOptionPane.showInputDialog(this, "Expression to watch:");
        if (expr != null && !expr.isEmpty()) {
            add(expr);
        }
    }

    private void maybePopup(final MouseEvent e) {
        if (e.isPopupTrigger()) {
            menuAt(e.getPoint()).show(list, e.getX(), e.getY());
        }
    }

    /** The context menu for a click at {@code point}: row actions only on a row. */
    JPopupMenu menuAt(final Point point) {
        final JPopupMenu menu = new JPopupMenu();
        final int index = rowAt(point);
        if (index >= 0) {
            list.setSelectedIndex(index);
            final String expr = model.get(index);
            final JMenuItem edit = new JMenuItem("Edit…");
            edit.addActionListener(a -> {
                final String entered = JOptionPane.showInputDialog(this, "Expression to watch:", expr);
                if (entered != null && !entered.isEmpty()) {
                    replace(expr, entered);
                }
            });
            menu.add(edit);
            final JMenuItem remove = new JMenuItem("Remove");
            remove.addActionListener(a -> remove(expr));
            menu.add(remove);
            menu.addSeparator();
        }
        final JMenuItem add = new JMenuItem("Add…");
        add.addActionListener(a -> promptAdd());
        menu.add(add);
        final JMenuItem removeAll = new JMenuItem("Remove all");
        removeAll.addActionListener(a -> expressions().forEach(this::remove));
        removeAll.setEnabled(!model.isEmpty());
        menu.add(removeAll);
        return menu;
    }

    // locationToIndex answers the nearest row, even for a click below the last one
    private int rowAt(final Point point) {
        final int index = list.locationToIndex(point);
        final Rectangle bounds = index < 0 ? null : list.getCellBounds(index, index);
        return bounds != null && bounds.contains(point) ? index : -1;
    }

    /** Adds a watch, unless already watched. */
    void add(final String expr) {
        if (!contains(expr)) {
            model.addElement(expr);
            onAdd.accept(expr);
        }
    }

    /** Removes a watch. */
    void remove(final String expr) {
        if (model.removeElement(expr)) {
            values.remove(expr);
            onRemove.accept(expr);
        }
    }

    private void replace(final String expr, final String entered) {
        if (entered.equals(expr) || contains(entered)) {
            return;
        }
        final int index = model.indexOf(expr);
        remove(expr);
        model.add(index, entered);
        onAdd.accept(entered);
    }

    private boolean contains(final String expr) {
        for (int i = 0; i < model.size(); i++) {
            if (model.get(i).equals(expr)) {
                return true;
            }
        }
        return false;
    }

    /** Sets a watch's shown value. */
    void setValue(final String expr, final String value) {
        values.put(expr, value);
        list.repaint();
    }

    /** Clears the shown values (resume/detach), keeping the expressions. */
    void clearValues() {
        values.clear();
        list.repaint();
    }

    /** The current expressions, in order. */
    List<String> expressions() {
        return java.util.Collections.list(model.elements());
    }

    private final class Renderer extends DefaultListCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getListCellRendererComponent(final JList<?> list, final Object value,
                final int index, final boolean selected, final boolean focus) {
            super.getListCellRendererComponent(list, value, index, selected, focus);
            final String expr = String.valueOf(value);
            final String shown = values.get(expr);
            setText(shown == null ? expr : expr + ": " + shown);
            return this;
        }
    }
}
