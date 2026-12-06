package org.moboxmc.MoBoxGame.Proxy.Config;

import org.moboxmc.MoBoxGame.Lib.Config.Config;
import org.moboxmc.MoBoxGame.Lib.Config.ConfigException;
import org.moboxmc.MoBoxGame.Lib.Config.ConfigService;
import org.moboxmc.MoBoxGame.Lib.Config.ConfigTemplate;
import org.moboxmc.MoBoxGame.Lib.Config.YamlConfig;

import java.nio.file.Path;

/**
 * Proxy 专用配置服务，同时维护主配置、消息、服务器列表和服务器组文件。
 */
public class ProxyConfigService implements ConfigService {
    private static final String CONFIG_RESOURCE = "moboxgame/proxy/config.yml";
    private static final String MESSAGES_RESOURCE = "moboxgame/proxy/messages.yml";
    private static final String SERVERS_RESOURCE = "moboxgame/proxy/servers.yml";
    private static final String GROUPS_RESOURCE = "moboxgame/proxy/groups.yml";

    private final Path dataDirectory;
    private YamlConfig config;
    private YamlConfig messages;
    private YamlConfig servers;
    private YamlConfig groups;
    private Path messagesPath;
    private Path serversPath;
    private Path groupsPath;

    public ProxyConfigService(Path dataDirectory) {
        if (dataDirectory == null) {
            throw new ConfigException("数据目录不能为空");
        }
        this.dataDirectory = dataDirectory.toAbsolutePath().normalize();
        Path configPath = this.dataDirectory.resolve("config.yml");
        ConfigTemplate.copyIfMissing(configPath,CONFIG_RESOURCE);
        this.config = new YamlConfig(configPath);
        loadAllFiles();
    }

    private void loadAllFiles() {
        String messagesFile = config.getString("messages.file","messages.yml");
        String serversFile = config.getString("network.servers-file","servers.yml");
        String groupsFile = config.getString("network.groups-file","groups.yml");
        this.messagesPath = resolve(messagesFile,"messages.yml");
        this.serversPath = resolve(serversFile,"servers.yml");
        this.groupsPath = resolve(groupsFile,"groups.yml");
        ConfigTemplate.copyIfMissing(messagesPath,MESSAGES_RESOURCE);
        ConfigTemplate.copyIfMissing(serversPath,SERVERS_RESOURCE);
        ConfigTemplate.copyIfMissing(groupsPath,GROUPS_RESOURCE);
        this.messages = new YamlConfig(messagesPath);
        this.servers = new YamlConfig(serversPath);
        this.groups = new YamlConfig(groupsPath);
    }

    private Path resolve(String fileName, String defaultName) {
        String safeName = fileName == null || fileName.trim().isEmpty() ? defaultName : fileName.trim();
        Path resolved = dataDirectory.resolve(safeName).normalize();
        if (!resolved.startsWith(dataDirectory)) {
            throw new ConfigException("配置文件必须位于插件数据目录内：" + safeName);
        }
        return resolved;
    }

    @Override
    public Path getDataDirectory() {
        return dataDirectory;
    }

    @Override
    public Config getConfig() {
        return config;
    }

    @Override
    public Config getMessages() {
        return messages;
    }

    public Config getServers() {
        return servers;
    }

    public Config getGroups() {
        return groups;
    }

    @Override
    public void reload() {
        config.reload();
        String messagesFile = config.getString("messages.file","messages.yml");
        String serversFile = config.getString("network.servers-file","servers.yml");
        String groupsFile = config.getString("network.groups-file","groups.yml");
        Path newMessages = resolve(messagesFile,"messages.yml");
        Path newServers = resolve(serversFile,"servers.yml");
        Path newGroups = resolve(groupsFile,"groups.yml");
        if (!newMessages.equals(messagesPath)) {
            ConfigTemplate.copyIfMissing(newMessages,MESSAGES_RESOURCE);
            messagesPath = newMessages;
            messages = new YamlConfig(newMessages);
        } else {
            messages.reload();
        }
        if (!newServers.equals(serversPath)) {
            ConfigTemplate.copyIfMissing(newServers,SERVERS_RESOURCE);
            serversPath = newServers;
            servers = new YamlConfig(newServers);
        } else {
            servers.reload();
        }
        if (!newGroups.equals(groupsPath)) {
            ConfigTemplate.copyIfMissing(newGroups,GROUPS_RESOURCE);
            groupsPath = newGroups;
            groups = new YamlConfig(newGroups);
        } else {
            groups.reload();
        }
    }
}
