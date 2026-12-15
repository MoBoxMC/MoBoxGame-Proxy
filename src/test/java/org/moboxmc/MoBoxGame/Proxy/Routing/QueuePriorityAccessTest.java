package org.moboxmc.MoBoxGame.Proxy.Routing;

import net.md_5.bungee.api.connection.ProxiedPlayer;
import org.junit.Test;
import org.moboxmc.MoBoxGame.Proxy.Config.GroupType;
import org.moboxmc.MoBoxGame.Proxy.Config.ProxySettings;
import org.moboxmc.MoBoxGame.Proxy.Config.ServerGroup;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class QueuePriorityAccessTest {
    @Test
    public void groupSwitchDisabledAlwaysUsesNormalQueue() {
        ServerGroup group = group(false);
        ProxiedPlayer player = player(ProxySettings.DEFAULT_VIP_QUEUE_PERMISSION);
        assertFalse(RoutingService.hasVipQueueAccess(player,group,
                ProxySettings.DEFAULT_VIP_QUEUE_PERMISSION,
                ProxySettings.LEGACY_VIP_QUEUE_PERMISSION));
    }

    @Test
    public void newPermissionSelectsVipQueueWhenGroupEnabled() {
        ServerGroup group = group(true);
        ProxiedPlayer player = player(ProxySettings.DEFAULT_VIP_QUEUE_PERMISSION);
        assertTrue(RoutingService.hasVipQueueAccess(player,group,
                ProxySettings.DEFAULT_VIP_QUEUE_PERMISSION,
                ProxySettings.LEGACY_VIP_QUEUE_PERMISSION));
    }

    @Test
    public void legacyPermissionIsAcceptedAsCompatibilityFallback() {
        ServerGroup group = group(true);
        ProxiedPlayer player = player(ProxySettings.LEGACY_VIP_QUEUE_PERMISSION);
        assertTrue(RoutingService.hasVipQueueAccess(player,group,
                ProxySettings.DEFAULT_VIP_QUEUE_PERMISSION,
                ProxySettings.LEGACY_VIP_QUEUE_PERMISSION));
    }

    @Test
    public void missingPermissionsUseNormalQueue() {
        ServerGroup group = group(true);
        ProxiedPlayer player = player();
        assertFalse(RoutingService.hasVipQueueAccess(player,group,
                ProxySettings.DEFAULT_VIP_QUEUE_PERMISSION,
                ProxySettings.LEGACY_VIP_QUEUE_PERMISSION));
    }

    @Test
    public void configuredNewNodeWorksAndLegacyNodeStillFallsBack() {
        ServerGroup group = group(true);
        ProxiedPlayer customPlayer = player("custom.proxy.vip");
        assertTrue(RoutingService.hasVipQueueAccess(customPlayer,group,
                "custom.proxy.vip",ProxySettings.LEGACY_VIP_QUEUE_PERMISSION));

        ProxiedPlayer legacyPlayer = player(ProxySettings.LEGACY_VIP_QUEUE_PERMISSION);
        assertTrue(RoutingService.hasVipQueueAccess(legacyPlayer,group,
                "custom.proxy.vip",ProxySettings.LEGACY_VIP_QUEUE_PERMISSION));
    }

    private ServerGroup group(boolean vipPriority) {
        return new ServerGroup("hunter","Hunter",GroupType.GAME,"hunter",
                null,true,vipPriority,null);
    }

    private ProxiedPlayer player(final String... permissions) {
        final Set<String> granted = new HashSet<String>(Arrays.asList(permissions));
        return (ProxiedPlayer) Proxy.newProxyInstance(
                ProxiedPlayer.class.getClassLoader(),
                new Class<?>[] { ProxiedPlayer.class },
                new InvocationHandler() {
                    @Override
                    public Object invoke(Object proxy, Method method, Object[] args) {
                        if ("hasPermission".equals(method.getName())) {
                            return Boolean.valueOf(args != null && args.length == 1
                                    && granted.contains(String.valueOf(args[0])));
                        }
                        if ("toString".equals(method.getName())) {
                            return "TestPlayer";
                        }
                        if ("hashCode".equals(method.getName())) {
                            return Integer.valueOf(1);
                        }
                        if ("equals".equals(method.getName())) {
                            return Boolean.valueOf(proxy == args[0]);
                        }
                        Class<?> returnType = method.getReturnType();
                        if (!returnType.isPrimitive()) {
                            return null;
                        }
                        if (returnType == boolean.class) {
                            return Boolean.FALSE;
                        }
                        if (returnType == int.class) {
                            return Integer.valueOf(0);
                        }
                        if (returnType == long.class) {
                            return Long.valueOf(0L);
                        }
                        if (returnType == short.class) {
                            return Short.valueOf((short) 0);
                        }
                        if (returnType == byte.class) {
                            return Byte.valueOf((byte) 0);
                        }
                        if (returnType == double.class) {
                            return Double.valueOf(0D);
                        }
                        if (returnType == float.class) {
                            return Float.valueOf(0F);
                        }
                        if (returnType == char.class) {
                            return Character.valueOf('\0');
                        }
                        return null;
                    }
                });
    }
}
