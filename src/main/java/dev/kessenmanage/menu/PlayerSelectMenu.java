package dev.kessenmanage.menu;

import dev.kessenmanage.KessenManagePlugin;
import dev.kessenmanage.duel.ActionResult;
import dev.kessenmanage.duel.DuelMode;
import dev.kessenmanage.duel.DuelSide;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

/**
 * 対戦相手を選ぶメニュー。1対1（1 人選択）とバトルロイヤル（複数選択）に対応する。
 */
public final class PlayerSelectMenu extends KessenMenu {
    public enum Mode {
        SINGLE,
        FFA
    }

    private static final int PAGE_SIZE = 36;
    private static final int LIST_START = 9;
    private static final int LIST_END = 44;

    private final Mode mode;
    private final Set<UUID> selected = new LinkedHashSet<>();
    private int page;

    public PlayerSelectMenu(KessenManagePlugin plugin, Player viewer, Mode mode) {
        super(plugin, viewer);
        this.mode = mode;
    }

    @Override
    protected int size() {
        return 54;
    }

    @Override
    protected Component title() {
        return Component.text(
                mode == Mode.SINGLE ? "1対1の相手を選択" : "バトルロイヤル参加者を選択",
                NamedTextColor.DARK_RED,
                TextDecoration.BOLD);
    }

    @Override
    protected void render(Inventory inventory) {
        fillEmpty(inventory);
        List<Player> candidates = MenuUtil.onlinePlayersExcluding(viewer.getUniqueId());
        int pageCount = pageCount(candidates.size());
        if (page >= pageCount) {
            page = pageCount - 1;
        }
        if (page < 0) {
            page = 0;
        }

        inventory.setItem(4, MenuIcons.button(
                Material.PAPER,
                Component.text(mode == Mode.SINGLE ? "1対1の決闘" : "バトルロイヤル", NamedTextColor.GOLD),
                buildInfoLore(candidates),
                false));
        inventory.setItem(8, MenuIcons.button(
                Material.BARRIER,
                Component.text("閉じる", NamedTextColor.RED),
                List.of(),
                false));

        if (candidates.isEmpty()) {
            inventory.setItem(22, MenuIcons.button(
                    Material.PAPER,
                    Component.text("選択できるプレイヤーがいません", NamedTextColor.GRAY),
                    List.of(Component.text("他のプレイヤーが参加すると選べるようになります。", NamedTextColor.DARK_GRAY)),
                    false));
        } else {
            int startIndex = page * PAGE_SIZE;
            int endIndex = Math.min(startIndex + PAGE_SIZE, candidates.size());
            for (int index = startIndex; index < endIndex; index++) {
                Player candidate = candidates.get(index);
                boolean isSelected = selected.contains(candidate.getUniqueId());
                int slot = LIST_START + (index - startIndex);
                List<Component> lore = new ArrayList<>();
                if (isSelected) {
                    lore.add(Component.text("選択中（クリックで解除）", NamedTextColor.GREEN));
                } else if (mode == Mode.SINGLE) {
                    lore.add(Component.text("クリックで対戦相手に選択", NamedTextColor.GRAY));
                } else {
                    lore.add(Component.text("クリックで選択に追加", NamedTextColor.GRAY));
                }
                inventory.setItem(slot, MenuIcons.playerHead(
                        candidate,
                        Component.text(candidate.getName(), isSelected ? NamedTextColor.GREEN : NamedTextColor.WHITE),
                        lore,
                        isSelected));
            }
        }

        renderPageControls(inventory, page, pageCount);

        inventory.setItem(46, MenuIcons.button(
                Material.PAPER,
                Component.text("選択数をクリア", NamedTextColor.YELLOW),
                List.of(Component.text("選択中のプレイヤーをすべて解除します。", NamedTextColor.GRAY)),
                false));
        inventory.setItem(47, MenuIcons.button(
                Material.ARROW,
                Component.text("メインメニューへ戻る", NamedTextColor.WHITE),
                List.of(),
                false));

        boolean canSend = canSend();
        boolean fixedLoadout = plugin.menus().fixedLoadoutEnabled(viewer.getUniqueId());
        inventory.setItem(50, MenuIcons.button(
                canSend ? Material.LIME_CONCRETE : Material.GRAY_CONCRETE,
                Component.text("申請する", canSend ? NamedTextColor.GREEN : NamedTextColor.GRAY),
                canSend
                        ? List.of(
                                Component.text("選択した相手に決闘を申請します。", NamedTextColor.GRAY),
                                Component.text("相手が承認すると決闘が始まります。", NamedTextColor.GRAY),
                                Component.text("装備固定: " + (fixedLoadout ? "有効" : "無効"),
                                        fixedLoadout ? NamedTextColor.GREEN : NamedTextColor.GRAY))
                        : List.of(Component.text(
                                mode == Mode.SINGLE ? "対戦相手を 1 人選んでください。" : "対戦相手を 1 人以上選んでください。",
                                NamedTextColor.GRAY)),
                canSend));
    }

    private List<Component> buildInfoLore(List<Player> candidates) {
        List<Component> lore = new ArrayList<>();
        if (mode == Mode.SINGLE) {
            lore.add(Component.text("対戦相手を 1 人選んで「申請する」を押してください。", NamedTextColor.GRAY));
            lore.add(Component.text("自分は自動的に参加者になります。", NamedTextColor.GRAY));
        } else {
            lore.add(Component.text("対戦相手を 1 人以上選んで「申請する」を押してください。", NamedTextColor.GRAY));
            lore.add(Component.text("自分も含めた全員がそれぞれ敵として戦います。", NamedTextColor.GRAY));
            lore.add(Component.text("3 人以上選ぶと本格的なバトルロイヤルになります。", NamedTextColor.GRAY));
        }
        boolean fixedLoadout = plugin.menus().fixedLoadoutEnabled(viewer.getUniqueId());
        lore.add(Component.text("装備固定: " + (fixedLoadout ? "有効（固定装備のみ）" : "無効"),
                fixedLoadout ? NamedTextColor.GREEN : NamedTextColor.GRAY));
        if (selected.isEmpty()) {
            lore.add(Component.text("選択中: なし", NamedTextColor.YELLOW));
        } else {
            lore.add(Component.text("選択中: " + MenuUtil.namesOf(selected), NamedTextColor.YELLOW));
        }
        lore.add(Component.text("候補: " + candidates.size() + " 人", NamedTextColor.DARK_GRAY));
        return lore;
    }

    private void renderPageControls(Inventory inventory, int currentPage, int totalPages) {
        if (currentPage > 0) {
            inventory.setItem(45, MenuIcons.button(
                    Material.ARROW, Component.text("前のページ", NamedTextColor.WHITE), List.of(), false));
        }
        inventory.setItem(49, MenuIcons.button(
                Material.PAPER,
                Component.text("ページ " + (currentPage + 1) + " / " + totalPages, NamedTextColor.WHITE),
                List.of(),
                false));
        if (currentPage + 1 < totalPages) {
            inventory.setItem(53, MenuIcons.button(
                    Material.ARROW, Component.text("次のページ", NamedTextColor.WHITE), List.of(), false));
        }
    }

    private boolean canSend() {
        if (mode == Mode.SINGLE) {
            return selected.size() == 1;
        }
        return !selected.isEmpty();
    }

    private static int pageCount(int itemCount) {
        return Math.max(1, (itemCount + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    @Override
    public void handleClick(int slot, Player player) {
        switch (slot) {
            case 8 -> {
                player.closeInventory();
                return;
            }
            case 45 -> {
                if (page > 0) {
                    page--;
                    open();
                }
                return;
            }
            case 46 -> {
                selected.clear();
                open();
                return;
            }
            case 47 -> {
                plugin.menus().openMain(player);
                return;
            }
            case 50 -> {
                sendProposal(player);
                return;
            }
            case 53 -> {
                int pageCount = pageCount(MenuUtil.onlinePlayersExcluding(viewer.getUniqueId()).size());
                if (page + 1 < pageCount) {
                    page++;
                    open();
                }
                return;
            }
            default -> {
            }
        }
        if (slot < LIST_START || slot > LIST_END) {
            return;
        }
        List<Player> candidates = MenuUtil.onlinePlayersExcluding(viewer.getUniqueId());
        int index = page * PAGE_SIZE + (slot - LIST_START);
        if (index < 0 || index >= candidates.size()) {
            return;
        }
        UUID targetId = candidates.get(index).getUniqueId();
        if (mode == Mode.SINGLE) {
            if (selected.contains(targetId)) {
                selected.remove(targetId);
            } else {
                selected.clear();
                selected.add(targetId);
            }
        } else if (!selected.remove(targetId)) {
            selected.add(targetId);
        }
        open();
    }

    private void sendProposal(Player player) {
        if (!canSend()) {
            MenuUtil.send(player, "対戦相手を選択してください。", NamedTextColor.RED);
            return;
        }
        List<Player> targets = MenuUtil.onlinePlayersByIds(selected);
        if (targets.size() != selected.size()) {
            MenuUtil.send(player, "選択したプレイヤーがオフラインになりました。選び直してください。", NamedTextColor.RED);
            selected.removeIf(id -> plugin.getServer().getPlayer(id) == null);
            open();
            return;
        }

        List<DuelSide> sides = new ArrayList<>(targets.size() + 1);
        sides.add(DuelSide.of(player.getName(), player.getUniqueId()));
        for (Player target : targets) {
            sides.add(DuelSide.of(target.getName(), target.getUniqueId()));
        }
        ActionResult result = plugin.proposals().submit(
                DuelMode.FFA, sides, player, plugin.menus().optionsFor(player.getUniqueId()));
        if (result.success()) {
            MenuUtil.send(player, result.message(), NamedTextColor.GREEN);
            player.closeInventory();
        } else {
            MenuUtil.send(player, result.message(), NamedTextColor.RED);
        }
    }
}
