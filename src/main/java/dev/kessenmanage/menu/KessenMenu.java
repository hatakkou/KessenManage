package dev.kessenmanage.menu;

import dev.kessenmanage.KessenManagePlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/**
 * KessenManage のチェスト GUI メニューの基底クラス。
 * クリックのたびに新しいインベントリを作り直して開くことで、
 * Java 版・統合版（Geyser 経由）のどちらでも表示を確実に更新する。
 */
public abstract class KessenMenu implements InventoryHolder {
    protected final KessenManagePlugin plugin;
    protected final Player viewer;
    private Inventory inventory;

    protected KessenMenu(KessenManagePlugin plugin, Player viewer) {
        this.plugin = plugin;
        this.viewer = viewer;
    }

    /**
     * メニューを（再）描画して開く。
     */
    public final void open() {
        Inventory created = Bukkit.createInventory(this, size(), title());
        this.inventory = created;
        render(created);
        viewer.openInventory(created);
    }

    @Override
    public final Inventory getInventory() {
        return inventory;
    }

    protected abstract int size();

    protected abstract Component title();

    protected abstract void render(Inventory inventory);

    /**
     * メニュー上部のスロットがクリックされたときの処理。
     */
    public abstract void handleClick(int slot, Player player);

    protected static void fillEmpty(Inventory inventory) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, MenuIcons.filler());
        }
    }
}
