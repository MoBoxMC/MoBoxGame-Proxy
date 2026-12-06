package org.moboxmc.MoBoxGame.Proxy.Reconnect;

import org.moboxmc.MoBoxGame.Lib.Message.MessageService;
import org.moboxmc.MoBoxGame.Lib.Platform.LibLogger;
import org.moboxmc.MoBoxGame.Lib.Util.MatchIdUtil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * 内存重连会话权威视图，并异步同步到可选 MySQL 存储。
 */
public class ReconnectManager {
    private final ReconnectStore store;
    private final LibLogger logger;
    private final MessageService messages;
    private final ExecutorService storeExecutor;
    private final Map<UUID,ReconnectSession> sessions;
    private final Map<UUID,Long> blockedUntil;
    private volatile ReconnectSettings settings;

    public ReconnectManager(ReconnectStore store, LibLogger logger, MessageService messages,
                            ReconnectSettings settings) {
        if (store == null || logger == null || messages == null || settings == null) {
            throw new IllegalArgumentException("重连管理器参数不能为空");
        }
        this.store = store;
        this.logger = logger;
        this.messages = messages;
        this.settings = settings;
        this.sessions = new LinkedHashMap<UUID,ReconnectSession>();
        this.blockedUntil = new HashMap<UUID,Long>();
        this.storeExecutor = Executors.newSingleThreadExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable task) {
                Thread thread = new Thread(task,"MoBoxGame-Proxy-ReconnectStore");
                thread.setDaemon(true);
                return thread;
            }
        });
    }

    public synchronized void setSettings(ReconnectSettings settings) {
        if (settings != null) {
            this.settings = settings;
        }
    }

    public synchronized boolean isEnabled() {
        return settings.isEnabled();
    }

    public synchronized void restore(List<ReconnectSession> restored) {
        if (restored == null) {
            return;
        }
        long now = System.currentTimeMillis();
        int count = 0;
        for (int i = 0; i < restored.size(); i++) {
            ReconnectSession session = restored.get(i);
            if (session == null || session.isExpired(now) || session.getPlayerUuid() == null
                    || session.getServerName() == null || !MatchIdUtil.isValid(session.getMatchId())) {
                continue;
            }
            sessions.put(session.getPlayerUuid(),session);
            count++;
        }
        if (count > 0) {
            logger.info(messages.get("reconnect.log.restored",count));
        }
    }

    public synchronized void restoreBlocked(Map<UUID,Long> restored) {
        if (restored == null) {
            return;
        }
        long now = System.currentTimeMillis();
        int count = 0;
        for (Map.Entry<UUID,Long> entry : restored.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null && entry.getValue() > now) {
                blockedUntil.put(entry.getKey(),entry.getValue());
                count++;
            }
        }
        if (count > 0) {
            logger.info(messages.get("reconnect.log.block-restored",count));
        }
    }

    public synchronized ReconnectSession create(UUID playerUuid, String serverName, String gameId,
                                                String matchId) {
        if (!settings.isEnabled() || playerUuid == null || serverName == null || gameId == null) {
            return null;
        }
        if (!MatchIdUtil.isValid(matchId)) {
            logger.warn(messages.get("reconnect.log.invalid-match",playerUuid,matchId));
            return null;
        }
        String normalizedMatchId = MatchIdUtil.normalize(matchId);
        long now = System.currentTimeMillis();
        if (isBlockedLocked(playerUuid,now)) {
            logger.info(messages.get("reconnect.log.create-blocked",playerUuid));
            return null;
        }
        ReconnectSession session = new ReconnectSession(
                playerUuid,
                serverName,
                gameId,
                normalizedMatchId,
                now,
                now + settings.getTtlMillis()
        );
        sessions.put(playerUuid,session);
        persist(session);
        logger.info(messages.get("reconnect.log.created",playerUuid,serverName,gameId,normalizedMatchId));
        return session;
    }

    public synchronized ReconnectSession get(UUID playerUuid) {
        if (playerUuid == null) {
            return null;
        }
        ReconnectSession session = sessions.get(playerUuid);
        if (session == null) {
            return null;
        }
        if (session.isExpired(System.currentTimeMillis())) {
            sessions.remove(playerUuid);
            removePersistent(playerUuid);
            logger.info(messages.get("reconnect.log.expired",playerUuid,session.getServerName()));
            return null;
        }
        return session;
    }

    public synchronized ReconnectSession take(UUID playerUuid) {
        ReconnectSession session = get(playerUuid);
        if (session == null) {
            return null;
        }
        sessions.remove(playerUuid);
        removePersistent(playerUuid);
        return session;
    }

    public synchronized void clear(UUID playerUuid, String reason) {
        if (playerUuid == null) {
            return;
        }
        ReconnectSession removed = sessions.remove(playerUuid);
        removePersistent(playerUuid);
        if (removed != null) {
            logger.info(messages.get("reconnect.log.cleared",playerUuid,reason));
        }
    }

    public synchronized void blockForActiveLeave(UUID playerUuid) {
        if (playerUuid == null) {
            return;
        }
        sessions.remove(playerUuid);
        removePersistent(playerUuid);
        long until = System.currentTimeMillis() + settings.getTtlMillis();
        blockedUntil.put(playerUuid,until);
        persistBlock(playerUuid,until);
        logger.info(messages.get("reconnect.log.active-leave",playerUuid));
    }

    public synchronized void clearBlock(UUID playerUuid) {
        if (playerUuid != null) {
            blockedUntil.remove(playerUuid);
            removePersistentBlock(playerUuid);
        }
    }

    public synchronized boolean isBlocked(UUID playerUuid) {
        return playerUuid != null && isBlockedLocked(playerUuid,System.currentTimeMillis());
    }

    public synchronized int cleanup(long now) {
        List<UUID> expiredSessions = new ArrayList<UUID>();
        for (ReconnectSession session : sessions.values()) {
            if (session.isExpired(now)) {
                expiredSessions.add(session.getPlayerUuid());
            }
        }
        for (int i = 0; i < expiredSessions.size(); i++) {
            sessions.remove(expiredSessions.get(i));
        }
        List<UUID> expiredBlocks = new ArrayList<UUID>();
        for (Map.Entry<UUID,Long> entry : blockedUntil.entrySet()) {
            if (entry.getValue() <= now) {
                expiredBlocks.add(entry.getKey());
            }
        }
        for (int i = 0; i < expiredBlocks.size(); i++) {
            blockedUntil.remove(expiredBlocks.get(i));
        }
        if (!expiredSessions.isEmpty()) {
            logger.info(messages.get("reconnect.log.cleanup",expiredSessions.size()));
        }
        cleanupPersistent(now);
        return expiredSessions.size();
    }

    public synchronized int activeCount() {
        cleanup(System.currentTimeMillis());
        return sessions.size();
    }

    public void close() {
        storeExecutor.shutdownNow();
        store.close();
    }

    private boolean isBlockedLocked(UUID playerUuid, long now) {
        Long until = blockedUntil.get(playerUuid);
        if (until == null) {
            return false;
        }
        if (until <= now) {
            blockedUntil.remove(playerUuid);
            return false;
        }
        return true;
    }

    private void persist(final ReconnectSession session) {
        storeExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    store.save(session);
                } catch (Exception e) {
                    logger.error(messages.get("reconnect.log.save-failed",e.getMessage()),e);
                }
            }
        });
    }

    private void removePersistent(final UUID playerUuid) {
        storeExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    store.remove(playerUuid);
                } catch (Exception e) {
                    logger.error(messages.get("reconnect.log.remove-failed",e.getMessage()),e);
                }
            }
        });
    }

    private void cleanupPersistent(final long now) {
        storeExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    store.cleanup(now);
                } catch (Exception e) {
                    logger.error(messages.get("reconnect.log.cleanup-failed",e.getMessage()),e);
                }
            }
        });
    }

    private void persistBlock(final UUID playerUuid, final long blockedUntil) {
        storeExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    store.block(playerUuid,blockedUntil);
                } catch (Exception e) {
                    logger.error(messages.get("reconnect.log.block-save-failed",e.getMessage()),e);
                }
            }
        });
    }

    private void removePersistentBlock(final UUID playerUuid) {
        storeExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    store.clearBlock(playerUuid);
                } catch (Exception e) {
                    logger.error(messages.get("reconnect.log.block-remove-failed",e.getMessage()),e);
                }
            }
        });
    }
}
