package org.moboxmc.MoBoxGame.Proxy.Routing;

import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PlayerSessionFallbackTest {
    @Test
    public void fallbackAttemptsAreLimitedInsideCooldownWindow() {
        PlayerSession session = new PlayerSession(UUID.randomUUID(),"Player");
        assertTrue(session.canAttemptFallback(1000L,5000L,2));
        session.recordFallback(1000L,"login-02");
        assertTrue(session.canAttemptFallback(2000L,5000L,2));
        session.recordFallback(2000L,"lobby-01");
        assertFalse(session.canAttemptFallback(3000L,5000L,2));
        assertTrue(session.canAttemptFallback(7000L,5000L,2));
    }

    @Test
    public void successfulConnectionResetsFallbackGuard() {
        PlayerSession session = new PlayerSession(UUID.randomUUID(),"Player");
        session.recordFallback(1000L,"lobby-01");
        session.resetFallbackGuard();
        assertTrue(session.canAttemptFallback(2000L,5000L,1));
    }
}
