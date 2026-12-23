package br.breach.origem;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class OrigemListener implements Listener {
    private final Abilities abilities;
    private final Collapse collapse;

    public OrigemListener(Abilities abilities, Collapse collapse) {
        this.abilities = abilities;
        this.collapse = collapse;
    }

    /** Botão direito = Eco Primordial; Shift + botão direito = Fragmentação. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Action a = e.getAction();
        if (a == Action.LEFT_CLICK_AIR || a == Action.LEFT_CLICK_BLOCK) {
            if (Items.isHeart(e.getItem())) {
                e.setCancelled(true);
                abilities.clearBlast(e.getPlayer());
            }
            return;
        }
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack item = e.getItem();
        if (!Items.isHeart(item)) return;

        Player p = e.getPlayer();
        if (a == Action.RIGHT_CLICK_BLOCK && !p.isSneaking()
                && e.getClickedBlock() != null && e.getClickedBlock().getType().isInteractable()) {
            return; // deixa abrir baú, porta etc.
        }
        e.setUseItemInHand(Event.Result.DENY);
        e.setCancelled(true);
        if (p.isSneaking()) {
            abilities.fragmentation(p);
        } else {
            abilities.eco(p);
        }
    }

    /** Tecla F (trocar de mão) com o Coração na mão principal = Auto Repartição. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        // getOffHandItem() = item que iria para a mão secundária (o que estava na principal)
        if (Items.isHeart(e.getOffHandItem())) {
            e.setCancelled(true);
            collapse.start(e.getPlayer());
        }
    }

    /** Bater em alguém segurando o Coração dispara o Clear (botão esquerdo). */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent e) {
        if (abilities.isInternalHit()) return;
        if (e.getDamager() instanceof Player p && Items.isHeart(p.getInventory().getItemInMainHand())) {
            e.setCancelled(true);
            abilities.clearBlast(p);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        if (collapse.isProtected(p)) {
            e.setCancelled(true);
            return;
        }
        // Invencível enquanto carrega o Coração (exceto na contagem da Auto Repartição, no void e /kill)
        EntityDamageEvent.DamageCause c = e.getCause();
        if (c != EntityDamageEvent.DamageCause.VOID && c != EntityDamageEvent.DamageCause.KILL
                && c != EntityDamageEvent.DamageCause.SUICIDE
                && !collapse.isFrozen(p) && abilities.isInvincible(p)) {
            e.setCancelled(true);
            p.setFireTicks(0);
            return;
        }
        abilities.onDamage(p, e);
    }

    @EventHandler
    public void onMove(PlayerMoveEvent e) {
        if (!collapse.isFrozen(e.getPlayer())) return;
        Location from = e.getFrom();
        Location to = e.getTo();
        if (to == null) return;
        if (from.getX() != to.getX() || from.getZ() != to.getZ() || to.getY() > from.getY()) {
            Location fixed = from.clone();
            fixed.setYaw(to.getYaw());
            fixed.setPitch(to.getPitch());
            e.setTo(fixed);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        abilities.onDeath(e);
        abilities.clear(e.getEntity());
        collapse.onDeath(e);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        collapse.onRespawn(e.getPlayer());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        collapse.onJoin(e.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        abilities.clear(e.getPlayer());
        collapse.onQuit(e.getPlayer());
    }
}
