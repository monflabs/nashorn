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

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import java.util.List;
import org.monflabs.js.debugger.ui.model.PropertyEntry;
import org.monflabs.js.debugger.ui.model.RemoteValue;
import org.testng.annotations.Test;

/** A refresh is merged into the tree: what was open stays open, and the rows keep their node. */
public class PropertyTreeTest {

    private static RemoteValue object(final String id) {
        return new RemoteValue("object", null, "Object", "Object", null, null, id);
    }

    private static RemoteValue number(final int n) {
        return new RemoteValue("number", null, null, String.valueOf(n), n, null, null);
    }

    private static PropertyEntry entry(final String name, final RemoteValue value) {
        return new PropertyEntry(name, value, true, true, false);
    }

    // "obj-N" holds a = N and inner, "inner-N" holds x = N: a new pause, a new N
    private static PropertyTree tree() {
        return new PropertyTree((objectId, whenReady) -> {
            final String n = objectId.substring(objectId.indexOf('-') + 1);
            whenReady.accept(objectId.startsWith("obj-")
                    ? List.of(entry("a", number(Integer.parseInt(n))), entry("inner", object("inner-" + n)))
                    : List.of(entry("x", number(Integer.parseInt(n)))));
        });
    }

    private static void pause(final PropertyTree tree, final int n) {
        tree.setRows(List.of(new PropertyTree.Row("obj", "obj: Object", object("obj-" + n))));
    }

    @Test
    public void anOpenedObjectStaysOpenedWithItsNewValues() {
        final PropertyTree tree = tree();
        pause(tree, 1);
        tree.tree.expandRow(0);
        tree.tree.expandRow(2); // inner
        assertEquals(tree.rows(), List.of("obj: Object", "a: 1", "inner: Object", "x: 1"));
        final Object node = tree.tree.getPathForRow(0).getLastPathComponent();
        pause(tree, 2);
        assertEquals(tree.rows(), List.of("obj: Object", "a: 2", "inner: Object", "x: 2"));
        // the same node, updated in place: nothing was rebuilt
        assertTrue(tree.tree.getPathForRow(0).getLastPathComponent() == node);
    }

    @Test
    public void aClosedObjectStaysClosed() {
        final PropertyTree tree = tree();
        pause(tree, 1);
        tree.tree.expandRow(0);
        tree.tree.collapseRow(0);
        pause(tree, 2);
        assertEquals(tree.rows(), List.of("obj: Object"));
        tree.tree.expandRow(0);
        assertEquals(tree.rows(), List.of("obj: Object", "a: 2", "inner: Object"));
    }

    @Test
    public void aRowThatComesBackOpensAsItWas() {
        final PropertyTree tree = tree();
        pause(tree, 1);
        tree.tree.expandRow(0);
        tree.setRows(List.of());
        assertEquals(tree.rows(), List.of());
        pause(tree, 3);
        assertEquals(tree.rows(), List.of("obj: Object", "a: 3", "inner: Object"));
    }

    @Test
    public void aStaleTreeKeepsItsRows() {
        final PropertyTree tree = tree();
        pause(tree, 1);
        tree.tree.expandRow(0);
        tree.setStale(true);
        assertEquals(tree.tree.isEnabled(), false);
        assertEquals(tree.rows(), List.of("obj: Object", "a: 1", "inner: Object"));
        tree.setStale(false);
        pause(tree, 2);
        assertEquals(tree.rows(), List.of("obj: Object", "a: 2", "inner: Object"));
    }

    @Test
    public void aRowOpenedTheFirstTimeStaysClosedOnceTheUserClosedIt() {
        final PropertyTree tree = tree();
        pause(tree, 1);
        tree.openFirstTime("obj");
        assertEquals(tree.rows(), List.of("obj: Object", "a: 1", "inner: Object"));
        tree.tree.collapseRow(0);
        pause(tree, 2);
        tree.openFirstTime("obj");
        assertEquals(tree.rows(), List.of("obj: Object"));
    }

    @Test
    public void rowsAreAddedRemovedAndReorderedByKey() {
        final PropertyTree tree = tree();
        tree.setRows(List.of(new PropertyTree.Row("a", "a: 1", number(1)), new PropertyTree.Row("b", "b: 2", number(2))));
        final Object b = tree.tree.getPathForRow(1).getLastPathComponent();
        tree.setRows(List.of(new PropertyTree.Row("c", "c: 3", number(3)), new PropertyTree.Row("b", "b: 2", number(2))));
        assertEquals(tree.rows(), List.of("c: 3", "b: 2"));
        assertTrue(tree.tree.getPathForRow(1).getLastPathComponent() == b);
    }
}
