package org.moboxmc.MoBoxGame.Proxy.command;

import net.md_5.bungee.api.CommandSender;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.plugin.Command;
import org.moboxmc.MoBoxGame.Proxy.MoBoxGameProxy;

/**
 * /lobby 返回大厅命令。
 */
public class LobbyCommand extends Command {
    private final MoBoxGameProxy plugin;

    public LobbyCommand(MoBoxGameProxy plugin) {
        super("lobby",null,"hub");
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof ProxiedPlayer)) {
            sender.sendMessage(plugin.getLib().getMessages().getWithPrefix("general.player-only"));
            return;
        }
        String permission = plugin.getSettings().getPermissionPlayer();
        if (permission != null && !permission.isEmpty() && !sender.hasPermission(permission)) {
            sender.sendMessage(plugin.getLib().getMessages().getWithPrefix("general.no-permission"));
            return;
        }
        ProxiedPlayer player = (ProxiedPlayer) sender;
        if (plugin.getRouting().requiresAuthentication(plugin.getSessions().get(player))) {
            sender.sendMessage(plugin.getLib().getMessages().getWithPrefix("auth.login-required"));
            return;
        }
        plugin.getRouting().connectLobby(player,null,true);
    }
}
