package org.moboxmc.MoBoxGame.Proxy.Server;

import org.junit.Test;
import org.moboxmc.MoBoxGame.Lib.Model.GameState;
import org.moboxmc.MoBoxGame.Lib.Model.MotdStatus;
import org.moboxmc.MoBoxGame.Lib.Model.ServerType;
import org.moboxmc.MoBoxGame.Proxy.Config.GroupType;
import org.moboxmc.MoBoxGame.Proxy.Config.MysqlSettings;
import org.moboxmc.MoBoxGame.Proxy.Config.ProxySettings;
import org.moboxmc.MoBoxGame.Proxy.Config.ServerDefinition;
import org.moboxmc.MoBoxGame.Proxy.Config.ServerGroup;
import org.moboxmc.MoBoxGame.Proxy.Reconnect.ReconnectSettings;

import java.util.Collections;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ManagedServerTest {
    @Test
    public void idleWaitingAndCountdownAreJoinableWhenCapacityAvailable() {
        ProxySettings settings = settings();
        long now = System.currentTimeMillis();
        GameState[] states = new GameState[] { GameState.IDLE, GameState.WAITING, GameState.COUNTDOWN };
        for (int i = 0; i < states.length; i++) {
            ManagedServer server = server(states[i],4,8,0);
            assertTrue(states[i].name(),server.isGameJoinable(settings,now,0,false));
        }
    }

    @Test
    public void capacityExhaustionBlocksNormalJoinButAllowsJoinFullAttempt() {
        ProxySettings settings = settings();
        long now = System.currentTimeMillis();

        ManagedServer reservedFull = server(GameState.COUNTDOWN,7,8,1);
        assertFalse(reservedFull.isGameJoinable(settings,now,0,false));
        assertTrue(reservedFull.isGameJoinable(settings,now,0,true));

        ManagedServer localReservationFull = server(GameState.COUNTDOWN,7,8,0);
        assertFalse(localReservationFull.isGameJoinable(settings,now,1,false));
        assertTrue(localReservationFull.isGameJoinable(settings,now,1,true));
    }

    @Test
    public void runningRoomIsNotJoinableEvenWithJoinFullPermission() {
        ProxySettings settings = settings();
        long now = System.currentTimeMillis();
        ManagedServer running = server(GameState.RUNNING,2,8,0);

        assertFalse(running.isGameJoinable(settings,now,0,false));
        assertFalse(running.isGameJoinable(settings,now,0,true));
    }

    @Test
    public void survivalUsesPlainPingWithoutMachineLine() {
        ProxySettings settings = settings();
        long now = System.currentTimeMillis();
        ManagedServer survival = survivalServer(5,20);

        assertNull(survival.getStatus());
        assertTrue(survival.isSurvivalOnline(settings,now));
        assertTrue(survival.isSurvivalJoinable(settings,now));
        assertFalse(survival.isSurvivalFull(settings,now));
        assertFalse(survival.isGameJoinable(settings,now,0,false));
    }

    @Test
    public void survivalFullOrOfflineIsNotJoinable() {
        ProxySettings settings = settings();
        long now = System.currentTimeMillis();

        ManagedServer full = survivalServer(20,20);
        assertTrue(full.isSurvivalOnline(settings,now));
        assertTrue(full.isSurvivalFull(settings,now));
        assertFalse(full.isSurvivalJoinable(settings,now));

        ManagedServer offline = survivalServer(5,20);
        offline.setManualMode(ManualMode.OFFLINE);
        assertFalse(offline.isSurvivalOnline(settings,now));
        assertFalse(offline.isSurvivalJoinable(settings,now));
    }

    private ManagedServer server(GameState state, int online, int max, int reserved) {
        ServerDefinition definition = new ServerDefinition(
                "hunter-01","Hunter 01","127.0.0.1",30101,"hunter",GroupType.GAME,"hunter");
        ManagedServer server = new ManagedServer(definition,null);
        MotdStatus status = new MotdStatus();
        status.setServerType(ServerType.GAME);
        status.setGameId("hunter");
        status.setRoomId("01");
        status.setState(state);
        status.setOnline(online);
        status.setReserved(reserved);
        status.setMax(max);
        status.setMapId("map01");
        status.setMatchId("MATCH001");
        server.recordProbe(status,true,online,max,reserved,0L,"MATCH001");
        return server;
    }

    private ManagedServer survivalServer(int online, int max) {
        ServerDefinition definition = new ServerDefinition(
                "survival-01","生存大服 01","127.0.0.1",25801,"survival",GroupType.SURVIVAL,null);
        ManagedServer server = new ManagedServer(definition,null);
        server.recordProbe(null,false,online,max,0,0L,null);
        return server;
    }

    private ProxySettings settings() {
        MysqlSettings mysql = new MysqlSettings(false,"127.0.0.1",3306,"moboxgame",
                "moboxgame","CHANGE_ME","com.mysql.cj.jdbc.Driver","mg_",3000,true,"");
        ReconnectSettings reconnect = new ReconnectSettings(false,300000L,5000L,
                "mg_reconnect_session",Collections.<GameState>emptyList());
        return new ProxySettings(
                "1",false,"login","lobby",10000L,true,true,750L,5000,false,5000L,3,
                true,6000L,Collections.<String>emptyList(),Collections.<String>emptyList(),
                2000L,1500L,3,1,100,1000L,30000L,30000L,1000L,600000L,false,true,
                "moboxgame.proxy.admin","moboxgame.proxy.use","moboxgame.proxy.queue.vip",
                "moboxgame.vip.joinfull",mysql,reconnect,
                Collections.<String,ServerGroup>emptyMap(),
                Collections.<String,ServerDefinition>emptyMap()
        );
    }
}
