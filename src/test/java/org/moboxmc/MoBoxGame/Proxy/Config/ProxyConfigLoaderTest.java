package org.moboxmc.MoBoxGame.Proxy.Config;

import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import org.moboxmc.MoBoxGame.Lib.Config.ConfigException;
import org.moboxmc.MoBoxGame.Lib.Config.MapConfig;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ProxyConfigLoaderTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void bundledTemplatesProduceValidSettings() throws Exception {
        ProxyConfigService service = new ProxyConfigService(temporaryFolder.newFolder().toPath());
        ProxySettings settings = ProxyConfigLoader.load(
                service.getConfig(),
                service.getServers(),
                service.getGroups()
        );
        assertEquals("login",settings.getLoginGroupId());
        assertEquals("lobby",settings.getLobbyGroupId());
        assertEquals(6,settings.getGroups().size());
        assertEquals(6,settings.getServers().size());
        assertFalse(settings.getMysql().isEnabled());
        assertTrue(settings.getGroups().get("hunter").isQueueEnabled());
        assertEquals(GroupType.GAME,settings.getGroups().get("hunter").getType());
        assertNotNull(settings.getServers().get("hunter-01"));
        ServerGroup survival = settings.getGroups().get("survival");
        assertNotNull(survival);
        assertEquals(GroupType.SURVIVAL,survival.getType());
        assertEquals("lobby",survival.getFallbackGroupId());
        assertFalse(survival.isQueueEnabled());
        assertFalse(survival.isVipPriority());
        assertNull(survival.getGameId());
        assertNotNull(settings.getServers().get("survival-01"));
        assertEquals(GroupType.SURVIVAL,settings.getServers().get("survival-01").getGroupType());
        assertTrue(settings.isTrustedAuthSource("auth-proxy"));
        assertTrue(settings.isTrustedAuthMessage("login-01","auth-proxy"));
        assertEquals(ProxySettings.DEFAULT_VIP_QUEUE_PERMISSION,settings.getPermissionVipQueue());
        assertEquals(ProxySettings.LEGACY_VIP_QUEUE_PERMISSION,settings.getPermissionVipLegacy());
        assertTrue(settings.getReconnect().isEnabled());
        assertEquals("mg_reconnect_session",settings.getReconnect().getTableName());
        assertEquals("lobby",settings.getGroups().get("login").getFallbackGroupId());
        assertEquals("login",settings.getGroups().get("lobby").getFallbackGroupId());
        assertEquals(5000L,settings.getFallbackCooldownMillis());
        assertEquals(3,settings.getFallbackMaxAttempts());
    }

    @Test
    public void vipQueuePermissionKeyLoadsAndOldConfigStillDefaultsToNewNode() throws Exception {
        ProxyConfigService service = new ProxyConfigService(temporaryFolder.newFolder().toPath());
        Map<String,Object> root = copyMap(service.getConfig().asMap());
        Map<String,Object> permissions = copyMap(root.get("permissions"));
        permissions.put("vip-queue","custom.proxy.queue.vip");
        root.put("permissions",permissions);

        ProxySettings configured = ProxyConfigLoader.load(
                new MapConfig(root),service.getServers(),service.getGroups());
        assertEquals("custom.proxy.queue.vip",configured.getPermissionVipQueue());
        assertEquals("moboxgame.vip.priority",configured.getPermissionVipLegacy());

        Map<String,Object> legacyRoot = copyMap(service.getConfig().asMap());
        Map<String,Object> legacyPermissions = copyMap(legacyRoot.get("permissions"));
        legacyPermissions.remove("vip-queue");
        legacyPermissions.put("vip","moboxgame.vip.priority");
        legacyRoot.put("permissions",legacyPermissions);

        ProxySettings legacy = ProxyConfigLoader.load(
                new MapConfig(legacyRoot),service.getServers(),service.getGroups());
        assertEquals("moboxgame.proxy.queue.vip",legacy.getPermissionVipQueue());
        assertEquals("moboxgame.vip.priority",legacy.getPermissionVipLegacy());
    }

    @Test(expected = ConfigException.class)
    public void gameGroupStillRequiresGameId() throws Exception {
        ProxyConfigService service = new ProxyConfigService(temporaryFolder.newFolder().toPath());
        Map<String,Object> groupsRoot = copyMap(service.getGroups().asMap());
        Map<String,Object> groups = copyMap(groupsRoot.get("groups"));
        Map<String,Object> hunter = copyMap(groups.get("hunter"));
        hunter.remove("game-id");
        groups.put("hunter",hunter);
        groupsRoot.put("groups",groups);

        ProxyConfigLoader.load(service.getConfig(),service.getServers(),new MapConfig(groupsRoot));
    }

    private Map<String,Object> copyMap(Object value) {
        Map<String,Object> result = new LinkedHashMap<String,Object>();
        if (value instanceof Map) {
            Map<?,?> source = (Map<?,?>) value;
            for (Map.Entry<?,?> entry : source.entrySet()) {
                result.put(String.valueOf(entry.getKey()),entry.getValue());
            }
        }
        return result;
    }
}
