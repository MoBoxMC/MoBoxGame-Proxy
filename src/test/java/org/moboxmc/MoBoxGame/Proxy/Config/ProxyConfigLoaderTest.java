package org.moboxmc.MoBoxGame.Proxy.Config;

import org.junit.Test;
import org.moboxmc.MoBoxGame.Lib.Config.Config;
import org.moboxmc.MoBoxGame.Lib.Config.MapConfig;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.InputStream;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class ProxyConfigLoaderTest {
    @Test
    public void bundledTemplatesProduceValidSettings() throws Exception {
        ProxySettings settings = ProxyConfigLoader.load(
                resource("config.yml"),
                resource("servers.yml"),
                resource("groups.yml")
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
    }

    @SuppressWarnings("unchecked")
    private Config resource(String name) throws Exception {
        InputStream input = getClass().getClassLoader().getResourceAsStream("moboxgame/proxy/" + name);
        if (input == null) {
            throw new IllegalStateException("missing resource " + name);
        }
        try {
            Yaml yaml = new Yaml(new SafeConstructor());
            Object value = yaml.load(input);
            return new MapConfig((Map<String,Object>) value);
        } finally {
            input.close();
        }
    }
}
