package org.moboxmc.MoBoxGame.Proxy.Network;

import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.plugin.Plugin;
import org.moboxmc.MoBoxGame.Lib.MoBoxGameLib;
import org.moboxmc.MoBoxGame.Lib.Protocol.MessageHandler;
import org.moboxmc.MoBoxGame.Lib.Protocol.MessageType;
import org.moboxmc.MoBoxGame.Lib.Protocol.NetworkMessage;
import org.moboxmc.MoBoxGame.Lib.Protocol.Payload.AuthFailurePayload;
import org.moboxmc.MoBoxGame.Lib.Protocol.Payload.AuthSuccessPayload;
import org.moboxmc.MoBoxGame.Lib.Protocol.Payload.PlayerConnectPayload;
import org.moboxmc.MoBoxGame.Lib.Protocol.Payload.QueueJoinPayload;
import org.moboxmc.MoBoxGame.Lib.Protocol.Payload.QueueLeavePayload;
import org.moboxmc.MoBoxGame.Lib.Protocol.Payload.QueueStatusPayload;
import org.moboxmc.MoBoxGame.Lib.Protocol.Payload.ReturnToLobbyPayload;
import org.moboxmc.MoBoxGame.Lib.Protocol.Payload.RoomListRequestPayload;
import org.moboxmc.MoBoxGame.Lib.Protocol.Payload.RoomListSnapshotPayload;
import org.moboxmc.MoBoxGame.Lib.Protocol.Payload.RoomReservePayload;
import org.moboxmc.MoBoxGame.Lib.Protocol.Payload.RoomReserveResultPayload;
import org.moboxmc.MoBoxGame.Lib.Protocol.Payload.RoomSummary;
import org.moboxmc.MoBoxGame.Lib.Protocol.Payload.ServerDrainingPayload;
import org.moboxmc.MoBoxGame.Lib.Protocol.ProtocolException;
import org.moboxmc.MoBoxGame.Proxy.Routing.RoutingService;
import org.moboxmc.MoBoxGame.Proxy.Server.ManagedServer;
import org.moboxmc.MoBoxGame.Proxy.Server.ManualMode;
import org.moboxmc.MoBoxGame.Proxy.Server.ServerRegistry;

import java.util.ArrayList;
import java.util.List;

/**
 * 处理来自登录服、大厅服和游戏服的跨服消息。
 */
public class ProxyMessageHandler implements MessageHandler {
    private final Plugin plugin;
    private final MoBoxGameLib lib;
    private final ServerRegistry registry;
    private final RoutingService routing;

    public ProxyMessageHandler(Plugin plugin, MoBoxGameLib lib, ServerRegistry registry, RoutingService routing) {
        this.plugin = plugin;
        this.lib = lib;
        this.registry = registry;
        this.routing = routing;
    }

    public void register() {
        MessageType[] types = MessageType.values();
        for (int i = 0; i < types.length; i++) {
            lib.getMessageBus().register(types[i],this);
        }
        lib.getMessageBus().setSourceValidator(new ProxySourceValidator(registry));
    }

    @Override
    public void handle(NetworkMessage message) {
        if (message == null || message.getType() == null) {
            return;
        }
        switch (message.getType()) {
            case AUTH_SUCCESS:
                handleAuthSuccess(message);
                break;
            case AUTH_FAILURE:
                handleAuthFailure(message);
                break;
            case QUEUE_JOIN:
                handleQueueJoin(message);
                break;
            case QUEUE_LEAVE:
                handleQueueLeave(message);
                break;
            case QUEUE_STATUS:
                handleQueueStatus(message);
                break;
            case ROOM_LIST_REQUEST:
                handleRoomList(message);
                break;
            case ROOM_RESERVE:
                handleRoomReserve(message);
                break;
            case PLAYER_CONNECT:
                handlePlayerConnect(message);
                break;
            case RETURN_TO_LOBBY:
                handleReturnToLobby(message);
                break;
            case GAME_FINISHED:
                break;
            case SERVER_DRAINING:
                handleServerDraining(message);
                break;
            default:
                break;
        }
    }

    private void handleAuthSuccess(NetworkMessage message) {
        final AuthSuccessPayload payload = decode(message,AuthSuccessPayload.class);
        if (payload == null) {
            return;
        }
        final String lobbyGroup = message.getString("lobbyGroup");
        final String destinationServer = message.getString("destinationServer");
        final ProxiedPlayer player = plugin.getProxy().getPlayer(payload.getPlayerUuid());
        if (player == null) {
            return;
        }
        schedule(new Runnable() {
            @Override
            public void run() {
                routing.handleAuthSuccess(player,lobbyGroup,destinationServer);
            }
        });
    }

    private void handleAuthFailure(NetworkMessage message) {
        final AuthFailurePayload payload = decode(message,AuthFailurePayload.class);
        if (payload == null) {
            return;
        }
        final ProxiedPlayer player = plugin.getProxy().getPlayer(payload.getPlayerUuid());
        if (player == null) {
            return;
        }
        schedule(new Runnable() {
            @Override
            public void run() {
                routing.handleAuthFailure(player,payload.getReason());
            }
        });
    }

    private void handleQueueJoin(NetworkMessage message) {
        final QueueJoinPayload payload = decode(message,QueueJoinPayload.class);
        if (payload == null || payload.getPlayerUuid() == null) {
            return;
        }
        final ProxiedPlayer player = plugin.getProxy().getPlayer(payload.getPlayerUuid());
        if (player == null) {
            return;
        }
        schedule(new Runnable() {
            @Override
            public void run() {
                routing.joinGame(player,payload.getGameId());
            }
        });
    }

    private void handleQueueLeave(NetworkMessage message) {
        final QueueLeavePayload payload = decode(message,QueueLeavePayload.class);
        if (payload == null || payload.getPlayerUuid() == null) {
            return;
        }
        final ProxiedPlayer player = plugin.getProxy().getPlayer(payload.getPlayerUuid());
        if (player == null) {
            return;
        }
        schedule(new Runnable() {
            @Override
            public void run() {
                routing.leaveQueue(player);
            }
        });
    }

    private void handleQueueStatus(NetworkMessage message) {
        QueueStatusPayload payload = decode(message,QueueStatusPayload.class);
        if (payload == null || payload.getPlayerUuid() == null) {
            return;
        }
        QueueEntryView view = queueView(payload.getPlayerUuid());
        payload.setGameId(view.gameId);
        payload.setPosition(view.position);
        payload.setStatus(view.status);
        payload.setEstimatedWaitMillis(view.position <= 0 ? 0L
                : registry.getSettings().getEstimatedRoomWaitMillis() * view.position);
        try {
            NetworkMessage response = NetworkMessage.reply(
                    message,MessageType.QUEUE_STATUS,ProxyProtocol.SOURCE_PROXY);
            response.setPayload(lib.getPayloadCodec().encode(payload));
            lib.getMessageBus().sendToServer(message.getSource(),response);
        } catch (ProtocolException e) {
            lib.getPlatform().getLogger().warn("生成队列状态失败：" + e.getMessage());
        }
    }

    private QueueEntryView queueView(java.util.UUID playerUuid) {
        org.moboxmc.MoBoxGame.Proxy.Queue.QueueEntry entry = routing.getQueues().find(playerUuid);
        if (entry == null) {
            return new QueueEntryView(null,-1,"NOT_QUEUED");
        }
        return new QueueEntryView(entry.getGameId(),routing.getQueues().position(playerUuid),"QUEUED");
    }

    private void handleRoomList(NetworkMessage message) {
        RoomListRequestPayload payload = decode(message,RoomListRequestPayload.class);
        String gameId = payload == null ? null : payload.getGameId();
        RoomListSnapshotPayload snapshot = buildSnapshot(gameId);
        try {
            NetworkMessage response = NetworkMessage.reply(
                    message,MessageType.ROOM_LIST_SNAPSHOT,ProxyProtocol.SOURCE_PROXY);
            response.setPayload(lib.getPayloadCodec().encode(snapshot));
            lib.getMessageBus().sendToServer(message.getSource(),response);
        } catch (ProtocolException e) {
            lib.getPlatform().getLogger().warn("生成房间列表快照失败：" + e.getMessage());
        }
    }

    private void handleRoomReserve(NetworkMessage message) {
        final RoomReservePayload payload = decode(message,RoomReservePayload.class);
        if (payload == null || payload.getPlayerUuid() == null) {
            return;
        }
        final NetworkMessage request = message;
        schedule(new Runnable() {
            @Override
            public void run() {
                ProxiedPlayer player = plugin.getProxy().getPlayer(payload.getPlayerUuid());
                RoomReserveResultPayload result = routing.reserveRoom(player,payload.getGameId(),payload.getRoomId());
                sendReserveResult(request,result);
            }
        });
    }

    private void sendReserveResult(NetworkMessage request, RoomReserveResultPayload result) {
        try {
            NetworkMessage response = NetworkMessage.reply(
                    request,MessageType.ROOM_RESERVE_RESULT,ProxyProtocol.SOURCE_PROXY);
            response.setPayload(lib.getPayloadCodec().encode(result));
            lib.getMessageBus().sendToServer(request.getSource(),response);
        } catch (ProtocolException e) {
            lib.getPlatform().getLogger().warn("生成房间预约结果失败：" + e.getMessage());
        }
    }

    private void handlePlayerConnect(NetworkMessage message) {
        final PlayerConnectPayload payload = decode(message,PlayerConnectPayload.class);
        if (payload == null || payload.getPlayerUuid() == null) {
            return;
        }
        final ProxiedPlayer player = plugin.getProxy().getPlayer(payload.getPlayerUuid());
        if (player == null) {
            return;
        }
        schedule(new Runnable() {
            @Override
            public void run() {
                routing.joinGame(player,payload.getGameId());
            }
        });
    }

    private void handleReturnToLobby(NetworkMessage message) {
        final ReturnToLobbyPayload payload = decode(message,ReturnToLobbyPayload.class);
        if (payload == null || payload.getPlayerUuid() == null) {
            return;
        }
        final ProxiedPlayer player = plugin.getProxy().getPlayer(payload.getPlayerUuid());
        if (player == null) {
            return;
        }
        schedule(new Runnable() {
            @Override
            public void run() {
                routing.leaveGameToLobby(player,false);
            }
        });
    }

    private void handleServerDraining(NetworkMessage message) {
        ServerDrainingPayload payload = decode(message,ServerDrainingPayload.class);
        if (payload != null && payload.getServerId() != null
                && payload.getServerId().equalsIgnoreCase(message.getSource())) {
            registry.setManualMode(payload.getServerId(),ManualMode.DRAIN);
        }
    }

    private RoomListSnapshotPayload buildSnapshot(String gameId) {
        RoomListSnapshotPayload snapshot = new RoomListSnapshotPayload();
        snapshot.setGameId(gameId);
        snapshot.setGeneratedAt(System.currentTimeMillis());
        List<RoomSummary> rooms = new ArrayList<RoomSummary>();
        for (ManagedServer server : registry.all()) {
            if (server.getDefinition().getGroupType() != org.moboxmc.MoBoxGame.Proxy.Config.GroupType.GAME) {
                continue;
            }
            if (gameId != null && !gameId.trim().isEmpty()
                    && (server.getGameId() == null || !server.getGameId().equalsIgnoreCase(gameId))) {
                continue;
            }
            RoomSummary summary = new RoomSummary();
            summary.setRoomId(server.getName());
            summary.setGameId(server.getGameId());
            summary.setMapId(server.getStatus() == null ? "-" : server.getStatus().getMapId());
            summary.setMatchId(server.getMatchId());
            summary.setState(server.getStatus() == null || server.getStatus().getState() == null
                    ? "OFFLINE" : server.getStatus().getState().name());
            summary.setOnline(server.getOnline());
            summary.setReserved(server.getReserved() + routing.getReservations().countByRoom(server.getName()));
            summary.setMax(server.getMax());
            summary.setJoinable(server.isGameJoinable(registry.getSettings(),System.currentTimeMillis(),
                    routing.getReservations().countByRoom(server.getName()),false));
            rooms.add(summary);
        }
        snapshot.setRooms(rooms);
        return snapshot;
    }

    private <T extends org.moboxmc.MoBoxGame.Lib.Protocol.Payload.Payload> T decode(
            NetworkMessage message, Class<T> type) {
        try {
            return lib.getPayloadCodec().decode(message.getPayload(),type);
        } catch (ProtocolException e) {
            lib.getPlatform().getLogger().warn("跨服消息载荷解析失败：" + message.getType()
                    + " / " + e.getMessage());
            return null;
        }
    }

    private void schedule(Runnable task) {
        lib.getPlatform().getScheduler().runSync(task);
    }

    private static class QueueEntryView {
        private final String gameId;
        private final int position;
        private final String status;

        private QueueEntryView(String gameId, int position, String status) {
            this.gameId = gameId;
            this.position = position;
            this.status = status;
        }
    }
}
