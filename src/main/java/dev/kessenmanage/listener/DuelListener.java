package dev.kessenmanage.listener;

import dev.kessenmanage.KessenManagePlugin;
import dev.kessenmanage.config.MenuItemSettings;
import dev.kessenmanage.duel.DuelSession;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * 決闘参加者の死亡・退出、カウントダウン中の無敵、参加時のメニューアイテム配布を処理する。
 */
public final class DuelListener implements Listener {
    private final KessenManagePlugin plugin;

    public DuelListener(KessenManagePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        boolean participant = plugin.duels().isParticipant(player.getUniqueId());
        boolean fixedLoadout = plugin.loadout().hasBackup(player.getUniqueId());
        if (fixedLoadout || (plugin.settings().keepInventoryOnDeath() && participant)) {
            event.setKeepInventory(true);
            event.getDrops().clear();
            event.setKeepLevel(true);
            event.setShouldDropExperience(false);
            event.setDroppedExp(0);
        }
        plugin.duels().handleDeath(player);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        plugin.duels().handleQuit(player);
        plugin.proposals().handleQuit(player);
        plugin.menus().handleQuit(player.getUniqueId());
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.loadout().restoreOnJoin(player);
        MenuItemSettings item = plugin.settings().menuItem();
        if (item.enabled() && item.giveOnJoin()) {
            plugin.items().give(player, false);
        }
    }

    /**
     * カウントダウン中は決闘参加者がダメージを受けたり与えたりしないようにする。
     */
    @EventHandler(ignoreCancelled = true)
    public void onEntityDamage(EntityDamageEvent event) {
        DuelSession session = plugin.duels().session();
        if (session == null || !session.isCountdown()) {
            return;
        }
        if (involvesParticipant(session, event.getEntity())) {
            event.setCancelled(true);
            return;
        }
        if (event instanceof EntityDamageByEntityEvent byEntity
                && isParticipantDamageSource(session, byEntity.getDamager())) {
            event.setCancelled(true);
        }
    }

    private static boolean involvesParticipant(DuelSession session, Entity entity) {
        return entity instanceof Player player && session.isParticipant(player.getUniqueId());
    }

    private static boolean isParticipantDamageSource(DuelSession session, Entity damager) {
        if (damager instanceof Player player) {
            return session.isParticipant(player.getUniqueId());
        }
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return session.isParticipant(shooter.getUniqueId());
        }
        return false;
    }
}
