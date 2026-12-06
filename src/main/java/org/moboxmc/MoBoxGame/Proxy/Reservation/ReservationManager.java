package org.moboxmc.MoBoxGame.Proxy.Reservation;

import org.moboxmc.MoBoxGame.Lib.Model.RoomReservation;
import org.moboxmc.MoBoxGame.Lib.Platform.LibLogger;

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
 * 内存预约权威视图，并异步同步到 MySQL 短预约存储。
 */
public class ReservationManager {
    private final ReservationStore store;
    private final LibLogger logger;
    private final ExecutorService storeExecutor;
    private final Map<String,RoomReservation> byRoom;
    private final Map<UUID,RoomReservation> byPlayer;
    private final Map<String,RoomReservation> byId;
    private volatile long timeoutMillis;

    public ReservationManager(ReservationStore store, LibLogger logger, long timeoutMillis) {
        if (store == null || logger == null) {
            throw new IllegalArgumentException("预约管理器参数不能为空");
        }
        this.store = store;
        this.logger = logger;
        this.storeExecutor = Executors.newSingleThreadExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable task) {
                Thread thread = new Thread(task,"MoBoxGame-Proxy-ReservationStore");
                thread.setDaemon(true);
                return thread;
            }
        });
        this.timeoutMillis = Math.max(1L,timeoutMillis);
        this.byRoom = new HashMap<String,RoomReservation>();
        this.byPlayer = new HashMap<UUID,RoomReservation>();
        this.byId = new LinkedHashMap<String,RoomReservation>();
    }

    public synchronized void restore(List<RoomReservation> reservations) {
        if (reservations == null) {
            return;
        }
        long now = System.currentTimeMillis();
        for (RoomReservation reservation : reservations) {
            if (reservation == null || reservation.getReservationId() == null
                    || reservation.getRoomId() == null || reservation.getPlayerUuid() == null
                    || reservation.isExpired(now)) {
                continue;
            }
            if (byRoom.containsKey(reservation.getRoomId()) || byPlayer.containsKey(reservation.getPlayerUuid())) {
                continue;
            }
            byRoom.put(reservation.getRoomId(),reservation);
            byPlayer.put(reservation.getPlayerUuid(),reservation);
            byId.put(reservation.getReservationId(),reservation);
        }
        logger.info("已恢复短预约 " + byId.size() + " 条");
    }

    public synchronized RoomReservation reserve(String roomId, String gameId, UUID playerUuid) {
        expireLocked(System.currentTimeMillis());
        if (roomId == null || gameId == null || playerUuid == null) {
            return null;
        }
        if (byRoom.containsKey(roomId) || byPlayer.containsKey(playerUuid)) {
            return null;
        }
        long now = System.currentTimeMillis();
        RoomReservation reservation = new RoomReservation();
        reservation.setReservationId(UUID.randomUUID().toString());
        reservation.setRoomId(roomId);
        reservation.setGameId(gameId);
        reservation.setPlayerUuid(playerUuid);
        reservation.setCreatedAt(now);
        reservation.setExpiresAt(now + timeoutMillis);
        reservation.setStatus("ACTIVE");
        byRoom.put(roomId,reservation);
        byPlayer.put(playerUuid,reservation);
        byId.put(reservation.getReservationId(),reservation);
        persist(reservation);
        return reservation;
    }

    public synchronized RoomReservation getByPlayer(UUID playerUuid) {
        expireLocked(System.currentTimeMillis());
        return byPlayer.get(playerUuid);
    }

    public synchronized RoomReservation getByRoom(String roomId) {
        expireLocked(System.currentTimeMillis());
        return byRoom.get(roomId);
    }

    public synchronized RoomReservation getById(String reservationId) {
        return byId.get(reservationId);
    }

    public synchronized int countByRoom(String roomId) {
        return roomId != null && byRoom.containsKey(roomId) ? 1 : 0;
    }

    public synchronized int activeCount() {
        expireLocked(System.currentTimeMillis());
        return byId.size();
    }

    public synchronized RoomReservation markUsed(String reservationId) {
        return remove(reservationId,"USED");
    }

    public synchronized RoomReservation release(String reservationId, String status) {
        return remove(reservationId,status);
    }

    public synchronized RoomReservation releaseByPlayer(UUID playerUuid, String status) {
        RoomReservation reservation = byPlayer.get(playerUuid);
        return reservation == null ? null : remove(reservation.getReservationId(),status);
    }

    public synchronized List<RoomReservation> expire() {
        List<RoomReservation> expired = expireLocked(System.currentTimeMillis());
        for (int i = 0; i < expired.size(); i++) {
            finish(expired.get(i).getReservationId(),"EXPIRED");
        }
        return expired;
    }

    public void cleanupStore(long retainMillis) {
        final long now = System.currentTimeMillis();
        final long retain = Math.max(0L,retainMillis);
        storeExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    store.cleanup(now,retain);
                } catch (Exception e) {
                    logger.error("清理 MySQL 短预约失败：" + e.getMessage(),e);
                }
            }
        });
    }

    public void setTimeoutMillis(long timeoutMillis) {
        this.timeoutMillis = Math.max(1L,timeoutMillis);
    }

    public void close() {
        storeExecutor.shutdownNow();
        store.close();
    }

    private RoomReservation remove(String reservationId, String status) {
        if (reservationId == null) {
            return null;
        }
        RoomReservation reservation = byId.remove(reservationId);
        if (reservation == null) {
            return null;
        }
        byRoom.remove(reservation.getRoomId());
        byPlayer.remove(reservation.getPlayerUuid());
        reservation.setStatus(status);
        finish(reservationId,status);
        return reservation;
    }

    private List<RoomReservation> expireLocked(long now) {
        List<RoomReservation> expired = new ArrayList<RoomReservation>();
        List<String> ids = new ArrayList<String>();
        for (RoomReservation reservation : byId.values()) {
            if (reservation.isExpired(now)) {
                ids.add(reservation.getReservationId());
                expired.add(reservation);
            }
        }
        for (int i = 0; i < ids.size(); i++) {
            remove(ids.get(i),"EXPIRED");
        }
        return expired;
    }

    private void persist(final RoomReservation reservation) {
        storeExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    boolean saved = store.saveActive(reservation);
                    if (!saved) {
                        logger.warn("短预约写入冲突：" + reservation.getRoomId()
                                + " / " + reservation.getPlayerUuid());
                    }
                } catch (Exception e) {
                        logger.error("短预约写入失败：" + e.getMessage(),e);
                }
            }
        });
    }

    private void finish(final String reservationId, final String status) {
        storeExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    store.finish(reservationId,status);
                } catch (Exception e) {
                    logger.error("短预约结束状态写入失败：" + e.getMessage(),e);
                }
            }
        });
    }
}
