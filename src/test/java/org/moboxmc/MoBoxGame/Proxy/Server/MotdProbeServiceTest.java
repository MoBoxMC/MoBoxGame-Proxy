package org.moboxmc.MoBoxGame.Proxy.Server;

import org.junit.Test;
import org.moboxmc.MoBoxGame.Lib.Model.ServerType;
import org.moboxmc.MoBoxGame.Proxy.Config.GroupType;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class MotdProbeServiceTest {
    @Test
    public void survivalUsesPlainPingWithoutMachineLineServerType() {
        assertNull(MotdProbeService.expectedServerType(GroupType.SURVIVAL));
        assertEquals(ServerType.LOGIN,MotdProbeService.expectedServerType(GroupType.LOGIN));
        assertEquals(ServerType.LOBBY,MotdProbeService.expectedServerType(GroupType.LOBBY));
        assertEquals(ServerType.GAME,MotdProbeService.expectedServerType(GroupType.GAME));
    }
}
