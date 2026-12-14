package org.moboxmc.MoBoxGame.Proxy.Queue;

import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class QueueLeaveServiceTest {
    @Test
    public void commandLeaveNotifiesAndRemovesEntry() {
        QueueManager manager = new QueueManager();
        QueueLeaveService service = new QueueLeaveService(manager);
        UUID player = UUID.randomUUID();
        manager.join(player,"Player","deathswap",false);

        QueueLeaveOutcome outcome = service.leave(player,QueueLeaveOrigin.COMMAND);

        assertTrue(outcome.shouldNotifyPlayer());
        assertEquals("deathswap",outcome.getEntry().getGameId());
        assertNull(manager.find(player));
    }

    @Test
    public void lobbyMessageLeaveRemovesEntryWithoutNotification() {
        QueueManager manager = new QueueManager();
        QueueLeaveService service = new QueueLeaveService(manager);
        UUID player = UUID.randomUUID();
        manager.join(player,"Player","deathswap",false);

        QueueLeaveOutcome outcome = service.leave(player,QueueLeaveOrigin.LOBBY_MESSAGE);

        assertFalse(outcome.shouldNotifyPlayer());
        assertEquals("deathswap",outcome.getEntry().getGameId());
        assertNull(manager.find(player));
    }

    @Test
    public void lobbyMessageLeaveWhenAbsentIsStillSilent() {
        QueueLeaveService service = new QueueLeaveService(new QueueManager());

        QueueLeaveOutcome outcome = service.leave(UUID.randomUUID(),QueueLeaveOrigin.LOBBY_MESSAGE);

        assertFalse(outcome.shouldNotifyPlayer());
        assertNull(outcome.getEntry());
    }
}
