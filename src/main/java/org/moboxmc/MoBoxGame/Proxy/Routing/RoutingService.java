package org.moboxmc.MoBoxGame.Proxy.Routing;

import net.md_5.bungee.api.Callback;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.config.ServerInfo;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.event.ServerConnectEvent;
import net.md_5.bungee.api.plugin.Plugin;
import org.moboxmc.MoBoxGame.Lib.Model.RoomReservation;
import org.moboxmc.MoBoxGame.Lib.Model.GameState;
import org.moboxmc.MoBoxGame.Lib.API.LibApi;
import org.moboxmc.MoBoxGame.Lib.Message.MessageService;
import org.moboxmc.MoBoxGame.Lib.Protocol.MessageType;
import org.moboxmc.MoBoxGame.Lib.Protocol.NetworkMessage;
import org.moboxmc.MoBoxGame.Lib.Protocol.ProtocolException;
import org.moboxmc.MoBoxGame.Lib.Protocol.Payload.PlayerConnectPayload;
import org.moboxmc.MoBoxGame.Lib.Protocol.Payload.PlayerLeaveGamePayload;
import org.moboxmc.MoBoxGame.Lib.Protocol.Payload.RoomReserveResultPayload;
import org.moboxmc.MoBoxGame.Proxy.Config.GroupType;
import org.moboxmc.MoBoxGame.Proxy.Config.ProxySettings;
import org.moboxmc.MoBoxGame.Proxy.Config.ServerGroup;
import org.moboxmc.MoBoxGame.Proxy.Network.ProxyProtocol;
import org.moboxmc.MoBoxGame.Proxy.Queue.QueueEntry;
import org.moboxmc.MoBoxGame.Proxy.Queue.QueueManager;
import org.moboxmc.MoBoxGame.Proxy.Queue.QueueLeaveOrigin;
import org.moboxmc.MoBoxGame.Proxy.Queue.QueueLeaveOutcome;
import org.moboxmc.MoBoxGame.Proxy.Queue.QueueLeaveService;
import org.moboxmc.MoBoxGame.Proxy.Queue.QueueScheduler;
import org.moboxmc.MoBoxGame.Proxy.Reconnect.ReconnectManager;
import org.moboxmc.MoBoxGame.Proxy.Reconnect.ReconnectPolicy;
import org.moboxmc.MoBoxGame.Proxy.Reconnect.ReconnectResult;
import org.moboxmc.MoBoxGame.Proxy.Reconnect.ReconnectSession;
import org.moboxmc.MoBoxGame.Proxy.Reservation.ReservationManager;
import org.moboxmc.MoBoxGame.Proxy.Server.ManagedServer;
import org.moboxmc.MoBoxGame.Proxy.Server.ServerRegistry;
import org.moboxmc.MoBoxGame.Proxy.Server.ServerSelector;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 登录、大厅、游戏房间、排队、预约与回退的核心路由服务。
 */
public class RoutingService {
    private final Plugin plugin;
    private final LibApi lib;
    private final MessageService messages;
    private final ServerRegistry registry;
    private final ReservationManager reservations;
    private final QueueManager queues;
    private final QueueLeaveService queueLeaveService;
    private final SessionManager sessions;
    private final ReconnectManager reconnects;
    private final Set<String> queueDispatchInFlight;
    private final AtomicBoolean maintenance;

    public RoutingService(Plugin plugin, LibApi lib, MessageService messages, ServerRegistry registry,
                          ReservationManager reservations, QueueManager queues, SessionManager sessions,
                          ReconnectManager reconnects) {
        this.plugin = plugin;
        this.lib = lib;
        this.messages = messages;
        this.registry = registry;
        this.reservations = reservations;
        this.queues = queues;
        this.queueLeaveService = new QueueLeaveService(queues);
        this.sessions = sessions;
        this.reconnects = reconnects;
        this.queueDispatchInFlight = new HashSet<String>();
        this.maintenance = new AtomicBoolean(registry.getSettings().isMaintenanceMode());
    }

    public SessionManager getSessions() {
        return sessions;
    }

    public QueueManager getQueues() {
        return queues;
    }

    public ReservationManager getReservations() {
        return reservations;
    }

    public ReconnectManager getReconnects() {
        return reconnects;
    }

    public boolean isMaintenance() {
        return maintenance.get();
    }

    public void setMaintenance(boolean enabled) {
        maintenance.set(enabled);
    }

    public void reloadSettings() {
        reservations.setTimeoutMillis(registry.getSettings().getReservationTimeoutMillis());
        maintenance.set(registry.getSettings().isMaintenanceMode());
    }

    public PlayerSession createSession(ProxiedPlayer player) {
        return sessions.getOrCreate(player);
    }

    public boolean canBypassMaintenance(ProxiedPlayer player) {
        return player != null && registry.getSettings().isAllowAdminMaintenanceBypass()
                && player.hasPermission(registry.getSettings().getPermissionAdmin());
    }

    public boolean requiresAuthentication(PlayerSession session) {
        ProxySettings settings = registry.getSettings();
        return settings.isRequireAuthentication() && (session == null || !session.isAuthenticated());
    }

    public ServerInfo prepareLogin(ProxiedPlayer player, String excluded, boolean announce) {
        PlayerSession session = createSession(player);
        String startGroupId = registry.getSettings().getLoginGroupId();
        ManagedServer server = selectFallbackTarget(player,session,startGroupId,excluded,false);
        if (server == null) {
            return null;
        }
        PendingAction action = server.getGroupId().equalsIgnoreCase(startGroupId)
                ? PendingAction.LOGIN : PendingAction.FALLBACK;
        session.prepare(server.getName(),action,null,null);
        if (announce) {
            message(player,"routing.login-connecting");
        }
        return server.getServerInfo();
    }

    public ServerInfo prepareLobby(ProxiedPlayer player, String excluded, boolean announce) {
        PlayerSession session = createSession(player);
        String startGroupId = registry.getSettings().getLobbyGroupId();
        ManagedServer server = selectFallbackTarget(player,session,startGroupId,excluded,false);
        if (server == null) {
            return null;
        }
        PendingAction action = server.getGroupId().equalsIgnoreCase(startGroupId)
                ? PendingAction.LOBBY : PendingAction.FALLBACK;
        session.prepare(server.getName(),action,null,null);
        if (announce) {
            message(player,"routing.lobby-connecting");
        }
        return server.getServerInfo();
    }

    public void connectLogin(ProxiedPlayer player, String excluded, boolean announce) {
        ServerInfo target = prepareLogin(player,excluded,announce);
        if (target != null) {
            connect(player,target,PendingAction.LOGIN,null);
        }
    }

    public void connectLobby(ProxiedPlayer player, String excluded, boolean announce) {
        ServerInfo target = prepareLobby(player,excluded,announce);
        if (target != null) {
            connect(player,target,PendingAction.LOBBY,null);
        }
    }

    public ServerInfo tryReconnect(ProxiedPlayer player) {
        if (player == null || !reconnects.isEnabled()) {
            return null;
        }
        ReconnectSession reconnect = reconnects.take(player.getUniqueId());
        if (reconnect == null) {
            return null;
        }
        message(player,"reconnect.connecting");
        long now = System.currentTimeMillis();
        ManagedServer server = registry.get(reconnect.getServerName());
        boolean online = server != null && server.isHealthy(registry.getSettings(),now);
        GameState state = server == null || server.getStatus() == null ? null : server.getStatus().getState();
        String currentMatchId = server == null ? null : server.getMatchId();
        ReconnectResult result = ReconnectPolicy.evaluate(
                reconnect,
                now,
                online,
                server == null ? null : server.getName(),
                server == null ? null : server.getGameId(),
                state,
                currentMatchId,
                registry.getSettings().getReconnect().getAllowedStates()
        );
        if (result != ReconnectResult.VALID) {
            message(player,reconnectMessageKey(result));
            lib.getPlatform().getLogger().info(messages.get(
                    "reconnect.log.rejected",player.getName(),reconnect.getServerName(),result.name()));
            return null;
        }
        PlayerSession session = createSession(player);
        session.prepare(server.getName(),PendingAction.RECONNECT,reconnect.getGameId(),null);
        session.setPendingMatchId(reconnect.getMatchId());
        lib.getPlatform().getLogger().info(messages.get(
                "reconnect.log.valid",player.getName(),server.getName(),reconnect.getMatchId()));
        return server.getServerInfo();
    }

    public void connectReconnect(ProxiedPlayer player) {
        ServerInfo target = tryReconnect(player);
        if (target != null) {
            connect(player,target,PendingAction.RECONNECT,null);
        }
    }

    public void leaveGameToLobby(ProxiedPlayer player, boolean notifyGameServer) {
        if (player == null || !player.isConnected()) {
            return;
        }
        PlayerSession session = createSession(player);
        ManagedServer current = registry.get(session.getCurrentServer());
        if (current != null && current.getDefinition().getGroupType() == GroupType.LOBBY) {
            session.clearPending();
            session.clearReconnectProtection();
            reconnects.clear(player.getUniqueId(),"already-in-lobby");
            reconnects.clearBlock(player.getUniqueId());
            message(player,"routing.already-in-lobby");
            return;
        }
        if (current != null && current.getDefinition().getGroupType() == GroupType.GAME) {
            session.markActiveLeave();
            reconnects.blockForActiveLeave(player.getUniqueId());
            if (notifyGameServer && !sendPlayerLeaveGame(player,current)) {
                message(player,"reconnect.leave-notify-failed");
            }
        } else {
            session.suppressReconnect();
            reconnects.clear(player.getUniqueId(),"lobby-command");
        }
        session.clearPending();
        connectLobby(player,null,true);
    }

    public void suppressReconnectForPlayer(ProxiedPlayer player, String reason) {
        if (player == null) {
            return;
        }
        PlayerSession session = sessions.get(player);
        if (session != null) {
            session.suppressReconnect();
        }
        reconnects.clear(player.getUniqueId(),reason);
    }

    public void joinGame(ProxiedPlayer player, String gameId) {
        if (player == null) {
            return;
        }
        if (!hasPlayerPermission(player)) {
            message(player,"general.no-permission");
            return;
        }
        PlayerSession session = createSession(player);
        if (requiresAuthentication(session)) {
            message(player,"auth.login-required");
            return;
        }
        if (maintenance.get() && !canBypassMaintenance(player)) {
            message(player,"general.maintenance");
            return;
        }
        if (!registry.hasGame(gameId)) {
            message(player,"general.game-not-found",gameId);
            return;
        }
        ManagedServer current = registry.get(session.getCurrentServer());
        if (current != null && current.getDefinition().getGroupType() == GroupType.GAME
                && current.getGameId() != null && current.getGameId().equalsIgnoreCase(gameId)) {
            message(player,"routing.already-in-game");
            return;
        }
        if (session.getPendingAction() == PendingAction.GAME) {
            return;
        }

        QueueEntry queued = queues.find(player.getUniqueId());
        if (queued != null) {
            message(player,"queue.already-waiting",gameId,queues.position(player.getUniqueId()));
            return;
        }

        ManagedServer server = selectGame(player,gameId,null);
        if (server != null) {
            RoomReservation reservation = reserveGame(player,session,server,gameId);
            if (reservation != null) {
                connect(player,server.getServerInfo(),PendingAction.GAME,reservation.getReservationId());
                return;
            }
        }

        ServerGroup group = firstGameGroup(gameId);
        if (group != null && group.isQueueEnabled()) {
            boolean vip = hasVipQueueAccess(player,group);
            boolean existing = queues.join(player.getUniqueId(),player.getName(),gameId,vip);
            if (existing) {
                message(player,"queue.already-waiting",gameId,queues.position(player.getUniqueId()));
            } else {
                message(player,"queue.joined",gameId,queues.position(player.getUniqueId()));
            }
        } else {
            message(player,"general.no-server-available",gameId);
        }
    }

    public void leaveQueue(ProxiedPlayer player) {
        QueueLeaveOutcome outcome = queueLeaveService.leave(
                player.getUniqueId(),QueueLeaveOrigin.COMMAND);
        QueueEntry entry = outcome.getEntry();
        if (!outcome.shouldNotifyPlayer()) {
            return;
        }
        if (entry == null) {
            message(player,"queue.not-in");
        } else {
            message(player,"queue.left",entry.getGameId());
        }
    }

    public void leaveQueueFromLobby(UUID playerUuid) {
        queueLeaveService.leave(playerUuid,QueueLeaveOrigin.LOBBY_MESSAGE);
    }

    public void processQueues() {
        List<String> games = queues.games();
        for (int i = 0; i < games.size(); i++) {
            final String gameId = games.get(i);
            //同一游戏同一时间只保留一个在途投放，避免慢连接期间连续从同一队列取人。
            if (queueDispatchInFlight.contains(gameId)) {
                continue;
            }
            QueueScheduler.processGame(queues,gameId,new QueueScheduler.CandidateHandler() {
                @Override
                public QueueScheduler.Decision attempt(String targetGameId, final QueueEntry entry) {
                    final ProxiedPlayer player = plugin.getProxy().getPlayer(entry.getPlayerUuid());
                    if (player == null) {
                        return QueueScheduler.Decision.remove();
                    }
                    PlayerSession session = sessions.get(player);
                    if (session == null || requiresAuthentication(session) || !hasPlayerPermission(player)) {
                        return QueueScheduler.Decision.remove();
                    }
                    ManagedServer current = registry.get(session.getCurrentServer());
                    if (current != null && current.getDefinition().getGroupType() == GroupType.GAME) {
                        return QueueScheduler.Decision.remove();
                    }
                    final ManagedServer server = selectGame(player,targetGameId,null);
                    if (server == null) {
                        return QueueScheduler.Decision.stop();
                    }
                    final RoomReservation reservation = reserveGame(player,session,server,targetGameId);
                    if (reservation == null) {
                        return QueueScheduler.Decision.skip();
                    }
                    final boolean previousVipTurn = queues.isVipTurn(targetGameId);
                    return QueueScheduler.Decision.dispatched(new Runnable() {
                        @Override
                        public void run() {
                            queueDispatchInFlight.add(entry.getGameId());
                            connectQueued(player,server.getServerInfo(),
                                    reservation.getReservationId(),entry,previousVipTurn);
                        }
                    });
                }
            });
        }
    }

    public void cleanupReservations() {
        List<RoomReservation> expired = reservations.expire();
        for (int i = 0; i < expired.size(); i++) {
            RoomReservation reservation = expired.get(i);
            ProxiedPlayer player = plugin.getProxy().getPlayer(reservation.getPlayerUuid());
            if (player == null) {
                continue;
            }
            PlayerSession session = sessions.get(player);
            if (session != null && reservation.getReservationId().equals(session.getPendingReservationId())) {
                session.clearPending();
                message(player,"reservation.expired");
                connectLobby(player,reservation.getRoomId(),false);
            }
        }
    }

    public void markAuthenticated(ProxiedPlayer player) {
        PlayerSession session = createSession(player);
        if (session != null) {
            session.setAuthenticated(true);
        }
    }

    public void markUnauthenticated(ProxiedPlayer player) {
        PlayerSession session = createSession(player);
        if (session == null) {
            return;
        }
        session.setAuthenticated(false);
        if (session.getPendingAction() == PendingAction.LOBBY) {
            session.clearPending();
        }
    }

    public void handleAuthSuccess(final ProxiedPlayer player, final String lobbyGroup,
                                  final String destinationServer) {
        if (player == null) {
            return;
        }
        markAuthenticated(player);
        lib.getPlatform().getScheduler().runSyncLater(new Runnable() {
            @Override
            public void run() {
                ensureLobbyAfterAuth(player,lobbyGroup,destinationServer);
            }
        },registry.getSettings().getAuthLobbyRouteGraceMillis());
    }

    public void handleAuthFailure(ProxiedPlayer player, String reason) {
        markUnauthenticated(player);
        lib.getPlatform().getLogger().debug("收到认证失败：" + (player == null ? "-" : player.getName())
                + " / " + (reason == null ? "-" : reason));
    }

    public void onServerConnected(ProxiedPlayer player, String serverName) {
        PlayerSession session = createSession(player);
        session.resetFallbackGuard();
        boolean expected = session.expects(serverName);
        PendingAction action = session.getPendingAction();
        String reservationId = session.getPendingReservationId();
        String pendingMatchId = session.getPendingMatchId();
        session.setCurrentServer(serverName);
        if (expected && action == PendingAction.GAME && reservationId != null) {
            reservations.markUsed(reservationId);
        }
        ManagedServer connected = registry.get(serverName);
        if (connected != null && connected.getDefinition().getGroupType() == GroupType.LOBBY) {
            session.clearReconnectProtection();
            reconnects.clearBlock(player.getUniqueId());
        } else if (expected && action == PendingAction.GAME) {
            session.clearReconnectProtection();
            reconnects.clear(player.getUniqueId(),"entered-new-game");
            reconnects.clearBlock(player.getUniqueId());
        } else if (expected && action == PendingAction.RECONNECT) {
            session.clearReconnectProtection();
            reconnects.clearBlock(player.getUniqueId());
        }
        if (expected && (action == PendingAction.GAME || action == PendingAction.RECONNECT)
                && connected != null && connected.getDefinition().getGroupType() == GroupType.GAME) {
            sendPlayerConnectNotice(player,connected,action == PendingAction.RECONNECT,pendingMatchId);
        }
        session.clearPending();
        if (!expected) {
            return;
        }
        if (action == PendingAction.LOGIN) {
            message(player,"routing.login-connected",serverName);
        } else if (action == PendingAction.LOBBY) {
            message(player,"routing.lobby-connected",serverName);
        } else if (action == PendingAction.GAME) {
            message(player,"routing.game-connected",serverName);
        } else if (action == PendingAction.RECONNECT) {
            session.clearReconnectProtection();
            message(player,"reconnect.restored",serverName);
        } else if (action == PendingAction.FALLBACK) {
            message(player,"routing.fallback",serverName);
        }
    }

    public void onPlayerDisconnect(ProxiedPlayer player) {
        if (player == null) {
            return;
        }
        captureReconnect(player,sessions.get(player));
        queues.remove(player.getUniqueId());
        reservations.releaseByPlayer(player.getUniqueId(),"RELEASED");
        sessions.remove(player.getUniqueId());
    }

    private void captureReconnect(ProxiedPlayer player, PlayerSession session) {
        if (session == null || !reconnects.isEnabled() || session.isActiveLeave()
                || session.isSuppressReconnect() || session.getExpectedServer() != null
                || session.getPendingAction() != PendingAction.NONE) {
            return;
        }
        ManagedServer server = registry.get(session.getCurrentServer());
        if (server == null || server.getDefinition().getGroupType() != GroupType.GAME
                || server.getStatus() == null || server.getGameId() == null
                || server.getMatchId() == null || server.getMatchId().trim().isEmpty()) {
            return;
        }
        if (!registry.getSettings().getReconnect().isStateAllowed(server.getStatus().getState())) {
            return;
        }
        reconnects.create(player.getUniqueId(),server.getName(),server.getGameId(),server.getMatchId());
    }

    public void fallbackAfterDisconnect(ProxiedPlayer player, String disconnectedServer) {
        if (player == null || !player.isConnected()) {
            return;
        }
        PlayerSession session = sessions.get(player);
        if (session == null) {
            session = createSession(player);
        }
        if (session.getExpectedServer() != null) {
            ManagedServer expected = registry.get(session.getExpectedServer());
            if (expected != null && expected.isHealthy(registry.getSettings(),System.currentTimeMillis())) {
                return;
            }
            session.clearPending();
        }
        ManagedServer definition = registry.get(disconnectedServer);
        if (definition == null) {
            return;
        }
        if (definition.getDefinition().getGroupType() == GroupType.GAME) {
            reservations.releaseByPlayer(player.getUniqueId(),"RELEASED");
        }
        connectFallback(player,fallbackStartGroupId(definition),disconnectedServer);
    }

    public ManagedServer kickFallbackTarget(ProxiedPlayer player, String kickedFrom) {
        PlayerSession session = createSession(player);
        ManagedServer definition = registry.get(kickedFrom);
        if (definition == null) {
            return null;
        }
        if (definition.getDefinition().getGroupType() == GroupType.GAME) {
            reservations.releaseByPlayer(player.getUniqueId(),"RELEASED");
        }
        session.clearPending();
        String startGroupId = fallbackStartGroupId(definition);
        ManagedServer target = selectFallbackTarget(player,session,startGroupId,kickedFrom,true);
        if (target != null) {
            session.prepare(target.getName(),PendingAction.FALLBACK,null,null);
        }
        return target;
    }

    private String fallbackStartGroupId(ManagedServer definition) {
        return fallbackStartGroupId(definition.getDefinition().getGroupType(),
                definition.getGroupId(),registry.getSettings().getLoginGroupId(),
                registry.getSettings().getLobbyGroupId());
    }

    static String fallbackStartGroupId(GroupType type, String serverGroupId,
                                       String loginGroupId, String lobbyGroupId) {
        if (type == GroupType.LOGIN) {
            return loginGroupId;
        }
        if (type == GroupType.SURVIVAL) {
            //生存大服断线/踢出只沿 survival -> lobby 回退，不回登录服。
            return serverGroupId;
        }
        return lobbyGroupId;
    }

    public boolean sendToServer(ProxiedPlayer player, String serverName) {
        ManagedServer server = registry.get(serverName);
        if (server == null) {
            message(player,"general.server-not-found",serverName);
            return false;
        }
        PlayerSession session = createSession(player);
        session.prepare(server.getName(),PendingAction.SEND,null,null);
        connect(player,server.getServerInfo(),PendingAction.SEND,null);
        return true;
    }

    public RoomReserveResultPayload reserveRoom(ProxiedPlayer player, String gameId, String roomId) {
        RoomReserveResultPayload result = new RoomReserveResultPayload();
        result.setRoomId(roomId);
        result.setSuccess(false);
        if (player == null) {
            result.setReason("PLAYER_OFFLINE");
            return result;
        }
        PlayerSession session = createSession(player);
        if (requiresAuthentication(session)) {
            result.setReason("AUTH_REQUIRED");
            return result;
        }
        if (maintenance.get() && !canBypassMaintenance(player)) {
            result.setReason("MAINTENANCE");
            return result;
        }
        ManagedServer server = registry.get(roomId);
        if (server == null || server.getDefinition().getGroupType() != GroupType.GAME) {
            result.setReason("ROOM_NOT_FOUND");
            return result;
        }
        if (gameId != null && !gameId.trim().isEmpty()
                && (server.getGameId() == null || !server.getGameId().equalsIgnoreCase(gameId))) {
            result.setReason("GAME_MISMATCH");
            return result;
        }
        boolean allowFull = false;
        ServerGroup group = registry.getGroup(server.getGroupId());
        if (group != null && group.getFullJoinPermission() != null
                && player.hasPermission(group.getFullJoinPermission())) {
            allowFull = true;
        }
        if (!server.isGameJoinable(registry.getSettings(),System.currentTimeMillis(),
                reservations.countByRoom(server.getName()),allowFull)) {
            result.setReason("ROOM_UNAVAILABLE");
            return result;
        }
        RoomReservation reservation = reservations.reserve(server.getName(),server.getGameId(),player.getUniqueId());
        if (reservation == null) {
            result.setReason("RESERVATION_CONFLICT");
            return result;
        }
        session.prepare(server.getName(),PendingAction.GAME,server.getGameId(),reservation.getReservationId());
        session.setPendingMatchId(server.getMatchId());
        message(player,"routing.game-connecting",server.getName());
        connect(player,server.getServerInfo(),PendingAction.GAME,reservation.getReservationId());
        result.setSuccess(true);
        result.setReservationId(reservation.getReservationId());
        result.setRoomId(server.getName());
        result.setExpiresAt(reservation.getExpiresAt());
        return result;
    }

    public void disconnect(ProxiedPlayer player, String key, Object... args) {
        if (player == null) {
            return;
        }
        BaseComponent[] components = TextComponent.fromLegacyText(messages.getWithPrefix(key,args));
        player.disconnect(components);
    }

    public void notify(ProxiedPlayer player, String key, Object... args) {
        message(player,key,args);
    }

    private RoomReservation reserveGame(ProxiedPlayer player, PlayerSession session,
                                        ManagedServer server, String gameId) {
        RoomReservation reservation = reservations.reserve(server.getName(),gameId,player.getUniqueId());
        if (reservation == null) {
            message(player,"reservation.failed");
            return null;
        }
        session.prepare(server.getName(),PendingAction.GAME,gameId,reservation.getReservationId());
        session.setPendingMatchId(server.getMatchId());
        message(player,"routing.game-connecting",server.getName());
        return reservation;
    }

    private void connectFallback(ProxiedPlayer player, String groupId, String excluded) {
        PlayerSession session = createSession(player);
        ManagedServer server = selectFallbackTarget(player,session,groupId,excluded,true);
        if (server == null) {
            return;
        }
        session.clearPending();
        session.prepare(server.getName(),PendingAction.FALLBACK,null,null);
        connect(player,server.getServerInfo(),PendingAction.FALLBACK,null);
    }

    private ManagedServer selectFallbackTarget(ProxiedPlayer player, PlayerSession session, String startGroupId,
                                               String excluded, boolean forceFallback) {
        ProxySettings settings = registry.getSettings();
        ManagedServer local = forceFallback ? null
                : ServerSelector.selectGroupServer(registry,startGroupId,excluded);
        if (local != null) {
            return local;
        }
        long now = System.currentTimeMillis();
        if (!session.canAttemptFallback(now,settings.getFallbackCooldownMillis(),
                settings.getFallbackMaxAttempts())) {
            message(player,"routing.fallback-cooldown");
            return null;
        }
        ManagedServer fallback = ServerSelector.selectFallbackServer(
                registry,startGroupId,session.isAuthenticated(),excluded);
        if (fallback == null) {
            message(player,"routing.fallback-unavailable");
            return null;
        }
        session.recordFallback(now,fallback.getName());
        return fallback;
    }

    private void ensureLobbyAfterAuth(ProxiedPlayer player, String lobbyGroup, String destinationServer) {
        if (player == null || !player.isConnected()) {
            return;
        }
        PlayerSession session = sessions.get(player);
        if (session == null || !session.isAuthenticated()) {
            return;
        }
        ManagedServer current = registry.get(session.getCurrentServer());
        if (current != null && (current.getDefinition().getGroupType() == GroupType.LOBBY
                || current.getDefinition().getGroupType() == GroupType.SURVIVAL)) {
            return;
        }
        if (session.getPendingAction() == PendingAction.LOBBY && session.getExpectedServer() != null) {
            return;
        }
        ServerInfo reconnectTarget = tryReconnect(player);
        if (reconnectTarget != null) {
            connect(player,reconnectTarget,PendingAction.RECONNECT,null);
            return;
        }
        ManagedServer destination = registry.get(destinationServer);
        if (destination != null && destination.getDefinition().getGroupType() == GroupType.LOBBY
                && destination.isHealthy(registry.getSettings(),System.currentTimeMillis())) {
            session.prepare(destination.getName(),PendingAction.LOBBY,null,null);
            connect(player,destination.getServerInfo(),PendingAction.LOBBY,null);
            return;
        }
        ServerGroup requested = registry.getGroup(lobbyGroup);
        String groupId = requested != null && requested.getType() == GroupType.LOBBY
                ? requested.getId() : registry.getSettings().getLobbyGroupId();
        ManagedServer target = ServerSelector.selectGroupServer(registry,groupId,null);
        if (target == null) {
            message(player,"general.no-server-available",messages.raw("value.lobby"));
            return;
        }
        session.prepare(target.getName(),PendingAction.LOBBY,null,null);
        connect(player,target.getServerInfo(),PendingAction.LOBBY,null);
    }

    private void connect(final ProxiedPlayer player, final ServerInfo target,
                         final PendingAction action, final String reservationId) {
        connectInternal(player,target,action,reservationId,null,false);
    }

    private void connectQueued(final ProxiedPlayer player, final ServerInfo target,
                               final String reservationId, final QueueEntry queuedEntry,
                               final boolean previousVipTurn) {
        connectInternal(player,target,PendingAction.GAME,reservationId,queuedEntry,previousVipTurn);
    }

    private void connectInternal(final ProxiedPlayer player, final ServerInfo target,
                                 final PendingAction action, final String reservationId,
                                 final QueueEntry queuedEntry, final boolean previousVipTurn) {
        player.connect(target,new Callback<Boolean>() {
            @Override
            public void done(final Boolean result, final Throwable error) {
                if (result != null && result.booleanValue()) {
                    if (queuedEntry != null) {
                        lib.getPlatform().getScheduler().runSync(new Runnable() {
                            @Override
                            public void run() {
                                finishQueuedDispatch(queuedEntry,true,previousVipTurn);
                            }
                        });
                    }
                    return;
                }
                lib.getPlatform().getScheduler().runSync(new Runnable() {
                    @Override
                    public void run() {
                        if (queuedEntry != null) {
                            finishQueuedDispatch(queuedEntry,false,previousVipTurn);
                        }
                        handleConnectFailure(player,target,action,reservationId,error);
                    }
                });
            }
        }, ServerConnectEvent.Reason.PLUGIN);
    }

    private void finishQueuedDispatch(QueueEntry entry, boolean connected, boolean previousVipTurn) {
        queueDispatchInFlight.remove(entry.getGameId());
        if (!connected) {
            //连接失败恢复投放前的优先方向，不消耗该队列的公平回合。
            queues.rollbackRotation(entry.getGameId(),previousVipTurn);
        }
    }

    private void handleConnectFailure(ProxiedPlayer player, ServerInfo target, PendingAction action,
                                      String reservationId, Throwable error) {
        if (player == null || !player.isConnected()) {
            return;
        }
        if (reservationId != null) {
            reservations.release(reservationId,"CONNECT_FAILED");
        }
        PlayerSession session = sessions.get(player);
        if (session != null && session.expects(target.getName())) {
            session.clearPending();
        }
        if (session != null && (action == PendingAction.LOBBY || action == PendingAction.LOGIN)) {
            long now = System.currentTimeMillis();
            if (!session.canAttemptFallback(now,registry.getSettings().getFallbackCooldownMillis(),
                    registry.getSettings().getFallbackMaxAttempts())) {
                message(player,"routing.fallback-cooldown");
                return;
            }
            session.recordFallback(now,target.getName());
        }
        String reason = error == null || error.getMessage() == null
                ? messages.raw("routing.unknown-connect-error") : error.getMessage();
        if (action == PendingAction.GAME) {
            message(player,"routing.game-connect-failed",reason);
            connectLobby(player,target.getName(),false);
        } else if (action == PendingAction.RECONNECT) {
            message(player,"reconnect.failed");
            connectLobby(player,target.getName(),false);
        } else if (action == PendingAction.LOBBY) {
            connectLobby(player,target.getName(),false);
        } else if (action == PendingAction.LOGIN) {
            connectLogin(player,target.getName(),false);
        } else if (action == PendingAction.SEND) {
            message(player,"routing.connect-failed",target.getName(),reason);
        } else if (action == PendingAction.FALLBACK) {
            if (requiresAuthentication(session)) {
                connectLogin(player,target.getName(),false);
            } else {
                connectLobby(player,target.getName(),false);
            }
        }
    }

    private ManagedServer selectGame(ProxiedPlayer player, String gameId, String excluded) {
        boolean allowFull = false;
        List<ServerGroup> groups = registry.gameGroups(gameId);
        for (int i = 0; i < groups.size(); i++) {
            ServerGroup group = groups.get(i);
            String permission = group.getFullJoinPermission();
            if (permission != null && player.hasPermission(permission)) {
                allowFull = true;
                break;
            }
        }
        return ServerSelector.selectGameServer(registry,gameId,allowFull,reservations,excluded);
    }

    private ServerGroup firstGameGroup(String gameId) {
        List<ServerGroup> groups = registry.gameGroups(gameId);
        return groups.isEmpty() ? null : groups.get(0);
    }

    private boolean hasVipQueueAccess(ProxiedPlayer player, ServerGroup group) {
        ProxySettings settings = registry.getSettings();
        return hasVipQueueAccess(player,group,settings.getPermissionVipQueue(),
                settings.getPermissionVipLegacy());
    }

    static boolean hasVipQueueAccess(ProxiedPlayer player, ServerGroup group,
                                     String permissionVipQueue, String permissionVipLegacy) {
        if (player == null || group == null || !group.isVipPriority()) {
            return false;
        }
        String primary = permissionVipQueue == null ? "" : permissionVipQueue.trim();
        if (!primary.isEmpty() && player.hasPermission(primary)) {
            return true;
        }
        String legacy = permissionVipLegacy == null ? "" : permissionVipLegacy.trim();
        if (legacy.isEmpty() || legacy.equalsIgnoreCase(primary)) {
            return false;
        }
        return player.hasPermission(legacy);
    }

    private boolean hasPlayerPermission(ProxiedPlayer player) {
        String permission = registry.getSettings().getPermissionPlayer();
        return permission == null || permission.trim().isEmpty() || player.hasPermission(permission);
    }

    private String reconnectMessageKey(ReconnectResult result) {
        if (result == ReconnectResult.EXPIRED) {
            return "reconnect.expired";
        }
        if (result == ReconnectResult.MATCH_MISMATCH || result == ReconnectResult.GAME_MISMATCH) {
            return "reconnect.match-changed";
        }
        if (result == ReconnectResult.SERVER_OFFLINE || result == ReconnectResult.SERVER_MISMATCH) {
            return "reconnect.server-unavailable";
        }
        return "reconnect.state-invalid";
    }

    private boolean sendPlayerLeaveGame(ProxiedPlayer player, ManagedServer server) {
        try {
            PlayerLeaveGamePayload payload = new PlayerLeaveGamePayload();
            payload.setPlayerUuid(player.getUniqueId());
            payload.setGameId(server.getGameId());
            payload.setRoomId(server.getName());
            payload.setMatchId(server.getMatchId());
            payload.setReason("PLAYER_LOBBY_COMMAND");
            payload.setLeaveAt(System.currentTimeMillis());
            NetworkMessage message = NetworkMessage.create(
                    MessageType.PLAYER_LEAVE_GAME,ProxyProtocol.SOURCE_PROXY,
                    ProxyProtocol.serverTarget(server.getName()));
            message.setPayload(lib.getPayloadCodec().encode(payload));
            boolean sent = lib.getMessageBus().sendToServer(server.getName(),message);
            if (!sent) {
                lib.getPlatform().getLogger().warn(messages.get(
                        "reconnect.log.leave-message-failed",player.getName(),server.getName(),"SEND_FAILED"));
            }
            return sent;
        } catch (ProtocolException e) {
            lib.getPlatform().getLogger().warn(messages.get(
                    "reconnect.log.leave-message-failed",player.getName(),server.getName(),e.getMessage()));
            return false;
        }
    }

    private void sendPlayerConnectNotice(ProxiedPlayer player, ManagedServer server, boolean reconnect,
                                         String pendingMatchId) {
        try {
            PlayerConnectPayload payload = new PlayerConnectPayload();
            payload.setPlayerUuid(player.getUniqueId());
            payload.setGameId(server.getGameId());
            payload.setRoomId(server.getName());
            payload.setServerId(server.getName());
            payload.setMatchId(pendingMatchId == null ? server.getMatchId() : pendingMatchId);
            payload.setReconnect(reconnect);
            NetworkMessage message = NetworkMessage.create(
                    MessageType.PLAYER_CONNECT,ProxyProtocol.SOURCE_PROXY,
                    ProxyProtocol.serverTarget(server.getName()));
            message.setPayload(lib.getPayloadCodec().encode(payload));
            if (!lib.getMessageBus().sendToServer(server.getName(),message)) {
                lib.getPlatform().getLogger().warn(messages.get(
                        "reconnect.log.connect-notice-failed",player.getName(),server.getName(),"SEND_FAILED"));
            }
        } catch (ProtocolException e) {
            lib.getPlatform().getLogger().warn(messages.get(
                    "reconnect.log.connect-notice-failed",player.getName(),server.getName(),e.getMessage()));
        }
    }

    private void message(ProxiedPlayer player, String key, Object... args) {
        if (player != null && player.isConnected()) {
            player.sendMessage(messages.getWithPrefix(key,args));
        }
    }
}
