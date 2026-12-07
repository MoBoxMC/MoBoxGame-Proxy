package org.moboxmc.MoBoxGame.Proxy.Server;

import org.junit.Test;
import org.moboxmc.MoBoxGame.Proxy.Config.GroupType;
import org.moboxmc.MoBoxGame.Proxy.Config.ServerGroup;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FallbackPlannerTest {
    @Test
    public void authenticatedPlayerCanFallbackBetweenLoginAndLobby() {
        Map<String,ServerGroup> groups = groups();
        List<String> loginChain = FallbackPlanner.plan(groups,"login",true);
        assertEquals(2,loginChain.size());
        assertEquals("login",loginChain.get(0));
        assertEquals("lobby",loginChain.get(1));

        List<String> lobbyChain = FallbackPlanner.plan(groups,"lobby",true);
        assertEquals(2,lobbyChain.size());
        assertEquals("lobby",lobbyChain.get(0));
        assertEquals("login",lobbyChain.get(1));
    }

    @Test
    public void unauthenticatedPlayerCannotFallbackToLobby() {
        List<String> chain = FallbackPlanner.plan(groups(),"login",false);
        assertEquals(1,chain.size());
        assertEquals("login",chain.get(0));
    }

    @Test
    public void gameGroupIsNeverUsedByControlPlaneFallback() {
        Map<String,ServerGroup> groups = groups();
        groups.put("game",new ServerGroup("game","Game",GroupType.GAME,"hunter",
                "lobby",true,true,"moboxgame.vip.joinfull"));
        ServerGroup replacement = new ServerGroup("login","Login",GroupType.LOGIN,"",
                "game",false,false,null);
        groups.put("login",replacement);
        List<String> chain = FallbackPlanner.plan(groups,"login",true);
        assertTrue(chain.contains("login"));
        assertFalse(chain.contains("game"));
    }

    private Map<String,ServerGroup> groups() {
        Map<String,ServerGroup> groups = new LinkedHashMap<String,ServerGroup>();
        groups.put("login",new ServerGroup("login","Login",GroupType.LOGIN,"",
                "lobby",false,false,null));
        groups.put("lobby",new ServerGroup("lobby","Lobby",GroupType.LOBBY,"",
                "login",false,false,null));
        return groups;
    }
}
