package org.moboxmc.MoBoxGame.Proxy.Routing;

import org.moboxmc.MoBoxGame.Proxy.Config.GroupType;

/**
 * 玩家直接通过 BungeeCord Connect 切换到纳管服务器时的访问判定。
 */
public final class DirectConnectPolicy {
    public enum Result {
        ALLOW(null),
        REQUIRE_LOGIN("auth.login-required"),
        DENY_GAME("routing.direct-game-denied"),
        DENY_SURVIVAL_FULL("routing.survival-full"),
        DENY_SURVIVAL_UNAVAILABLE("routing.survival-unavailable");

        private final String messageKey;

        private Result(String messageKey) {
            this.messageKey = messageKey;
        }

        public String getMessageKey() {
            return messageKey;
        }

        public boolean isRedirectToLogin() {
            return this == REQUIRE_LOGIN;
        }

        public boolean isConnectCancelled() {
            return this == DENY_GAME || this == DENY_SURVIVAL_FULL
                    || this == DENY_SURVIVAL_UNAVAILABLE;
        }
    }

    private DirectConnectPolicy() {
    }

    public static Result evaluate(boolean authenticationRequired, GroupType targetType,
                                  boolean survivalOnline, boolean survivalFull) {
        if (authenticationRequired) {
            return Result.REQUIRE_LOGIN;
        }
        if (targetType == GroupType.GAME) {
            return Result.DENY_GAME;
        }
        if (targetType == GroupType.SURVIVAL) {
            if (!survivalOnline) {
                return Result.DENY_SURVIVAL_UNAVAILABLE;
            }
            if (survivalFull) {
                return Result.DENY_SURVIVAL_FULL;
            }
        }
        return Result.ALLOW;
    }
}
