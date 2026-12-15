package org.moboxmc.MoBoxGame.Proxy.Queue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 按游戏维护 VIP/普通两个独立 FIFO 队列与公平轮转状态。
 */
public class QueueManager {
    private final Map<String,GameQueue> queues;

    public QueueManager() {
        this.queues = new LinkedHashMap<String,GameQueue>();
    }

    public synchronized boolean join(UUID uuid, String name, String gameId, boolean vip) {
        QueueEntry existing = findLocked(uuid);
        if (existing != null) {
            if (existing.getGameId().equalsIgnoreCase(gameId)) {
                return true;
            }
            leaveLocked(uuid);
        }
        GameQueue queue = queues.get(gameId);
        if (queue == null) {
            queue = new GameQueue();
            queues.put(gameId,queue);
        }
        List<QueueEntry> lane = vip ? queue.vip : queue.normal;
        lane.add(new QueueEntry(uuid,name,gameId,vip,System.currentTimeMillis()));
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
        GameQueue queue = queues.get(entry.getGameId());
        if (queue == null) {
            return -1;
        }
        List<QueueEntry> ordered = orderedLocked(queue,queue.nextVip);
        for (int i = 0; i < ordered.size(); i++) {
            if (ordered.get(i).getPlayerUuid().equals(uuid)) {
                return i + 1;
            }
        }
        return -1;
    }

    /**
     * 返回当前轮转指针下的下一位候选，不修改队列与轮转状态。
     */
    public synchronized QueueEntry peekNext(String gameId) {
        GameQueue queue = queues.get(gameId);
        if (queue == null) {
            return null;
        }
        if (queue.nextVip) {
            if (!queue.vip.isEmpty()) {
                return queue.vip.get(0);
            }
            return queue.normal.isEmpty() ? null : queue.normal.get(0);
        }
        if (!queue.normal.isEmpty()) {
            return queue.normal.get(0);
        }
        return queue.vip.isEmpty() ? null : queue.vip.get(0);
    }

    /**
     * 返回指定队列中首个未被本轮跳过的候选，保持该队列 FIFO。
     */
    public synchronized QueueEntry peekLane(String gameId, boolean vip, Set<UUID> excluded) {
        GameQueue queue = queues.get(gameId);
        if (queue == null) {
            return null;
        }
        List<QueueEntry> lane = vip ? queue.vip : queue.normal;
        for (int i = 0; i < lane.size(); i++) {
            QueueEntry entry = lane.get(i);
            if (excluded == null || !excluded.contains(entry.getPlayerUuid())) {
                return entry;
            }
        }
        return null;
    }

    /**
     * 在一次成功投放后推进公平轮转：本次放行 VIP 后优先普通，反之优先 VIP。
     */
    public synchronized void advanceRotation(String gameId, boolean dispatchedVip) {
        GameQueue queue = queues.get(gameId);
        if (queue != null) {
            queue.nextVip = !dispatchedVip;
        }
    }

    /**
     * 连接失败时恢复投放前的优先方向，避免失败候选消耗公平回合。
     */
    public synchronized void rollbackRotation(String gameId, boolean previousNextVip) {
        GameQueue queue = queues.get(gameId);
        if (queue != null) {
            queue.nextVip = previousNextVip;
        }
    }

    public synchronized boolean isVipTurn(String gameId) {
        GameQueue queue = queues.get(gameId);
        return queue == null || queue.nextVip;
    }

    /**
     * 按当前公平投放顺序返回快照，各队列内部保持 FIFO。
     */
    public synchronized List<QueueEntry> snapshot(String gameId) {
        GameQueue queue = queues.get(gameId);
        if (queue == null) {
            return new ArrayList<QueueEntry>();
        }
        return orderedLocked(queue,queue.nextVip);
    }

    public synchronized List<String> games() {
        List<String> result = new ArrayList<String>();
        for (Map.Entry<String,GameQueue> entry : queues.entrySet()) {
            if (!entry.getValue().isEmpty()) {
                result.add(entry.getKey());
            }
        }
        return result;
    }

    public synchronized int size(String gameId) {
        GameQueue queue = queues.get(gameId);
        return queue == null ? 0 : queue.size();
    }

    public synchronized int size(String gameId, boolean vip) {
        GameQueue queue = queues.get(gameId);
        if (queue == null) {
            return 0;
        }
        return vip ? queue.vip.size() : queue.normal.size();
    }

    public synchronized void remove(UUID uuid) {
        leaveLocked(uuid);
    }

    public synchronized int totalSize() {
        int total = 0;
        for (GameQueue queue : queues.values()) {
            total += queue.size();
        }
        return total;
    }

    private QueueEntry findLocked(UUID uuid) {
        if (uuid == null) {
            return null;
        }
        for (GameQueue queue : queues.values()) {
            QueueEntry entry = findInLane(queue.vip,uuid);
            if (entry != null) {
                return entry;
            }
            entry = findInLane(queue.normal,uuid);
            if (entry != null) {
                return entry;
            }
        }
        return null;
    }

    private QueueEntry findInLane(List<QueueEntry> lane, UUID uuid) {
        for (int i = 0; i < lane.size(); i++) {
            QueueEntry entry = lane.get(i);
            if (entry.getPlayerUuid().equals(uuid)) {
                return entry;
            }
        }
        return null;
    }

    private QueueEntry leaveLocked(UUID uuid) {
        QueueEntry entry = findLocked(uuid);
        if (entry == null) {
            return null;
        }
        GameQueue queue = queues.get(entry.getGameId());
        if (queue == null) {
            return null;
        }
        List<QueueEntry> lane = entry.isVip() ? queue.vip : queue.normal;
        lane.remove(entry);
        if (queue.isEmpty()) {
            queues.remove(entry.getGameId());
        }
        return entry;
    }

    private List<QueueEntry> orderedLocked(GameQueue queue, boolean startVip) {
        List<QueueEntry> result = new ArrayList<QueueEntry>(queue.size());
        int vipIndex = 0;
        int normalIndex = 0;
        boolean preferVip = startVip;
        while (vipIndex < queue.vip.size() || normalIndex < queue.normal.size()) {
            boolean vipAvailable = vipIndex < queue.vip.size();
            boolean normalAvailable = normalIndex < queue.normal.size();
            boolean takeVip = vipAvailable && (preferVip || !normalAvailable);
            if (takeVip) {
                result.add(queue.vip.get(vipIndex));
                vipIndex++;
                preferVip = false;
            } else {
                result.add(queue.normal.get(normalIndex));
                normalIndex++;
                preferVip = true;
            }
        }
        return result;
    }

    private static final class GameQueue {
        private final List<QueueEntry> vip;
        private final List<QueueEntry> normal;
        private boolean nextVip;

        private GameQueue() {
            this.vip = new ArrayList<QueueEntry>();
            this.normal = new ArrayList<QueueEntry>();
            this.nextVip = true;
        }

        private int size() {
            return vip.size() + normal.size();
        }

        private boolean isEmpty() {
            return vip.isEmpty() && normal.isEmpty();
        }
    }
}
