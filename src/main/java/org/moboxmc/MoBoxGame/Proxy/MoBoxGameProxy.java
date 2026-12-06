package org.moboxmc.MoBoxGame.Proxy;

import net.md_5.bungee.api.plugin.Plugin;
import org.moboxmc.MoBoxGame.Lib.Bungee.BungeePlatformAdapter;
import org.moboxmc.MoBoxGame.Lib.Model.RoomReservation;
import org.moboxmc.MoBoxGame.Lib.MoBoxGameLib;
import org.moboxmc.MoBoxGame.Lib.Platform.LibTask;
import org.moboxmc.MoBoxGame.Proxy.command.LobbyCommand;
import org.moboxmc.MoBoxGame.Proxy.command.MoBoxProxyCommand;
import org.moboxmc.MoBoxGame.Proxy.command.QueueCommand;
import org.moboxmc.MoBoxGame.Proxy.config.ProxyConfigLoader;
import org.moboxmc.MoBoxGame.Proxy.config.ProxyConfigService;
import org.moboxmc.MoBoxGame.Proxy.config.ProxySettings;
import org.moboxmc.MoBoxGame.Proxy.listener.AuthMessageListener;
import org.moboxmc.MoBoxGame.Proxy.listener.ProxyListener;
import org.moboxmc.MoBoxGame.Proxy.network.ProxyMessageHandler;
import org.moboxmc.MoBoxGame.Proxy.queue.QueueManager;
import org.moboxmc.MoBoxGame.Proxy.reservation.MySqlReservationStore;
import org.moboxmc.MoBoxGame.Proxy.reservation.NoopReservationStore;
import org.moboxmc.MoBoxGame.Proxy.reservation.ReservationManager;
import org.moboxmc.MoBoxGame.Proxy.reservation.ReservationStore;
import org.moboxmc.MoBoxGame.Proxy.routing.RoutingService;
import org.moboxmc.MoBoxGame.Proxy.routing.SessionManager;
import org.moboxmc.MoBoxGame.Proxy.server.MotdProbeService;
import org.moboxmc.MoBoxGame.Proxy.server.ServerRegistry;

import java.util.List;
import java.util.logging.Level;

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
    private QueueManager queues;
    private SessionManager sessions;
    private RoutingService routing;
    private LibTask queueTask;
    private LibTask cleanupTask;
    private LibTask storeCleanupTask;

    @Override
    public void onEnable() {
        try {
            startPlugin();
        } catch (Exception e) {
            getLogger().log(Level.SEVERE,"MoBoxGame-Proxy 启动失败",e);
            onDisable();
        }
    }

    private void startPlugin() throws Exception {
        configService = new ProxyConfigService(getDataFolder().toPath());
        lib = new MoBoxGameLib(new BungeePlatformAdapter(this,"proxy"),configService);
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
            getLogger().severe("读取 MySQL 短预约失败，已降级为内存预约：" + e.getMessage());
            reservations.close();
            reservationStore = new NoopReservationStore();
            reservations = new ReservationManager(
                    reservationStore,
                    lib.getPlatform().getLogger(),
                    settings.getReservationTimeoutMillis()
            );
        }
        queues = new QueueManager();
        sessions = new SessionManager();
        routing = new RoutingService(this,lib,registry,reservations,queues,sessions);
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
        getLogger().info("MoBoxGame-Proxy " + ProxyVersion.VERSION + " 已启动，服务器 "
                + registry.all().size() + " 台，组 " + settings.getGroups().size() + " 个");
    }

    private ProxySettings loadSettings() {
        return ProxyConfigLoader.load(configService.getConfig(),configService.getServers(),configService.getGroups());
    }

    private ReservationStore createReservationStore() {
        if (!settings.getMysql().isEnabled()) {
            getLogger().info("MySQL 短预约兜底未启用，仅使用内存预约");
            return new NoopReservationStore();
        }
        MySqlReservationStore store = new MySqlReservationStore(settings.getMysql());
        try {
            store.initialize();
            getLogger().info("MySQL 短预约兜底已启用");
            return store;
        } catch (Exception e) {
            getLogger().severe("MySQL 短预约初始化失败，已降级为内存预约：" + e.getMessage());
            return new NoopReservationStore();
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
                    || settings.getProtocolVersion() != next.getProtocolVersion()
                    || !settings.getChannel().equals(next.getChannel())) {
                getLogger().warning("服务器拓扑、MySQL 或协议配置已变化，本次重载未应用，需要重启代理");
                return false;
            }
            settings = next;
            registry.setSettings(next);
            routing.reloadSettings();
            lib.getPlatform().getLogger().setDebug(next.isDebug());
            stopTimers();
            startTimers();
            probeService.stop();
            probeService.start();
            getLogger().info("MoBoxGame-Proxy 配置与消息已重载");
            return true;
        } catch (Exception e) {
            getLogger().severe("MoBoxGame-Proxy 重载失败：" + e.getMessage());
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
        getLogger().info("MoBoxGame-Proxy 已停止");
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
}
