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
import java.util.List;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.tree.DefaultMutableTreeNode;
import org.monflabs.js.debugger.ui.model.CallFrame;
import org.monflabs.js.debugger.ui.model.Scope;

/**
 * The selected frame's scopes as an expandable tree, like Chrome's Scope pane. Each scope and each
 * object is a node whose children are fetched lazily when it is first expanded; the whole tree is
 * cleared on resume, when the object ids it holds go stale.
 */
final class ScopesPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    private final transient PropertyTree tree;

    ScopesPanel(final PropertyTree.PropertySupplier properties) {
        super(new BorderLayout());
        tree = new PropertyTree(properties);
        add(new JScrollPane(tree.tree), BorderLayout.CENTER);
    }

    /** Shows a frame's scope chain. */
    void setFrame(final CallFrame frame) {
        tree.root.removeAllChildren();
        DefaultMutableTreeNode open = null;
        if (frame != null) {
            for (final Scope scope : frame.scopeChain()) {
                final DefaultMutableTreeNode node =
                        PropertyTree.node(scope.label(), scope.object());
                if (open == null && node.getChildCount() > 0 && !"global".equals(scope.type())) {
                    open = node;
                }
                tree.root.add(node);
            }
        }
        tree.model.reload();
        if (open != null) {
            // the innermost scope opened, as in Chrome: its variables are what one looks for
            tree.open(open);
        }
    }

    /** Empties the tree (resume: the ids are stale). */
    void clear() {
        tree.root.removeAllChildren();
        tree.model.reload();
    }

    /** The labels of the shown rows, scopes and their opened properties, for the tests. */
    List<String> rows() {
        return tree.rows();
    }
}
