package org.moboxmc.MoBoxGame.Proxy.Server;

import net.md_5.bungee.api.config.ServerInfo;
import org.moboxmc.MoBoxGame.Lib.Model.GameState;
import org.moboxmc.MoBoxGame.Lib.Model.MotdStatus;
import org.moboxmc.MoBoxGame.Lib.Model.ServerType;
import org.moboxmc.MoBoxGame.Proxy.Config.GroupType;
import org.moboxmc.MoBoxGame.Proxy.Config.ProxySettings;
import org.moboxmc.MoBoxGame.Proxy.Config.ServerDefinition;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 一台纳管服务器的运行时状态。
 */
public class ManagedServer {
    private final ServerDefinition definition;
    private final ServerInfo serverInfo;
    private final long createdAt;
    private final AtomicBoolean probing;
    private volatile MotdStatus status;
    private volatile boolean machineLineParsed;
    private volatile int online;
    private volatile int max;
    private volatile int reserved;
    private volatile String matchId;
    private volatile long latencyMillis;
    private volatile long lastAttemptAt;
    private volatile long lastSuccessAt;
    private volatile int consecutiveFailures;
    private volatile String lastError;
    private volatile ManualMode manualMode;

    public ManagedServer(ServerDefinition definition, ServerInfo serverInfo) {
        this.definition = definition;
        this.serverInfo = serverInfo;
        this.createdAt = System.currentTimeMillis();
        this.probing = new AtomicBoolean(false);
        this.manualMode = ManualMode.AUTO;
    }

    public ServerDefinition getDefinition() {
        return definition;
    }

    public String getName() {
        return definition.getName();
    }

    public String getDisplayName() {
        return definition.getDisplayName();
    }

    public String getGroupId() {
        return definition.getGroupId();
    }

    public String getGameId() {
        return definition.getGameId();
    }

    public ServerInfo getServerInfo() {
        return serverInfo;
    }

    public MotdStatus getStatus() {
        return status;
    }

    public boolean isMachineLineParsed() {
        return machineLineParsed;
    }

    public int getOnline() {
        return online;
    }

    public int getMax() {
        return max;
    }

    public int getReserved() {
        return reserved;
    }

    public String getMatchId() {
        return matchId;
    }

    public long getLatencyMillis() {
        return latencyMillis;
    }

    public long getLastAttemptAt() {
        return lastAttemptAt;
    }

    public long getLastSuccessAt() {
        return lastSuccessAt;
    }

    public int getConsecutiveFailures() {
        return consecutiveFailures;
    }

    public String getLastError() {
        return lastError;
    }

    public ManualMode getManualMode() {
        return manualMode;
    }

    public void setManualMode(ManualMode mode) {
        this.manualMode = mode == null ? ManualMode.AUTO : mode;
    }

    public boolean beginProbe() {
        return probing.compareAndSet(false,true);
    }

    public void endProbe() {
        probing.set(false);
    }

    public void recordProbe(MotdStatus status, boolean machineLineParsed, int online, int max,
                            int reserved, long latencyMillis) {
        recordProbe(status,machineLineParsed,online,max,reserved,latencyMillis,null);
    }

    public void recordProbe(MotdStatus status, boolean machineLineParsed, int online, int max,
                            int reserved, long latencyMillis, String matchId) {
        this.status = status;
        this.machineLineParsed = machineLineParsed;
        this.online = Math.max(0,online);
        this.max = Math.max(0,max);
        this.reserved = Math.max(0,reserved);
        this.matchId = matchId == null || matchId.trim().isEmpty() ? null : matchId.trim();
        this.latencyMillis = Math.max(0L,latencyMillis);
        this.lastAttemptAt = System.currentTimeMillis();
        this.lastSuccessAt = this.lastAttemptAt;
        this.consecutiveFailures = 0;
        this.lastError = null;
    }

    public void recordFailure(String error, long latencyMillis) {
        this.lastAttemptAt = System.currentTimeMillis();
        this.latencyMillis = Math.max(0L,latencyMillis);
        this.consecutiveFailures++;
        this.lastError = error;
    }

    public boolean isHealthy(ProxySettings settings, long now) {
        if (manualMode == ManualMode.OFFLINE || manualMode == ManualMode.DRAIN) {
            return false;
        }
        if (manualMode == ManualMode.ONLINE) {
            return true;
        }
        if (lastSuccessAt > 0L) {
            return consecutiveFailures < settings.getFailureThreshold();
        }
        if (lastAttemptAt == 0L || now - createdAt <= settings.getStartupGraceMillis()) {
            return true;
        }
        return settings.isAllowUnprobedServers();
    }

    public boolean isGameJoinable(ProxySettings settings, long now, int localReservations, boolean allowFull) {
        if (definition.getGroupType() != GroupType.GAME
                || !isHealthy(settings,now) || status == null) {
            return false;
        }
        if (status.getServerType() != ServerType.GAME) {
            return false;
        }
        GameState state = status.getState();
        if (state != GameState.IDLE && state != GameState.WAITING && state != GameState.COUNTDOWN) {
            return false;
        }
        return allowFull || getAvailableSlots(localReservations) > 0;
    }

    /**
     * 常驻生存服不要求 MOTD 机器行，只要普通 ping 成功且容量字段已知即视为在线。
     */
    public boolean isSurvivalOnline(ProxySettings settings, long now) {
        return definition.getGroupType() == GroupType.SURVIVAL
                && isHealthy(settings,now) && max > 0;
    }

    public boolean isSurvivalFull(ProxySettings settings, long now) {
        return isSurvivalOnline(settings,now) && getAvailableSlots(0) <= 0;
    }

    public boolean isSurvivalJoinable(ProxySettings settings, long now) {
        return isSurvivalOnline(settings,now) && getAvailableSlots(0) > 0;
    }

    public int getAvailableSlots(int localReservations) {
        int effectiveReserved = reserved + Math.max(0,localReservations);
        return max - online - effectiveReserved;
    }

    public long loadScore() {
        int boundedMax = Math.max(1,max);
        int boundedOnline = Math.max(0,online);
        long utilization = (long) boundedOnline * 10000L / boundedMax;
        return utilization * 100000L + Math.min(latencyMillis,99999L);
    }

    public String stateText(ProxySettings settings, long now) {
        if (manualMode == ManualMode.DRAIN) {
            return "DRAIN";
        }
        if (manualMode == ManualMode.OFFLINE) {
            return "OFFLINE";
        }
        if (status != null && status.getState() != null) {
            return status.getState().name();
        }
        return isHealthy(settings,now) ? "UNKNOWN" : "OFFLINE";
    }
}
