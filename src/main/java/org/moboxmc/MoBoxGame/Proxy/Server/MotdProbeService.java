package org.moboxmc.MoBoxGame.Proxy.Server;

import net.md_5.bungee.api.Callback;
import net.md_5.bungee.api.ServerPing;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.plugin.Plugin;
import net.md_5.bungee.api.scheduler.ScheduledTask;
import org.moboxmc.MoBoxGame.Lib.Model.GameState;
import org.moboxmc.MoBoxGame.Lib.Model.MotdStatus;
import org.moboxmc.MoBoxGame.Lib.Model.ServerType;
import org.moboxmc.MoBoxGame.Lib.Motd.MotdParseResult;
import org.moboxmc.MoBoxGame.Lib.API.LibApi;
import org.moboxmc.MoBoxGame.Proxy.Config.GroupType;
import org.moboxmc.MoBoxGame.Proxy.Config.ProxySettings;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 异步 MOTD 与 ping 探测服务。
 */
public class MotdProbeService {
    private final Plugin plugin;
    private final LibApi lib;
    private final ServerRegistry registry;
    private ScheduledTask timer;
    private volatile boolean running;

    public MotdProbeService(Plugin plugin, LibApi lib, ServerRegistry registry) {
        if (plugin == null || lib == null || registry == null) {
            throw new IllegalArgumentException("探测服务参数不能为空");
        }
        this.plugin = plugin;
        this.lib = lib;
        this.registry = registry;
    }

    public void start() {
        if (running) {
            return;
        }
        running = true;
        ProxySettings settings = registry.getSettings();
        probeAll();
        timer = plugin.getProxy().getScheduler().schedule(
                plugin,
                new Runnable() {
                    @Override
                    public void run() {
                        probeAll();
                    }
                },
                settings.getProbeIntervalMillis(),
                settings.getProbeIntervalMillis(),
                TimeUnit.MILLISECONDS
        );
    }

    public void stop() {
        running = false;
        if (timer != null) {
            timer.cancel();
            timer = null;
        }
    }

    private void probeAll() {
        if (!running) {
            return;
        }
        for (final ManagedServer server : registry.all()) {
            if (!server.beginProbe()) {
                continue;
            }
            plugin.getProxy().getScheduler().runAsync(plugin,new Runnable() {
                @Override
                public void run() {
                    probe(server);
                }
            });
        }
    }

    private void probe(final ManagedServer server) {
        final ProxySettings settings = registry.getSettings();
        final long startedAt = System.currentTimeMillis();
        final AtomicBoolean finished = new AtomicBoolean(false);
        final ScheduledTask[] timeoutTask = new ScheduledTask[1];
        timeoutTask[0] = plugin.getProxy().getScheduler().schedule(plugin,new Runnable() {
            @Override
            public void run() {
                if (finished.compareAndSet(false,true)) {
                    server.recordFailure("探测超时",System.currentTimeMillis() - startedAt);
                    logFailureTransition(server,settings);
                    server.endProbe();
                }
            }
        },settings.getProbeTimeoutMillis(),TimeUnit.MILLISECONDS);

        try {
            server.getServerInfo().ping(new Callback<ServerPing>() {
                @Override
                public void done(ServerPing ping, Throwable error) {
                    if (!finished.compareAndSet(false,true)) {
                        return;
                    }
                    if (timeoutTask[0] != null) {
                        timeoutTask[0].cancel();
                    }
                    long latency = System.currentTimeMillis() - startedAt;
                    if (error != null || ping == null) {
                        String reason = error == null ? "无响应" : error.getMessage();
                        server.recordFailure(reason == null ? error.getClass().getSimpleName() : reason,latency);
                        logFailureTransition(server,settings);
                    } else {
                        applyPing(server,settings,ping,latency);
                    }
                    server.endProbe();
                }
            });
        } catch (RuntimeException e) {
            if (finished.compareAndSet(false,true)) {
                if (timeoutTask[0] != null) {
                    timeoutTask[0].cancel();
                }
                server.recordFailure(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage(),
                        System.currentTimeMillis() - startedAt);
                logFailureTransition(server,settings);
                server.endProbe();
            }
        }
    }

    private void applyPing(ManagedServer server, ProxySettings settings, ServerPing ping, long latency) {
        int online = 0;
        int max = settings.getDefaultMaxPlayers();
        if (ping.getPlayers() != null) {
            online = Math.max(0,ping.getPlayers().getOnline());
            max = ping.getPlayers().getMax() > 0 ? ping.getPlayers().getMax() : max;
        }
        if (max < online) {
            max = online;
        }

        GroupType groupType = server.getDefinition().getGroupType();
        MotdStatus status = null;
        boolean parsed = false;
        //生存大服只使用普通 ping 的在线/容量，不要求也不解析 MBG 机器行。
        String machineLine = expectedServerType(groupType) == null ? null : findMachineLine(ping);
        if (machineLine != null) {
            MotdParseResult result = lib.getMotdCodec().decode(machineLine);
            if (result.isAvailable() && isExpected(server,result.getStatus())) {
                status = result.getStatus();
                status.setOnline(online);
                status.setMax(max);
                parsed = true;
            }
        }

        if (status == null && (groupType == GroupType.LOGIN || groupType == GroupType.LOBBY)) {
            status = new MotdStatus();
            status.setServerType(expectedServerType(groupType));
            status.setGameId("-");
            status.setRoomId(server.getName());
            status.setState(GameState.IDLE);
            status.setOnline(online);
            status.setReserved(0);
            status.setMax(max);
            status.setMapId("-");
        }

        int reserved = status == null ? 0 : Math.max(0,status.getReserved());
        String matchId = status == null ? null : status.getMatchId();
        server.recordProbe(status,parsed,online,max,reserved,latency,matchId);
        lib.getPlatform().getLogger().debug("探测成功 " + server.getName()
                + " online=" + online + " max=" + max + " motd=" + parsed
                + " match=" + (matchId == null ? "-" : matchId) + " latency=" + latency + "ms");
    }

    private boolean isExpected(ManagedServer server, MotdStatus status) {
        ServerType expectedType = expectedServerType(server.getDefinition().getGroupType());
        if (status == null || expectedType == null || status.getServerType() != expectedType) {
            return false;
        }
        if (server.getDefinition().getGroupType() == GroupType.GAME) {
            String expectedGame = server.getDefinition().getGameId();
            return expectedGame == null || expectedGame.equalsIgnoreCase(status.getGameId());
        }
        return true;
    }

    static ServerType expectedServerType(GroupType type) {
        if (type == GroupType.LOGIN) {
            return ServerType.LOGIN;
        }
        if (type == GroupType.LOBBY) {
            return ServerType.LOBBY;
        }
        if (type == GroupType.GAME) {
            return ServerType.GAME;
        }
        return null;
    }

    private String findMachineLine(ServerPing ping) {
        if (ping.getDescriptionComponent() == null) {
            return null;
        }
        String plain = BaseComponent.toPlainText(ping.getDescriptionComponent());
        if (plain == null) {
            return null;
        }
        String[] lines = plain.replace('\r','\n').split("\\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.startsWith("MBG|")) {
                return line;
            }
        }
        return null;
    }

    private void logFailureTransition(ManagedServer server, ProxySettings settings) {
        if (server.getConsecutiveFailures() == settings.getFailureThreshold()) {
            lib.getPlatform().getLogger().warn("服务器探测连续失败，已标记不可用：" + server.getName()
                    + "，原因：" + server.getLastError());
        } else {
            lib.getPlatform().getLogger().debug("服务器探测失败：" + server.getName()
                    + "，原因：" + server.getLastError());
        }
    }
}
