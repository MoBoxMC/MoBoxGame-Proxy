package org.moboxmc.MoBoxGame.Proxy.Reconnect;

import org.junit.Test;
import org.moboxmc.MoBoxGame.Lib.Config.MapConfig;
import org.moboxmc.MoBoxGame.Lib.Message.YamlMessageService;
import org.moboxmc.MoBoxGame.Lib.Model.GameState;
import org.moboxmc.MoBoxGame.Lib.Platform.LibLogger;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.UUID;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class ReconnectManagerTest {
    @Test
    public void activeLeaveBlocksNewReconnectSession() {
        ReconnectSettings settings = new ReconnectSettings(true,60000L,5000L,"mg_reconnect_session",
                Arrays.asList(GameState.WAITING,GameState.COUNTDOWN,GameState.RUNNING));
        ReconnectManager manager = new ReconnectManager(
                new InMemoryReconnectStore(),new SilentLogger(),
                new YamlMessageService(new MapConfig(new LinkedHashMap<String,Object>())),settings);
        UUID player = UUID.randomUUID();
        manager.blockForActiveLeave(player);
        assertNull(manager.create(player,"hunter-01","hunter","MATCH001"));
        manager.clearBlock(player);
        assertNotNull(manager.create(player,"hunter-01","hunter","MATCH001"));
        manager.close();
    }

    private static class SilentLogger implements LibLogger {
        private boolean debug;
        @Override public void info(String message) { }
        @Override public void warn(String message) { }
        @Override public void error(String message) { }
        @Override public void error(String message, Throwable throwable) { }
        @Override public void debug(String message) { }
        @Override public boolean isDebug() { return debug; }
        @Override public void setDebug(boolean debug) { this.debug = debug; }
    }
}
