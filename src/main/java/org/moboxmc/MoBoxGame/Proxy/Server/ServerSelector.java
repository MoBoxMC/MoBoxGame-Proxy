package org.moboxmc.MoBoxGame.Proxy.Server;

import org.moboxmc.MoBoxGame.Proxy.Config.GroupType;
import org.moboxmc.MoBoxGame.Proxy.Config.ProxySettings;
import org.moboxmc.MoBoxGame.Proxy.Config.ServerGroup;
import org.moboxmc.MoBoxGame.Proxy.Reservation.ReservationManager;

import java.util.List;

/**
 * 登录服、大厅服、游戏房间和常驻生存服的选择算法。
 */
public final class ServerSelector {
    private ServerSelector() {
    }

    public static ManagedServer selectGroupServer(ServerRegistry registry, String groupId, String excludedServer) {
        ProxySettings settings = registry.getSettings();
        long now = System.currentTimeMillis();
        ManagedServer best = null;
        for (ManagedServer server : registry.serversInGroup(groupId)) {
            if (excludedServer != null && excludedServer.equals(server.getName())) {
                continue;
            }
            if (!isControlPlaneServer(server.getDefinition().getGroupType())) {
                continue;
            }
            if (!server.isHealthy(settings,now)) {
                continue;
            }
            if (best == null || server.loadScore() < best.loadScore()) {
                best = server;
            }
        }
        return best;
    }

    /** 控制面自动选择只接受 LOGIN/LOBBY，不选 GAME 或 SURVIVAL。 */
    static boolean isControlPlaneServer(GroupType type) {
        return type == GroupType.LOGIN || type == GroupType.LOBBY;
    }

    public static ManagedServer selectFallbackServer(ServerRegistry registry, String startGroupId,
                                                     boolean authenticated, String excludedServer) {
        List<String> chain = FallbackPlanner.plan(registry.getSettings().getGroups(),
                startGroupId,authenticated);
        for (int i = 0; i < chain.size(); i++) {
            ManagedServer server = selectGroupServer(registry,chain.get(i),excludedServer);
            if (server != null) {
                return server;
            }
        }
        return null;
    }

    public static ManagedServer selectGameServer(ServerRegistry registry, String gameId,
                                                 boolean allowFull, ReservationManager reservations,
                                                 String excludedServer) {
        ProxySettings settings = registry.getSettings();
        long now = System.currentTimeMillis();
        ManagedServer best = null;
        List<ServerGroup> groups = registry.gameGroups(gameId);
        for (int i = 0; i < groups.size(); i++) {
            ServerGroup group = groups.get(i);
            List<ManagedServer> members = registry.serversInGroup(group.getId());
            for (int j = 0; j < members.size(); j++) {
                ManagedServer server = members.get(j);
                if (excludedServer != null && excludedServer.equals(server.getName())) {
                    continue;
                }
                int localReservations = reservations == null ? 0 : reservations.countByRoom(server.getName());
                if (!server.isGameJoinable(settings,now,localReservations,allowFull)) {
                    continue;
                }
                if (best == null || compareGame(server,best,localReservations,reservations) < 0) {
                    best = server;
                }
            }
        }
        return best;
    }

    private static int compareGame(ManagedServer left, ManagedServer right, int leftReservations,
                                   ReservationManager reservations) {
        int rightReservations = reservations == null ? 0 : reservations.countByRoom(right.getName());
        int leftSlots = left.getAvailableSlots(leftReservations);
        int rightSlots = right.getAvailableSlots(rightReservations);
        if (leftSlots != rightSlots) {
            return leftSlots > rightSlots ? -1 : 1;
        }
        long leftScore = left.loadScore();
        long rightScore = right.loadScore();
        if (leftScore != rightScore) {
            return leftScore < rightScore ? -1 : 1;
        }
        return left.getName().compareTo(right.getName());
    }
}
