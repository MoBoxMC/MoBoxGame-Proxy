package org.moboxmc.MoBoxGame.Proxy.reservation;

import org.junit.Test;
import org.moboxmc.MoBoxGame.Lib.Model.RoomReservation;
import org.moboxmc.MoBoxGame.Lib.Platform.LibLogger;

import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class ReservationManagerTest {
    @Test
    public void roomAndPlayerAreExclusive() {
        ReservationManager manager = new ReservationManager(
                new InMemoryReservationStore(),new SilentLogger(),30000L);
        UUID firstPlayer = UUID.randomUUID();
        UUID secondPlayer = UUID.randomUUID();
        RoomReservation first = manager.reserve("hunter-01","hunter",firstPlayer);
        assertNotNull(first);
        assertNull(manager.reserve("hunter-01","hunter",secondPlayer));
        assertNull(manager.reserve("hunter-02","hunter",firstPlayer));
        assertEquals(1,manager.countByRoom("hunter-01"));
        manager.markUsed(first.getReservationId());
        assertEquals(0,manager.countByRoom("hunter-01"));
        assertNotNull(manager.reserve("hunter-02","hunter",firstPlayer));
    }

    @Test
    public void expiredReservationIsRemoved() throws Exception {
        ReservationManager manager = new ReservationManager(
                new InMemoryReservationStore(),new SilentLogger(),20L);
        manager.reserve("bedwars-01","bedwars",UUID.randomUUID());
        Thread.sleep(30L);
        assertEquals(1,manager.expire().size());
        assertEquals(0,manager.activeCount());
    }

    private static class SilentLogger implements LibLogger {
        private boolean debug;
        @Override public void info(String message) { }
        @Override public void warn(String message) { }
        @Override public void error(String message) { }
        @Override public void error(String message, Throwable throwable) { }
        @Override public void debug(String message) { }
        @Override public boolean isDebug() { return debug; }
        @Override public void setDebug(boolean debug) { this.debug = debug; }
    }
}
