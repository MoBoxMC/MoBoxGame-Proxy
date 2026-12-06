package org.moboxmc.MoBoxGame.Proxy.Reconnect;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 测试使用的内存重连存储。
 */
public class InMemoryReconnectStore implements ReconnectStore {
    private final Map<UUID,ReconnectSession> sessions = new LinkedHashMap<UUID,ReconnectSession>();
    private final Map<UUID,Long> blocked = new LinkedHashMap<UUID,Long>();

    @Override
    public void initialize() {
    }

    @Override
    public synchronized List<ReconnectSession> loadActive(long now) {
        List<ReconnectSession> result = new ArrayList<ReconnectSession>();
        for (ReconnectSession session : sessions.values()) {
            if (!session.isExpired(now)) {
                result.add(session);
            }
        }
        return result;
    }

    @Override
    public synchronized void save(ReconnectSession session) {
        sessions.put(session.getPlayerUuid(),session);
    }

    @Override
    public synchronized void remove(UUID playerUuid) {
        sessions.remove(playerUuid);
    }

    @Override
    public synchronized void cleanup(long now) {
        List<UUID> expired = new ArrayList<UUID>();
        for (ReconnectSession session : sessions.values()) {
            if (session.isExpired(now)) {
                expired.add(session.getPlayerUuid());
            }
        }
        for (int i = 0; i < expired.size(); i++) {
            sessions.remove(expired.get(i));
        }
    }

    @Override
    public void close() {
    }

    @Override
    public synchronized Map<UUID,Long> loadBlocked(long now) {
        Map<UUID,Long> result = new LinkedHashMap<UUID,Long>();
        for (Map.Entry<UUID,Long> entry : blocked.entrySet()) {
            if (entry.getValue() > now) {
                result.put(entry.getKey(),entry.getValue());
            }
        }
        return result;
    }

    @Override
    public synchronized void block(UUID playerUuid, long blockedUntil) {
        blocked.put(playerUuid,blockedUntil);
    }

    @Override
    public synchronized void clearBlock(UUID playerUuid) {
        blocked.remove(playerUuid);
    }
}
