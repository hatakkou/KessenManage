package dev.kessenmanage.listener;

import dev.kessenmanage.KessenManagePlugin;
import dev.kessenmanage.config.MenuItemSettings;
import dev.kessenmanage.duel.ActionResult;
import dev.kessenmanage.duel.DuelMode;
import dev.kessenmanage.duel.DuelSide;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * 「決闘の書」アイテムの操作を処理する。
 * <ul>
 *   <li>空中・ブロックに向けて右クリック: 決闘メニューを開く</li>
 *   <li>プレイヤーに向けて右クリック: そのプレイヤーに 1 対 1 の申請を送る</li>
 *   <li>設定によりドロップを禁止する</li>
 * </ul>
 */
public final class MenuItemListener implements Listener {
    private final KessenManagePlugin plugin;

    public MenuItemListener(KessenManagePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (!plugin.settings().menuItem().enabled()) {
            return;
        }
        if (!plugin.items().isMenuItem(event.getItem())) {
            return;
        }
        event.setCancelled(true);
        plugin.menus().openMain(event.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (!plugin.settings().menuItem().enabled()) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack held = player.getInventory().getItemInMainHand();
        if (!plugin.items().isMenuItem(held)) {
            return;
        }
        if (!(event.getRightClicked() instanceof Player target)) {
            return;
        }
        event.setCancelled(true);
        if (target.getUniqueId().equals(player.getUniqueId())) {
            return;
        }
        if (!plugin.menus().ensureCanUse(player)) {
            return;
        }

        List<DuelSide> sides = List.of(
                DuelSide.of(player.getName(), player.getUniqueId()),
                DuelSide.of(target.getName(), target.getUniqueId()));
        ActionResult result = plugin.proposals().submit(
                DuelMode.FFA, sides, player, plugin.menus().optionsFor(player.getUniqueId()));
        player.sendMessage(Component.text(
                result.message(), result.success() ? NamedTextColor.GREEN : NamedTextColor.RED));
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        MenuItemSettings settings = plugin.settings().menuItem();
        if (!settings.enabled() || !settings.preventDrop()) {
            return;
        }
        if (plugin.items().isMenuItem(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(Component.text("決闘の書は捨てられません。", NamedTextColor.RED));
        }
    }
}
