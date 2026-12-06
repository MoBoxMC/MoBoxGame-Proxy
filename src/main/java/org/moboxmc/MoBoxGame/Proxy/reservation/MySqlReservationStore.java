package org.moboxmc.MoBoxGame.Proxy.reservation;

import org.moboxmc.MoBoxGame.Lib.Model.RoomReservation;
import org.moboxmc.MoBoxGame.Proxy.config.MysqlSettings;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 基于 JDBC 的 MySQL 短预约兜底存储。
 */
public class MySqlReservationStore implements ReservationStore {
    private final MysqlSettings settings;
    private final String table;

    public MySqlReservationStore(MysqlSettings settings) {
        if (settings == null) {
            throw new IllegalArgumentException("MySQL 配置不能为空");
        }
        this.settings = settings;
        this.table = settings.getTablePrefix() + "room_reservation";
    }

    @Override
    public void initialize() throws Exception {
        Class.forName(settings.getDriver());
        if (settings.isCreateTable()) {
            createTable();
        }
        try (Connection ignored = open()) {
            //验证连接
        }
    }

    private void createTable() throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS " + table + " ("
                + "reservation_id VARCHAR(36) NOT NULL PRIMARY KEY,"
                + "room_id VARCHAR(64) NOT NULL,"
                + "game_id VARCHAR(64) NOT NULL,"
                + "player_uuid CHAR(36) NOT NULL,"
                + "expires_at BIGINT NOT NULL,"
                + "status VARCHAR(16) NOT NULL,"
                + "created_at BIGINT NOT NULL,"
                + "active_room_id VARCHAR(64) DEFAULT NULL,"
                + "active_player_uuid CHAR(36) DEFAULT NULL,"
                + "UNIQUE KEY uk_mg_active_room (active_room_id),"
                + "UNIQUE KEY uk_mg_active_player (active_player_uuid),"
                + "KEY idx_mg_expires (expires_at),"
                + "KEY idx_mg_created (created_at)"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";
        try (Connection connection = open(); Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    @Override
    public List<RoomReservation> loadActive(long now) throws SQLException {
        expireActive(now);
        List<RoomReservation> result = new ArrayList<RoomReservation>();
        String sql = "SELECT reservation_id,room_id,game_id,player_uuid,expires_at,status,created_at FROM "
                + table + " WHERE status='ACTIVE' AND expires_at>? ORDER BY created_at ASC";
        try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1,now);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    RoomReservation reservation = new RoomReservation();
                    reservation.setReservationId(resultSet.getString("reservation_id"));
                    reservation.setRoomId(resultSet.getString("room_id"));
                    reservation.setGameId(resultSet.getString("game_id"));
                    reservation.setPlayerUuid(UUID.fromString(resultSet.getString("player_uuid")));
                    reservation.setExpiresAt(resultSet.getLong("expires_at"));
                    reservation.setStatus(resultSet.getString("status"));
                    reservation.setCreatedAt(resultSet.getLong("created_at"));
                    result.add(reservation);
                }
            }
        }
        return result;
    }

    private void expireActive(long now) throws SQLException {
        String sql = "UPDATE " + table + " SET status='EXPIRED',active_room_id=NULL,active_player_uuid=NULL"
                + " WHERE status='ACTIVE' AND expires_at<=?";
        try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1,now);
            statement.executeUpdate();
        }
    }

    @Override
    public boolean saveActive(RoomReservation reservation) throws SQLException {
        String sql = "INSERT INTO " + table
                + " (reservation_id,room_id,game_id,player_uuid,expires_at,status,created_at,active_room_id,active_player_uuid)"
                + " VALUES (?,?,?,?,?,?,?,?,?)";
        try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1,reservation.getReservationId());
            statement.setString(2,reservation.getRoomId());
            statement.setString(3,reservation.getGameId());
            statement.setString(4,reservation.getPlayerUuid().toString());
            statement.setLong(5,reservation.getExpiresAt());
            statement.setString(6,reservation.getStatus());
            statement.setLong(7,reservation.getCreatedAt());
            statement.setString(8,reservation.getRoomId());
            statement.setString(9,reservation.getPlayerUuid().toString());
            return statement.executeUpdate() == 1;
        } catch (SQLException e) {
            if (isDuplicate(e)) {
                return false;
            }
            throw e;
        }
    }

    @Override
    public void finish(String reservationId, String status) throws SQLException {
        String sql = "UPDATE " + table + " SET status=?,active_room_id=NULL,active_player_uuid=NULL"
                + " WHERE reservation_id=? AND status='ACTIVE'";
        try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1,status);
            statement.setString(2,reservationId);
            statement.executeUpdate();
        }
    }

    @Override
    public void cleanup(long now, long retainMillis) throws SQLException {
        String expireSql = "UPDATE " + table + " SET status='EXPIRED',active_room_id=NULL,active_player_uuid=NULL"
                + " WHERE status='ACTIVE' AND expires_at<=?";
        String deleteSql = "DELETE FROM " + table + " WHERE status<>'ACTIVE' AND created_at<?";
        try (Connection connection = open()) {
            try (PreparedStatement statement = connection.prepareStatement(expireSql)) {
                statement.setLong(1,now);
                statement.executeUpdate();
            }
            try (PreparedStatement statement = connection.prepareStatement(deleteSql)) {
                statement.setLong(1,now - retainMillis);
                statement.executeUpdate();
            }
        }
    }

    @Override
    public void close() {
    }

    private Connection open() throws SQLException {
        return DriverManager.getConnection(buildUrl(),settings.getUsername(),settings.getPassword());
    }

    private String buildUrl() {
        String properties = settings.getProperties() == null ? "" : settings.getProperties().trim();
        if (!properties.isEmpty() && !properties.startsWith("?")) {
            properties = "?" + properties;
        }
        String joiner = properties.isEmpty() || properties.contains("?") ? "&" : "?";
        return "jdbc:mysql://" + settings.getHost() + ":" + settings.getPort() + "/"
                + settings.getDatabase() + properties + joiner
                + "connectTimeout=" + settings.getConnectTimeoutMillis();
    }

    private boolean isDuplicate(SQLException error) {
        return error.getErrorCode() == 1062 || "23000".equals(error.getSQLState());
    }
}
