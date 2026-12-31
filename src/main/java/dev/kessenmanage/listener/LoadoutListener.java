package dev.kessenmanage.listener;

import dev.kessenmanage.KessenManagePlugin;
import dev.kessenmanage.loadout.LoadoutLayout;
import dev.kessenmanage.menu.LoadoutMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.Inventory;

/**
 * 固定装備セットの編集 GUI と、固定装備で戦っている間のアイテム保護を処理する。
 */
public final class LoadoutListener implements Listener {
    private final KessenManagePlugin plugin;

    public LoadoutListener(KessenManagePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onEditorClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof LoadoutMenu)) {
            return;
        }
        if (event.isShiftClick()
                || event.getAction() == InventoryAction.COLLECT_TO_CURSOR
                || event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY) {
            event.setCancelled(true);
            return;
        }
        int rawSlot = event.getRawSlot();
        if (rawSlot >= 0 && rawSlot < LoadoutLayout.GUI_SIZE && rawSlot >= LoadoutLayout.EDITABLE_GUI_SLOTS) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onEditorDrag(InventoryDragEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof LoadoutMenu)) {
            return;
        }
        boolean touchesTop = false;
        boolean touchesBottom = false;
        for (int rawSlot : event.getRawSlots()) {
            if (rawSlot < 0) {
                continue;
            }
            if (rawSlot < LoadoutLayout.GUI_SIZE) {
                if (rawSlot >= LoadoutLayout.EDITABLE_GUI_SLOTS) {
                    event.setCancelled(true);
                    return;
                }
                touchesTop = true;
            } else {
                touchesBottom = true;
            }
        }
        if (touchesTop && touchesBottom) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onEditorClose(InventoryCloseEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof LoadoutMenu)) {
            return;
        }
        if (event.getPlayer() instanceof Player player) {
            plugin.loadout().saveEditedInventory(top, player);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (!plugin.loadout().hasBackup(event.getPlayer().getUniqueId())) {
            return;
        }
        event.setCancelled(true);
        event.getPlayer().sendActionBar(Component.text(
                "装備固定の決闘中はアイテムを捨てられません。", NamedTextColor.RED));
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (plugin.loadout().hasBackup(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (!plugin.loadout().hasBackup(player.getUniqueId())) {
            return;
        }
        if (event.getInventory().getType() == InventoryType.PLAYER) {
            return;
        }
        event.setCancelled(true);
        player.sendActionBar(Component.text(
                "装備固定の決闘中は他のインベントリを開けません。", NamedTextColor.RED));
    }

    @EventHandler(ignoreCancelled = true)
    public void onProtectedClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!plugin.loadout().hasBackup(player.getUniqueId())) {
            return;
        }
        Inventory top = event.getView().getTopInventory();
        if (top.getHolder() instanceof LoadoutMenu) {
            return;
        }
        if (top.getType() != InventoryType.PLAYER && top.getType() != InventoryType.CRAFTING) {
            event.setCancelled(true);
            return;
        }
        InventoryAction action = event.getAction();
        if (action == InventoryAction.DROP_ALL_CURSOR
                || action == InventoryAction.DROP_ONE_CURSOR
                || action == InventoryAction.DROP_ALL_SLOT
                || action == InventoryAction.DROP_ONE_SLOT) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onProtectedDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!plugin.loadout().hasBackup(player.getUniqueId())) {
            return;
        }
        Inventory top = event.getView().getTopInventory();
        if (top.getHolder() instanceof LoadoutMenu) {
            return;
        }
        if (top.getType() != InventoryType.PLAYER && top.getType() != InventoryType.CRAFTING) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (!plugin.loadout().hasBackup(event.getPlayer().getUniqueId())) {
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteractAtEntity(PlayerInteractAtEntityEvent event) {
        if (!plugin.loadout().hasBackup(event.getPlayer().getUniqueId())) {
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onArmorStandManipulate(PlayerArmorStandManipulateEvent event) {
        if (!plugin.loadout().hasBackup(event.getPlayer().getUniqueId())) {
            return;
        }
        event.setCancelled(true);
    }
}
