package dev.kessenmanage.menu;

import dev.kessenmanage.loadout.LoadoutLayout;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/**
 * 固定装備セットを編集するための仮想チェスト GUI。
 * 実体のブロックは置かず、プレイヤーのインベントリ構成に対応したスロットをそのまま編集する。
 */
public final class LoadoutMenu implements InventoryHolder {
    private final Inventory inventory;

    public LoadoutMenu(ItemStack[] playerSlotItems) {
        this.inventory = Bukkit.createInventory(
                this,
                LoadoutLayout.GUI_SIZE,
                Component.text("固定装備セット", NamedTextColor.DARK_GREEN, TextDecoration.BOLD));
        for (int guiSlot = 0; guiSlot < LoadoutLayout.EDITABLE_GUI_SLOTS; guiSlot++) {
            int playerSlot = LoadoutLayout.playerSlotForGuiSlot(guiSlot);
            if (playerSlot < 0 || playerSlot >= playerSlotItems.length) {
                continue;
            }
            ItemStack item = playerSlotItems[playerSlot];
            if (item != null && !item.getType().isAir()) {
                inventory.setItem(guiSlot, item.clone());
            }
        }
        ItemStack filler = MenuIcons.filler();
        for (int guiSlot = LoadoutLayout.EDITABLE_GUI_SLOTS; guiSlot < LoadoutLayout.GUI_SIZE; guiSlot++) {
            inventory.setItem(guiSlot, filler.clone());
        }
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
