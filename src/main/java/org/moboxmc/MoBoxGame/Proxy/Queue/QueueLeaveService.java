package org.moboxmc.MoBoxGame.Proxy.Queue;

import java.util.UUID;

/**
 * 统一处理命令与 Lobby 插件消息的离开队列请求。
 */
public final class QueueLeaveService {
    private final QueueManager queues;

    public QueueLeaveService(QueueManager queues) {
        if (queues == null) {
            throw new IllegalArgumentException("队列管理器不能为空");
        }
        this.queues = queues;
    }

    public QueueLeaveOutcome leave(UUID playerUuid, QueueLeaveOrigin origin) {
        QueueEntry entry = queues.leave(playerUuid);
        boolean notify = origin == QueueLeaveOrigin.COMMAND;
        return new QueueLeaveOutcome(entry,notify);
    }
}
