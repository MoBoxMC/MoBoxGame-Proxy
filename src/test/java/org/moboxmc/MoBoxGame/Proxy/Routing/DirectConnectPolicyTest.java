package org.moboxmc.MoBoxGame.Proxy.Routing;

import org.junit.Test;
import org.moboxmc.MoBoxGame.Proxy.Config.GroupType;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class DirectConnectPolicyTest {
    @Test
    public void authenticatedPlayerCanConnectToHealthySurvivalWithCapacity() {
        DirectConnectPolicy.Result result = DirectConnectPolicy.evaluate(
                false,GroupType.SURVIVAL,true,false);
        assertEquals(DirectConnectPolicy.Result.ALLOW,result);
        assertNull(result.getMessageKey());
        assertFalse(result.isRedirectToLogin());
        assertFalse(result.isConnectCancelled());
    }

    @Test
    public void fullSurvivalIsDeniedWithFriendlyMessage() {
        DirectConnectPolicy.Result result = DirectConnectPolicy.evaluate(
                false,GroupType.SURVIVAL,true,true);
        assertEquals(DirectConnectPolicy.Result.DENY_SURVIVAL_FULL,result);
        assertEquals("routing.survival-full",result.getMessageKey());
        assertTrue(result.isConnectCancelled());
        assertFalse(result.isRedirectToLogin());
    }

    @Test
    public void offlineSurvivalIsDeniedWithFriendlyMessage() {
        DirectConnectPolicy.Result result = DirectConnectPolicy.evaluate(
                false,GroupType.SURVIVAL,false,false);
        assertEquals(DirectConnectPolicy.Result.DENY_SURVIVAL_UNAVAILABLE,result);
        assertEquals("routing.survival-unavailable",result.getMessageKey());
        assertTrue(result.isConnectCancelled());
        assertFalse(result.isRedirectToLogin());
    }

    @Test
    public void unauthenticatedPlayerIsRedirectedToLogin() {
        DirectConnectPolicy.Result result = DirectConnectPolicy.evaluate(
                true,GroupType.SURVIVAL,true,false);
        assertEquals(DirectConnectPolicy.Result.REQUIRE_LOGIN,result);
        assertEquals("auth.login-required",result.getMessageKey());
        assertTrue(result.isRedirectToLogin());
        assertFalse(result.isConnectCancelled());
    }

    @Test
    public void directGameConnectRemainsDenied() {
        DirectConnectPolicy.Result result = DirectConnectPolicy.evaluate(
                false,GroupType.GAME,false,false);
        assertEquals(DirectConnectPolicy.Result.DENY_GAME,result);
        assertEquals("routing.direct-game-denied",result.getMessageKey());
        assertTrue(result.isConnectCancelled());
        assertFalse(result.isRedirectToLogin());
    }

    @Test
    public void loginAndLobbyTargetsRemainAllowed() {
        assertEquals(DirectConnectPolicy.Result.ALLOW,
                DirectConnectPolicy.evaluate(false,GroupType.LOGIN,false,false));
        assertEquals(DirectConnectPolicy.Result.ALLOW,
                DirectConnectPolicy.evaluate(false,GroupType.LOBBY,false,false));
    }

    @Test
    public void survivalFallbackStartsAtItsOwnGroup() {
        assertEquals("survival",RoutingService.fallbackStartGroupId(
                GroupType.SURVIVAL,"survival","login","lobby"));
        assertEquals("lobby",RoutingService.fallbackStartGroupId(
                GroupType.GAME,"hunter","login","lobby"));
        assertEquals("login",RoutingService.fallbackStartGroupId(
                GroupType.LOGIN,"login","login","lobby"));
    }
}
