package org.moboxmc.MoBoxGame.Proxy.Config;

import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import org.moboxmc.MoBoxGame.Lib.Config.Config;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MessagesConfigTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void messagesTemplateContainsRequiredKeys() throws Exception {
        ProxyConfigService service = new ProxyConfigService(temporaryFolder.newFolder().toPath());
        Config config = service.getMessages();
        assertFalse(config.getString("prefix","").isEmpty());
        assertFalse(config.getString("general.no-permission","").isEmpty());
        assertFalse(config.getString("routing.game-connected","").isEmpty());
        assertFalse(config.getString("command.reload-ok","").isEmpty());
        assertFalse(config.getString("reconnect.restored","").isEmpty());
        assertFalse(config.getString("reconnect.log.created","").isEmpty());
        assertTrue(config.contains("value.vip"));
        assertTrue(config.contains("value.normal"));
        assertFalse(config.getString("queue.joined","").isEmpty());
        assertFalse(config.getString("command.queue-line","").isEmpty());
        assertFalse(config.getString("routing.survival-full","").isEmpty());
        assertFalse(config.getString("routing.survival-unavailable","").isEmpty());
    }
}
