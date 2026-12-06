package org.moboxmc.MoBoxGame.Proxy.Config;

/**
 * MySQL 短预约兜底配置。
 */
public final class MysqlSettings {
    private final boolean enabled;
    private final String host;
    private final int port;
    private final String database;
    private final String username;
    private final String password;
    private final String driver;
    private final String tablePrefix;
    private final int connectTimeoutMillis;
    private final boolean createTable;
    private final String properties;

    public MysqlSettings(boolean enabled, String host, int port, String database,
                         String username, String password, String driver, String tablePrefix,
                         int connectTimeoutMillis, boolean createTable, String properties) {
        this.enabled = enabled;
        this.host = host;
        this.port = port;
        this.database = database;
        this.username = username;
        this.password = password;
        this.driver = driver;
        this.tablePrefix = tablePrefix;
        this.connectTimeoutMillis = connectTimeoutMillis;
        this.createTable = createTable;
        this.properties = properties;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public String getHost() {
        return host;
    }

    public int getPort() {
        return port;
    }

    public String getDatabase() {
        return database;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    public String getDriver() {
        return driver;
    }

    public String getTablePrefix() {
        return tablePrefix;
    }

    public int getConnectTimeoutMillis() {
        return connectTimeoutMillis;
    }

    public boolean isCreateTable() {
        return createTable;
    }

    public String getProperties() {
        return properties;
    }

    public String signature() {
        return enabled + "|" + host + "|" + port + "|" + database + "|" + username + "|"
                + Integer.toHexString(password == null ? 0 : password.hashCode()) + "|"
                + driver + "|" + tablePrefix + "|" + connectTimeoutMillis + "|" + createTable + "|"
                + properties;
    }
}
