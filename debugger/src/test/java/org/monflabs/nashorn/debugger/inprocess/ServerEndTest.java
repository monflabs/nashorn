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

package org.monflabs.nashorn.debugger.inprocess;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.monflabs.nashorn.debugger.CdpClientChannel;
import org.testng.annotations.Test;

/** The paused script and the session send at the same time. */
@SuppressWarnings("javadoc")
public class ServerEndTest {

    @Test
    public void messagesSentByTwoThreadsAreDeliveredOneAtATime() throws Exception {
        final AtomicBoolean closed = new AtomicBoolean();
        final ServerEnd server = new ServerEnd(closed);
        final ClientEnd client = new ClientEnd(closed);
        server.setPeer(client);
        client.setPeer(server);
        final AtomicInteger inside = new AtomicInteger();
        final AtomicInteger delivered = new AtomicInteger();
        final AtomicBoolean overlap = new AtomicBoolean();
        client.listen(new CdpClientChannel.ChannelListener() {
            @Override
            public void onText(final CharSequence data, final boolean last) {
                if (inside.incrementAndGet() > 1) {
                    overlap.set(true);
                }
                try {
                    Thread.sleep(2);
                } catch (final InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                delivered.incrementAndGet();
                inside.decrementAndGet();
            }

            @Override
            public void onClosed(final String reason) {
                // not closed here
            }
        });
        final CountDownLatch start = new CountDownLatch(1);
        final List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            threads.add(Thread.ofPlatform().start(() -> {
                try {
                    start.await();
                    for (int n = 0; n < 20; n++) {
                        server.send("message");
                    }
                } catch (final Exception e) {
                    throw new IllegalStateException(e);
                }
            }));
        }
        start.countDown();
        for (final Thread thread : threads) {
            thread.join();
        }
        assertEquals(delivered.get(), 40);
        assertFalse(overlap.get());
    }
}
