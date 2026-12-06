package org.moboxmc.MoBoxGame.Proxy.Routing;

import net.md_5.bungee.api.connection.ProxiedPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 玩家路由会话索引。
 */
public class SessionManager {
    private final Map<UUID,PlayerSession> sessions;

    public SessionManager() {
        this.sessions = new ConcurrentHashMap<UUID,PlayerSession>();
    }

    public PlayerSession getOrCreate(ProxiedPlayer player) {
        if (player == null) {
            return null;
        }
        PlayerSession session = sessions.get(player.getUniqueId());
        if (session == null) {
            PlayerSession created = new PlayerSession(player.getUniqueId(),player.getName());
            PlayerSession existing = sessions.putIfAbsent(player.getUniqueId(),created);
            session = existing == null ? created : existing;
        }
        return session;
    }

    public PlayerSession get(UUID uuid) {
        return uuid == null ? null : sessions.get(uuid);
    }

    public PlayerSession get(ProxiedPlayer player) {
        return player == null ? null : sessions.get(player.getUniqueId());
    }

    public void remove(UUID uuid) {
        if (uuid != null) {
            sessions.remove(uuid);
        }
    }
}
