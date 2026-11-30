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

import java.util.ArrayList;
import java.util.List;
import org.monflabs.js.debugger.ui.model.CallFrame;
import org.monflabs.js.debugger.ui.model.PropertyEntry;
import org.monflabs.js.debugger.ui.model.RemoteValue;
import org.monflabs.js.debugger.ui.model.Scope;
import org.testng.annotations.Test;

/** The innermost scope of a paused frame is shown opened, as in Chrome; the global one is not. */
public class ScopesPanelTest {

    private static RemoteValue object(final String id) {
        return new RemoteValue("object", null, "Object", "Object", null, null, id);
    }

    private static PropertyEntry number(final String name, final int value) {
        return new PropertyEntry(name, new RemoteValue("number", null, null, String.valueOf(value), value, null, null),
                true, true, false);
    }

    private static final class Fixture {
        final List<String> fetched = new ArrayList<>();
        final ScopesPanel panel = new ScopesPanel((objectId, whenReady) -> {
            fetched.add(objectId);
            if (objectId.startsWith("local-")) {
                // a step: local-N holds o, an object o-N holding v = N
                whenReady.accept(List.of(new PropertyEntry("o", object("o-" + objectId.substring(6)), true, true, false)));
                return;
            }
            if (objectId.startsWith("o-")) {
                whenReady.accept(List.of(number("v", Integer.parseInt(objectId.substring(2)))));
                return;
            }
            whenReady.accept("script".equals(objectId) ? List.of(number("top", 2), number("c", 3)) : List.of(number("x", 1)));
        });
    }

    private static CallFrame frame(final Scope... scopes) {
        return new CallFrame("0", "", "file:///a.js", "1", 0, 0, List.of(scopes), null);
    }

    @Test
    public void theInnermostScopeIsOpened() {
        final Fixture f = new Fixture();
        f.panel.setFrame(frame(new Scope("script", null, object("script")), new Scope("global", "global", object("global"))));
        assertEquals(f.fetched, List.of("script"));
        assertEquals(f.panel.rows(), List.of("Script", "top: 2", "c: 3", "Global: global"));
    }

    @Test
    public void aFrameWithOnlyTheGlobalScopeOpensNothing() {
        final Fixture f = new Fixture();
        f.panel.setFrame(frame(new Scope("global", "global", object("global"))));
        assertEquals(f.fetched, List.of());
        assertEquals(f.panel.rows(), List.of("Global: global"));
    }

    @Test
    public void aStepKeepsWhatWasOpen() {
        final Fixture f = new Fixture();
        f.panel.setFrame(frame(new Scope("local", "f", object("local-1"))));
        assertEquals(f.panel.rows(), List.of("Local: f", "o: Object"));
        f.panel.expandRow(1);
        assertEquals(f.panel.rows(), List.of("Local: f", "o: Object", "v: 1"));
        // resume: kept, greyed; the next pause is merged in
        f.panel.clear();
        assertEquals(f.panel.isCurrent(), false);
        assertEquals(f.panel.rows(), List.of("Local: f", "o: Object", "v: 1"));
        f.panel.setFrame(frame(new Scope("local", "f", object("local-2"))));
        assertEquals(f.panel.isCurrent(), true);
        assertEquals(f.panel.rows(), List.of("Local: f", "o: Object", "v: 2"));
    }

    @Test
    public void detachingEmptiesThePane() {
        final Fixture f = new Fixture();
        f.panel.setFrame(frame(new Scope("local", "f", object("local-1"))));
        f.panel.clear();
        f.panel.reset();
        assertEquals(f.panel.rows(), List.of());
        assertEquals(f.panel.isCurrent(), true);
    }
}
