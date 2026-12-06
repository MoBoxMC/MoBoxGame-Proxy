package org.moboxmc.MoBoxGame.Proxy.Reconnect;

import org.junit.Test;
import org.moboxmc.MoBoxGame.Lib.Model.GameState;

import java.util.Arrays;
import java.util.UUID;

import static org.junit.Assert.assertEquals;

public class ReconnectPolicyTest {
    private final ReconnectSession session = new ReconnectSession(
            UUID.randomUUID(),"hunter-01","hunter","MATCH001",1000L,5000L);
    private final java.util.List<GameState> allowed = Arrays.asList(
            GameState.WAITING,GameState.COUNTDOWN,GameState.RUNNING);

    @Test
    public void sameMatchAndRunningStateIsValid() {
        assertEquals(ReconnectResult.VALID,ReconnectPolicy.evaluate(
                session,2000L,true,"hunter-01","hunter",GameState.RUNNING,"MATCH001",allowed));
    }

    @Test
    public void changedMatchIsRejected() {
        assertEquals(ReconnectResult.MATCH_MISMATCH,ReconnectPolicy.evaluate(
                session,2000L,true,"hunter-01","hunter",GameState.RUNNING,"MATCH002",allowed));
    }

    @Test
    public void matchIdComparisonIsExact() {
        assertEquals(ReconnectResult.MATCH_MISMATCH,ReconnectPolicy.evaluate(
                session,2000L,true,"hunter-01","hunter",GameState.RUNNING,"match001",allowed));
    }

    @Test
    public void expiredSessionIsRejected() {
        assertEquals(ReconnectResult.EXPIRED,ReconnectPolicy.evaluate(
                session,6000L,true,"hunter-01","hunter",GameState.RUNNING,"MATCH001",allowed));
    }

    @Test
    public void disallowedStateIsRejected() {
        assertEquals(ReconnectResult.STATE_INVALID,ReconnectPolicy.evaluate(
                session,2000L,true,"hunter-01","hunter",GameState.ENDING,"MATCH001",allowed));
    }
}
