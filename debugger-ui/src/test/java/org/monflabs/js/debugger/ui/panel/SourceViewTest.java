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

import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JMenuItem;
import java.util.function.Consumer;
import java.awt.geom.Rectangle2D;
import java.awt.event.MouseEvent;
import java.awt.Point;
import java.awt.Component;
import org.monflabs.js.debugger.ui.model.Breakpoint;
import org.monflabs.js.debugger.ui.model.PropertyEntry;
import org.monflabs.js.debugger.ui.model.RemoteValue;
import org.testng.annotations.Test;

/**
 * The source view headless: the gutter toggle reaches the callback once, the
 * model reconciles dots, and the execution pointer leaves nothing behind.
 */
public class SourceViewTest {

    private static SourceView view(final List<String> toggles) {
        return new SourceView("file:///work/x.js", "var a = 1;\nvar b = 2;\nvar c = 3;\n",
                new Font(Font.MONOSPACED, Font.PLAIN, 12), false,
                (url, line) -> toggles.add(url + ":" + line));
    }

    @Test
    public void aGutterToggleReachesTheCallbackOnce() throws Exception {
        final List<String> toggles = new ArrayList<>();
        final SourceView view = view(toggles);
        // a user click is what RSTA turns into toggleBookmark; drive it directly
        view.gutter().toggleBookmark(1);
        assertEquals(toggles, List.of("file:///work/x.js:1"));
    }

    @Test
    public void syncingBreakpointsDoesNotLoopBackAsToggles() throws Exception {
        final List<String> toggles = new ArrayList<>();
        final SourceView view = view(toggles);
        view.syncBreakpoints(List.of(new Breakpoint("file:///work/x.js", 2, null, true, "1", List.of())));
        // the dot was placed by the model, not the user: no callback
        assertTrue(toggles.isEmpty(), "unexpected toggles: " + toggles);
        assertEquals(view.gutter().getBookmarks().length, 1);
    }

    @Test
    public void aResolvedLineMovesTheDot() throws Exception {
        final List<String> toggles = new ArrayList<>();
        final SourceView view = view(toggles);
        // requested line 0 but the server resolved it to line 1
        view.syncBreakpoints(List.of(new Breakpoint("file:///work/x.js", 0, null, true, "1", List.of(1))));
        assertEquals(view.gutter().getBookmarks().length, 1);
        assertEquals(view.textArea().getLineOfOffset(view.gutter().getBookmarks()[0].getMarkedOffset()), 1);
    }

    @Test
    public void aBreakpointOnThePausedLineBecomesOneCombinedGlyph() {
        final List<String> toggles = new ArrayList<>();
        final SourceView view = view(toggles);
        view.setExecutionLine(1);
        // a breakpoint arrives on the very line the engine is paused on: the plain
        // dot is suppressed and a single arrow-over-dot glyph stands for both, so
        // there is exactly one icon on the line rather than two fighting for it
        view.syncBreakpoints(List.of(new Breakpoint("file:///work/x.js", 1, null, true, "1", List.of())));
        assertEquals(view.gutter().getBookmarks().length, 0);
        assertTrue(view.hasExecutionMarker(), "the combined execution glyph is missing");
    }

    @Test
    public void aBreakpointOnAnotherLineKeepsItsDotWhilePaused() throws Exception {
        final List<String> toggles = new ArrayList<>();
        final SourceView view = view(toggles);
        view.setExecutionLine(0);
        view.syncBreakpoints(List.of(new Breakpoint("file:///work/x.js", 2, null, true, "1", List.of())));
        // the arrow on line 0 and a plain dot on line 2 coexist
        assertTrue(view.hasExecutionMarker());
        assertEquals(view.gutter().getBookmarks().length, 1);
        assertEquals(view.textArea().getLineOfOffset(view.gutter().getBookmarks()[0].getMarkedOffset()), 2);
    }

    @Test
    public void theExecutionPointerSetsAndClears() {
        final SourceView view = view(new ArrayList<>());
        view.setExecutionLine(1);
        view.clearExecutionLine();
        // the arrow lives as a tracking icon, not a bookmark; a cleared pointer leaves the bookmarks alone
        assertEquals(view.gutter().getBookmarks().length, 0);
        // and setting it again does not accumulate
        view.setExecutionLine(2);
        view.setExecutionLine(0);
        view.clearExecutionLine();
        assertEquals(view.gutter().getBookmarks().length, 0);
    }

    @Test
    public void theExpressionUnderTheMouseIsTheIdentifierWithItsMembers() {
        final String line = "var x = obj.prop.leaf + a?.b + c[0].d + this.e; return 42;";
        assertEquals(SourceView.expressionAt(line, line.indexOf("leaf") + 1), "obj.prop.leaf");
        assertEquals(SourceView.expressionAt(line, line.indexOf("prop")), "obj.prop");
        assertEquals(SourceView.expressionAt(line, line.indexOf("obj") + 2), "obj");
        // no optional chain or computed member: they could run code, or mean another thing
        assertEquals(SourceView.expressionAt(line, line.indexOf("b +")), "b");
        assertEquals(SourceView.expressionAt(line, line.indexOf("d +")), "d");
        assertEquals(SourceView.expressionAt(line, line.indexOf("this")), "this");
        assertEquals(SourceView.expressionAt(line, line.indexOf("e;")), "this.e");
        // a keyword, a number, an operator: nothing
        assertEquals(SourceView.expressionAt(line, line.indexOf("return")), null);
        assertEquals(SourceView.expressionAt(line, line.indexOf("42")), null);
        assertEquals(SourceView.expressionAt(line, line.indexOf("=")), null);
    }

    /** An inspector that answers at once, recording what it is asked: b is 2, c an object. */
    private static final class Answering implements SourceView.Inspector {
        final List<String> asked = new ArrayList<>();
        final List<String> watched = new ArrayList<>();

        @Override
        public void evaluate(final String expression, final Consumer<RemoteValue> whenReady) {
            asked.add(expression);
            whenReady.accept(
                    switch (expression) {
                        case "b" -> new RemoteValue("number", null, null, "2", 2, null, null);
                        case "c" ->
                                new RemoteValue(
                                        "object", null, "Object", "Object", null, null, "obj-c");
                        default -> null;
                    });
        }

        @Override
        public void fetch(final String objectId, final Consumer<List<PropertyEntry>> whenReady) {
            whenReady.accept(
                    List.of(
                            new PropertyEntry(
                                    "x",
                                    new RemoteValue("number", null, null, "1", 1, null, null),
                                    true,
                                    true,
                                    false)));
        }

        @Override
        public void addWatch(final String expression) {
            watched.add(expression);
        }
    }

    private static MouseEvent hoverAt(final SourceView view, final int offset) throws Exception {
        final Rectangle2D at = view.textArea().modelToView2D(offset);
        final Point point = new Point((int) at.getX() + 2, (int) at.getCenterY());
        return new MouseEvent(
                view.textArea(), MouseEvent.MOUSE_MOVED, 0, 0, point.x, point.y, 0, false);
    }

    @Test
    public void hoveringAVariableShowsItsValueOnceEvaluated() throws Exception {
        final SourceView view = view(new ArrayList<>());
        view.setSize(400, 300);
        view.doLayout();
        view.textArea().setSize(400, 300);
        final Answering inspector = new Answering();
        view.setInspector(inspector);
        final int b = view.textArea().getText().indexOf("b =");
        // the value is asked for, then shown when the mouse is over the variable again
        assertEquals(view.textArea().getToolTipText(hoverAt(view, b)), null);
        assertEquals(view.textArea().getToolTipText(hoverAt(view, b)), "b: 2");
        assertEquals(inspector.asked, List.of("b"));
        // a new pause: asked again
        view.forgetHover();
        view.textArea().getToolTipText(hoverAt(view, b));
        assertEquals(inspector.asked, List.of("b", "b"));
    }

    @Test
    public void withoutAnInspectorThereIsNoTooltip() throws Exception {
        final SourceView view = view(new ArrayList<>());
        view.textArea().setSize(400, 300);
        assertEquals(view.textArea().getToolTipText(hoverAt(view, 4)), null);
    }

    @Test
    public void theSelectionIsAddedToTheWatchesFromTheContextMenu() {
        final SourceView view = view(new ArrayList<>());
        final Answering inspector = new Answering();
        view.setInspector(inspector);
        final String text = view.textArea().getText();
        view.textArea().select(text.indexOf("b"), text.indexOf("b") + 5);
        JMenuItem addWatch = null;
        for (final Component c : view.textArea().getPopupMenu().getComponents()) {
            if (c instanceof JMenuItem item && "Add to Watches".equals(item.getText())) {
                addWatch = item;
            }
        }
        assertTrue(addWatch != null, "no Add to Watches item");
        addWatch.doClick();
        assertEquals(inspector.watched, List.of("b = 2"));
    }

    @Test
    public void hoveringAnObjectShowsItAsATreeThatOpens() throws Exception {
        final SourceView view = view(new ArrayList<>());
        view.textArea().setSize(400, 300);
        final Answering inspector = new Answering();
        view.setInspector(inspector);
        final int c = view.textArea().getText().indexOf("c =");
        // no text tooltip: a popup with the object, opened one level
        assertEquals(view.textArea().getToolTipText(hoverAt(view, c)), null);
        assertEquals(view.popupRows(), List.of("c: Object", "x: 1"));
        assertEquals(view.textArea().getToolTipText(hoverAt(view, c)), null);
        // gone, it comes back on the same variable, from the same value
        view.hidePopup();
        assertEquals(view.popupRows(), null);
        assertEquals(view.textArea().getToolTipText(hoverAt(view, c)), null);
        assertEquals(view.popupRows(), List.of("c: Object", "x: 1"));
        assertEquals(inspector.asked, List.of("c"));
        // a new pause: gone
        view.forgetHover();
        assertEquals(view.popupRows(), null);
    }
}
