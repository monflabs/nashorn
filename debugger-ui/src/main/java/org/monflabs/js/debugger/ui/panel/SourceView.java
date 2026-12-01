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

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.io.InputStream;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.Popup;
import javax.swing.PopupFactory;
import javax.swing.Timer;
import javax.swing.ToolTipManager;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import java.awt.BorderLayout;
import javax.swing.text.BadLocationException;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.fife.ui.rsyntaxtextarea.Theme;
import org.fife.ui.rtextarea.Gutter;
import org.fife.ui.rtextarea.GutterIconInfo;
import org.fife.ui.rtextarea.IconRowEvent;
import org.fife.ui.rtextarea.IconRowListener;
import org.fife.ui.rtextarea.RTextScrollPane;
import org.monflabs.js.debugger.ui.model.Breakpoint;
import org.monflabs.js.debugger.ui.model.RemoteValue;

/**
 * One script's source, read only, with a breakpoint gutter and an execution
 * pointer - the centre of a Chrome Sources tab. Clicking the gutter toggles a
 * breakpoint through the callback; the model then calls {@link #syncBreakpoints}
 * to reconcile the dots (which is how a server-adjusted line moves one). The
 * execution arrow and the paused-line highlight are set and cleared as the
 * engine pauses and resumes.
 */
final class SourceView extends JPanel {
    private static final long serialVersionUID = 1L;

    /** What the view asks of the paused debugger: the values under the mouse, and new watches. */
    interface Inspector extends PropertyTree.PropertySupplier {
        /**
         * Evaluates an expression in the selected frame of the pause.
         *
         * @param expression the expression
         * @param whenReady receives its value, or null when there is none (not paused, or the
         *     expression failed), on the ui thread
         */
        void evaluate(String expression, Consumer<RemoteValue> whenReady);

        /**
         * @param expression an expression to watch
         */
        void addWatch(String expression);
    }

    /** Told when the user toggles a breakpoint on a line. */
    interface BreakpointToggle {
        /** @param url the script url @param line the line, zero based */
        void toggled(String url, int line);
    }

    private final String url;
    private final transient RSyntaxTextArea area;
    private final transient Gutter gutter;
    private final transient BreakpointToggle toggle;
    private final Color highlightColor;
    private boolean syncing;
    private int executionLine = -1;
    private final transient java.util.Set<Integer> breakpointLines = new java.util.HashSet<>();
    private transient GutterIconInfo executionIcon;
    private transient Object executionHighlight;
    private transient Inspector inspector;

    /** The expression under the mouse, and its value once evaluated (null until then). */
    private String hoverExpression;
    private RemoteValue hoverValue;
    private int hoverRequest;
    /** The popup that shows an object under the mouse as a tree, and what it shows. */
    private transient Popup popup;
    private transient JComponent popupContent;
    private transient PropertyTree popupTree;
    private String popupExpression;
    private final transient Timer popupHide = new Timer(POPUP_GRACE_MS, e -> hidePopup());

    SourceView(final String url, final String source, final Font font, final boolean dark, final BreakpointToggle toggle) {
        super(new BorderLayout());
        this.url = url;
        this.toggle = toggle;
        // a bright, semi-transparent wash - fillRect blends the alpha, so the
        // paused line stands out while its text stays readable
        this.highlightColor = dark ? new Color(0x4A, 0x90, 0xE2, 110) : new Color(0xFF, 0xEB, 0x8C, 160);

        // a value tooltip over a variable, as in Chrome, while paused. The text area's own tips
        // (its parsers' notices, none here) are cached per point on macOS, which would keep the
        // empty answer given while the value was being evaluated
        area =
                new RSyntaxTextArea() {
                    private static final long serialVersionUID = 1L;

                    @Override
                    public String getToolTipText(final MouseEvent e) {
                        return hoverTooltip(e);
                    }
                };
        ToolTipManager.sharedInstance().registerComponent(area);
        popupHide.setRepeats(false);
        area.addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(final MouseEvent e) {
                hoverMoved(e);
            }
        });
        area.addMouseListener(
                new MouseAdapter() {
                    // the values show sooner than the other tooltips: half their delay
                    private int initialDelay = -1;

                    @Override
                    public void mouseEntered(final MouseEvent e) {
                        final ToolTipManager tips = ToolTipManager.sharedInstance();
                        if (initialDelay < 0) {
                            initialDelay = tips.getInitialDelay();
                            tips.setInitialDelay(initialDelay / 2);
                        }
                    }

                    @Override
                    public void mouseExited(final MouseEvent e) {
                        if (initialDelay >= 0) {
                            ToolTipManager.sharedInstance().setInitialDelay(initialDelay);
                            initialDelay = -1;
                        }
                        if (popupContent != null && !popupHide.isRunning()) {
                            popupHide.restart();
                        }
                    }
                });
        area.setSyntaxEditingStyle(SyntaxConstants.SYNTAX_STYLE_JAVASCRIPT);
        area.setCodeFoldingEnabled(true);
        area.setBracketMatchingEnabled(true);
        area.setAnimateBracketMatching(false);
        area.setHighlightCurrentLine(false);
        area.setEditable(false);
        applyTheme(area, dark);
        area.setFont(font);
        area.setText(source);
        area.setCaretPosition(0);
        area.discardAllEdits();

        final RTextScrollPane scroll = new RTextScrollPane(area, true);
        scroll.setIconRowHeaderEnabled(true);
        gutter = scroll.getGutter();
        gutter.setBookmarkingEnabled(true);
        gutter.setBookmarkIcon(DebuggerIcons.breakpoint());
        gutter.addIconRowListener(new IconRowListener() {
            @Override
            public void bookmarkAdded(final IconRowEvent e) {
                if (!syncing) {
                    toggle.toggled(SourceView.this.url, e.getLine());
                }
            }

            @Override
            public void bookmarkRemoved(final IconRowEvent e) {
                if (!syncing) {
                    toggle.toggled(SourceView.this.url, e.getLine());
                }
            }
        });
        add(scroll, BorderLayout.CENTER);

        // the selection, added to the watches from the context menu
        final JPopupMenu menu = area.getPopupMenu();
        if (menu != null) {
            final JMenuItem addWatch = new JMenuItem("Add to Watches");
            addWatch.addActionListener(
                    e -> {
                        final String selected = selectedExpression();
                        if (selected != null && inspector != null) {
                            inspector.addWatch(selected);
                        }
                    });
            menu.insert(addWatch, 0);
            menu.insert(new JPopupMenu.Separator(), 1);
            menu.addPopupMenuListener(
                    new PopupMenuListener() {
                        @Override
                        public void popupMenuWillBecomeVisible(final PopupMenuEvent e) {
                            addWatch.setEnabled(inspector != null && selectedExpression() != null);
                        }

                        @Override
                        public void popupMenuWillBecomeInvisible(final PopupMenuEvent e) {
                            // nothing
                        }

                        @Override
                        public void popupMenuCanceled(final PopupMenuEvent e) {
                            // nothing
                        }
                    });
        }
    }

    /** Sets what the view asks of the debugger; without one, no tooltip and no watch to add. */
    void setInspector(final Inspector inspector) {
        this.inspector = inspector;
    }

    /** Forgets the value under the mouse: the pause it was of is over. */
    void forgetHover() {
        hoverExpression = null;
        hoverValue = null;
        hoverRequest++;
        hidePopup();
    }

    /** The selected text as an expression to watch, or null when there is none. */
    String selectedExpression() {
        final String selected = area.getSelectedText();
        if (selected == null) {
            return null;
        }
        final String trimmed = selected.strip();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String hoverTooltip(final MouseEvent e) {
        if (inspector == null) {
            return null;
        }
        final String expression = expressionAt(e.getPoint());
        if (expression == null) {
            return null;
        }
        if (expression.equals(hoverExpression)) {
            if (hoverValue != null && hoverValue.expandable()) {
                // an object is shown by its popup, again once it went
                if (popupTree == null) {
                    showPopup(expression, hoverValue, e.getPoint());
                }
                return null;
            }
            return hoverValue == null ? null : expression + ": " + hoverValue.display();
        }
        hoverExpression = expression;
        hoverValue = null;
        final int request = ++hoverRequest;
        final Point point = e.getPoint();
        inspector.evaluate(
                expression,
                value -> {
                    if (request != hoverRequest || value == null) {
                        return;
                    }
                    hoverValue = value;
                    if (value.expandable()) {
                        showPopup(expression, value, point);
                        return;
                    }
                    // asks again, now that the value is here: the tooltip shows it
                    ToolTipManager.sharedInstance()
                            .mouseMoved(
                                    new MouseEvent(
                                            area,
                                            MouseEvent.MOUSE_MOVED,
                                            System.currentTimeMillis(),
                                            0,
                                            point.x,
                                            point.y,
                                            0,
                                            false));
                });
        return null;
    }

    /**
     * Shows an object under the mouse as a tree that opens like the Scope pane's, below the line.
     * It stays while the mouse is on its expression or in it, and goes a moment after the mouse
     * left both.
     */
    private void showPopup(final String expression, final RemoteValue value, final Point point) {
        hidePopup();
        popupExpression = expression;
        popupTree = new PropertyTree(inspector);
        popupTree.setRows(List.of(new PropertyTree.Row(expression, expression + ": " + value.display(), value)));
        popupTree.openFirstTime(expression);
        final JScrollPane scroll = new JScrollPane(popupTree.tree);
        scroll.setPreferredSize(new Dimension(POPUP_WIDTH, POPUP_HEIGHT));
        final MouseAdapter keep = new MouseAdapter() {
            @Override
            public void mouseEntered(final MouseEvent e) {
                popupHide.stop();
            }

            @Override
            public void mouseExited(final MouseEvent e) {
                final Point inScroll = javax.swing.SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), scroll);
                if (!scroll.contains(inScroll)) {
                    popupHide.restart();
                }
            }
        };
        scroll.addMouseListener(keep);
        popupTree.tree.addMouseListener(keep);
        popupContent = scroll;
        if (area.isShowing()) {
            final Point screen = new Point(point.x, point.y + area.getFont().getSize() + 6);
            javax.swing.SwingUtilities.convertPointToScreen(screen, area);
            popup = PopupFactory.getSharedInstance().getPopup(area, scroll, screen.x, screen.y);
            popup.show();
        }
    }

    void hidePopup() {
        popupHide.stop();
        if (popup != null) {
            popup.hide();
        }
        popup = null;
        popupContent = null;
        popupTree = null;
        popupExpression = null;
    }

    // the mouse left the expression of the popup: it goes, unless the mouse reaches it
    private void hoverMoved(final MouseEvent e) {
        if (popupContent != null) {
            if (popupExpression.equals(expressionAt(e.getPoint()))) {
                popupHide.stop();
            } else if (!popupHide.isRunning()) {
                popupHide.restart();
            }
        }
    }

    /** The rows of the object popup, or null when it is not shown: for the tests. */
    List<String> popupRows() {
        return popupTree == null ? null : popupTree.rows();
    }

    private static final int POPUP_WIDTH = 360;
    private static final int POPUP_HEIGHT = 220;
    private static final int POPUP_GRACE_MS = 400;

    /** The expression under a point of the text: an identifier, with the members before it. */
    String expressionAt(final Point point) {
        final int offset = area.viewToModel2D(point);
        if (offset < 0) {
            return null;
        }
        try {
            final int line = area.getLineOfOffset(offset);
            final int lineStart = area.getLineStartOffset(line);
            final int lineEnd = area.getLineEndOffset(line);
            final String text = area.getText(lineStart, lineEnd - lineStart);
            // the point must be over the text of the line, not past its end
            final java.awt.geom.Rectangle2D at = area.modelToView2D(offset);
            if (at == null || point.x > at.getX() + at.getWidth() + area.getFont().getSize()) {
                return null;
            }
            return expressionAt(text, offset - lineStart);
        } catch (BadLocationException ex) {
            return null;
        }
    }

    /**
     * The expression at an index of a line of source: the identifier there, with the member
     * accesses before it ({@code a.b} for the {@code b} of {@code a.b.c}), or null when the index
     * is not on an identifier (a keyword other than {@code this}, a number, an operator).
     */
    static String expressionAt(final String line, final int index) {
        int start = index;
        int end = index;
        while (end < line.length() && isIdentifierPart(line.charAt(end))) {
            end++;
        }
        while (start > 0 && isIdentifierPart(line.charAt(start - 1))) {
            start--;
        }
        if (start == end || !Character.isJavaIdentifierStart(line.charAt(start))) {
            return null;
        }
        final String name = line.substring(start, end);
        if (KEYWORDS.contains(name)) {
            return null;
        }
        // the member accesses before it: a.b.c, not a?.b or a[0].b
        int from = start;
        while (from > 1 && line.charAt(from - 1) == '.' && line.charAt(from - 2) != '.') {
            int before = from - 1;
            while (before > 0 && isIdentifierPart(line.charAt(before - 1))) {
                before--;
            }
            if (before == from - 1 || !Character.isJavaIdentifierStart(line.charAt(before))) {
                break;
            }
            from = before;
        }
        return line.substring(from, end);
    }

    private static boolean isIdentifierPart(final char c) {
        return Character.isJavaIdentifierPart(c) && c != '\u0000';
    }

    /**
     * The reserved words, which name no variable ({@code this}, which has a value, is not one; nor
     * are the contextual ones, {@code of} or {@code get}, which can be names).
     */
    private static final java.util.Set<String> KEYWORDS =
            java.util.Set.of(
                    "await",
                    "break",
                    "case",
                    "catch",
                    "class",
                    "const",
                    "continue",
                    "debugger",
                    "default",
                    "delete",
                    "do",
                    "else",
                    "export",
                    "extends",
                    "false",
                    "finally",
                    "for",
                    "function",
                    "if",
                    "import",
                    "in",
                    "instanceof",
                    "let",
                    "new",
                    "null",
                    "return",
                    "static",
                    "super",
                    "switch",
                    "throw",
                    "true",
                    "try",
                    "typeof",
                    "var",
                    "void",
                    "while",
                    "with",
                    "yield");

    /** The url this view shows. */
    String url() {
        return url;
    }

    /**
     * Sets the breakpoints for this url; the gutter then shows a dot on each,
     * except the paused line, where a combined arrow-over-dot glyph stands for
     * both. Runs under a guard so its own bookmark changes are not read back as
     * user toggles.
     * @param breakpoints the breakpoints for this url
     */
    void syncBreakpoints(final List<Breakpoint> breakpoints) {
        breakpointLines.clear();
        for (final Breakpoint bp : breakpoints) {
            if (bp.enabled()) {
                breakpointLines.add(bp.resolvedLines().isEmpty() ? bp.line() : bp.resolvedLines().get(0));
            }
        }
        refresh();
    }

    /**
     * Marks a line as the one about to run.
     * @param line the line, zero based
     */
    /** The line the execution arrow is on, or -1 if none. */
    int executionLine() {
        return executionLine;
    }

    void setExecutionLine(final int line) {
        executionLine = line;
        refresh();
        try {
            area.setCaretPosition(area.getLineStartOffset(line));
        } catch (final BadLocationException ignored) {
            // the line is out of range
        }
    }

    /** Removes the execution pointer, if any. */
    void clearExecutionLine() {
        executionLine = -1;
        refresh();
    }

    /**
     * Redraws every gutter marker from the model, so that exactly one icon sits
     * on any line: a breakpoint dot, the paused-line arrow, or - where the two
     * coincide - a single glyph showing both. Rebuilding the bookmarks and the
     * tracking icon together is what keeps them from fighting over one line in
     * the gutter's shared icon list.
     */
    private void refresh() {
        syncing = true;
        try {
            for (final GutterIconInfo info : gutter.getBookmarks()) {
                try {
                    gutter.toggleBookmark(area.getLineOfOffset(info.getMarkedOffset()));
                } catch (final BadLocationException ignored) {
                    // the offset is ours; cannot happen
                }
            }
            for (final int line : breakpointLines) {
                if (line == executionLine) {
                    continue;   // shown as the combined glyph below, not a plain dot
                }
                try {
                    gutter.toggleBookmark(line);
                } catch (final BadLocationException ignored) {
                    // a line past the end; skip it
                }
            }
        } finally {
            syncing = false;
        }
        removeExecutionMarker();
        if (executionLine < 0 || executionLine > area.getLineCount() - 1) {
            return;
        }
        try {
            final javax.swing.Icon icon = breakpointLines.contains(executionLine)
                    ? DebuggerIcons.executionArrowOnBreakpoint() : DebuggerIcons.executionArrow();
            executionIcon = gutter.addLineTrackingIcon(executionLine, icon, "Execution position");
            executionHighlight = area.addLineHighlight(executionLine, highlightColor);
        } catch (final BadLocationException ignored) {
            // the line is out of range; leave it unmarked
        }
    }

    private void removeExecutionMarker() {
        if (executionIcon != null) {
            gutter.removeTrackingIcon(executionIcon);
            executionIcon = null;
        }
        if (executionHighlight != null) {
            area.removeLineHighlight(executionHighlight);
            executionHighlight = null;
        }
    }

    /** Whether an execution pointer is currently drawn, for tests. */
    boolean hasExecutionMarker() {
        return executionIcon != null;
    }

    /** The text area, for tests. */
    RSyntaxTextArea textArea() {
        return area;
    }

    /** The gutter, for tests. */
    Gutter gutter() {
        return gutter;
    }

    private static void applyTheme(final RSyntaxTextArea area, final boolean dark) {
        final String name = dark ? "dark.xml" : "default.xml";
        try (InputStream in = Theme.class.getResourceAsStream("/org/fife/ui/rsyntaxtextarea/themes/" + name)) {
            if (in != null) {
                Theme.load(in).apply(area);
            }
        } catch (final Exception ignored) {
            // keep the default theme
        }
    }
}
