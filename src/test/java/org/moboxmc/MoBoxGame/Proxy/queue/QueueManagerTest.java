package org.moboxmc.MoBoxGame.Proxy.queue;

import org.junit.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class QueueManagerTest {
    @Test
    public void vipEntryIsOrderedBeforeNormalPlayers() {
        QueueManager manager = new QueueManager();
        UUID normal = UUID.randomUUID();
        UUID vip = UUID.randomUUID();
        manager.join(normal,"Normal","hunter",false);
        manager.join(vip,"Vip","hunter",true);

        List<QueueEntry> entries = manager.snapshot("hunter");
        assertEquals(2,entries.size());
        assertTrue(entries.get(0).isVip());
        assertEquals(1,manager.position(vip));
        assertEquals(2,manager.position(normal));
    }

    @Test
    public void duplicateJoinKeepsSingleEntry() {
        QueueManager manager = new QueueManager();
        UUID player = UUID.randomUUID();
        assertFalse(manager.join(player,"Player","bedwars",false));
        assertTrue(manager.join(player,"Player","bedwars",false));
        assertEquals(1,manager.size("bedwars"));
        assertEquals(1,manager.position(player));
    }

    @Test
    public void leaveRemovesEntry() {
        QueueManager manager = new QueueManager();
        UUID player = UUID.randomUUID();
        manager.join(player,"Player","deathswap",false);
        assertEquals("deathswap",manager.leave(player).getGameId());
        assertNull(manager.find(player));
    }
}
