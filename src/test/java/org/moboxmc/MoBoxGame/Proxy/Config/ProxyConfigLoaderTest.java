package org.moboxmc.MoBoxGame.Proxy.Config;

import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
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
        assertEquals(5,settings.getGroups().size());
        assertEquals(5,settings.getServers().size());
        assertFalse(settings.getMysql().isEnabled());
        assertTrue(settings.getGroups().get("hunter").isQueueEnabled());
        assertEquals(GroupType.GAME,settings.getGroups().get("hunter").getType());
        assertNotNull(settings.getServers().get("hunter-01"));
        assertTrue(settings.isTrustedAuthSource("auth-proxy"));
        assertTrue(settings.isTrustedAuthMessage("login-01","auth-proxy"));
        assertEquals("moboxgame.vip.priority",settings.getPermissionVip());
        assertTrue(settings.getReconnect().isEnabled());
        assertEquals("mg_reconnect_session",settings.getReconnect().getTableName());
        assertEquals("lobby",settings.getGroups().get("login").getFallbackGroupId());
        assertEquals("login",settings.getGroups().get("lobby").getFallbackGroupId());
        assertEquals(5000L,settings.getFallbackCooldownMillis());
        assertEquals(3,settings.getFallbackMaxAttempts());
    }

}
