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

package org.monflabs.nashorn.playground.test;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.monflabs.nashorn.api.debugger.DebugListener;
import org.monflabs.nashorn.api.debugger.Debugger;
import org.monflabs.nashorn.api.debugger.PausedEvent;
import org.monflabs.nashorn.playground.Sample;
import org.monflabs.nashorn.playground.ScriptRunner;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/**
 * A debug run after a stopped one: a stop must not leave the worker thread an
 * interrupt that ends the next run at its first pause.
 */
@SuppressWarnings("javadoc")
public class DebugRunTest {
    private ScriptRunner runner;

    @BeforeMethod
    public void start() {
        runner = new ScriptRunner();
    }

    @AfterMethod
    public void stop() {
        runner.close();
    }

    private static Sample sample(final String source) {
        return new Sample("debug", List.of(), "debug", source, null, Map.of(), List.of());
    }

    /** A front end that stops the first run at its first pause, and resumes the others. */
    @Test
    public void aRunAfterAStoppedOneIsNotStopped() throws Exception {
        final String source = "print('run');\n";
        final Debugger debugger = runner.debuggerFor(sample(source));
        final List<String> pauses = new CopyOnWriteArrayList<>();
        final List<Boolean> interrupts = new CopyOnWriteArrayList<>();
        debugger.addListener(new DebugListener() {
            @Override
            public void paused(final PausedEvent event) {
                pauses.add(event.reason().name());
                interrupts.add(Thread.currentThread().isInterrupted());
                if (pauses.size() == 1) {
                    runner.stop();
                    // terminated, not interrupted
                    interrupts.add(Thread.currentThread().isInterrupted());
                } else {
                    event.resume();
                }
            }
        });
        for (int i = 0; i < 3; i++) {
            runner.pauseOnNextRun(true);
            final Recorder recorder = new Recorder();
            runner.run(sample(source), source, false, recorder, recorder);
            final ScriptRunner.Result result = recorder.await(30, "debug run " + i);
            assertNull(result.failure());
            assertEquals(result.terminated(), i == 0);
            assertEquals(recorder.out.toString(), i == 0 ? "" : "run\n");
        }
        assertEquals(pauses.size(), 3);
        assertEquals(interrupts, List.of(false, false, false, false));
    }

    @Test
    public void aDebugRunAfterAnInterruptedRun() throws Exception {
        final String sleeping = "java.lang.Thread.sleep(60000);";
        final Recorder stopped = new Recorder();
        runner.run(sample(sleeping), sleeping, false, stopped, stopped);
        assertTrue(stopped.started.await(30, TimeUnit.SECONDS));
        Thread.sleep(200);
        runner.stop();
        final ScriptRunner.Result first = stopped.await(30, "the stopped run");
        assertTrue(first.terminated(), first + " " + stopped.err);

        final String source = "print('run');\n";
        final List<String> pauses = new CopyOnWriteArrayList<>();
        runner.debuggerFor(sample(source)).addListener(new DebugListener() {
            @Override
            public void paused(final PausedEvent event) {
                pauses.add(event.reason().name());
                event.resume();
            }
        });
        runner.pauseOnNextRun(true);
        final Recorder recorder = new Recorder();
        runner.run(sample(source), source, false, recorder, recorder);
        final ScriptRunner.Result result = recorder.await(30, "the debug run");
        assertTrue(result.ok(), String.valueOf(result.failure()));
        assertEquals(recorder.out.toString(), "run\n");
        assertEquals(pauses.size(), 1);
    }
}
