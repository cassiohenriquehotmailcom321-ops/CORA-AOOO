package br.breach.origem;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class OrigemPlugin extends JavaPlugin {
    private Abilities abilities;
    private Collapse collapse;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Items.init(this);
        abilities = new Abilities(this);
        collapse = new Collapse(this);
        getServer().getPluginManager().registerEvents(new OrigemListener(abilities, collapse), this);

        PluginCommand cmd = getCommand("origem");
        if (cmd != null) {
            OrigemCommand handler = new OrigemCommand(this, collapse);
            cmd.setExecutor(handler);
            cmd.setTabCompleter(handler);
        }
        getLogger().info("Coração Primordial carregado.");
    }

    @Override
    public void onDisable() {
        if (collapse != null) collapse.shutdown();
        if (abilities != null) abilities.shutdown();
    }
}
