package org.moboxmc.MoBoxGame.Proxy.Reservation;

import org.moboxmc.MoBoxGame.Lib.Model.RoomReservation;

import java.util.ArrayList;
import java.util.List;

/**
 * 未启用 MySQL 时使用的空预约存储。
 */
public class NoopReservationStore implements ReservationStore {
    @Override
    public void initialize() {
    }

    @Override
    public List<RoomReservation> loadActive(long now) {
        return new ArrayList<RoomReservation>();
    }

    @Override
    public boolean saveActive(RoomReservation reservation) {
        return true;
    }

    @Override
    public void finish(String reservationId, String status) {
    }

    @Override
    public void cleanup(long now, long retainMillis) {
    }

    @Override
    public void close() {
    }
}
