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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import org.monflabs.js.debugger.ui.model.CallFrame;
import org.monflabs.js.debugger.ui.model.Scope;

/**
 * The selected frame's scopes as an expandable tree, like Chrome's Scope pane. Each scope and each
 * object is a node whose children are fetched when it is opened. A new pause or frame is merged
 * into the tree, which keeps open what was open; on resume the tree is kept, greyed, until the next
 * pause.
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
        final List<PropertyTree.Row> rows = new ArrayList<>();
        String innermost = null;
        if (frame != null) {
            // several scopes can have the same label (closures): the nth of a label is its key
            final Map<String, Integer> seen = new HashMap<>();
            for (final Scope scope : frame.scopeChain()) {
                final String label = scope.label();
                final int nth = seen.merge(label, 1, Integer::sum);
                final String key = nth == 1 ? label : label + "#" + nth;
                rows.add(new PropertyTree.Row(key, label, scope.object()));
                if (innermost == null
                        && !"global".equals(scope.type())
                        && scope.object() != null
                        && scope.object().expandable()) {
                    innermost = key;
                }
            }
        }
        tree.setStale(false);
        tree.setRows(rows);
        if (innermost != null) {
            // the innermost scope opened the first time, as in Chrome: its variables are what one
            // looks for; closed by the user, it stays closed
            tree.openFirstTime(innermost);
        }
    }

    /** Shows the scopes as stale (resume): the next pause merges its own into them. */
    void clear() {
        tree.setStale(true);
    }

    /**
     * Empties the pane (detach). What was open is still remembered, for the next connection's
     * scopes.
     */
    void reset() {
        tree.setStale(false);
        tree.setRows(List.of());
    }

    /** The labels of the shown rows, scopes and their opened properties, for the tests. */
    List<String> rows() {
        return tree.rows();
    }

    /** Opens a shown row, as a click does, for the tests. */
    void expandRow(final int row) {
        tree.tree.expandRow(row);
    }

    /** Whether the rows are shown as current, for the tests. */
    boolean isCurrent() {
        return tree.tree.isEnabled();
    }
}
