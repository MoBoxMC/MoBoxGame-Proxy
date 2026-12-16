package org.moboxmc.MoBoxGame.Proxy.Server;

import org.moboxmc.MoBoxGame.Proxy.Config.GroupType;
import org.moboxmc.MoBoxGame.Proxy.Config.ServerGroup;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 规划控制面与生存大服的组级回退顺序，避免循环、误入游戏房间或从生存服回退到登录服。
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
        boolean first = true;
        while (current != null && !visited.contains(current)) {
            visited.add(current);
            ServerGroup group = find(groups,current);
            if (group == null || !isSafeGroup(group.getType(),authenticated,first)) {
                break;
            }
            result.add(group.getId());
            if (group.getType() == GroupType.SURVIVAL) {
                //生存大服只允许直接回退到大厅组，不继续沿大厅链回退到登录服。
                ServerGroup survivalFallback = find(groups,group.getFallbackGroupId());
                if (authenticated && survivalFallback != null
                        && survivalFallback.getType() == GroupType.LOBBY
                        && !visited.contains(survivalFallback.getId())) {
                    result.add(survivalFallback.getId());
                }
                break;
            }
            first = false;
            current = group.getFallbackGroupId();
        }
        return result;
    }

    private static ServerGroup find(Map<String,ServerGroup> groups, String groupId) {
        if (groupId == null) {
            return null;
        }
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

    private static boolean isSafeGroup(GroupType type, boolean authenticated, boolean first) {
        if (type == GroupType.LOGIN) {
            return true;
        }
        if (type == GroupType.LOBBY) {
            return authenticated;
        }
        return first && authenticated && type == GroupType.SURVIVAL;
    }
}
