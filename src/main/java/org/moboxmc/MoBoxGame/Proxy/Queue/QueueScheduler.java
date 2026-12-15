package org.moboxmc.MoBoxGame.Proxy.Queue;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 按游戏执行一轮公平队列调度：清理无效候选、跳过失败候选，并在成功投放后推进轮转。
 */
public final class QueueScheduler {
    public enum Outcome {
        REMOVE,
        SKIP,
        STOP,
        DISPATCHED
    }

    public interface CandidateHandler {
        Decision attempt(String gameId, QueueEntry entry);
    }

    public static final class Decision {
        private final Outcome outcome;
        private final Runnable dispatchAction;

        private Decision(Outcome outcome, Runnable dispatchAction) {
            this.outcome = outcome;
            this.dispatchAction = dispatchAction;
        }

        public Outcome getOutcome() {
            return outcome;
        }

        public Runnable getDispatchAction() {
            return dispatchAction;
        }

        public static Decision remove() {
            return new Decision(Outcome.REMOVE,null);
        }

        public static Decision skip() {
            return new Decision(Outcome.SKIP,null);
        }

        public static Decision stop() {
            return new Decision(Outcome.STOP,null);
        }

        public static Decision dispatched(Runnable dispatchAction) {
            return new Decision(Outcome.DISPATCHED,dispatchAction);
        }
    }

    private QueueScheduler() {
    }

    public static void processGame(QueueManager queues, String gameId, CandidateHandler handler) {
        if (queues == null || gameId == null || handler == null) {
            return;
        }
        Set<UUID> skipped = new HashSet<UUID>();
        boolean preferredVip = queues.isVipTurn(gameId);
        boolean preferredLane = true;
        while (true) {
            QueueEntry entry;
            if (preferredLane) {
                entry = queues.peekLane(gameId,preferredVip,skipped);
                if (entry == null) {
                    //优先侧为空或本轮候选均失败时尝试另一侧；轮转指针未推进，下一轮仍优先原侧。
                    preferredLane = false;
                    entry = queues.peekLane(gameId,!preferredVip,skipped);
                    if (entry == null) {
                        return;
                    }
                }
            } else {
                entry = queues.peekLane(gameId,!preferredVip,skipped);
                if (entry == null) {
                    return;
                }
            }

            Decision decision = handler.attempt(gameId,entry);
            if (decision == null || decision.getOutcome() == Outcome.STOP) {
                return;
            }
            if (decision.getOutcome() == Outcome.REMOVE) {
                queues.remove(entry.getPlayerUuid());
                continue;
            }
            if (decision.getOutcome() == Outcome.DISPATCHED) {
                queues.remove(entry.getPlayerUuid());
                queues.advanceRotation(entry.getGameId(),entry.isVip());
                Runnable action = decision.getDispatchAction();
                if (action != null) {
                    action.run();
                }
                return;
            }
            //SKIP 不删除候选，仅在当前调度轮内跳过，避免重复尝试同一失败候选。
            skipped.add(entry.getPlayerUuid());
        }
    }
}
