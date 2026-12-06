package org.moboxmc.MoBoxGame.Proxy.queue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 按游戏维护的 VIP 优先队列。
 */
public class QueueManager {
    private static final Comparator<QueueEntry> ORDER = new Comparator<QueueEntry>() {
        @Override
        public int compare(QueueEntry left, QueueEntry right) {
            if (left.isVip() != right.isVip()) {
                return left.isVip() ? -1 : 1;
            }
            if (left.getJoinedAt() < right.getJoinedAt()) {
                return -1;
            }
            if (left.getJoinedAt() > right.getJoinedAt()) {
                return 1;
            }
            return left.getPlayerName().compareToIgnoreCase(right.getPlayerName());
        }
    };

    private final Map<String,List<QueueEntry>> queues;

    public QueueManager() {
        this.queues = new LinkedHashMap<String,List<QueueEntry>>();
    }

    public synchronized boolean join(UUID uuid, String name, String gameId, boolean vip) {
        QueueEntry existing = findLocked(uuid);
        if (existing != null) {
            if (existing.getGameId().equalsIgnoreCase(gameId)) {
                return true;
            }
            leaveLocked(uuid);
        }
        List<QueueEntry> queue = queues.get(gameId);
        if (queue == null) {
            queue = new ArrayList<QueueEntry>();
            queues.put(gameId,queue);
        }
        queue.add(new QueueEntry(uuid,name,gameId,vip,System.currentTimeMillis()));
        Collections.sort(queue,ORDER);
        return false;
    }

    public synchronized QueueEntry leave(UUID uuid) {
        return leaveLocked(uuid);
    }

    public synchronized QueueEntry find(UUID uuid) {
        return findLocked(uuid);
    }

    public synchronized int position(UUID uuid) {
        QueueEntry entry = findLocked(uuid);
        if (entry == null) {
            return -1;
        }
        List<QueueEntry> queue = queues.get(entry.getGameId());
        if (queue == null) {
            return -1;
        }
        for (int i = 0; i < queue.size(); i++) {
            if (queue.get(i).getPlayerUuid().equals(uuid)) {
                return i + 1;
            }
        }
        return -1;
    }

    public synchronized List<QueueEntry> snapshot(String gameId) {
        List<QueueEntry> queue = queues.get(gameId);
        if (queue == null) {
            return new ArrayList<QueueEntry>();
        }
        List<QueueEntry> result = new ArrayList<QueueEntry>(queue);
        Collections.sort(result,ORDER);
        return result;
    }

    public synchronized List<String> games() {
        List<String> result = new ArrayList<String>();
        for (Map.Entry<String,List<QueueEntry>> entry : queues.entrySet()) {
            if (!entry.getValue().isEmpty()) {
                result.add(entry.getKey());
            }
        }
        return result;
    }

    public synchronized int size(String gameId) {
        List<QueueEntry> queue = queues.get(gameId);
        return queue == null ? 0 : queue.size();
    }

    public synchronized void remove(UUID uuid) {
        leaveLocked(uuid);
    }

    public synchronized int totalSize() {
        int total = 0;
        for (List<QueueEntry> queue : queues.values()) {
            total += queue.size();
        }
        return total;
    }

    private QueueEntry findLocked(UUID uuid) {
        if (uuid == null) {
            return null;
        }
        for (List<QueueEntry> queue : queues.values()) {
            for (int i = 0; i < queue.size(); i++) {
                QueueEntry entry = queue.get(i);
                if (entry.getPlayerUuid().equals(uuid)) {
                    return entry;
                }
            }
        }
        return null;
    }

    private QueueEntry leaveLocked(UUID uuid) {
        QueueEntry entry = findLocked(uuid);
        if (entry == null) {
            return null;
        }
        List<QueueEntry> queue = queues.get(entry.getGameId());
        queue.remove(entry);
        if (queue.isEmpty()) {
            queues.remove(entry.getGameId());
        }
        return entry;
    }
}
