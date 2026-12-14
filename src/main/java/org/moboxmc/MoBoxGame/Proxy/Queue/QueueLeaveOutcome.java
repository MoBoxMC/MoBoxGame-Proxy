package org.moboxmc.MoBoxGame.Proxy.Queue;

/**
 * 离开队列处理结果。
 */
public final class QueueLeaveOutcome {
    private final QueueEntry entry;
    private final boolean notifyPlayer;

    public QueueLeaveOutcome(QueueEntry entry, boolean notifyPlayer) {
        this.entry = entry;
        this.notifyPlayer = notifyPlayer;
    }

    public QueueEntry getEntry() {
        return entry;
    }

    public boolean shouldNotifyPlayer() {
        return notifyPlayer;
    }
}
