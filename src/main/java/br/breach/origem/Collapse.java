package br.breach.origem;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.text.Normalizer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Habilidade 3 (especial, tecla F): Auto Repartição.
 *
 * Fluxo: COUNTDOWN (contagem com faíscas) -> WAVE (onda de explosões, todos morrem
 * menos o usuário) -> RAIN (fragmentos caem do céu perto de cada jogador que renasce).
 */
public final class Collapse {
    private enum State { IDLE, COUNTDOWN, WAVE, RAIN }

    private final OrigemPlugin plugin;
    private final Random rnd = new Random();

    private State state = State.IDLE;
    private boolean used = false;
    private UUID userId;
    private BossBar bar;
    private int total;
    private int remaining;
    private boolean protectUser;

    private BukkitTask countTask;
    private BukkitTask waveTask;
    private BukkitTask finishTask;

    private final Set<UUID> victims = new HashSet<>();
    /** nick normalizado -> id da relíquia que ainda precisa cair para essa pessoa. */
    private final Map<String, String> waiting = new HashMap<>();

    public Collapse(OrigemPlugin plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------ consultas

    public boolean isFrozen(Player p) {
        return state == State.COUNTDOWN && p.getUniqueId().equals(userId);
    }

    /** O usuário não leva dano enquanto a onda de explosões acontece. */
    public boolean isProtected(Player p) {
        return state == State.WAVE && protectUser && p.getUniqueId().equals(userId);
    }

    // --------------------------------------------------------------- início

    public void start(Player user) {
        if (state != State.IDLE) {
            user.sendActionBar(Component.text("Uma Auto Repartição já está acontecendo.", NamedTextColor.RED));
            return;
        }
        if (used) {
            user.sendActionBar(Component.text("O Coração já se partiu desde que o servidor ligou.", NamedTextColor.GRAY));
            return;
        }
        state = State.COUNTDOWN;
        userId = user.getUniqueId();
        total = Math.max(1, plugin.getConfig().getInt("countdown-seconds", 10)) * 20;
        remaining = total;

        bar = BossBar.bossBar(
                Component.text("☄ AUTO REPARTIÇÃO — " + user.getName() + " ☄", NamedTextColor.RED, TextDecoration.BOLD),
                1.0f, BossBar.Color.RED, BossBar.Overlay.NOTCHED_10);
        for (Player pl : Bukkit.getOnlinePlayers()) pl.showBossBar(bar);

        user.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, total + 60, 0, false, false));
        Bukkit.broadcast(Component.text("☄ O Coração Primordial despertou. Mate " + user.getName()
                + " antes que a contagem termine!", NamedTextColor.GOLD, TextDecoration.BOLD));
        second(total / 20);

        countTask = new BukkitRunnable() {
            @Override
            public void run() {
                tick();
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private void tick() {
        Player u = Bukkit.getPlayer(userId);
        if (u == null || !u.isOnline() || u.isDead()) {
            cancel("O portador do Coração caiu. A Auto Repartição foi interrompida!");
            return;
        }
        remaining--;
        if (remaining > 0 && remaining % 20 == 0) second(remaining / 20);
        bar.progress(Math.max(0f, Math.min(1f, remaining / (float) total)));
        sparks(u);
        if (remaining <= 0) {
            countTask.cancel();
            explode(u);
        }
    }

    private void second(int s) {
        Title title = Title.title(
                Component.text(String.valueOf(s), NamedTextColor.RED, TextDecoration.BOLD),
                Component.text("A Origem vai se repartir", NamedTextColor.GOLD),
                Title.Times.times(Duration.ZERO, Duration.ofMillis(1100), Duration.ofMillis(200)));
        for (Player pl : Bukkit.getOnlinePlayers()) {
            pl.showTitle(title);
            pl.playSound(pl.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, SoundCategory.MASTER, 2f, 1f);
            if (s <= 5) {
                pl.playSound(pl.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, SoundCategory.MASTER, 2f, 0.7f + (6 - s) * 0.25f);
            }
        }
    }

    /** Faíscas saindo do corpo (cada vez mais intensas) + 7 fragmentos orbitando. */
    private void sparks(Player u) {
        World w = u.getWorld();
        Location c = u.getLocation().add(0, 1, 0);
        double progress = (total - remaining) / (double) total; // 0 -> 1
        int k = 1 + (int) (progress * 3);

        w.spawnParticle(Particle.ELECTRIC_SPARK, c, 8 * k, 0.5, 0.9, 0.5, 0.4);
        w.spawnParticle(Particle.DUST, c, 5 * k, 0.5, 0.9, 0.5, 0, new Particle.DustOptions(Color.fromRGB(255, 160, 30), 1.3f));
        w.spawnParticle(Particle.DUST, c, 5 * k, 0.5, 0.9, 0.5, 0, new Particle.DustOptions(Color.fromRGB(230, 25, 40), 1.3f));
        w.spawnParticle(Particle.END_ROD, c, 2 * k, 0.3, 0.8, 0.3, 0.12);
        if (remaining <= 100) w.spawnParticle(Particle.FLAME, c, 6, 0.6, 1.0, 0.6, 0.05);

        double base = (total - remaining) * 0.35;
        for (int i = 0; i < Items.ORBIT; i++) {
            double a = base + i * (Math.PI * 2 / Items.ORBIT);
            Location l = u.getLocation().add(Math.cos(a) * 1.7, 1.0 + 0.4 * Math.sin(base * 0.5 + i), Math.sin(a) * 1.7);
            w.spawnParticle(Particle.DUST, l, 2, 0.02, 0.02, 0.02, 0, new Particle.DustOptions(Items.color(i), 1.5f));
        }
    }

    // ------------------------------------------------------------- cancelar

    private void cancel(String reason) {
        if (countTask != null) countTask.cancel();
        hideBar();
        Player u = Bukkit.getPlayer(userId);
        if (u != null) u.removePotionEffect(PotionEffectType.GLOWING);
        state = State.IDLE;
        userId = null;
        Bukkit.broadcast(Component.text(reason, NamedTextColor.YELLOW));
        for (Player pl : Bukkit.getOnlinePlayers()) pl.clearTitle();
    }

    private void hideBar() {
        if (bar == null) return;
        for (Player pl : Bukkit.getOnlinePlayers()) pl.hideBossBar(bar);
        bar = null;
    }

    // ------------------------------------------------------------ explosão

    private void explode(Player u) {
        state = State.WAVE;
        hideBar();
        boolean breakBlocks = plugin.getConfig().getBoolean("wave-break-blocks", true);

        Title title = Title.title(
                Component.text("A ORIGEM SE PARTIU", NamedTextColor.GOLD, TextDecoration.BOLD),
                Component.text("✦", NamedTextColor.RED),
                Title.Times.times(Duration.ZERO, Duration.ofSeconds(3), Duration.ofSeconds(1)));
        for (Player pl : Bukkit.getOnlinePlayers()) {
            pl.showTitle(title);
            pl.playSound(pl.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.MASTER, 4f, 0.6f);
        }

        // kill-user: true = todos morrem, inclusive quem usou; false = o usuário sobra com meio coração
        boolean killUser = plugin.getConfig().getBoolean("kill-user", true);
        protectUser = !killUser;

        // Usuário: armadura quebra e o Coração se parte
        u.removePotionEffect(PotionEffectType.GLOWING);
        PlayerInventory inv = u.getInventory();
        inv.setArmorContents(new ItemStack[4]);
        for (int i = 0; i < inv.getSize(); i++) {
            if (Items.isHeart(inv.getItem(i))) inv.setItem(i, null);
        }
        if (protectUser) u.setHealth(1.0);
        Location center = u.getLocation();
        u.getWorld().spawnParticle(Particle.ITEM, center.clone().add(0, 1, 0), 40, 0.3, 0.6, 0.3, 0.1,
                new ItemStack(Material.IRON_CHESTPLATE));
        u.getWorld().playSound(center, Sound.ENTITY_ITEM_BREAK, SoundCategory.PLAYERS, 2f, 0.6f);

        // Todos (e o usuário, se kill-user): explodem e morrem
        victims.clear();
        for (Player pl : new ArrayList<>(Bukkit.getOnlinePlayers())) {
            if ((protectUser && pl.equals(u)) || pl.getGameMode() == GameMode.SPECTATOR) continue;
            victims.add(pl.getUniqueId());
            Location l = pl.getLocation();
            pl.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, l, 1);
            pl.getWorld().createExplosion(l, 4f, false, breakBlocks);
            pl.getWorld().strikeLightningEffect(l);
            if (!pl.isDead()) pl.setHealth(0.0);
        }

        // Cada fragmento pertence a um jogador (fragment-owners no config.yml)
        waiting.clear();
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("fragment-owners");
        if (sec != null) {
            for (String nick : sec.getKeys(false)) {
                String id = sec.getString(nick);
                if (id != null && Items.isRelic(id.toLowerCase(Locale.ROOT))) {
                    waiting.put(norm(nick), id.toLowerCase(Locale.ROOT));
                }
            }
        } else {
            defaultOwners().forEach((k, v) -> waiting.put(norm(k), v));
        }

        // Onda de explosões saindo do usuário
        final int steps = 20;
        final double maxRadius = plugin.getConfig().getDouble("wave-max-radius", 100.0);
        waveTask = new BukkitRunnable() {
            int step = 0;

            @Override
            public void run() {
                step++;
                World w = center.getWorld();
                double r = step * (maxRadius / steps);
                int count = 10 + step;
                for (int i = 0; i < count; i++) {
                    double a = rnd.nextDouble() * Math.PI * 2;
                    double x = center.getX() + Math.cos(a) * r;
                    double z = center.getZ() + Math.sin(a) * r;
                    int bx = (int) Math.floor(x);
                    int bz = (int) Math.floor(z);
                    if (!w.isChunkLoaded(bx >> 4, bz >> 4)) continue;
                    int y = w.getHighestBlockYAt(bx, bz) + 1;
                    w.createExplosion(new Location(w, x, y, z), 5f, false, breakBlocks);
                }
                if (step >= steps) {
                    cancel();
                    endWave();
                }
            }
        }.runTaskTimer(plugin, 5L, 2L);
    }

    private void endWave() {
        state = State.RAIN;
        used = true;
        Player u = userId == null ? null : Bukkit.getPlayer(userId);
        if (u != null && protectUser && !u.isDead()) {
            u.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 200, 1));
            u.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 200, 1));
            u.sendMessage(Component.text("O Coração se partiu. Você está fraco e sem armadura...", NamedTextColor.DARK_RED));
        }
        // Tudo automático: quem está na tela de morte renasce sozinho e cada dono recebe o seu fragmento
        if (plugin.getConfig().getBoolean("auto-respawn", true)) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (Player pl : new ArrayList<>(Bukkit.getOnlinePlayers())) {
                    if (pl.isDead()) pl.spigot().respawn();
                }
            }, 20L);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (Player pl : new ArrayList<>(Bukkit.getOnlinePlayers())) {
                if (!pl.isDead()) dropOwned(pl);
            }
        }, 100L);
        int window = plugin.getConfig().getInt("rain-window-seconds", 90);
        finishTask = Bukkit.getScheduler().runTaskLater(plugin, this::finishRain, window * 20L);
    }

    // --------------------------------------------------- chuva de fragmentos

    public void onRespawn(Player p) {
        if ((state == State.WAVE || state == State.RAIN) && victims.remove(p.getUniqueId())) {
            new BukkitRunnable() {
                int tries = 0;

                @Override
                public void run() {
                    tries++;
                    if (!p.isOnline() || state == State.IDLE || tries > 200) {
                        cancel();
                        return;
                    }
                    if (state == State.RAIN) {
                        cancel();
                        dropOwned(p);
                    }
                }
            }.runTaskTimer(plugin, 40L, 10L);
        } else if (state == State.IDLE && waiting.containsKey(norm(p.getName()))) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> dropOwned(p), 60L);
        }
    }

    /** Faz cair o fragmento que pertence a este jogador (se ainda não caiu). */
    private void dropOwned(Player p) {
        if (!p.isOnline()) return;
        String id = waiting.remove(norm(p.getName()));
        if (id != null) dropFragment(p, id);
    }

    private static String norm(String s) {
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.toLowerCase(Locale.ROOT);
    }

    private static Map<String, String> defaultOwners() {
        Map<String, String> m = new HashMap<>();
        m.put("Arcanjo_unknown", "vampire");
        m.put("LegendGG", "ghost");
        m.put("Ykzinn_HD", "zombie");
        m.put("TrackyGG_", "chameleon");
        m.put("itsKnerr", "raven");
        m.put("DekuBR", "sentinel");
        m.put("Olapo", "paradox");
        m.put("D0GAOBR", "specter");
        return m;
    }

    private void dropFragment(Player p, String id) {
        if (!p.isOnline()) return;
        int idx = Items.indexOf(id);

        World w = p.getWorld();
        Location base = p.getLocation();
        double ang = rnd.nextDouble() * Math.PI * 2;
        double dist = 6 + rnd.nextDouble() * 12;
        double x = base.getX() + Math.cos(ang) * dist;
        double z = base.getZ() + Math.sin(ang) * dist;

        double groundY;
        double spawnY;
        if (w.getEnvironment() == World.Environment.NORMAL) {
            groundY = w.getHighestBlockYAt((int) Math.floor(x), (int) Math.floor(z)) + 1;
            spawnY = Math.min(w.getMaxHeight() - 2, groundY + 60);
        } else {
            groundY = base.getY();
            spawnY = base.getY() + 8;
        }
        Location spawn = new Location(w, x, spawnY, z);
        Item item = w.dropItem(spawn, Items.fragment(id));
        item.setVelocity(new Vector(0, -0.4, 0));
        item.setGlowing(true);
        item.setInvulnerable(true);
        item.setUnlimitedLifetime(true);
        item.setPickupDelay(60);

        p.showTitle(Title.title(
                Component.text("✦ Fragmento da Origem ✦", NamedTextColor.GOLD, TextDecoration.BOLD),
                Component.text("Algo caiu do céu perto de você...", NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(3), Duration.ofSeconds(1))));
        p.playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.MASTER, 3f, 1.2f);

        final org.bukkit.Color color = Items.color(idx);
        new BukkitRunnable() {
            boolean landed = false;
            int t = 0;

            @Override
            public void run() {
                t++;
                if (!item.isValid() || t > 20 * 60 * 30) {
                    cancel();
                    return;
                }
                Location l = item.getLocation();
                w.spawnParticle(Particle.END_ROD, l, 4, 0.1, 0.3, 0.1, 0.01);
                w.spawnParticle(Particle.DUST, l, 5, 0.15, 0.3, 0.15, 0, new Particle.DustOptions(color, 1.6f));
                if (!landed && item.isOnGround()) {
                    landed = true;
                    w.playSound(l, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.WEATHER, 4f, 1.4f);
                    w.spawnParticle(Particle.EXPLOSION, l, 1);
                    w.strikeLightningEffect(l);
                }
                if (landed && t % 4 == 0) {
                    w.spawnParticle(Particle.END_ROD, l.clone().add(0, 1.5, 0), 6, 0.05, 1.5, 0.05, 0);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void finishRain() {
        // Quem está online e vivo mas ainda não recebeu o fragmento recebe agora.
        // Quem está offline ou morto recebe ao entrar/renascer.
        for (Player pl : new ArrayList<>(Bukkit.getOnlinePlayers())) {
            if (!pl.isDead()) dropOwned(pl);
        }
        victims.clear();
        userId = null;
        state = State.IDLE;
    }

    // ---------------------------------------------------- eventos de jogador

    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        UUID id = p.getUniqueId();
        if (state == State.COUNTDOWN && id.equals(userId)) {
            cancel("O portador do Coração foi derrotado. A Auto Repartição foi interrompida!");
            return;
        }
        if ((state == State.WAVE || state == State.RAIN) && victims.contains(id)) {
            e.deathMessage(Component.text(p.getName() + " foi consumido pela Auto Repartição", NamedTextColor.DARK_RED));
            if (plugin.getConfig().getBoolean("keep-inventory-on-collapse", true)) {
                e.setKeepInventory(true);
                e.getDrops().clear();
                e.setKeepLevel(true);
                e.setDroppedExp(0);
            }
        }
    }

    public void onJoin(Player p) {
        if (state == State.COUNTDOWN && bar != null) p.showBossBar(bar);
        if ((state == State.IDLE || state == State.RAIN) && waiting.containsKey(norm(p.getName()))) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> dropOwned(p), 100L);
        }
    }

    public void onQuit(Player p) {
        if (state == State.COUNTDOWN && p.getUniqueId().equals(userId)) {
            cancel("O portador do Coração desconectou. A Auto Repartição foi interrompida!");
        }
    }

    // ------------------------------------------------------------- admin

    public void reset() {
        shutdown();
        hideBar();
        Player u = userId == null ? null : Bukkit.getPlayer(userId);
        if (u != null) u.removePotionEffect(PotionEffectType.GLOWING);
        victims.clear();
        waiting.clear();
        userId = null;
        used = false;
        state = State.IDLE;
    }

    public void shutdown() {
        if (countTask != null) countTask.cancel();
        if (waveTask != null) waveTask.cancel();
        if (finishTask != null) finishTask.cancel();
    }
}
