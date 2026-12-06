package org.moboxmc.MoBoxGame.Proxy.Config;

import org.junit.Test;
import org.moboxmc.MoBoxGame.Lib.Config.Config;
import org.moboxmc.MoBoxGame.Lib.Config.MapConfig;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.InputStream;
import java.util.Map;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MessagesConfigTest {
    @Test
    @SuppressWarnings("unchecked")
    public void messagesTemplateContainsRequiredKeys() throws Exception {
        InputStream input = getClass().getClassLoader().getResourceAsStream("moboxgame/proxy/messages.yml");
        try {
            Yaml yaml = new Yaml(new SafeConstructor());
            Config config = new MapConfig((Map<String,Object>) yaml.load(input));
            assertFalse(config.getString("prefix","").isEmpty());
            assertFalse(config.getString("general.no-permission","").isEmpty());
            assertFalse(config.getString("routing.game-connected","").isEmpty());
            assertFalse(config.getString("command.reload-ok","").isEmpty());
            assertFalse(config.getString("reconnect.restored","").isEmpty());
            assertFalse(config.getString("reconnect.log.created","").isEmpty());
            assertTrue(config.contains("value.vip"));
        } finally {
            input.close();
        }
    }
}
