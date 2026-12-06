package org.moboxmc.MoBoxGame.Proxy.Server;

import net.md_5.bungee.api.ProxyServer;
import net.md_5.bungee.api.config.ServerInfo;
import org.moboxmc.MoBoxGame.Proxy.Config.GroupType;
import org.moboxmc.MoBoxGame.Proxy.Config.ProxySettings;
import org.moboxmc.MoBoxGame.Proxy.Config.ServerDefinition;
import org.moboxmc.MoBoxGame.Proxy.Config.ServerGroup;

import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 纳管服务器与服务器组的运行时索引。
 */
public class ServerRegistry {
    private volatile ProxySettings settings;
    private final Map<String,ManagedServer> servers;

    public ServerRegistry(ProxyServer proxy, ProxySettings settings) {
        if (proxy == null || settings == null) {
            throw new IllegalArgumentException("代理或配置不能为空");
        }
        this.settings = settings;
        this.servers = new LinkedHashMap<String,ManagedServer>();
        for (Map.Entry<String,ServerDefinition> entry : settings.getServers().entrySet()) {
            ServerDefinition definition = entry.getValue();
            ServerInfo info = proxy.getServerInfo(definition.getName());
            if (info == null) {
                InetSocketAddress address = new InetSocketAddress(definition.getAddress(),definition.getPort());
                info = proxy.constructServerInfo(definition.getName(),address,"MoBoxGame",false);
            }
            registerWithBungee(proxy,info);
            this.servers.put(entry.getKey(),new ManagedServer(definition,info));
        }
    }

    public ProxySettings getSettings() {
        return settings;
    }

    public void setSettings(ProxySettings settings) {
        if (settings != null) {
            this.settings = settings;
        }
    }

    public ManagedServer get(String name) {
        if (name == null) {
            return null;
        }
        ManagedServer direct = servers.get(name);
        if (direct != null) {
            return direct;
        }
        for (Map.Entry<String,ManagedServer> entry : servers.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(name)) {
                return entry.getValue();
            }
        }
        return null;
    }

    public ServerGroup getGroup(String groupId) {
        if (groupId == null) {
            return null;
        }
        ServerGroup direct = settings.getGroups().get(groupId);
        if (direct != null) {
            return direct;
        }
        for (ServerGroup group : settings.getGroups().values()) {
            if (group.getId().equalsIgnoreCase(groupId)) {
                return group;
            }
        }
        return null;
    }

    public Collection<ManagedServer> all() {
        return Collections.unmodifiableCollection(servers.values());
    }

    public List<ManagedServer> serversInGroup(String groupId) {
        List<ManagedServer> result = new ArrayList<ManagedServer>();
        for (ManagedServer server : servers.values()) {
            if (server.getGroupId().equals(groupId)) {
                result.add(server);
            }
        }
        return result;
    }

    public List<ServerGroup> gameGroups(String gameId) {
        List<ServerGroup> result = new ArrayList<ServerGroup>();
        for (ServerGroup group : settings.getGroups().values()) {
            if (group.getType() == GroupType.GAME && group.getGameId() != null
                    && group.getGameId().equalsIgnoreCase(gameId)) {
                result.add(group);
            }
        }
        return result;
    }

    public boolean hasGame(String gameId) {
        return !gameGroups(gameId).isEmpty();
    }

    public boolean isManaged(String serverName) {
        return get(serverName) != null;
    }

    public ManagedServer setManualMode(String serverName, ManualMode mode) {
        ManagedServer server = get(serverName);
        if (server != null) {
            server.setManualMode(mode);
        }
        return server;
    }

    private void registerWithBungee(ProxyServer proxy, ServerInfo info) {
        try {
            Map<String,ServerInfo> registered = proxy.getServers();
            if (!registered.containsKey(info.getName())) {
                registered.put(info.getName(),info);
            }
            String alias = Character.toUpperCase(info.getName().charAt(0)) + info.getName().substring(1);
            if (!alias.equals(info.getName()) && !registered.containsKey(alias)) {
                registered.put(alias,info);
            }
        } catch (RuntimeException ignored) {
            //Bungee 应在 config.yml 中预注册服务器；此处失败时仍使用构造的 ServerInfo。
        }
    }
}
