package org.moboxmc.MoBoxGame.Proxy;

import net.md_5.bungee.api.plugin.Plugin;
import org.moboxmc.MoBoxGame.Lib.Bungee.BungeeLogger;
import org.moboxmc.MoBoxGame.Lib.Bungee.BungeePlatformAdapter;
import org.moboxmc.MoBoxGame.Lib.Model.RoomReservation;
import org.moboxmc.MoBoxGame.Lib.MoBoxGameLib;
import org.moboxmc.MoBoxGame.Lib.Platform.LibTask;
import org.moboxmc.MoBoxGame.Lib.Platform.LibLogger;
import org.moboxmc.MoBoxGame.Proxy.Command.LobbyCommand;
import org.moboxmc.MoBoxGame.Proxy.Command.MoBoxProxyCommand;
import org.moboxmc.MoBoxGame.Proxy.Command.QueueCommand;
import org.moboxmc.MoBoxGame.Proxy.Config.ProxyConfigLoader;
import org.moboxmc.MoBoxGame.Proxy.Config.ProxyConfigService;
import org.moboxmc.MoBoxGame.Proxy.Config.ProxySettings;
import org.moboxmc.MoBoxGame.Proxy.Listener.AuthMessageListener;
import org.moboxmc.MoBoxGame.Proxy.Listener.ProxyListener;
import org.moboxmc.MoBoxGame.Proxy.Network.ProxyProtocol;
import org.moboxmc.MoBoxGame.Proxy.Network.ProxyMessageHandler;
import org.moboxmc.MoBoxGame.Proxy.Queue.QueueManager;
import org.moboxmc.MoBoxGame.Proxy.Reconnect.MySqlReconnectStore;
import org.moboxmc.MoBoxGame.Proxy.Reconnect.NoopReconnectStore;
import org.moboxmc.MoBoxGame.Proxy.Reconnect.ReconnectManager;
import org.moboxmc.MoBoxGame.Proxy.Reconnect.ReconnectSession;
import org.moboxmc.MoBoxGame.Proxy.Reconnect.ReconnectStore;
import org.moboxmc.MoBoxGame.Proxy.Reservation.MySqlReservationStore;
import org.moboxmc.MoBoxGame.Proxy.Reservation.NoopReservationStore;
import org.moboxmc.MoBoxGame.Proxy.Reservation.ReservationManager;
import org.moboxmc.MoBoxGame.Proxy.Reservation.ReservationStore;
import org.moboxmc.MoBoxGame.Proxy.Routing.RoutingService;
import org.moboxmc.MoBoxGame.Proxy.Routing.SessionManager;
import org.moboxmc.MoBoxGame.Proxy.Server.MotdProbeService;
import org.moboxmc.MoBoxGame.Proxy.Server.ServerRegistry;

import java.util.List;

/**
 * MoBoxGame-Proxy 插件入口。
 */
public class MoBoxGameProxy extends Plugin {
    private ProxyConfigService configService;
    private MoBoxGameLib lib;
    private ProxySettings settings;
    private ServerRegistry registry;
    private MotdProbeService probeService;
    private ReservationManager reservations;
    private ReservationStore reservationStore;
    private ReconnectManager reconnects;
    private ReconnectStore reconnectStore;
    private QueueManager queues;
    private SessionManager sessions;
    private RoutingService routing;
    private LibTask queueTask;
    private LibTask cleanupTask;
    private LibTask storeCleanupTask;
    private LibTask reconnectCleanupTask;

    @Override
    public void onEnable() {
        try {
            startPlugin();
        } catch (Exception e) {
            log().error("MoBoxGame-Proxy 启动失败",e);
            onDisable();
        }
    }

    private void startPlugin() throws Exception {
        configService = new ProxyConfigService(getDataFolder().toPath());
        lib = new MoBoxGameLib(new BungeePlatformAdapter(this,ProxyProtocol.SOURCE_PROXY),configService);
        settings = loadSettings();
        registry = new ServerRegistry(getProxy(),settings);
        reservationStore = createReservationStore();
        reservations = new ReservationManager(
                reservationStore,
                lib.getPlatform().getLogger(),
                settings.getReservationTimeoutMillis()
        );
        try {
            List<RoomReservation> restored = reservationStore.loadActive(System.currentTimeMillis());
            reservations.restore(restored);
        } catch (Exception e) {
            log().error("读取 MySQL 短预约失败，已降级为内存预约",e);
            reservations.close();
            reservationStore = new NoopReservationStore();
            reservations = new ReservationManager(
                    reservationStore,
                    lib.getPlatform().getLogger(),
                    settings.getReservationTimeoutMillis()
            );
        }
        reconnectStore = createReconnectStore();
        reconnects = new ReconnectManager(reconnectStore,lib.getPlatform().getLogger(),
                lib.getMessages(),settings.getReconnect());
        try {
            List<ReconnectSession> restoredReconnects = reconnectStore.loadActive(System.currentTimeMillis());
            reconnects.restore(restoredReconnects);
        } catch (Exception e) {
            log().error("读取 MySQL 重连会话失败，已降级为内存重连",e);
            reconnects.close();
            reconnectStore = new NoopReconnectStore();
            reconnects = new ReconnectManager(reconnectStore,lib.getPlatform().getLogger(),
                    lib.getMessages(),settings.getReconnect());
        }
        queues = new QueueManager();
        sessions = new SessionManager();
        routing = new RoutingService(this,lib,registry,reservations,queues,sessions,reconnects);
        probeService = new MotdProbeService(this,lib,registry);

        ProxyMessageHandler messageHandler = new ProxyMessageHandler(this,lib,registry,routing);
        messageHandler.register();
        getProxy().getPluginManager().registerListener(this,new AuthMessageListener(lib,registry,routing));
        getProxy().getPluginManager().registerListener(this,new ProxyListener(this,routing,registry));
        getProxy().getPluginManager().registerCommand(this,new MoBoxProxyCommand(this));
        getProxy().getPluginManager().registerCommand(this,new LobbyCommand(this));
        getProxy().getPluginManager().registerCommand(this,new QueueCommand(this));

        lib.start();
        probeService.start();
        startTimers();
        log().info("MoBoxGame-Proxy " + ProxyVersion.VERSION + " 已启动，服务器 "
                + registry.all().size() + " 台，组 " + settings.getGroups().size() + " 个");
    }

    private ProxySettings loadSettings() {
        return ProxyConfigLoader.load(configService.getConfig(),configService.getServers(),configService.getGroups());
    }

    private ReservationStore createReservationStore() {
        if (!settings.getMysql().isEnabled()) {
            log().info("MySQL 短预约兜底未启用，仅使用内存预约");
            return new NoopReservationStore();
        }
        MySqlReservationStore store = new MySqlReservationStore(settings.getMysql());
        try {
            store.initialize();
            log().info("MySQL 短预约兜底已启用");
            return store;
        } catch (Exception e) {
            log().error("MySQL 短预约初始化失败，已降级为内存预约",e);
            return new NoopReservationStore();
        }
    }

    private ReconnectStore createReconnectStore() {
        if (!settings.getReconnect().isEnabled() || !settings.getMysql().isEnabled()) {
            log().info("MySQL 重连会话兜底未启用，仅使用内存重连");
            return new NoopReconnectStore();
        }
        MySqlReconnectStore store = new MySqlReconnectStore(settings.getMysql(),settings.getReconnect());
        try {
            store.initialize();
            log().info("MySQL 重连会话兜底已启用");
            return store;
        } catch (Exception e) {
            log().error("MySQL 重连会话初始化失败，已降级为内存重连",e);
            return new NoopReconnectStore();
        }
    }

    private void startTimers() {
        queueTask = lib.getPlatform().getScheduler().runSyncTimer(new Runnable() {
            @Override
            public void run() {
                routing.processQueues();
            }
        },settings.getQueueIntervalMillis(),settings.getQueueIntervalMillis());
        cleanupTask = lib.getPlatform().getScheduler().runSyncTimer(new Runnable() {
            @Override
            public void run() {
                routing.cleanupReservations();
            }
        },settings.getReservationCleanupIntervalMillis(),settings.getReservationCleanupIntervalMillis());
        if (settings.getMysql().isEnabled()) {
            storeCleanupTask = lib.getPlatform().getScheduler().runSyncTimer(new Runnable() {
                @Override
                public void run() {
                    reservations.cleanupStore(settings.getMysqlRetainMillis());
                }
            },60000L,60000L);
        }
        if (settings.getReconnect().isEnabled()) {
            reconnectCleanupTask = lib.getPlatform().getScheduler().runSyncTimer(new Runnable() {
                @Override
                public void run() {
                    reconnects.cleanup(System.currentTimeMillis());
                }
            },settings.getReconnect().getCleanupIntervalMillis(),
                    settings.getReconnect().getCleanupIntervalMillis());
        }
    }

    private void stopTimers() {
        if (queueTask != null) {
            queueTask.cancel();
            queueTask = null;
        }
        if (cleanupTask != null) {
            cleanupTask.cancel();
            cleanupTask = null;
        }
        if (storeCleanupTask != null) {
            storeCleanupTask.cancel();
            storeCleanupTask = null;
        }
        if (reconnectCleanupTask != null) {
            reconnectCleanupTask.cancel();
            reconnectCleanupTask = null;
        }
    }

    /**
     * 重载消息与安全配置。服务器拓扑、MySQL 和协议通道变化需要重启。
     */
    public boolean reloadSafely() {
        try {
            configService.reload();
            ProxySettings next = loadSettings();
            if (!settings.topologySignature().equals(next.topologySignature())
                    || !settings.getMysql().signature().equals(next.getMysql().signature())
                    || !settings.getReconnect().storageSignature().equals(next.getReconnect().storageSignature())
                    || settings.getProtocolVersion() != next.getProtocolVersion()
                    || !settings.getChannel().equals(next.getChannel())) {
                log().warn("服务器拓扑、MySQL 或协议配置已变化，本次重载未应用，需要重启代理");
                return false;
            }
            settings = next;
            registry.setSettings(next);
            reconnects.setSettings(next.getReconnect());
            routing.reloadSettings();
            lib.getPlatform().getLogger().setDebug(next.isDebug());
            stopTimers();
            startTimers();
            probeService.stop();
            probeService.start();
            log().info("MoBoxGame-Proxy 配置与消息已重载");
            return true;
        } catch (Exception e) {
            log().error("MoBoxGame-Proxy 重载失败",e);
            return false;
        }
    }

    @Override
    public void onDisable() {
        stopTimers();
        if (probeService != null) {
            probeService.stop();
        }
        if (lib != null) {
            lib.stop();
        }
        if (reservations != null) {
            reservations.close();
        }
        if (reconnects != null) {
            reconnects.close();
        }
        log().info("MoBoxGame-Proxy 已停止");
    }

    public MoBoxGameLib getLib() {
        return lib;
    }

    public ProxySettings getSettings() {
        return settings;
    }

    public ServerRegistry getRegistry() {
        return registry;
    }

    public RoutingService getRouting() {
        return routing;
    }

    public QueueManager getQueues() {
        return queues;
    }

    public SessionManager getSessions() {
        return sessions;
    }

    public ReservationManager getReservations() {
        return reservations;
    }

    public ReconnectManager getReconnects() {
        return reconnects;
    }

    private LibLogger log() {
        return lib == null ? new BungeeLogger(getLogger()) : lib.getPlatform().getLogger();
    }
}
