package org.moboxmc.MoBoxGame.Proxy.Listener;

import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.connection.Server;
import net.md_5.bungee.api.event.PluginMessageEvent;
import net.md_5.bungee.api.plugin.Listener;
import net.md_5.bungee.event.EventHandler;
import net.md_5.bungee.event.EventPriority;
import org.moboxmc.MoBoxGame.Lib.MoBoxGameLib;
import org.moboxmc.MoBoxGame.Lib.Protocol.MessageType;
import org.moboxmc.MoBoxGame.Lib.Protocol.NetworkMessage;
import org.moboxmc.MoBoxGame.Lib.Protocol.Payload.AuthFailurePayload;
import org.moboxmc.MoBoxGame.Lib.Protocol.Payload.AuthSuccessPayload;
import org.moboxmc.MoBoxGame.Lib.Protocol.ProtocolException;
import org.moboxmc.MoBoxGame.Proxy.Config.GroupType;
import org.moboxmc.MoBoxGame.Proxy.Network.ProxyProtocol;
import org.moboxmc.MoBoxGame.Proxy.Routing.RoutingService;
import org.moboxmc.MoBoxGame.Proxy.Server.ManagedServer;
import org.moboxmc.MoBoxGame.Proxy.Server.ServerRegistry;

/**
 * 在 Auth 立即发起大厅连接前，同步更新 Proxy 的认证状态。
 *
 * Lib MessageBus 仍会异步处理同一条消息，用于协议校验、日志和大厅保底路由。
 */
public class AuthMessageListener implements Listener {
    private final MoBoxGameLib lib;
    private final ServerRegistry registry;
    private final RoutingService routing;

    public AuthMessageListener(MoBoxGameLib lib, ServerRegistry registry, RoutingService routing) {
        this.lib = lib;
        this.registry = registry;
        this.routing = routing;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPluginMessage(PluginMessageEvent event) {
        if (event.getTag() == null || !event.getTag().equalsIgnoreCase(lib.getChannel())
                || !(event.getSender() instanceof Server)) {
            return;
        }
        Server senderServer = (Server) event.getSender();
        ManagedServer managed = registry.get(senderServer.getInfo().getName());
        if (managed == null || managed.getDefinition().getGroupType() != GroupType.LOGIN
                || !registry.getSettings().hasTrustedAuthServer(managed.getName())) {
            return;
        }
        NetworkMessage message;
        try {
            message = lib.getMessageCodec().decode(event.getData());
        } catch (ProtocolException e) {
            return;
        }
        if (!message.isCompatible() || message.getType() == null
                || !ProxyProtocol.isProxyTarget(message.getTarget())
                || !registry.getSettings().isTrustedAuthSource(message.getSource())) {
            return;
        }
        if (message.getType() == MessageType.AUTH_SUCCESS) {
            markSuccess(event.getReceiver(),message,managed);
        } else if (message.getType() == MessageType.AUTH_FAILURE) {
            markFailure(event.getReceiver(),message,managed);
        }
    }

    private void markSuccess(Object receiver, NetworkMessage message, ManagedServer sender) {
        if (!(receiver instanceof ProxiedPlayer)) {
            return;
        }
        ProxiedPlayer player = (ProxiedPlayer) receiver;
        if (player.getServer() == null || !player.getServer().getInfo().getName().equals(sender.getName())
                || message.getSource() == null
                || message.getSource().trim().isEmpty()) {
            return;
        }
        try {
            AuthSuccessPayload payload = lib.getPayloadCodec().decode(message.getPayload(),AuthSuccessPayload.class);
            if (payload.getPlayerUuid() == null || !payload.getPlayerUuid().equals(player.getUniqueId())) {
                return;
            }
            if (payload.getUsername() != null && !payload.getUsername().equalsIgnoreCase(player.getName())) {
                return;
            }
            routing.markAuthenticated(player);
        } catch (ProtocolException ignored) {
            //异步 MessageBus 会记录完整的解析错误。
        }
    }

    private void markFailure(Object receiver, NetworkMessage message, ManagedServer sender) {
        if (!(receiver instanceof ProxiedPlayer)) {
            return;
        }
        ProxiedPlayer player = (ProxiedPlayer) receiver;
        if (player.getServer() == null || !player.getServer().getInfo().getName().equals(sender.getName())) {
            return;
        }
        try {
            AuthFailurePayload payload = lib.getPayloadCodec().decode(message.getPayload(),AuthFailurePayload.class);
            if (payload.getPlayerUuid() != null && payload.getPlayerUuid().equals(player.getUniqueId())) {
                routing.markUnauthenticated(player);
            }
        } catch (ProtocolException ignored) {
            //异步 MessageBus 会记录完整的解析错误。
        }
    }
}
