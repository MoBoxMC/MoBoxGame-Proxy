package org.moboxmc.MoBoxGame.Proxy.Reservation;

import org.moboxmc.MoBoxGame.Lib.Model.RoomReservation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 测试与独立逻辑验证使用的内存预约存储。
 */
public class InMemoryReservationStore implements ReservationStore {
    private final Map<String,RoomReservation> records = new LinkedHashMap<String,RoomReservation>();

    @Override
    public void initialize() {
    }

    @Override
    public synchronized List<RoomReservation> loadActive(long now) {
        List<RoomReservation> result = new ArrayList<RoomReservation>();
        for (RoomReservation reservation : records.values()) {
            if ("ACTIVE".equals(reservation.getStatus()) && !reservation.isExpired(now)) {
                result.add(copy(reservation));
            }
        }
        return result;
    }

    @Override
    public synchronized boolean saveActive(RoomReservation reservation) {
        for (RoomReservation existing : records.values()) {
            if ("ACTIVE".equals(existing.getStatus())
                    && (existing.getRoomId().equals(reservation.getRoomId())
                    || existing.getPlayerUuid().equals(reservation.getPlayerUuid()))) {
                return false;
            }
        }
        records.put(reservation.getReservationId(),copy(reservation));
        return true;
    }

    @Override
    public synchronized void finish(String reservationId, String status) {
        RoomReservation reservation = records.get(reservationId);
        if (reservation != null) {
            reservation.setStatus(status);
        }
    }

    @Override
    public synchronized void cleanup(long now, long retainMillis) {
        List<String> remove = new ArrayList<String>();
        long before = now - retainMillis;
        for (RoomReservation reservation : records.values()) {
            if ("ACTIVE".equals(reservation.getStatus()) && reservation.isExpired(now)) {
                reservation.setStatus("EXPIRED");
            }
            if (!"ACTIVE".equals(reservation.getStatus()) && reservation.getCreatedAt() < before) {
                remove.add(reservation.getReservationId());
            }
        }
        for (int i = 0; i < remove.size(); i++) {
            records.remove(remove.get(i));
        }
    }

    @Override
    public void close() {
    }

    private RoomReservation copy(RoomReservation source) {
        RoomReservation target = new RoomReservation();
        target.setReservationId(source.getReservationId());
        target.setRoomId(source.getRoomId());
        target.setGameId(source.getGameId());
        target.setPlayerUuid(source.getPlayerUuid());
        target.setExpiresAt(source.getExpiresAt());
        target.setStatus(source.getStatus());
        target.setCreatedAt(source.getCreatedAt());
        return target;
    }
}
