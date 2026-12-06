package org.moboxmc.MoBoxGame.Proxy.reservation;

import org.moboxmc.MoBoxGame.Lib.Model.RoomReservation;

import java.util.List;

/**
 * 短预约持久化接口。
 */
public interface ReservationStore {
    void initialize() throws Exception;

    List<RoomReservation> loadActive(long now) throws Exception;

    boolean saveActive(RoomReservation reservation) throws Exception;

    void finish(String reservationId, String status) throws Exception;

    void cleanup(long now, long retainMillis) throws Exception;

    void close();
}
