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
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreePath;
import org.monflabs.js.debugger.ui.model.RemoteValue;

/**
 * Watch expressions, re-evaluated at every pause, like Chrome's Watch pane. Add with the {@code +}
 * in the section title; a context menu adds, edits and removes them. Each row shows the expression
 * and its latest value, which opens like an object of the Scope pane; a new value is merged into
 * the tree, which keeps open what was open.
 */
final class WatchPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    private final transient JButton addButton = new JButton("+");
    private final transient PropertyTree tree;
    private final List<String> expressions = new ArrayList<>();

    /** The latest value of each expression: a RemoteValue, or the String of a failure. */
    private final transient Map<String, Object> values = new HashMap<>();

    private final transient Consumer<String> onAdd;
    private final transient Consumer<String> onRemove;

    WatchPanel(
            final Consumer<String> onAdd,
            final Consumer<String> onRemove,
            final PropertyTree.PropertySupplier properties) {
        super(new BorderLayout());
        this.onAdd = onAdd;
        this.onRemove = onRemove;
        tree = new PropertyTree(properties);
        tree.tree.addMouseListener(
                new MouseAdapter() {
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
        add(new JScrollPane(tree.tree), BorderLayout.CENTER);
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
            menuAt(e.getPoint()).show(tree.tree, e.getX(), e.getY());
        }
    }

    /** The context menu for a click at {@code point}: row actions only on a watch's row. */
    JPopupMenu menuAt(final Point point) {
        final JPopupMenu menu = new JPopupMenu();
        final String expr = expressionAt(point);
        if (expr != null) {
            final JMenuItem edit = new JMenuItem("Edit…");
            edit.addActionListener(
                    a -> {
                        final String entered =
                                JOptionPane.showInputDialog(this, "Expression to watch:", expr);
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
        removeAll.setEnabled(!expressions.isEmpty());
        menu.add(removeAll);
        return menu;
    }

    /** The expression of the watch row at a point, or null: a property row is not a watch. */
    private String expressionAt(final Point point) {
        final TreePath path = tree.tree.getPathForLocation(point.x, point.y);
        if (path == null || path.getPathCount() != 2) {
            return null;
        }
        final int index = tree.root.getIndex((DefaultMutableTreeNode) path.getLastPathComponent());
        return index < 0 ? null : expressions.get(index);
    }

    /** Adds a watch, unless already watched. */
    void add(final String expr) {
        if (!expressions.contains(expr)) {
            expressions.add(expr);
            rebuild();
            onAdd.accept(expr);
        }
    }

    /** Removes a watch. */
    void remove(final String expr) {
        if (expressions.remove(expr)) {
            values.remove(expr);
            rebuild();
            onRemove.accept(expr);
        }
    }

    private void replace(final String expr, final String entered) {
        if (entered.equals(expr) || expressions.contains(entered)) {
            return;
        }
        final int index = expressions.indexOf(expr);
        remove(expr);
        expressions.add(index, entered);
        rebuild();
        onAdd.accept(entered);
    }

    /** Sets a watch's value. */
    void setValue(final String expr, final RemoteValue value) {
        values.put(expr, value == null ? RemoteValue.UNDEFINED : value);
        tree.setStale(false);
        rebuild();
    }

    /** Sets a watch that could not be evaluated. */
    void setError(final String expr, final String message) {
        values.put(expr, message);
        tree.setStale(false);
        rebuild();
    }

    /**
     * Shows the values as stale (resume), keeping them, greyed, until the next pause merges its
     * own: what was open stays open.
     */
    void clearValues() {
        tree.setStale(true);
    }

    /** Drops the values (detach), keeping the expressions, to evaluate at the next pause. */
    void forgetValues() {
        values.clear();
        tree.setStale(false);
        rebuild();
    }

    private void rebuild() {
        final List<PropertyTree.Row> rows = new ArrayList<>();
        for (final String expr : expressions) {
            final Object value = values.get(expr);
            if (value instanceof RemoteValue remote) {
                rows.add(new PropertyTree.Row(expr, expr + ": " + remote.display(), remote));
            } else {
                rows.add(
                        new PropertyTree.Row(
                                expr, value == null ? expr : expr + ": " + value, null));
            }
        }
        tree.setRows(rows);
    }

    /** The current expressions, in order. */
    List<String> expressions() {
        return List.copyOf(expressions);
    }

    /** The labels of the shown rows, for the tests. */
    List<String> rows() {
        return tree.rows();
    }

    /** The bounds of a shown row, for the tests. */
    java.awt.Rectangle rowBounds(final int row) {
        return tree.tree.getRowBounds(row);
    }

    /** Whether the values are shown as current, for the tests. */
    boolean isCurrent() {
        return tree.tree.isEnabled();
    }
}
