package org.moboxmc.MoBoxGame.Proxy.command;

import net.md_5.bungee.api.CommandSender;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.plugin.Command;
import org.moboxmc.MoBoxGame.Lib.Message.MessageService;
import org.moboxmc.MoBoxGame.Lib.Model.GameState;
import org.moboxmc.MoBoxGame.Lib.Model.RoomReservation;
import org.moboxmc.MoBoxGame.Proxy.MoBoxGameProxy;
import org.moboxmc.MoBoxGame.Proxy.config.GroupType;
import org.moboxmc.MoBoxGame.Proxy.config.ServerGroup;
import org.moboxmc.MoBoxGame.Proxy.queue.QueueEntry;
import org.moboxmc.MoBoxGame.Proxy.server.ManagedServer;
import org.moboxmc.MoBoxGame.Proxy.server.ManualMode;

import java.util.List;
import java.util.Locale;

/**
 * /moboxproxy 管理命令。
 */
public class MoBoxProxyCommand extends Command {
    private final MoBoxGameProxy plugin;

    public MoBoxProxyCommand(MoBoxGameProxy plugin) {
        super("moboxproxy",null,"mbp","mbproxy");
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ENGLISH);
        if ("help".equals(sub)) {
            help(sender);
        } else if ("status".equals(sub)) {
            if (admin(sender)) {
                status(sender);
            }
        } else if ("groups".equals(sub)) {
            if (admin(sender)) {
                groups(sender);
            }
        } else if ("rooms".equals(sub)) {
            if (admin(sender)) {
                rooms(sender,args.length > 1 ? args[1] : null);
            }
        } else if ("queue".equals(sub)) {
            queue(sender,args.length > 1 ? args[1] : null);
        } else if ("join".equals(sub)) {
            join(sender,args);
        } else if ("leave".equals(sub)) {
            leave(sender);
        } else if ("lobby".equals(sub)) {
            lobby(sender);
        } else if ("send".equals(sub)) {
            if (admin(sender)) {
                send(sender,args);
            }
        } else if ("maintenance".equals(sub)) {
            if (admin(sender)) {
                maintenance(sender,args);
            }
        } else if ("server".equals(sub)) {
            if (admin(sender)) {
                server(sender,args);
            }
        } else if ("room".equals(sub)) {
            if (admin(sender)) {
                room(sender,args);
            }
        } else if ("reload".equals(sub)) {
            if (admin(sender)) {
                reload(sender);
            }
        } else {
            reply(sender,"command.unknown-subcommand",sub);
        }
    }

    private void help(CommandSender sender) {
        line(sender,"command.help-header");
        line(sender,"command.help-status");
        line(sender,"command.help-groups");
        line(sender,"command.help-rooms");
        line(sender,"command.help-queue");
        line(sender,"command.help-join");
        line(sender,"command.help-leave");
        line(sender,"command.help-lobby");
        if (hasAdmin(sender)) {
            line(sender,"command.help-send");
            line(sender,"command.help-maintenance");
            line(sender,"command.help-server");
            line(sender,"command.help-room");
            line(sender,"command.help-reload");
        }
    }

    private void status(CommandSender sender) {
        reply(sender,"command.status-header");
        line(sender,"command.status-line",plugin.getProxy().getOnlineCount(),plugin.getRegistry().all().size(),
                value(plugin.getRouting().isMaintenance()));
        line(sender,"command.status-protocol",plugin.getLib().getProtocolVersion(),plugin.getLib().getChannel(),
                plugin.getReservations().activeCount());
    }

    private void groups(CommandSender sender) {
        line(sender,"command.groups-header");
        for (ServerGroup group : plugin.getSettings().getGroups().values()) {
            int healthy = 0;
            for (ManagedServer server : plugin.getRegistry().serversInGroup(group.getId())) {
                if (server.isHealthy(plugin.getSettings(),System.currentTimeMillis())) {
                    healthy++;
                }
            }
            line(sender,"command.group-line",group.getId(),group.getType().name(),
                    group.getGameId() == null ? "-" : group.getGameId(),group.getServers().size(),healthy);
        }
    }

    private void rooms(CommandSender sender, String gameId) {
        if (gameId != null && !plugin.getRegistry().hasGame(gameId)) {
            reply(sender,"general.game-not-found",gameId);
            return;
        }
        line(sender,"command.rooms-header",gameId == null
                ? plugin.getLib().getMessages().raw("value.all") : gameId);
        boolean found = false;
        long now = System.currentTimeMillis();
        for (ManagedServer server : plugin.getRegistry().all()) {
            if (server.getDefinition().getGroupType() != GroupType.GAME) {
                continue;
            }
            if (gameId != null && (server.getGameId() == null || !server.getGameId().equalsIgnoreCase(gameId))) {
                continue;
            }
            found = true;
            if (server.getStatus() == null && !server.isHealthy(plugin.getSettings(),now)) {
                line(sender,"queue.room-unavailable",server.getName(),server.getLastError() == null
                        ? server.stateText(plugin.getSettings(),now) : server.getLastError());
            } else {
                line(sender,"queue.room-status",server.getName(),server.stateText(plugin.getSettings(),now),
                        server.getOnline(),server.getMax(),server.getReserved()
                                + plugin.getReservations().countByRoom(server.getName()),server.getLatencyMillis());
            }
        }
        if (!found) {
            line(sender,"command.rooms-empty");
        }
    }

    private void queue(CommandSender sender, String gameId) {
        if (sender instanceof ProxiedPlayer && gameId == null) {
            QueueEntry own = plugin.getQueues().find(((ProxiedPlayer) sender).getUniqueId());
            if (own != null) {
                line(sender,"command.queue-header",own.getGameId());
                line(sender,"command.queue-line",plugin.getQueues().position(own.getPlayerUuid()),
                        own.getPlayerName(),own.isVip()
                                ? plugin.getLib().getMessages().raw("value.vip")
                                : plugin.getLib().getMessages().raw("value.normal"));
                return;
            }
        }
        if (gameId != null) {
            queueForGame(sender,gameId);
            return;
        }
        List<String> games = plugin.getQueues().games();
        if (games.isEmpty()) {
            reply(sender,"queue.status-none");
            return;
        }
        for (int i = 0; i < games.size(); i++) {
            queueForGame(sender,games.get(i));
        }
    }

    private void queueForGame(CommandSender sender, String gameId) {
        List<QueueEntry> entries = plugin.getQueues().snapshot(gameId);
        line(sender,"command.queue-header",gameId);
        if (entries.isEmpty()) {
            line(sender,"queue.status-none");
            return;
        }
        for (int i = 0; i < entries.size(); i++) {
            QueueEntry entry = entries.get(i);
            line(sender,"command.queue-line",i + 1,entry.getPlayerName(),entry.isVip()
                    ? plugin.getLib().getMessages().raw("value.vip")
                    : plugin.getLib().getMessages().raw("value.normal"));
        }
    }

    private void join(CommandSender sender, String[] args) {
        if (!player(sender) || !playerPermission(sender)) {
            return;
        }
        if (args.length < 2) {
            reply(sender,"command.usage-join");
            return;
        }
        plugin.getRouting().joinGame((ProxiedPlayer) sender,args[1]);
    }

    private void leave(CommandSender sender) {
        if (!player(sender) || !playerPermission(sender)) {
            return;
        }
        plugin.getRouting().leaveQueue((ProxiedPlayer) sender);
    }

    private void lobby(CommandSender sender) {
        if (!player(sender) || !playerPermission(sender)) {
            return;
        }
        ProxiedPlayer player = (ProxiedPlayer) sender;
        if (plugin.getRouting().requiresAuthentication(plugin.getSessions().get(player))) {
            reply(sender,"auth.login-required");
            return;
        }
        plugin.getRouting().connectLobby(player,null,true);
    }

    private void send(CommandSender sender, String[] args) {
        if (args.length < 3) {
            reply(sender,"command.usage-send");
            return;
        }
        ProxiedPlayer target = plugin.getProxy().getPlayer(args[1]);
        if (target == null) {
            reply(sender,"general.player-not-found",args[1]);
            return;
        }
        if (plugin.getRouting().sendToServer(target,args[2])) {
            reply(sender,"command.send-ok",target.getName(),args[2]);
        }
    }

    private void maintenance(CommandSender sender, String[] args) {
        if (args.length < 2) {
            reply(sender,"command.usage-maintenance");
            return;
        }
        String mode = args[1].toLowerCase(Locale.ENGLISH);
        if ("on".equals(mode)) {
            plugin.getRouting().setMaintenance(true);
            reply(sender,"command.maintenance-on");
        } else if ("off".equals(mode)) {
            plugin.getRouting().setMaintenance(false);
            reply(sender,"command.maintenance-off");
        } else if ("status".equals(mode)) {
            reply(sender,plugin.getRouting().isMaintenance()
                    ? "command.maintenance-status-on" : "command.maintenance-status-off");
        } else {
            reply(sender,"command.usage-maintenance");
        }
    }

    private void server(CommandSender sender, String[] args) {
        if (args.length < 3) {
            reply(sender,"command.usage-server");
            return;
        }
        ManualMode mode = ManualMode.fromCode(args[2]);
        if (mode == null) {
            reply(sender,"command.usage-server");
            return;
        }
        ManagedServer server = plugin.getRegistry().setManualMode(args[1],mode);
        if (server == null) {
            reply(sender,"general.server-not-found",args[1]);
            return;
        }
        reply(sender,"command.server-mode",server.getName(),mode.name());
    }

    private void room(CommandSender sender, String[] args) {
        if (args.length < 3) {
            reply(sender,"command.usage-room");
            return;
        }
        String action = args[2].toLowerCase(Locale.ENGLISH);
        ManualMode mode;
        if ("close".equals(action)) {
            mode = ManualMode.OFFLINE;
        } else if ("open".equals(action)) {
            mode = ManualMode.AUTO;
        } else {
            reply(sender,"command.usage-room");
            return;
        }
        ManagedServer server = plugin.getRegistry().setManualMode(args[1],mode);
        if (server == null) {
            reply(sender,"general.server-not-found",args[1]);
            return;
        }
        if (mode == ManualMode.OFFLINE) {
            reply(sender,"command.room-closed",server.getName());
        } else {
            reply(sender,"command.room-opened",server.getName());
        }
    }

    private void reload(CommandSender sender) {
        if (plugin.reloadSafely()) {
            reply(sender,"command.reload-ok");
        } else {
            reply(sender,"command.reload-restart");
        }
    }

    private boolean admin(CommandSender sender) {
        if (hasAdmin(sender)) {
            return true;
        }
        reply(sender,"general.no-permission");
        return false;
    }

    private boolean hasAdmin(CommandSender sender) {
        return sender.hasPermission(plugin.getSettings().getPermissionAdmin());
    }

    private boolean playerPermission(CommandSender sender) {
        String permission = plugin.getSettings().getPermissionPlayer();
        if (permission == null || permission.isEmpty() || sender.hasPermission(permission)) {
            return true;
        }
        reply(sender,"general.no-permission");
        return false;
    }

    private boolean player(CommandSender sender) {
        if (sender instanceof ProxiedPlayer) {
            return true;
        }
        reply(sender,"general.player-only");
        return false;
    }

    private String value(boolean enabled) {
        MessageService messages = plugin.getLib().getMessages();
        return messages.raw(enabled ? "value.enabled" : "value.disabled");
    }

    private void reply(CommandSender sender, String key, Object... args) {
        sender.sendMessage(plugin.getLib().getMessages().getWithPrefix(key,args));
    }

    private void line(CommandSender sender, String key, Object... args) {
        sender.sendMessage(plugin.getLib().getMessages().get(key,args));
    }
}
