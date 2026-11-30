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
import java.util.List;
import java.util.function.Consumer;
import javax.swing.JTree;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeWillExpandListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import org.monflabs.js.debugger.ui.model.PropertyEntry;
import org.monflabs.js.debugger.ui.model.RemoteValue;

/**
 * A tree of values whose objects fetch their properties when first opened: the Scope and Watch
 * panes. Its root is hidden; the panes add their own top-level rows.
 */
final class PropertyTree {

    /** Fetches an object's properties, calling back on the ui thread. */
    interface PropertySupplier {
        /**
         * @param objectId the object @param whenReady receives the properties
         */
        void fetch(String objectId, Consumer<List<PropertyEntry>> whenReady);
    }

    /** A tree node's payload: its label and, when expandable, the value behind it. */
    static final class Node {
        static final Object LOADING = "Loading…";
        final String label;
        final RemoteValue value;

        Node(final String label, final RemoteValue value) {
            this.label = label;
            this.value = value;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    final DefaultMutableTreeNode root = new DefaultMutableTreeNode("root");
    final DefaultTreeModel model = new DefaultTreeModel(root);
    final JTree tree = new JTree(model);
    private final PropertySupplier properties;

    PropertyTree(final PropertySupplier properties) {
        this.properties = properties;
        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.addTreeWillExpandListener(
                new TreeWillExpandListener() {
                    @Override
                    public void treeWillExpand(final TreeExpansionEvent event) {
                        expand((DefaultMutableTreeNode) event.getPath().getLastPathComponent());
                    }

                    @Override
                    public void treeWillCollapse(final TreeExpansionEvent event) {
                        // nothing
                    }
                });
    }

    /** A node for a value: one that can be opened when the value is an object. */
    static DefaultMutableTreeNode node(final String label, final RemoteValue value) {
        final DefaultMutableTreeNode node = new DefaultMutableTreeNode(new Node(label, value));
        if (value != null && value.expandable()) {
            node.add(new DefaultMutableTreeNode(Node.LOADING));
        }
        return node;
    }

    /** Opens a node, fetching its properties. */
    void open(final DefaultMutableTreeNode node) {
        tree.expandPath(new TreePath(node.getPath()));
    }

    private void expand(final DefaultMutableTreeNode node) {
        if (node.getChildCount() != 1
                || !(node.getFirstChild() instanceof DefaultMutableTreeNode child)
                || child.getUserObject() != Node.LOADING) {
            return;
        }
        if (!(node.getUserObject() instanceof Node info)
                || info.value == null
                || info.value.objectId() == null) {
            return;
        }
        properties.fetch(
                info.value.objectId(),
                entries -> {
                    node.removeAllChildren();
                    for (final PropertyEntry entry : entries) {
                        node.add(node(entry.name() + ": " + display(entry), entry.value()));
                    }
                    if (node.getChildCount() == 0) {
                        node.add(new DefaultMutableTreeNode(new Node("(no properties)", null)));
                    }
                    model.reload(node);
                    tree.expandPath(new TreePath(node.getPath()));
                });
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
