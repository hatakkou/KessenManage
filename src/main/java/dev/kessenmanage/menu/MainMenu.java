package dev.kessenmanage.menu;

import dev.kessenmanage.KessenManagePlugin;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

/**
 * 決闘メニューのトップ画面。
 */
public final class MainMenu extends KessenMenu {
    public MainMenu(KessenManagePlugin plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected int size() {
        return 27;
    }

    @Override
    protected Component title() {
        return Component.text("決闘メニュー", NamedTextColor.DARK_RED, TextDecoration.BOLD);
    }

    @Override
    protected void render(Inventory inventory) {
        fillEmpty(inventory);

        inventory.setItem(10, MenuIcons.button(
                Material.DIAMOND_SWORD,
                Component.text("1対1の決闘", NamedTextColor.GOLD),
                List.of(
                        Component.text("対戦相手を 1 人選んで申請します。", NamedTextColor.GRAY),
                        Component.text("相手が承認すると決闘が始まります。", NamedTextColor.GRAY)),
                false));

        inventory.setItem(12, MenuIcons.button(
                Material.NETHER_STAR,
                Component.text("チーム戦", NamedTextColor.AQUA),
                List.of(
                        Component.text("最大 " + plugin.settings().maxTeams() + " チームに分かれて戦います。", NamedTextColor.GRAY),
                        Component.text("プレイヤーを各チームに振り分けて申請します。", NamedTextColor.GRAY)),
                false));

        inventory.setItem(14, MenuIcons.button(
                Material.GOLDEN_APPLE,
                Component.text("バトルロイヤル（全員敵）", NamedTextColor.RED),
                List.of(
                        Component.text("3 人以上を選んで全員同時に戦います。", NamedTextColor.GRAY),
                        Component.text("最後まで生き残ったプレイヤーの勝利です。", NamedTextColor.GRAY)),
                false));

        int incoming = plugin.proposals().pendingIncomingCount(viewer.getUniqueId());
        List<Component> requestLore = new ArrayList<>();
        requestLore.add(Component.text("あなた宛ての承認待ち: " + incoming + " 件", NamedTextColor.YELLOW));
        requestLore.add(Component.text("届いた申請や自分の申請を確認・承認・拒否します。", NamedTextColor.GRAY));
        requestLore.add(Component.text("クリックで申請一覧を開く", NamedTextColor.GREEN));
        inventory.setItem(16, MenuIcons.button(
                Material.PAPER,
                Component.text("決闘の申請一覧", NamedTextColor.LIGHT_PURPLE),
                requestLore,
                incoming > 0));

        List<Component> statusLore = new ArrayList<>();
        List<String> statusLines = plugin.duels().statusLines();
        int limit = Math.min(statusLines.size(), 10);
        for (int index = 0; index < limit; index++) {
            statusLore.add(Component.text(statusLines.get(index), NamedTextColor.GRAY));
        }
        if (statusLines.size() > limit) {
            statusLore.add(Component.text("…ほか " + (statusLines.size() - limit) + " 行", NamedTextColor.DARK_GRAY));
        }
        statusLore.add(Component.text("クリックで最新の状況に更新", NamedTextColor.GREEN));
        inventory.setItem(22, MenuIcons.button(
                Material.COMPASS,
                Component.text("現在の決闘状況", NamedTextColor.YELLOW),
                statusLore,
                plugin.duels().hasSession()));

        inventory.setItem(26, MenuIcons.button(
                Material.BARRIER,
                Component.text("閉じる", NamedTextColor.RED),
                List.of(Component.text("メニューを閉じます。", NamedTextColor.GRAY)),
                false));
    }

    @Override
    public void handleClick(int slot, Player player) {
        switch (slot) {
            case 10 -> plugin.menus().openPlayerSelect(player, PlayerSelectMenu.Mode.SINGLE);
            case 12 -> plugin.menus().openTeamBuilder(player);
            case 14 -> plugin.menus().openPlayerSelect(player, PlayerSelectMenu.Mode.FFA);
            case 16 -> plugin.menus().openRequestList(player);
            case 22 -> open();
            case 26 -> player.closeInventory();
            default -> {
            }
        }
    }
}
