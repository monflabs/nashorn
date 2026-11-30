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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.JTree;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeExpansionListener;
import javax.swing.event.TreeWillExpandListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import org.monflabs.js.debugger.ui.model.PropertyEntry;
import org.monflabs.js.debugger.ui.model.RemoteValue;

/**
 * A tree of values whose objects fetch their properties when opened: the Scope and Watch panes. Its
 * root is hidden; a pane gives its top-level rows to {@link #setRows}.
 *
 * <p>A refresh is merged into the tree rather than rebuilding it: a row is known by its key (a
 * scope's label, a watch's expression, a property's name), so the rows that remain keep their node,
 * only the ones whose value changed are repainted, and an opened object fetches its properties
 * again and merges them the same way. Which rows are open is remembered by their path of keys, so a
 * row that goes away and comes back opens again.
 */
final class PropertyTree {

    /** Fetches an object's properties, calling back on the ui thread. */
    interface PropertySupplier {
        /**
         * @param objectId the object @param whenReady receives the properties
         */
        void fetch(String objectId, Consumer<List<PropertyEntry>> whenReady);
    }

    /** A row: its key among its siblings, what it shows, and the value it opens to. */
    record Row(String key, String label, RemoteValue value) {}

    /** A tree node's payload. */
    static final class Node {
        final String key;
        String label;
        RemoteValue value;

        /** Bumped by every fetch of the properties, so that only the latest one is merged. */
        int fetch;

        Node(final String key, final String label, final RemoteValue value) {
            this.key = key;
            this.label = label;
            this.value = value;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final String LOADING = "Loading…";
    private static final String NO_PROPERTIES = "(no properties)";

    final DefaultMutableTreeNode root = new DefaultMutableTreeNode("root");
    final DefaultTreeModel model = new DefaultTreeModel(root);
    final JTree tree = new JTree(model);
    private final PropertySupplier properties;

    /** The key paths of the opened rows. */
    private final Set<List<String>> expanded = new HashSet<>();

    /** The key paths of the top-level rows ever shown, for {@link #openFirstTime}. */
    private final Set<List<String>> seen = new HashSet<>();

    PropertyTree(final PropertySupplier properties) {
        this.properties = properties;
        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.addTreeWillExpandListener(
                new TreeWillExpandListener() {
                    @Override
                    public void treeWillExpand(final TreeExpansionEvent event) {
                        final DefaultMutableTreeNode node =
                                (DefaultMutableTreeNode) event.getPath().getLastPathComponent();
                        if (isPlaceholder(node)) {
                            load(node);
                        }
                    }

                    @Override
                    public void treeWillCollapse(final TreeExpansionEvent event) {
                        // nothing
                    }
                });
        tree.addTreeExpansionListener(
                new TreeExpansionListener() {
                    @Override
                    public void treeExpanded(final TreeExpansionEvent event) {
                        expanded.add(keyPath(event.getPath()));
                    }

                    @Override
                    public void treeCollapsed(final TreeExpansionEvent event) {
                        expanded.remove(keyPath(event.getPath()));
                    }
                });
    }

    /** Merges the top-level rows into the tree. */
    void setRows(final List<Row> rows) {
        merge(root, rows);
        // the hidden root was a leaf while empty: its first rows would stay hidden under it
        final TreePath top = new TreePath(root);
        if (root.getChildCount() > 0 && !tree.isExpanded(top)) {
            tree.expandPath(top);
        }
    }

    /**
     * Shows the rows as stale, values of a former pause (greyed, until the next pause merges its
     * own), or as current.
     */
    void setStale(final boolean stale) {
        tree.setEnabled(!stale);
    }

    /** Opens a top-level row the first time it is shown; later, it stays as the user left it. */
    void openFirstTime(final String key) {
        final List<String> path = List.of(key);
        if (seen.add(path)) {
            expanded.add(path);
            for (int i = 0; i < root.getChildCount(); i++) {
                final DefaultMutableTreeNode child = (DefaultMutableTreeNode) root.getChildAt(i);
                if (child.getUserObject() instanceof Node info && key.equals(info.key)) {
                    reopen(child);
                }
            }
        }
    }

    /** Marks the top-level rows as shown, without opening them. */
    void markSeen(final String key) {
        seen.add(List.of(key));
    }

    private void merge(final DefaultMutableTreeNode parent, final List<Row> rows) {
        final Map<String, Row> byKey = new HashMap<>();
        for (final Row row : rows) {
            byKey.put(row.key(), row);
        }
        final Map<String, DefaultMutableTreeNode> kept = new HashMap<>();
        for (int i = parent.getChildCount() - 1; i >= 0; i--) {
            final DefaultMutableTreeNode child = (DefaultMutableTreeNode) parent.getChildAt(i);
            if (child.getUserObject() instanceof Node info && byKey.containsKey(info.key)) {
                kept.put(info.key, child);
            } else {
                model.removeNodeFromParent(child);
            }
        }
        for (int i = 0; i < rows.size(); i++) {
            final Row row = rows.get(i);
            DefaultMutableTreeNode node = kept.get(row.key());
            if (node == null) {
                node = new DefaultMutableTreeNode(new Node(row.key(), row.label(), row.value()));
                if (expandable(row.value())) {
                    node.add(new DefaultMutableTreeNode(LOADING));
                }
                model.insertNodeInto(node, parent, i);
                reopen(node);
            } else {
                if (parent.getIndex(node) != i) {
                    model.removeNodeFromParent(node);
                    model.insertNodeInto(node, parent, i);
                }
                update(node, row);
            }
        }
        if (rows.isEmpty() && parent != root) {
            model.insertNodeInto(new DefaultMutableTreeNode(NO_PROPERTIES), parent, 0);
        }
    }

    private void update(final DefaultMutableTreeNode node, final Row row) {
        final Node info = (Node) node.getUserObject();
        if (info.value == row.value() && info.label.equals(row.label())) {
            reopen(node);
            return;
        }
        info.label = row.label();
        info.value = row.value();
        model.nodeChanged(node);
        if (!expandable(row.value())) {
            while (node.getChildCount() > 0) {
                model.removeNodeFromParent((DefaultMutableTreeNode) node.getChildAt(0));
            }
            return;
        }
        if (tree.isExpanded(new TreePath(node.getPath()))) {
            // opened: its properties are fetched again and merged
            load(node);
        } else {
            // closed: the properties it held are of the former value, fetched when it opens
            while (node.getChildCount() > 0) {
                model.removeNodeFromParent((DefaultMutableTreeNode) node.getChildAt(0));
            }
            model.insertNodeInto(new DefaultMutableTreeNode(LOADING), node, 0);
            reopen(node);
        }
    }

    /** Opens a node that was open the last time a row of its key path was shown. */
    private void reopen(final DefaultMutableTreeNode node) {
        final TreePath path = new TreePath(node.getPath());
        if (node.getChildCount() > 0
                && expanded.contains(keyPath(path))
                && !tree.isExpanded(path)) {
            tree.expandPath(path);
        }
    }

    private void load(final DefaultMutableTreeNode node) {
        if (!(node.getUserObject() instanceof Node info)
                || info.value == null
                || info.value.objectId() == null) {
            return;
        }
        final int fetch = ++info.fetch;
        properties.fetch(
                info.value.objectId(),
                entries -> {
                    if (fetch != info.fetch || node.getRoot() != root) {
                        return; // a later fetch, or the row is gone
                    }
                    final List<Row> rows = new ArrayList<>();
                    for (final PropertyEntry entry : entries) {
                        rows.add(
                                new Row(
                                        entry.name(),
                                        entry.name() + ": " + display(entry),
                                        entry.value()));
                    }
                    merge(node, rows);
                    final TreePath path = new TreePath(node.getPath());
                    if (expanded.contains(keyPath(path))) {
                        tree.expandPath(path);
                    }
                });
    }

    private static boolean isPlaceholder(final DefaultMutableTreeNode node) {
        return node.getChildCount() == 1
                && ((DefaultMutableTreeNode) node.getFirstChild()).getUserObject() == LOADING;
    }

    private static boolean expandable(final RemoteValue value) {
        return value != null && value.expandable();
    }

    private static List<String> keyPath(final TreePath path) {
        final List<String> keys = new ArrayList<>();
        for (final Object part : path.getPath()) {
            if (part instanceof DefaultMutableTreeNode n
                    && n.getUserObject() instanceof Node info) {
                keys.add(info.key);
            }
        }
        return keys;
    }

    private static String display(final PropertyEntry entry) {
        if (entry.wasThrown()) {
            return "(throws)";
        }
        return entry.value() == null ? "undefined" : entry.value().display();
    }

    /** The labels of the shown rows, for the tests. */
    List<String> rows() {
        final List<String> rows = new ArrayList<>();
        for (int i = 0; i < tree.getRowCount(); i++) {
            rows.add(String.valueOf(tree.getPathForRow(i).getLastPathComponent()));
        }
        return rows;
    }
}
