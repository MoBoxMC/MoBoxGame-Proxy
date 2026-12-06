package org.moboxmc.MoBoxGame.Proxy.Reconnect;

import org.moboxmc.MoBoxGame.Proxy.Config.MysqlSettings;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 基于现有 MySQL 配置的断线重连会话兜底存储。
 */
public class MySqlReconnectStore implements ReconnectStore {
    private final MysqlSettings mysql;
    private final String table;
    private final String blockTable;

    public MySqlReconnectStore(MysqlSettings mysql, ReconnectSettings reconnect) {
        if (mysql == null || reconnect == null) {
            throw new IllegalArgumentException("MySQL 重连配置不能为空");
        }
        this.mysql = mysql;
        this.table = reconnect.getTableName();
        this.blockTable = this.table + "_block";
    }

    @Override
    public void initialize() throws Exception {
        Class.forName(mysql.getDriver());
        if (mysql.isCreateTable()) {
            createTable();
        }
        try (Connection ignored = open()) {
            //验证连接
        }
    }

    private void createTable() throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS " + table + " ("
                + "player_uuid CHAR(36) NOT NULL PRIMARY KEY,"
                + "server_name VARCHAR(64) NOT NULL,"
                + "game_id VARCHAR(64) NOT NULL,"
                + "match_id VARCHAR(128) NOT NULL,"
                + "disconnected_at BIGINT NOT NULL,"
                + "expires_at BIGINT NOT NULL,"
                + "KEY idx_mg_reconnect_expires (expires_at)"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";
        try (Connection connection = open(); Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS " + blockTable + " ("
                    + "player_uuid CHAR(36) NOT NULL PRIMARY KEY,"
                    + "blocked_until BIGINT NOT NULL,"
                    + "KEY idx_mg_reconnect_block_until (blocked_until)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
        }
    }

    @Override
    public List<ReconnectSession> loadActive(long now) throws SQLException {
        cleanup(now);
        List<ReconnectSession> result = new ArrayList<ReconnectSession>();
        String sql = "SELECT player_uuid,server_name,game_id,match_id,disconnected_at,expires_at FROM "
                + table + " WHERE expires_at>? ORDER BY disconnected_at ASC";
        try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1,now);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    result.add(new ReconnectSession(
                            UUID.fromString(resultSet.getString("player_uuid")),
                            resultSet.getString("server_name"),
                            resultSet.getString("game_id"),
                            resultSet.getString("match_id"),
                            resultSet.getLong("disconnected_at"),
                            resultSet.getLong("expires_at")
                    ));
                }
            }
        }
        return result;
    }

    @Override
    public void save(ReconnectSession session) throws SQLException {
        String sql = "INSERT INTO " + table
                + " (player_uuid,server_name,game_id,match_id,disconnected_at,expires_at)"
                + " VALUES (?,?,?,?,?,?) ON DUPLICATE KEY UPDATE"
                + " server_name=VALUES(server_name),game_id=VALUES(game_id),match_id=VALUES(match_id),"
                + " disconnected_at=VALUES(disconnected_at),expires_at=VALUES(expires_at)";
        try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1,session.getPlayerUuid().toString());
            statement.setString(2,session.getServerName());
            statement.setString(3,session.getGameId());
            statement.setString(4,session.getMatchId());
            statement.setLong(5,session.getDisconnectedAt());
            statement.setLong(6,session.getExpiresAt());
            statement.executeUpdate();
        }
    }

    @Override
    public void remove(UUID playerUuid) throws SQLException {
        String sql = "DELETE FROM " + table + " WHERE player_uuid=?";
        try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1,playerUuid.toString());
            statement.executeUpdate();
        }
    }

    @Override
    public void cleanup(long now) throws SQLException {
        String sql = "DELETE FROM " + table + " WHERE expires_at<=?";
        String blockSql = "DELETE FROM " + blockTable + " WHERE blocked_until<=?";
        try (Connection connection = open()) {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setLong(1,now);
                statement.executeUpdate();
            }
            try (PreparedStatement statement = connection.prepareStatement(blockSql)) {
                statement.setLong(1,now);
                statement.executeUpdate();
            }
        }
    }

    @Override
    public Map<UUID,Long> loadBlocked(long now) throws SQLException {
        Map<UUID,Long> result = new LinkedHashMap<UUID,Long>();
        String sql = "SELECT player_uuid,blocked_until FROM " + blockTable + " WHERE blocked_until>?";
        try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1,now);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    result.put(UUID.fromString(resultSet.getString("player_uuid")),
                            resultSet.getLong("blocked_until"));
                }
            }
        }
        return result;
    }

    @Override
    public void block(UUID playerUuid, long blockedUntil) throws SQLException {
        String sql = "INSERT INTO " + blockTable + " (player_uuid,blocked_until) VALUES (?,?)"
                + " ON DUPLICATE KEY UPDATE blocked_until=VALUES(blocked_until)";
        try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1,playerUuid.toString());
            statement.setLong(2,blockedUntil);
            statement.executeUpdate();
        }
    }

    @Override
    public void clearBlock(UUID playerUuid) throws SQLException {
        String sql = "DELETE FROM " + blockTable + " WHERE player_uuid=?";
        try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1,playerUuid.toString());
            statement.executeUpdate();
        }
    }

    @Override
    public void close() {
    }

    private Connection open() throws SQLException {
        return DriverManager.getConnection(buildUrl(),mysql.getUsername(),mysql.getPassword());
    }

    private String buildUrl() {
        String properties = mysql.getProperties() == null ? "" : mysql.getProperties().trim();
        if (!properties.isEmpty() && !properties.startsWith("?")) {
            properties = "?" + properties;
        }
        String joiner = properties.isEmpty() || properties.contains("?") ? "&" : "?";
        return "jdbc:mysql://" + mysql.getHost() + ":" + mysql.getPort() + "/"
                + mysql.getDatabase() + properties + joiner
                + "connectTimeout=" + mysql.getConnectTimeoutMillis();
    }
}
