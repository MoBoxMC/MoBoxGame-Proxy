package org.moboxmc.MoBoxGame.Proxy.Queue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class QueueSchedulerTest {
    @Test
    public void processesOneCandidatePerCycleAndAlternatesFairly() {
        QueueManager manager = new QueueManager();
        UUID vipOne = UUID.randomUUID();
        UUID vipTwo = UUID.randomUUID();
        UUID normalOne = UUID.randomUUID();
        UUID normalTwo = UUID.randomUUID();
        manager.join(vipOne,"Vip1","hunter",true);
        manager.join(vipTwo,"Vip2","hunter",true);
        manager.join(normalOne,"Normal1","hunter",false);
        manager.join(normalTwo,"Normal2","hunter",false);
        final List<UUID> dispatched = new ArrayList<UUID>();

        QueueScheduler.CandidateHandler handler = new QueueScheduler.CandidateHandler() {
            @Override
            public QueueScheduler.Decision attempt(String gameId, final QueueEntry entry) {
                return QueueScheduler.Decision.dispatched(new Runnable() {
                    @Override
                    public void run() {
                        dispatched.add(entry.getPlayerUuid());
                    }
                });
            }
        };

        for (int i = 0; i < 4; i++) {
            QueueScheduler.processGame(manager,"hunter",handler);
            assertEquals(i + 1,dispatched.size());
        }

        assertEquals(vipOne,dispatched.get(0));
        assertEquals(normalOne,dispatched.get(1));
        assertEquals(vipTwo,dispatched.get(2));
        assertEquals(normalTwo,dispatched.get(3));
        assertEquals(0,manager.size("hunter"));
    }

    @Test
    public void invalidCandidatesAreRemovedWithinTheirOwnFairTurn() {
        QueueManager manager = new QueueManager();
        UUID vipOffline = UUID.randomUUID();
        UUID vipInGame = UUID.randomUUID();
        UUID vipEligible = UUID.randomUUID();
        UUID normalUnauthenticated = UUID.randomUUID();
        UUID normalNoPermission = UUID.randomUUID();
        UUID normalEligible = UUID.randomUUID();
        manager.join(vipOffline,"VipOffline","hunter",true);
        manager.join(vipInGame,"VipInGame","hunter",true);
        manager.join(vipEligible,"VipEligible","hunter",true);
        manager.join(normalUnauthenticated,"NormalUnauth","hunter",false);
        manager.join(normalNoPermission,"NormalNoPerm","hunter",false);
        manager.join(normalEligible,"NormalEligible","hunter",false);

        final List<UUID> dispatched = new ArrayList<UUID>();
        final Map<UUID,QueueScheduler.Decision> decisions =
                new HashMap<UUID,QueueScheduler.Decision>();
        //离线、已进游戏、未认证、无权限候选按所在队列的公平回合清理，不推进轮转。
        decisions.put(vipOffline,QueueScheduler.Decision.remove());
        decisions.put(vipInGame,QueueScheduler.Decision.remove());
        decisions.put(normalUnauthenticated,QueueScheduler.Decision.remove());
        decisions.put(normalNoPermission,QueueScheduler.Decision.remove());
        decisions.put(vipEligible,dispatchedDecision(vipEligible,dispatched));
        decisions.put(normalEligible,dispatchedDecision(normalEligible,dispatched));

        QueueScheduler.CandidateHandler handler = new QueueScheduler.CandidateHandler() {
            @Override
            public QueueScheduler.Decision attempt(String gameId, QueueEntry entry) {
                QueueScheduler.Decision decision = decisions.get(entry.getPlayerUuid());
                return decision == null ? QueueScheduler.Decision.stop() : decision;
            }
        };

        QueueScheduler.processGame(manager,"hunter",handler);
        assertEquals(1,dispatched.size());
        assertEquals(vipEligible,dispatched.get(0));
        assertNull(manager.find(vipOffline));
        assertNull(manager.find(vipInGame));
        assertNull(manager.find(vipEligible));
        assertNotNull(manager.find(normalUnauthenticated));
        assertNotNull(manager.find(normalNoPermission));
        assertNotNull(manager.find(normalEligible));
        assertFalse(manager.isVipTurn("hunter"));

        QueueScheduler.processGame(manager,"hunter",handler);
        assertEquals(2,dispatched.size());
        assertEquals(normalEligible,dispatched.get(1));
        assertNull(manager.find(normalUnauthenticated));
        assertNull(manager.find(normalNoPermission));
        assertNull(manager.find(normalEligible));
        assertTrue(manager.isVipTurn("hunter"));
    }

    @Test
    public void invalidPreferredCandidateDoesNotHandTurnToOtherLane() {
        QueueManager manager = new QueueManager();
        UUID vipBefore = UUID.randomUUID();
        UUID vipWaiting = UUID.randomUUID();
        UUID normalInvalid = UUID.randomUUID();
        UUID normalValid = UUID.randomUUID();
        manager.join(vipBefore,"VipBefore","hunter",true);
        manager.join(vipWaiting,"VipWaiting","hunter",true);
        manager.join(normalInvalid,"NormalInvalid","hunter",false);
        manager.join(normalValid,"NormalValid","hunter",false);
        manager.remove(vipBefore);
        manager.advanceRotation("hunter",true);
        assertFalse(manager.isVipTurn("hunter"));

        final List<UUID> dispatched = new ArrayList<UUID>();
        QueueScheduler.processGame(manager,"hunter",new QueueScheduler.CandidateHandler() {
            @Override
            public QueueScheduler.Decision attempt(String gameId, QueueEntry entry) {
                if (entry.getPlayerUuid().equals(normalInvalid)) {
                    return QueueScheduler.Decision.remove();
                }
                return dispatchedDecision(entry.getPlayerUuid(),dispatched);
            }
        });

        assertEquals(1,dispatched.size());
        assertEquals(normalValid,dispatched.get(0));
        assertNull(manager.find(normalInvalid));
        assertNull(manager.find(normalValid));
        assertNotNull(manager.find(vipWaiting));
        assertTrue(manager.isVipTurn("hunter"));
    }

    @Test
    public void connectFailureSkipDoesNotConsumeTheFairTurn() {
        QueueManager manager = new QueueManager();
        UUID vipOne = UUID.randomUUID();
        UUID vipTwo = UUID.randomUUID();
        UUID normalOne = UUID.randomUUID();
        manager.join(vipOne,"Vip1","hunter",true);
        manager.join(vipTwo,"Vip2","hunter",true);
        manager.join(normalOne,"Normal1","hunter",false);
        final List<UUID> dispatched = new ArrayList<UUID>();

        QueueScheduler.processGame(manager,"hunter",new QueueScheduler.CandidateHandler() {
            @Override
            public QueueScheduler.Decision attempt(String gameId, QueueEntry entry) {
                if (entry.getPlayerUuid().equals(vipOne)) {
                    //模拟预约或发起连接失败：本轮跳过，保留候选，不推进轮转。
                    return QueueScheduler.Decision.skip();
                }
                return dispatchedDecision(entry.getPlayerUuid(),dispatched);
            }
        });

        assertEquals(1,dispatched.size());
        assertEquals(vipTwo,dispatched.get(0));
        assertNotNull(manager.find(vipOne));
        assertNull(manager.find(vipTwo));
        assertNotNull(manager.find(normalOne));
        assertFalse(manager.isVipTurn("hunter"));
        assertEquals(normalOne,manager.peekNext("hunter").getPlayerUuid());
    }

    @Test
    public void allPreferredLaneFailuresFallBackAndKeepTurnPriority() {
        QueueManager manager = new QueueManager();
        UUID vipOne = UUID.randomUUID();
        UUID normalOne = UUID.randomUUID();
        manager.join(vipOne,"Vip1","hunter",true);
        manager.join(normalOne,"Normal1","hunter",false);
        final List<UUID> dispatched = new ArrayList<UUID>();

        QueueScheduler.processGame(manager,"hunter",new QueueScheduler.CandidateHandler() {
            @Override
            public QueueScheduler.Decision attempt(String gameId, QueueEntry entry) {
                if (entry.getPlayerUuid().equals(vipOne)) {
                    return QueueScheduler.Decision.skip();
                }
                return dispatchedDecision(entry.getPlayerUuid(),dispatched);
            }
        });

        assertEquals(1,dispatched.size());
        assertEquals(normalOne,dispatched.get(0));
        assertNotNull(manager.find(vipOne));
        assertNull(manager.find(normalOne));
        //普通侧成功放行后轮转方向切回 VIP，优先回合没有因跳过而丢失。
        assertTrue(manager.isVipTurn("hunter"));
        assertEquals(vipOne,manager.peekNext("hunter").getPlayerUuid());
    }

    @Test
    public void failedConnectionRollsBackTheFairTurn() {
        QueueManager manager = new QueueManager();
        UUID vipOne = UUID.randomUUID();
        UUID normalOne = UUID.randomUUID();
        UUID vipTwo = UUID.randomUUID();
        manager.join(vipOne,"Vip1","hunter",true);
        manager.join(normalOne,"Normal1","hunter",false);
        manager.join(vipTwo,"Vip2","hunter",true);

        QueueScheduler.processGame(manager,"hunter",new QueueScheduler.CandidateHandler() {
            @Override
            public QueueScheduler.Decision attempt(String gameId, QueueEntry entry) {
                return QueueScheduler.Decision.dispatched(null);
            }
        });
        assertNull(manager.find(vipOne));
        assertFalse(manager.isVipTurn("hunter"));

        //连接失败回调撤销本次推进，下一次仍应优先补上 VIP 队列中的下一位。
        manager.rollbackRotation("hunter",true);
        assertTrue(manager.isVipTurn("hunter"));
        assertEquals(vipTwo,manager.peekNext("hunter").getPlayerUuid());
    }

    @Test
    public void noAvailableBackendStopsWithoutChangingQueueOrRotation() {
        QueueManager manager = new QueueManager();
        UUID vipOne = UUID.randomUUID();
        UUID normalOne = UUID.randomUUID();
        manager.join(vipOne,"Vip1","bedwars",true);
        manager.join(normalOne,"Normal1","bedwars",false);
        final int[] attempts = new int[] { 0 };

        QueueScheduler.processGame(manager,"bedwars",new QueueScheduler.CandidateHandler() {
            @Override
            public QueueScheduler.Decision attempt(String gameId, QueueEntry entry) {
                attempts[0]++;
                return QueueScheduler.Decision.stop();
            }
        });

        assertEquals(1,attempts[0]);
        assertEquals(2,manager.size("bedwars"));
        assertTrue(manager.isVipTurn("bedwars"));
        assertEquals(1,manager.position(vipOne));
        assertEquals(2,manager.position(normalOne));
    }

    private QueueScheduler.Decision dispatchedDecision(final UUID playerUuid,
                                                       final List<UUID> dispatched) {
        return QueueScheduler.Decision.dispatched(new Runnable() {
            @Override
            public void run() {
                dispatched.add(playerUuid);
            }
        });
    }
}
