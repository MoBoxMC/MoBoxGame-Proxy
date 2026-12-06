package org.moboxmc.MoBoxGame.Proxy.Reconnect;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 断线重连会话持久化接口。
 */
public interface ReconnectStore {
    void initialize() throws Exception;

    List<ReconnectSession> loadActive(long now) throws Exception;

    void save(ReconnectSession session) throws Exception;

    void remove(UUID playerUuid) throws Exception;

    void cleanup(long now) throws Exception;

    Map<UUID,Long> loadBlocked(long now) throws Exception;

    void block(UUID playerUuid, long blockedUntil) throws Exception;

    void clearBlock(UUID playerUuid) throws Exception;

    void close();
}
