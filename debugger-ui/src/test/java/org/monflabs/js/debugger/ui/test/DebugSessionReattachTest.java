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

package org.monflabs.js.debugger.ui.test;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import org.monflabs.js.debugger.ui.model.DebugSession;
import org.monflabs.nashorn.debugger.CdpClientChannel;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/** The callbacks of a connection that run after the session attached to another one. */
@SuppressWarnings("javadoc")
public class DebugSessionReattachTest {

    private Queue<Runnable> tasks;
    private DebugSession session;

    /** A channel whose server answers every request with an empty result. */
    private static final class Channel implements CdpClientChannel {
        ChannelListener listener;
        final List<String> sent = new ArrayList<>();

        @Override
        public void listen(final ChannelListener l) {
            listener = l;
        }

        @Override
        public CompletionStage<?> sendText(final String text) {
            sent.add(text);
            final String id = text.replaceFirst(".*\"id\":\\s*(\\d+).*", "$1");
            listener.onText("{\"id\":" + id + ",\"result\":{}}", true);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public void requestClose() {
            // nothing to close
        }
    }

    @BeforeMethod
    public void setUp() {
        tasks = new ArrayDeque<>();
        session = new DebugSession(tasks::add);
    }

    private void pump() {
        for (Runnable task; (task = tasks.poll()) != null;) {
            task.run();
        }
    }

    @Test
    public void closeOfThePreviousConnection() {
        session.attach(new Channel());
        pump();
        assertEquals(session.state(), DebugSession.State.RUNNING);
        session.detach();
        // the close of the first connection is still queued
        final Channel second = new Channel();
        session.attach(second);
        pump();
        assertEquals(session.state(), DebugSession.State.RUNNING);
        final int before = second.sent.size();
        session.toggleBreakpoint("file:///a.js", 1);
        assertTrue(second.sent.size() > before, "the new connection is in use");
    }

    @Test
    public void eventOfThePreviousConnection() {
        final Channel first = new Channel();
        session.attach(first);
        pump();
        first.listener.onText("{\"method\":\"Debugger.paused\",\"params\":{\"callFrames\":[]}}", true);
        session.detach();
        session.attach(new Channel());
        pump();
        assertEquals(session.state(), DebugSession.State.RUNNING);
    }

    @Test
    public void closeOfTheCurrentConnection() {
        final Channel channel = new Channel();
        session.attach(channel);
        pump();
        channel.listener.onClosed("gone");
        pump();
        assertEquals(session.state(), DebugSession.State.DETACHED);
    }

    @Test
    public void detachWhileConnecting() {
        session.attach("ws://127.0.0.1:1/none");
        session.detach();
        assertEquals(session.state(), DebugSession.State.DETACHED);
    }
}
