package org.moboxmc.MoBoxGame.Proxy.Server;

import org.moboxmc.MoBoxGame.Proxy.Config.GroupType;
import org.moboxmc.MoBoxGame.Proxy.Config.ServerGroup;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 只规划 LOGIN/LOBBY 的组级回退顺序，避免循环和跨到游戏房间。
 */
public final class FallbackPlanner {
    private FallbackPlanner() {
    }

    public static List<String> plan(Map<String,ServerGroup> groups, String startGroupId,
                                    boolean authenticated) {
        List<String> result = new ArrayList<String>();
        if (groups == null || startGroupId == null) {
            return result;
        }
        Set<String> visited = new HashSet<String>();
        String current = startGroupId;
        while (current != null && !visited.contains(current)) {
            visited.add(current);
            ServerGroup group = find(groups,current);
            if (group == null || !isSafeFallbackGroup(group.getType(),authenticated)) {
                break;
            }
            result.add(group.getId());
            current = group.getFallbackGroupId();
        }
        return result;
    }

    private static ServerGroup find(Map<String,ServerGroup> groups, String groupId) {
        ServerGroup direct = groups.get(groupId);
        if (direct != null) {
            return direct;
        }
        for (ServerGroup group : groups.values()) {
            if (group.getId().equalsIgnoreCase(groupId)) {
                return group;
            }
        }
        return null;
    }

    private static boolean isSafeFallbackGroup(GroupType type, boolean authenticated) {
        if (type == GroupType.LOGIN) {
            return true;
        }
        return authenticated && type == GroupType.LOBBY;
    }
}
