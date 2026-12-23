package br.breach.origem;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.EntityEffect;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Habilidade 1 (Eco Primordial) e Habilidade 2 (Fragmentação) do Coração Primordial.
 */
public final class Abilities {
    private final OrigemPlugin plugin;
    private final Random rnd = new Random();

    private final Map<UUID, Long> ecoCd = new HashMap<>();
    private final Map<UUID, Long> fragCd = new HashMap<>();
    private final Map<UUID, Long> clearCd = new HashMap<>();
    private final Map<UUID, String> clearedBy = new HashMap<>();
    private boolean internalHit = false;
    private final Map<UUID, Long> adaptUntil = new HashMap<>();
    private final Map<UUID, Long> reviveUntil = new HashMap<>();
    private final Map<UUID, boolean[]> shards = new HashMap<>();
    private final Map<UUID, BukkitTask> shardTasks = new HashMap<>();

    public Abilities(OrigemPlugin plugin) {
        this.plugin = plugin;
    }

    // ---------------------------------------------------------------- helpers

    private boolean onCooldown(Player p, Map<UUID, Long> map, String name) {
        long now = System.currentTimeMillis();
        Long until = map.get(p.getUniqueId());
        if (until != null && until > now) {
            long s = (until - now + 999) / 1000;
            p.sendActionBar(Component.text(name + " em recarga: " + s + "s", NamedTextColor.GRAY));
            return true;
        }
        return false;
    }

    private void setCooldown(Player p, Map<UUID, Long> map, int seconds) {
        map.put(p.getUniqueId(), System.currentTimeMillis() + seconds * 1000L);
    }

    private LivingEntity target(Player p, double range) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        RayTraceResult hit = p.getWorld().rayTraceEntities(eye, dir, range, 0.4,
                en -> en instanceof LivingEntity && !en.equals(p) && !(en instanceof ArmorStand));
        if (hit == null || hit.getHitEntity() == null) return null;
        RayTraceResult block = p.getWorld().rayTraceBlocks(eye, dir, range, FluidCollisionMode.NEVER, true);
        if (block != null && block.getHitPosition().distance(eye.toVector()) < hit.getHitPosition().distance(eye.toVector())) {
            return null; // tem parede no caminho
        }
        return (LivingEntity) hit.getHitEntity();
    }

    // ------------------------------------------------- Habilidade 1: Eco Primordial

    /**
     * Dispara, com 100% da força, a Habilidade 1 de um poder sorteado:
     * Teleporte Fantasma, Marca do Corvo, Adaptação (Sentinela) ou Morto-Vivo (Zombie).
     */
    public void eco(Player p) {
        if (onCooldown(p, ecoCd, "Eco Primordial")) return;

        List<Integer> options = new ArrayList<>(List.of(0, 1, 2, 3));
        Collections.shuffle(options, rnd);
        for (int option : options) {
            boolean ok = switch (option) {
                case 0 -> ghostTeleport(p);
                case 1 -> ravenMark(p);
                case 2 -> adaptation(p);
                default -> undeadSecondChance(p);
            };
            if (ok) {
                setCooldown(p, ecoCd, plugin.getConfig().getInt("eco-cooldown-seconds", 25));
                return;
            }
        }
        p.sendActionBar(Component.text("O Eco não encontrou um alvo à vista.", NamedTextColor.GRAY));
    }

    private boolean ghostTeleport(Player p) {
        LivingEntity t = target(p, 15);
        if (t == null) return false;

        Location tl = t.getLocation();
        Vector back = tl.getDirection().setY(0);
        if (back.lengthSquared() < 1.0e-4) back = new Vector(0, 0, 1);
        back.normalize().multiply(-1.5);
        Location dest = tl.clone().add(back);
        if (!dest.getBlock().isPassable() || !dest.clone().add(0, 1, 0).getBlock().isPassable()) {
            dest = tl.clone();
        }
        Vector look = tl.toVector().subtract(dest.toVector());
        if (look.lengthSquared() > 0.01) dest.setDirection(look);

        p.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, p.getLocation().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.05);
        p.teleport(dest);
        p.getWorld().spawnParticle(Particle.PORTAL, dest.clone().add(0, 1, 0), 40, 0.3, 0.6, 0.3, 0.5);
        p.getWorld().playSound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1f, 0.7f);

        double hearts = plugin.getConfig().getDouble("ghost-teleport-damage-hearts", 1.5);
        internalHit = true;
        try {
            t.damage(hearts * 2.0, p);
        } finally {
            internalHit = false;
        }
        p.sendActionBar(Component.text("Eco: Teleporte Fantasma", NamedTextColor.AQUA));
        return true;
    }

    private boolean ravenMark(Player p) {
        LivingEntity t = target(p, 40);
        if (t == null) return false;

        int seconds = plugin.getConfig().getInt("raven-mark-seconds", 20);
        t.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, seconds * 20, 0, false, false));
        p.playSound(p.getLocation(), Sound.ENTITY_PHANTOM_AMBIENT, SoundCategory.PLAYERS, 1f, 0.6f);
        p.sendActionBar(Component.text("Eco: Marca do Corvo", NamedTextColor.BLUE));

        new BukkitRunnable() {
            int left = seconds;

            @Override
            public void run() {
                if (left-- <= 0 || !p.isOnline() || !t.isValid() || t.isDead()) {
                    cancel();
                    return;
                }
                Location l = t.getLocation();
                String name = t instanceof Player tp ? tp.getName() : t.getType().name();
                p.sendActionBar(Component.text("Marca: " + name + "  X " + l.getBlockX() + "  Y " + l.getBlockY()
                        + "  Z " + l.getBlockZ(), NamedTextColor.DARK_PURPLE));
                t.getWorld().spawnParticle(Particle.DUST, l.clone().add(0, t.getHeight() + 0.6, 0), 8, 0.2, 0.1, 0.2, 0,
                        new Particle.DustOptions(Color.fromRGB(128, 112, 192), 1.4f));
            }
        }.runTaskTimer(plugin, 0L, 20L);
        return true;
    }

    private boolean adaptation(Player p) {
        int seconds = plugin.getConfig().getInt("eco-adaptation-seconds", 30);
        adaptUntil.put(p.getUniqueId(), System.currentTimeMillis() + seconds * 1000L);
        p.getWorld().spawnParticle(Particle.DUST, p.getLocation().add(0, 1, 0), 40, 0.5, 0.8, 0.5, 0,
                new Particle.DustOptions(Color.fromRGB(240, 192, 80), 1.3f));
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 1f, 1.4f);
        p.sendActionBar(Component.text("Eco: Adaptação (30% menos dano)", NamedTextColor.GOLD));
        return true;
    }

    private boolean undeadSecondChance(Player p) {
        int seconds = plugin.getConfig().getInt("eco-undead-seconds", 60);
        reviveUntil.put(p.getUniqueId(), System.currentTimeMillis() + seconds * 1000L);
        p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, p.getLocation().add(0, 1, 0), 30, 0.5, 0.8, 0.5, 0);
        p.playSound(p.getLocation(), Sound.ENTITY_ZOMBIE_VILLAGER_CURE, SoundCategory.PLAYERS, 1f, 1f);
        p.sendActionBar(Component.text("Eco: Morto-Vivo (segunda chance armada)", NamedTextColor.GREEN));
        return true;
    }

    /** Chamado pelo listener para todo dano em jogadores (já ignora cancelados). */
    public void onDamage(Player p, EntityDamageEvent e) {
        UUID id = p.getUniqueId();
        EntityDamageEvent.DamageCause cause = e.getCause();
        boolean unstoppable = cause == EntityDamageEvent.DamageCause.VOID
                || cause == EntityDamageEvent.DamageCause.KILL
                || cause == EntityDamageEvent.DamageCause.SUICIDE;

        // Fragmentação: cada fragmento absorve 1 golpe
        boolean[] s = shards.get(id);
        if (s != null && !unstoppable) {
            for (int i = 0; i < s.length; i++) {
                if (s[i]) {
                    s[i] = false;
                    e.setCancelled(true);
                    Location l = p.getLocation().add(0, 1, 0);
                    p.getWorld().spawnParticle(Particle.DUST, l, 25, 0.6, 0.6, 0.6, 0,
                            new Particle.DustOptions(Items.color(i), 1.6f));
                    p.getWorld().playSound(l, Sound.BLOCK_AMETHYST_BLOCK_BREAK, SoundCategory.PLAYERS, 1.5f, 1.2f);
                    boolean any = false;
                    for (boolean b : s) any |= b;
                    if (!any) endShards(p);
                    return;
                }
            }
        }

        long now = System.currentTimeMillis();

        // Adaptação: 30% menos dano
        Long adapt = adaptUntil.get(id);
        if (adapt != null) {
            if (adapt > now) e.setDamage(e.getDamage() * 0.7);
            else adaptUntil.remove(id);
        }

        // Morto-Vivo: segunda chance
        Long revive = reviveUntil.get(id);
        if (revive != null) {
            if (revive <= now) {
                reviveUntil.remove(id);
            } else if (!unstoppable && p.getHealth() - e.getFinalDamage() <= 0) {
                e.setCancelled(true);
                reviveUntil.remove(id);
                AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
                p.setHealth(max != null ? max.getValue() : 20.0);
                p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 80, 4, false, true));
                p.playEffect(EntityEffect.TOTEM_RESURRECT);
                p.sendActionBar(Component.text("Morto-Vivo: você voltou à vida!", NamedTextColor.GREEN));
            }
        }
    }

    // ------------------------------------------------- Habilidade 2: Fragmentação

    /** 7 fragmentos orbitam o usuário; cada um bloqueia 1 golpe. */
    public void fragmentation(Player p) {
        if (onCooldown(p, fragCd, "Fragmentação")) return;
        setCooldown(p, fragCd, plugin.getConfig().getInt("fragmentation-cooldown-seconds", 50));

        UUID id = p.getUniqueId();
        endShards(p);
        boolean[] alive = new boolean[Items.ORBIT];
        Arrays.fill(alive, true);
        shards.put(id, alive);

        int maxTicks = plugin.getConfig().getInt("fragmentation-duration-seconds", 20) * 20;
        p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_CLUSTER_BREAK, SoundCategory.PLAYERS, 2f, 0.6f);
        p.sendActionBar(Component.text("Fragmentação: 7 fragmentos protegem você", NamedTextColor.LIGHT_PURPLE));

        BukkitRunnable runnable = new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                tick += 2;
                if (!p.isOnline() || p.isDead() || tick > maxTicks) {
                    endShards(p);
                    return;
                }
                double base = tick * 0.12;
                for (int i = 0; i < alive.length; i++) {
                    if (!alive[i]) continue;
                    double a = base + i * (Math.PI * 2 / alive.length);
                    Location l = p.getLocation().add(Math.cos(a) * 1.4, 1.0 + 0.25 * Math.sin(base * 2 + i), Math.sin(a) * 1.4);
                    p.getWorld().spawnParticle(Particle.DUST, l, 3, 0.03, 0.03, 0.03, 0,
                            new Particle.DustOptions(Items.color(i), 1.4f));
                }
            }
        };
        shardTasks.put(id, runnable.runTaskTimer(plugin, 0L, 2L));
    }

    private void endShards(Player p) {
        UUID id = p.getUniqueId();
        BukkitTask old = shardTasks.remove(id);
        if (old != null) old.cancel();
        shards.remove(id);
    }

    // ------------------------------------------------- Habilidade 4: Clear

    /** Dano causado pelo próprio plugin (não deve disparar o Clear). */
    public boolean isInternalHit() {
        return internalHit;
    }

    /**
     * Clear (botão esquerdo): limpa todos os jogadores num cone à frente do portador.
     * clear-mode: kill (elimina) ou inventory (esvazia o inventário).
     */
    public void clearBlast(Player p) {
        if (onCooldown(p, clearCd, "Clear")) return;
        setCooldown(p, clearCd, plugin.getConfig().getInt("clear-cooldown-seconds", 20));

        final double range = plugin.getConfig().getDouble("clear-range", 14.0);
        final double angle = plugin.getConfig().getDouble("clear-angle-degrees", 70.0);
        final String mode = plugin.getConfig().getString("clear-mode", "kill");
        final double cos = Math.cos(Math.toRadians(angle / 2.0));

        World w = p.getWorld();
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().normalize();

        w.playSound(eye, Sound.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.PLAYERS, 3f, 1f);

        // onda visual expandindo em cone
        new BukkitRunnable() {
            int step = 0;

            @Override
            public void run() {
                step++;
                double dist = range * step / 8.0;
                for (double a = -angle / 2.0; a <= angle / 2.0; a += 6.0) {
                    Vector v = dir.clone().rotateAroundY(Math.toRadians(a)).multiply(dist);
                    Location l = eye.clone().add(v);
                    w.spawnParticle(Particle.END_ROD, l, 1, 0.05, 0.05, 0.05, 0);
                    w.spawnParticle(Particle.DUST, l, 2, 0.1, 0.1, 0.1, 0,
                            new Particle.DustOptions(Color.fromRGB(240, 50, 70), 1.5f));
                }
                if (step >= 8) cancel();
            }
        }.runTaskTimer(plugin, 0L, 1L);

        // quem está no cone
        List<Player> hit = new ArrayList<>();
        for (Entity en : p.getNearbyEntities(range, range, range)) {
            if (!(en instanceof Player t) || t.equals(p) || t.getGameMode() == GameMode.SPECTATOR) continue;
            Vector to = t.getLocation().add(0, 1, 0).toVector().subtract(eye.toVector());
            double d = to.length();
            if (d < 0.01 || d > range) continue;
            Vector unit = to.clone().multiply(1.0 / d);
            if (unit.dot(dir) < cos) continue;
            RayTraceResult wall = w.rayTraceBlocks(eye, unit, d, FluidCollisionMode.NEVER, true);
            if (wall != null) continue; // parede no caminho
            hit.add(t);
        }

        for (Player t : hit) {
            Location l = t.getLocation().add(0, 1, 0);
            w.spawnParticle(Particle.EXPLOSION, l, 1);
            if (mode.equalsIgnoreCase("inventory")) {
                t.getInventory().clear();
                t.sendMessage(Component.text(p.getName() + " limpou o seu inventário com o Clear!", NamedTextColor.RED));
            } else {
                clearedBy.put(t.getUniqueId(), p.getName());
                if (!t.isDead()) t.setHealth(0.0);
            }
        }
        p.sendActionBar(Component.text("Clear: " + hit.size() + " jogador(es) atingido(s)", NamedTextColor.RED));
    }

    /** Mensagem de morte personalizada para quem foi atingido pelo Clear. */
    public void onDeath(PlayerDeathEvent e) {
        String killer = clearedBy.remove(e.getEntity().getUniqueId());
        if (killer != null) {
            e.deathMessage(Component.text(e.getEntity().getName() + " foi apagado pelo Clear de " + killer,
                    NamedTextColor.DARK_RED));
        }
    }

    // ------------------------------------------------- Passiva: invencibilidade

    /** O portador do Coração é invencível (modo "inventory" = em qualquer lugar do inventário; "hand" = só nas mãos). */
    public boolean isInvincible(Player p) {
        if (!plugin.getConfig().getBoolean("invincible", true)) return false;
        String mode = plugin.getConfig().getString("invincible-mode", "inventory");
        if (mode.equalsIgnoreCase("hand")) {
            return Items.isHeart(p.getInventory().getItemInMainHand()) || Items.isHeart(p.getInventory().getItemInOffHand());
        }
        for (ItemStack it : p.getInventory().getContents()) {
            if (Items.isHeart(it)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------- limpeza

    public void clear(Player p) {
        UUID id = p.getUniqueId();
        endShards(p);
        adaptUntil.remove(id);
        reviveUntil.remove(id);
    }

    public void shutdown() {
        for (BukkitTask t : shardTasks.values()) t.cancel();
        shardTasks.clear();
        shards.clear();
    }
}
