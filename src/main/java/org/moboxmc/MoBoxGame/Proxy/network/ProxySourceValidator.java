package org.moboxmc.MoBoxGame.Proxy.network;

import org.moboxmc.MoBoxGame.Lib.Protocol.MessageSourceValidator;
import org.moboxmc.MoBoxGame.Lib.Protocol.NetworkMessage;
import org.moboxmc.MoBoxGame.Lib.Protocol.RawMessage;
import org.moboxmc.MoBoxGame.Proxy.config.GroupType;
import org.moboxmc.MoBoxGame.Proxy.server.ManagedServer;
import org.moboxmc.MoBoxGame.Proxy.server.ServerRegistry;

/**
 * 跨服消息来源白名单校验。
 */
public class ProxySourceValidator implements MessageSourceValidator {
    private final ServerRegistry registry;

    public ProxySourceValidator(ServerRegistry registry) {
        this.registry = registry;
    }

    @Override
    public boolean isAllowed(NetworkMessage message, RawMessage rawMessage) {
        if (message == null || rawMessage == null) {
            return false;
        }
        String target = message.getTarget();
        if (target == null || !target.trim().equalsIgnoreCase("proxy")) {
            return false;
        }
        String sender = rawMessage.getSenderId();
        ManagedServer server = registry.get(sender);
        if (message.getType() == org.moboxmc.MoBoxGame.Lib.Protocol.MessageType.AUTH_SUCCESS
                || message.getType() == org.moboxmc.MoBoxGame.Lib.Protocol.MessageType.AUTH_FAILURE) {
            return registry.getSettings().isTrustedAuthMessage(sender,message.getSource());
        }
        if (!sameSender(message.getSource(),sender)) {
            return false;
        }
        switch (message.getType()) {
            case ROOM_LIST_REQUEST:
            case QUEUE_JOIN:
            case QUEUE_LEAVE:
            case QUEUE_STATUS:
            case ROOM_RESERVE:
                return server != null && server.getDefinition().getGroupType() == GroupType.LOBBY;
            case RETURN_TO_LOBBY:
            case GAME_FINISHED:
                return server != null && server.getDefinition().getGroupType() == GroupType.GAME;
            case SERVER_DRAINING:
                return server != null;
            case PLAYER_CONNECT:
                return server != null && (server.getDefinition().getGroupType() == GroupType.LOBBY
                        || server.getDefinition().getGroupType() == GroupType.GAME);
            default:
                return server != null;
        }
    }

    private boolean sameSender(String source, String sender) {
        return source != null && sender != null && source.equalsIgnoreCase(sender);
    }
}
