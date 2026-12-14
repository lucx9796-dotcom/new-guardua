package com.recomeco.eclipse;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class EclipseCommand implements CommandExecutor, TabCompleter {

    private final RecomecoEclipse plugin;

    public EclipseCommand(RecomecoEclipse plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(Util.color(plugin.getConfig().getString("mensagens.uso")));
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "gui" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Util.color(plugin.getConfig().getString("mensagens.so-jogador")));
                    return true;
                }
                if (!player.hasPermission("eclipse.gui")) {
                    player.sendMessage(Util.color(plugin.getConfig().getString("mensagens.sem-permissao")));
                    return true;
                }
                player.openInventory(new EclipseGui(plugin).getInventory());
            }
            case "reload" -> {
                if (!sender.hasPermission("eclipse.admin")) {
                    sender.sendMessage(Util.color(plugin.getConfig().getString("mensagens.sem-permissao")));
                    return true;
                }
                plugin.reloadConfig();
                sender.sendMessage(Util.color(plugin.getConfig().getString("mensagens.recarregado")));
            }
            case "resetcoracoes" -> {
                if (!sender.hasPermission("eclipse.admin")) {
                    sender.sendMessage(Util.color(plugin.getConfig().getString("mensagens.sem-permissao")));
                    return true;
                }
                Player alvo = args.length > 1 ? Bukkit.getPlayerExact(args[1]) : null;
                if (alvo == null) {
                    sender.sendMessage(Util.color(plugin.getConfig().getString("mensagens.jogador-offline")));
                    return true;
                }
                plugin.getAssassin().resetar(alvo);
                sender.sendMessage(Util.color(plugin.getConfig().getString("mensagens.coracoes-resetados", "")
                        .replace("%alvo%", alvo.getName())));
            }
            default -> sender.sendMessage(Util.color(plugin.getConfig().getString("mensagens.uso")));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            if (sender.hasPermission("eclipse.gui")) out.add("gui");
            if (sender.hasPermission("eclipse.admin")) {
                out.add("reload");
                out.add("resetcoracoes");
            }
            out.removeIf(s -> !s.startsWith(args[0].toLowerCase()));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("resetcoracoes") && sender.hasPermission("eclipse.admin")) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase().startsWith(args[1].toLowerCase())) out.add(p.getName());
            }
        }
        return out;
    }
}
