package org.moboxmc.MoBoxGame.Proxy.Command;

import net.md_5.bungee.api.CommandSender;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.plugin.Command;
import org.moboxmc.MoBoxGame.Proxy.MoBoxGameProxy;
import org.moboxmc.MoBoxGame.Proxy.Queue.QueueEntry;

import java.util.Locale;

/**
 * /queue 玩家队列命令。
 */
public class QueueCommand extends Command {
    private final MoBoxGameProxy plugin;

    public QueueCommand(MoBoxGameProxy plugin) {
        super("queue");
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof ProxiedPlayer)) {
            reply(sender,"general.player-only");
            return;
        }
        String permission = plugin.getSettings().getPermissionPlayer();
        if (permission != null && !permission.isEmpty() && !sender.hasPermission(permission)) {
            reply(sender,"general.no-permission");
            return;
        }
        ProxiedPlayer player = (ProxiedPlayer) sender;
        String sub = args.length == 0 ? "status" : args[0].toLowerCase(Locale.ENGLISH);
        if ("join".equals(sub)) {
            if (args.length < 2) {
                reply(sender,"command.usage-join");
                return;
            }
            plugin.getRouting().joinGame(player,args[1]);
        } else if (args.length == 1 && plugin.getRegistry().hasGame(sub)) {
            // 兼容大厅菜单/NPC 配置中的 /queue <game-id> 简写。
            plugin.getRouting().joinGame(player,sub);
        } else if ("leave".equals(sub)) {
            plugin.getRouting().leaveQueue(player);
        } else if ("status".equals(sub)) {
            QueueEntry entry = plugin.getQueues().find(player.getUniqueId());
            if (entry == null) {
                reply(sender,"queue.not-in");
                return;
            }
            line(sender,"command.queue-header",entry.getGameId());
            line(sender,"command.queue-line",plugin.getQueues().position(player.getUniqueId()),
                    player.getName(),entry.isVip()
                            ? plugin.getMessages().raw("value.vip")
                            : plugin.getMessages().raw("value.normal"));
        } else {
            reply(sender,"command.unknown-subcommand",sub);
        }
    }

    private void reply(CommandSender sender, String key, Object... args) {
        sender.sendMessage(plugin.getMessages().getWithPrefix(key,args));
    }

    private void line(CommandSender sender, String key, Object... args) {
        sender.sendMessage(plugin.getMessages().get(key,args));
    }
}

