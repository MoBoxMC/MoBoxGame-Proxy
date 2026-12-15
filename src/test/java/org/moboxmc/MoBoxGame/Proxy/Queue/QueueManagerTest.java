package org.moboxmc.MoBoxGame.Proxy.Queue;

import org.junit.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class QueueManagerTest {
    @Test
    public void vipAndNormalQueuesKeepIndependentFifoOrder() {
        QueueManager manager = new QueueManager();
        UUID normalOne = UUID.randomUUID();
        UUID normalTwo = UUID.randomUUID();
        UUID vipOne = UUID.randomUUID();
        UUID vipTwo = UUID.randomUUID();
        manager.join(normalOne,"Normal1","hunter",false);
        manager.join(normalTwo,"Normal2","hunter",false);
        manager.join(vipOne,"Vip1","hunter",true);
        manager.join(vipTwo,"Vip2","hunter",true);

        List<QueueEntry> entries = manager.snapshot("hunter");
        assertEquals(4,entries.size());
        assertEquals(vipOne,entries.get(0).getPlayerUuid());
        assertEquals(normalOne,entries.get(1).getPlayerUuid());
        assertEquals(vipTwo,entries.get(2).getPlayerUuid());
        assertEquals(normalTwo,entries.get(3).getPlayerUuid());
        assertEquals(1,manager.position(vipOne));
        assertEquals(2,manager.position(normalOne));
        assertEquals(3,manager.position(vipTwo));
        assertEquals(4,manager.position(normalTwo));
        assertEquals(2,manager.size("hunter",true));
        assertEquals(2,manager.size("hunter",false));
        assertEquals(4,manager.size("hunter"));
    }

    @Test
    public void rotationStrictlyAlternatesWhenBothQueuesHavePlayers() {
        QueueManager manager = new QueueManager();
        UUID vipOne = UUID.randomUUID();
        UUID vipTwo = UUID.randomUUID();
        UUID normalOne = UUID.randomUUID();
        UUID normalTwo = UUID.randomUUID();
        manager.join(vipOne,"Vip1","hunter",true);
        manager.join(vipTwo,"Vip2","hunter",true);
        manager.join(normalOne,"Normal1","hunter",false);
        manager.join(normalTwo,"Normal2","hunter",false);

        QueueEntry[] expected = new QueueEntry[] {
                manager.find(vipOne),
                manager.find(normalOne),
                manager.find(vipTwo),
                manager.find(normalTwo)
        };
        for (int i = 0; i < expected.length; i++) {
            QueueEntry next = manager.peekNext("hunter");
            assertSame(expected[i],next);
            assertTrue(manager.isVipTurn("hunter") == expected[i].isVip());
            manager.remove(expected[i].getPlayerUuid());
            manager.advanceRotation("hunter",expected[i].isVip());
        }
        assertNull(manager.peekNext("hunter"));
        assertEquals(0,manager.size("hunter"));
    }

    @Test
    public void emptySideFallsBackWithoutPermanentStarvation() {
        QueueManager manager = new QueueManager();
        UUID vipOne = UUID.randomUUID();
        UUID vipTwo = UUID.randomUUID();
        UUID normalOne = UUID.randomUUID();
        manager.join(vipOne,"Vip1","hunter",true);
        manager.join(vipTwo,"Vip2","hunter",true);

        QueueEntry first = manager.peekNext("hunter");
        assertEquals(vipOne,first.getPlayerUuid());
        manager.remove(vipOne);
        manager.advanceRotation("hunter",true);
        assertFalse(manager.isVipTurn("hunter"));

        manager.join(normalOne,"Normal1","hunter",false);
        assertEquals(normalOne,manager.peekNext("hunter").getPlayerUuid());
        manager.remove(normalOne);
        manager.advanceRotation("hunter",false);
        assertTrue(manager.isVipTurn("hunter"));
        assertEquals(vipTwo,manager.peekNext("hunter").getPlayerUuid());

        QueueManager normalOnly = new QueueManager();
        UUID normalA = UUID.randomUUID();
        UUID normalB = UUID.randomUUID();
        UUID vipLate = UUID.randomUUID();
        normalOnly.join(normalA,"NormalA","bedwars",false);
        normalOnly.join(normalB,"NormalB","bedwars",false);
        assertEquals(normalA,normalOnly.peekNext("bedwars").getPlayerUuid());
        normalOnly.remove(normalA);
        normalOnly.advanceRotation("bedwars",false);
        assertTrue(normalOnly.isVipTurn("bedwars"));
        normalOnly.join(vipLate,"VipLate","bedwars",true);
        assertEquals(vipLate,normalOnly.peekNext("bedwars").getPlayerUuid());
        normalOnly.remove(vipLate);
        normalOnly.advanceRotation("bedwars",true);
        assertEquals(normalB,normalOnly.peekNext("bedwars").getPlayerUuid());
    }

    @Test
    public void positionReflectsCurrentFairDispatchOrder() {
        QueueManager manager = new QueueManager();
        UUID vipOne = UUID.randomUUID();
        UUID vipTwo = UUID.randomUUID();
        UUID normalOne = UUID.randomUUID();
        UUID normalTwo = UUID.randomUUID();
        manager.join(vipOne,"Vip1","hunter",true);
        manager.join(vipTwo,"Vip2","hunter",true);
        manager.join(normalOne,"Normal1","hunter",false);
        manager.join(normalTwo,"Normal2","hunter",false);

        manager.remove(vipOne);
        manager.advanceRotation("hunter",true);
        assertEquals(1,manager.position(normalOne));
        assertEquals(2,manager.position(vipTwo));
        assertEquals(3,manager.position(normalTwo));

        manager.rollbackRotation("hunter",true);
        assertEquals(1,manager.position(vipTwo));
        assertEquals(2,manager.position(normalOne));
        assertEquals(3,manager.position(normalTwo));
    }

    @Test
    public void duplicateJoinKeepsSingleEntry() {
        QueueManager manager = new QueueManager();
        UUID player = UUID.randomUUID();
        assertFalse(manager.join(player,"Player","bedwars",false));
        assertTrue(manager.join(player,"Player","bedwars",false));
        assertEquals(1,manager.size("bedwars"));
        assertEquals(1,manager.size("bedwars",false));
        assertEquals(0,manager.size("bedwars",true));
        assertEquals(1,manager.position(player));
        assertFalse(manager.find(player).isVip());
    }

    @Test
    public void joinDifferentGameMovesPlayerWithoutGhost() {
        QueueManager manager = new QueueManager();
        UUID player = UUID.randomUUID();
        manager.join(player,"Player","hunter",true);
        assertFalse(manager.join(player,"Player","deathswap",false));

        assertEquals("deathswap",manager.find(player).getGameId());
        assertEquals(0,manager.size("hunter"));
        assertEquals(1,manager.size("deathswap"));
        assertTrue(manager.snapshot("hunter").isEmpty());
        assertEquals(1,manager.games().size());
        assertEquals("deathswap",manager.games().get(0));
    }

    @Test
    public void leaveRemovesEntryFromCorrectLane() {
        QueueManager manager = new QueueManager();
        UUID normalOne = UUID.randomUUID();
        UUID vip = UUID.randomUUID();
        UUID normalTwo = UUID.randomUUID();
        manager.join(normalOne,"Normal1","deathswap",false);
        manager.join(vip,"Vip","deathswap",true);
        manager.join(normalTwo,"Normal2","deathswap",false);

        QueueEntry left = manager.leave(vip);
        assertEquals("deathswap",left.getGameId());
        assertTrue(left.isVip());
        assertNull(manager.find(vip));
        assertEquals(0,manager.size("deathswap",true));
        List<QueueEntry> entries = manager.snapshot("deathswap");
        assertEquals(2,entries.size());
        assertEquals(normalOne,entries.get(0).getPlayerUuid());
        assertEquals(normalTwo,entries.get(1).getPlayerUuid());
        assertEquals(1,manager.position(normalOne));
        assertEquals(2,manager.position(normalTwo));
    }
}
