package br.breach.origem;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public final class OrigemCommand implements CommandExecutor, TabCompleter {
    private final OrigemPlugin plugin;
    private final Collapse collapse;

    public OrigemCommand(OrigemPlugin plugin, Collapse collapse) {
        this.plugin = plugin;
        this.collapse = collapse;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("origem.admin")) {
            sender.sendMessage(Component.text("Sem permissão.", NamedTextColor.RED));
            return true;
        }
        if (args.length == 0) return false;

        switch (args[0].toLowerCase()) {
            case "give" -> {
                final Player target = args.length >= 2
                        ? Bukkit.getPlayerExact(args[1])
                        : (sender instanceof Player self ? self : null);
                if (target == null) {
                    sender.sendMessage(Component.text("Jogador não encontrado.", NamedTextColor.RED));
                    return true;
                }
                target.getInventory().addItem(Items.heart()).values()
                        .forEach(left -> target.getWorld().dropItemNaturally(target.getLocation(), left));
                sender.sendMessage(Component.text("Coração Primordial entregue a " + target.getName() + ".", NamedTextColor.GOLD));
            }
            case "reset" -> {
                collapse.reset();
                sender.sendMessage(Component.text("Auto Repartição resetada (pode ser usada de novo).", NamedTextColor.GOLD));
            }
            case "reload" -> {
                plugin.reloadConfig();
                sender.sendMessage(Component.text("Configuração recarregada.", NamedTextColor.GOLD));
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : List.of("give", "reset", "reload")) {
                if (s.startsWith(args[0].toLowerCase())) out.add(s);
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase().startsWith(args[1].toLowerCase())) out.add(p.getName());
            }
        }
        return out;
    }
}
