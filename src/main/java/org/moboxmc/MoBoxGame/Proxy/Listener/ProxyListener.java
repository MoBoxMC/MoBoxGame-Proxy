package org.moboxmc.MoBoxGame.Proxy.Listener;

import net.md_5.bungee.api.config.ServerInfo;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.connection.Server;
import net.md_5.bungee.api.event.PlayerDisconnectEvent;
import net.md_5.bungee.api.event.PostLoginEvent;
import net.md_5.bungee.api.event.ServerConnectedEvent;
import net.md_5.bungee.api.event.ServerConnectEvent;
import net.md_5.bungee.api.event.ServerDisconnectEvent;
import net.md_5.bungee.api.event.ServerKickEvent;
import net.md_5.bungee.api.plugin.Listener;
import net.md_5.bungee.api.plugin.Plugin;
import net.md_5.bungee.event.EventHandler;
import org.moboxmc.MoBoxGame.Proxy.Config.GroupType;
import org.moboxmc.MoBoxGame.Proxy.Routing.PlayerSession;
import org.moboxmc.MoBoxGame.Proxy.Routing.RoutingService;
import org.moboxmc.MoBoxGame.Proxy.Server.ManagedServer;
import org.moboxmc.MoBoxGame.Proxy.Server.ServerRegistry;

import java.util.concurrent.TimeUnit;

/**
 * BungeeCord 玩家连接、切换、掉线和踢出事件监听器。
 */
public class ProxyListener implements Listener {
    private final Plugin plugin;
    private final RoutingService routing;
    private final ServerRegistry registry;

    public ProxyListener(Plugin plugin, RoutingService routing, ServerRegistry registry) {
        this.plugin = plugin;
        this.routing = routing;
        this.registry = registry;
    }

    @EventHandler
    public void onPostLogin(PostLoginEvent event) {
        ProxiedPlayer player = event.getPlayer();
        routing.createSession(player);
        if (routing.isMaintenance() && !routing.canBypassMaintenance(player)) {
            routing.disconnect(player,"general.maintenance");
        }
    }

    @EventHandler
    public void onServerConnect(ServerConnectEvent event) {
        ProxiedPlayer player = event.getPlayer();
        PlayerSession session = routing.createSession(player);
        String requestedName = event.getTarget() == null ? null : event.getTarget().getName();
        if (requestedName != null && session.expects(requestedName)) {
            return;
        }
        if (session.getCurrentServer() == null && routing.isMaintenance()
                && !routing.canBypassMaintenance(player)) {
            event.setCancelled(true);
            routing.disconnect(player,"general.maintenance");
            return;
        }
        if (routing.requiresAuthentication(session)) {
            ServerInfo target;
            if (event.getReason() == ServerConnectEvent.Reason.JOIN_PROXY || requestedName == null) {
                target = routing.prepareLogin(player,null,false);
            } else {
                ManagedServer requested = registry.get(requestedName);
                if (requested != null && requested.getDefinition().getGroupType() == GroupType.LOGIN) {
                    return;
                }
                target = routing.prepareLogin(player,null,false);
            }
            applyTarget(event,target);
            return;
        }

        ManagedServer currentServer = registry.get(session.getCurrentServer());
        if (currentServer == null || currentServer.getDefinition().getGroupType() == GroupType.LOGIN) {
            ServerInfo reconnectTarget = routing.tryReconnect(player);
            if (reconnectTarget != null) {
                event.setTarget(reconnectTarget);
                return;
            }
        }

        if (event.getReason() == ServerConnectEvent.Reason.JOIN_PROXY) {
            applyTarget(event,routing.prepareLobby(player,null,false));
            return;
        }

        ManagedServer requested = registry.get(requestedName);
        if (requested == null) {
            if (registry.getSettings().isBlockUnmanagedServers()) {
                routing.notify(player,"general.unmanaged-server");
                event.setCancelled(true);
            }
            return;
        }
        if (requested.getDefinition().getGroupType() == GroupType.GAME) {
            routing.notify(player,"routing.direct-game-denied");
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onServerConnected(ServerConnectedEvent event) {
        routing.onServerConnected(event.getPlayer(),event.getServer().getInfo().getName());
    }

    @EventHandler
    public void onServerDisconnect(final ServerDisconnectEvent event) {
        final String disconnected = event.getTarget().getName();
        final ProxiedPlayer player = event.getPlayer();
        plugin.getProxy().getScheduler().schedule(plugin,new Runnable() {
            @Override
            public void run() {
                if (!player.isConnected()) {
                    return;
                }
                Server current = player.getServer();
                if (current != null && !current.getInfo().getName().equals(disconnected)) {
                    return;
                }
                routing.fallbackAfterDisconnect(player,disconnected);
            }
        },registry.getSettings().getFallbackDelayMillis(),TimeUnit.MILLISECONDS);
    }

    @EventHandler
    public void onServerKick(ServerKickEvent event) {
        String kickedFrom = event.getKickedFrom() == null ? null : event.getKickedFrom().getName();
        routing.suppressReconnectForPlayer(event.getPlayer(),"server-kick");
        ManagedServer target = routing.kickFallbackTarget(event.getPlayer(),kickedFrom);
        if (target != null) {
            event.setCancelled(true);
            event.setCancelServer(target.getServerInfo());
        }
    }

    @EventHandler
    public void onPlayerDisconnect(PlayerDisconnectEvent event) {
        routing.onPlayerDisconnect(event.getPlayer());
    }

    private void applyTarget(ServerConnectEvent event, ServerInfo target) {
        if (target == null) {
            event.setCancelled(true);
            return;
        }
        event.setTarget(target);
    }
}
