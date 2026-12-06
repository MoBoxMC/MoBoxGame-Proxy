package org.moboxmc.MoBoxGame.Proxy.Reconnect;

import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 未启用 MySQL 时使用的空重连存储。
 */
public class NoopReconnectStore implements ReconnectStore {
    @Override
    public void initialize() {
    }

    @Override
    public List<ReconnectSession> loadActive(long now) {
        return new ArrayList<ReconnectSession>();
    }

    @Override
    public void save(ReconnectSession session) {
    }

    @Override
    public void remove(UUID playerUuid) {
    }

    @Override
    public void cleanup(long now) {
    }

    @Override
    public Map<UUID,Long> loadBlocked(long now) {
        return new LinkedHashMap<UUID,Long>();
    }

    @Override
    public void block(UUID playerUuid, long blockedUntil) {
    }

    @Override
    public void clearBlock(UUID playerUuid) {
    }

    @Override
    public void close() {
    }
}
