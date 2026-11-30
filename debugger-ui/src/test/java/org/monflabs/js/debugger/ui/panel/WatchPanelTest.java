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

import java.awt.Component;
import java.awt.Point;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import org.testng.annotations.Test;

/** A right-click opens a menu; it never removes a watch by itself. */
public class WatchPanelTest {

    private static final class Fixture {
        final List<String> removed = new ArrayList<>();
        final WatchPanel panel = new WatchPanel(e -> { }, removed::add);

        Point firstRow() {
            final JList<?> list = (JList<?>) ((JScrollPane) panel.getComponent(0)).getViewport().getView();
            list.setSize(200, 400);
            return list.getCellBounds(0, 0).getLocation();
        }
    }

    private static List<String> labels(final JPopupMenu menu) {
        final List<String> labels = new ArrayList<>();
        for (final Component c : menu.getComponents()) {
            if (c instanceof JMenuItem item) {
                labels.add(item.getText());
            }
        }
        return labels;
    }

    private static void click(final JPopupMenu menu, final String label) {
        for (final Component c : menu.getComponents()) {
            if (c instanceof JMenuItem item && item.getText().equals(label)) {
                item.doClick();
            }
        }
    }

    @Test
    public void rightClickingARowOffersToEditOrRemoveIt() {
        final Fixture f = new Fixture();
        f.panel.add("a");
        f.panel.add("b");
        final JPopupMenu menu = f.panel.menuAt(f.firstRow());
        assertEquals(labels(menu), List.of("Edit…", "Remove", "Add…", "Remove all"));
        assertEquals(f.removed, List.of());
        click(menu, "Remove");
        assertEquals(f.removed, List.of("a"));
        assertEquals(f.panel.expressions(), List.of("b"));
    }

    @Test
    public void rightClickingBelowTheRowsTargetsNoRow() {
        final Fixture f = new Fixture();
        f.panel.add("a");
        f.firstRow();
        final JPopupMenu menu = f.panel.menuAt(new Point(10, 300));
        assertEquals(labels(menu), List.of("Add…", "Remove all"));
        assertEquals(f.panel.expressions(), List.of("a"));
    }

    @Test
    public void removeAllRemovesEveryWatch() {
        final Fixture f = new Fixture();
        f.panel.add("a");
        f.panel.add("b");
        f.firstRow();
        click(f.panel.menuAt(new Point(10, 300)), "Remove all");
        assertEquals(f.removed, List.of("a", "b"));
        assertEquals(f.panel.expressions(), List.of());
    }
}
