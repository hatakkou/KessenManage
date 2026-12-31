package dev.kessenmanage.menu;

import dev.kessenmanage.KessenManagePlugin;
import dev.kessenmanage.config.KessenSettings;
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
 * チーム戦のメンバーを振り分けるメニュー。
 * 上部のタブで編集中のチームを切り替え、プレイヤーの頭をクリックして追加・解除する。
 */
public final class TeamBuilderMenu extends KessenMenu {
    private static final int PAGE_SIZE = 36;
    private static final int LIST_START = 9;
    private static final int LIST_END = 44;

    private static final Material[] TEAM_ICONS = {
            Material.RED_CONCRETE,
            Material.LIGHT_BLUE_CONCRETE,
            Material.GREEN_CONCRETE,
            Material.YELLOW_CONCRETE
    };
    private static final NamedTextColor[] TEAM_COLORS = {
            NamedTextColor.RED,
            NamedTextColor.AQUA,
            NamedTextColor.GREEN,
            NamedTextColor.YELLOW
    };

    private final List<Set<UUID>> teams = new ArrayList<>();
    private int activeTeam;
    private int page;

    public TeamBuilderMenu(KessenManagePlugin plugin, Player viewer) {
        super(plugin, viewer);
        int teamCount = plugin.settings().maxTeams();
        for (int index = 0; index < teamCount; index++) {
            teams.add(new LinkedHashSet<>());
        }
    }

    @Override
    protected int size() {
        return 54;
    }

    @Override
    protected Component title() {
        return Component.text("チーム戦の編成", NamedTextColor.DARK_AQUA, TextDecoration.BOLD);
    }

    @Override
    protected void render(Inventory inventory) {
        fillEmpty(inventory);
        KessenSettings settings = plugin.settings();
        List<String> teamNames = settings.teamNames();
        int teamCount = teams.size();

        for (int teamIndex = 0; teamIndex < teamCount; teamIndex++) {
            boolean active = teamIndex == activeTeam;
            List<Component> lore = new ArrayList<>();
            if (!teams.get(teamIndex).isEmpty()) {
                lore.add(Component.text(MenuUtil.namesOf(teams.get(teamIndex)), NamedTextColor.WHITE));
            } else {
                lore.add(Component.text("メンバーがいません", NamedTextColor.GRAY));
            }
            lore.add(Component.text(active ? "▶ 編集中のチーム" : "クリックでこのチームを編集",
                    active ? NamedTextColor.GREEN : NamedTextColor.GRAY));
            inventory.setItem(teamIndex, MenuIcons.button(
                    teamIcon(teamIndex),
                    Component.text(teamNames.get(teamIndex), teamColor(teamIndex)),
                    lore,
                    active));
        }

        List<Component> infoLore = new ArrayList<>();
        infoLore.add(Component.text("編集中: " + teamNames.get(activeTeam), teamColor(activeTeam)));
        infoLore.add(Component.text("プレイヤーの頭をクリックすると、編集中のチームに追加されます。", NamedTextColor.GRAY));
        infoLore.add(Component.text("編集中のチームのプレイヤーをもう一度クリックすると解除されます。", NamedTextColor.GRAY));
        infoLore.add(Component.text("2 チーム以上にメンバーを入れて「申請する」を押してください。", NamedTextColor.GRAY));
        for (int teamIndex = 0; teamIndex < teamCount; teamIndex++) {
            Set<UUID> members = teams.get(teamIndex);
            String memberText = members.isEmpty() ? "なし" : MenuUtil.namesOf(members);
            infoLore.add(Component.text("・" + teamNames.get(teamIndex) + ": " + memberText, teamColor(teamIndex)));
        }
        boolean fixedLoadout = plugin.menus().fixedLoadoutEnabled(viewer.getUniqueId());
        infoLore.add(Component.text("装備固定: " + (fixedLoadout ? "有効（固定装備のみ）" : "無効"),
                fixedLoadout ? NamedTextColor.GREEN : NamedTextColor.GRAY));
        inventory.setItem(4, MenuIcons.button(
                Material.PAPER,
                Component.text("チーム戦 (" + teamCount + " チーム)", NamedTextColor.GOLD),
                infoLore,
                false));
        inventory.setItem(8, MenuIcons.button(
                Material.BARRIER, Component.text("閉じる", NamedTextColor.RED), List.of(), false));

        List<Player> candidates = MenuUtil.onlinePlayers();
        int pageCount = pageCount(candidates.size());
        if (page >= pageCount) {
            page = pageCount - 1;
        }
        if (page < 0) {
            page = 0;
        }

        if (candidates.isEmpty()) {
            inventory.setItem(22, MenuIcons.button(
                    Material.PAPER,
                    Component.text("プレイヤーがいません", NamedTextColor.GRAY),
                    List.of(),
                    false));
        } else {
            int startIndex = page * PAGE_SIZE;
            int endIndex = Math.min(startIndex + PAGE_SIZE, candidates.size());
            for (int index = startIndex; index < endIndex; index++) {
                Player candidate = candidates.get(index);
                int assignedTeam = teamOf(candidate.getUniqueId());
                List<Component> lore = new ArrayList<>();
                if (assignedTeam >= 0) {
                    lore.add(Component.text("所属: " + teamNames.get(assignedTeam), teamColor(assignedTeam)));
                    if (assignedTeam == activeTeam) {
                        lore.add(Component.text("クリックで「" + teamNames.get(activeTeam) + "」から解除", NamedTextColor.GRAY));
                    } else {
                        lore.add(Component.text("クリックで「" + teamNames.get(activeTeam) + "」へ移動", NamedTextColor.GRAY));
                    }
                } else {
                    lore.add(Component.text("所属: 未所属", NamedTextColor.GRAY));
                    lore.add(Component.text("クリックで「" + teamNames.get(activeTeam) + "」に追加", NamedTextColor.GRAY));
                }
                NamedTextColor nameColor = assignedTeam >= 0 ? teamColor(assignedTeam) : NamedTextColor.WHITE;
                int slot = LIST_START + (index - startIndex);
                inventory.setItem(slot, MenuIcons.playerHead(
                        candidate,
                        Component.text(candidate.getName(), nameColor),
                        lore,
                        assignedTeam == activeTeam));
            }
        }

        if (page > 0) {
            inventory.setItem(45, MenuIcons.button(
                    Material.ARROW, Component.text("前のページ", NamedTextColor.WHITE), List.of(), false));
        }
        inventory.setItem(49, MenuIcons.button(
                Material.PAPER,
                Component.text("ページ " + (page + 1) + " / " + pageCount, NamedTextColor.WHITE),
                List.of(),
                false));
        if (page + 1 < pageCount) {
            inventory.setItem(53, MenuIcons.button(
                    Material.ARROW, Component.text("次のページ", NamedTextColor.WHITE), List.of(), false));
        }

        inventory.setItem(46, MenuIcons.button(
                Material.RED_DYE,
                Component.text("編集中のチームを空にする", NamedTextColor.YELLOW),
                List.of(Component.text("「" + teamNames.get(activeTeam) + "」のメンバーを全員外します。", NamedTextColor.GRAY)),
                false));
        inventory.setItem(47, MenuIcons.button(
                Material.REDSTONE,
                Component.text("すべてのチームを空にする", NamedTextColor.RED),
                List.of(Component.text("全チームのメンバーをリセットします。", NamedTextColor.GRAY)),
                false));
        inventory.setItem(48, MenuIcons.button(
                Material.ARROW,
                Component.text("メインメニューへ戻る", NamedTextColor.WHITE),
                List.of(),
                false));

        boolean ready = readyTeamCount() >= 2;
        List<Component> sendLore = new ArrayList<>();
        if (ready) {
            sendLore.add(Component.text("編成したチームでチーム戦を申請します。", NamedTextColor.GRAY));
            sendLore.add(Component.text("各チームのメンバー全員の承認で決闘が始まります。", NamedTextColor.GRAY));
            sendLore.add(Component.text("装備固定: " + (fixedLoadout ? "有効" : "無効"),
                    fixedLoadout ? NamedTextColor.GREEN : NamedTextColor.GRAY));
        } else {
            sendLore.add(Component.text("2 チーム以上にメンバーを入れてください。", NamedTextColor.GRAY));
            sendLore.add(Component.text("現在メンバーがいるチーム: " + readyTeamCount() + " / " + teamCount, NamedTextColor.DARK_GRAY));
        }
        inventory.setItem(50, MenuIcons.button(
                ready ? Material.LIME_CONCRETE : Material.GRAY_CONCRETE,
                Component.text("チーム戦を申請する", ready ? NamedTextColor.GREEN : NamedTextColor.GRAY),
                sendLore,
                ready));
    }

    private int readyTeamCount() {
        int count = 0;
        for (Set<UUID> team : teams) {
            if (!team.isEmpty()) {
                count++;
            }
        }
        return count;
    }

    private int teamOf(UUID playerId) {
        for (int index = 0; index < teams.size(); index++) {
            if (teams.get(index).contains(playerId)) {
                return index;
            }
        }
        return -1;
    }

    private static Material teamIcon(int teamIndex) {
        return teamIndex >= 0 && teamIndex < TEAM_ICONS.length ? TEAM_ICONS[teamIndex] : Material.WHITE_CONCRETE;
    }

    private static NamedTextColor teamColor(int teamIndex) {
        return teamIndex >= 0 && teamIndex < TEAM_COLORS.length ? TEAM_COLORS[teamIndex] : NamedTextColor.WHITE;
    }

    private static int pageCount(int itemCount) {
        return Math.max(1, (itemCount + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    @Override
    public void handleClick(int slot, Player player) {
        if (slot >= 0 && slot < teams.size()) {
            activeTeam = slot;
            open();
            return;
        }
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
                teams.get(activeTeam).clear();
                open();
                return;
            }
            case 47 -> {
                for (Set<UUID> team : teams) {
                    team.clear();
                }
                open();
                return;
            }
            case 48 -> {
                plugin.menus().openMain(player);
                return;
            }
            case 50 -> {
                sendProposal(player);
                return;
            }
            case 53 -> {
                int pageCount = pageCount(MenuUtil.onlinePlayers().size());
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
        List<Player> candidates = MenuUtil.onlinePlayers();
        int index = page * PAGE_SIZE + (slot - LIST_START);
        if (index < 0 || index >= candidates.size()) {
            return;
        }
        UUID targetId = candidates.get(index).getUniqueId();
        Set<UUID> activeMembers = teams.get(activeTeam);
        if (!activeMembers.remove(targetId)) {
            for (Set<UUID> team : teams) {
                team.remove(targetId);
            }
            activeMembers.add(targetId);
        }
        open();
    }

    private void sendProposal(Player player) {
        int readyTeams = readyTeamCount();
        if (readyTeams < 2) {
            MenuUtil.send(player, "チーム戦を申請するには、2 チーム以上にメンバーを入れてください。", NamedTextColor.RED);
            return;
        }
        List<String> teamNames = plugin.settings().teamNames();
        List<DuelSide> sides = new ArrayList<>(readyTeams);
        for (int teamIndex = 0; teamIndex < teams.size(); teamIndex++) {
            Set<UUID> members = teams.get(teamIndex);
            if (members.isEmpty()) {
                continue;
            }
            List<UUID> onlineMembers = new ArrayList<>();
            List<String> missingNames = new ArrayList<>();
            for (UUID memberId : members) {
                Player member = plugin.getServer().getPlayer(memberId);
                if (member == null) {
                    missingNames.add(memberId.toString());
                } else {
                    onlineMembers.add(memberId);
                }
            }
            if (!missingNames.isEmpty()) {
                MenuUtil.send(player, "チーム「" + teamNames.get(teamIndex)
                        + "」にオフラインのプレイヤーが含まれています。メンバーを選び直してください。", NamedTextColor.RED);
                return;
            }
            sides.add(new DuelSide(teamNames.get(teamIndex), onlineMembers));
        }

        ActionResult result = plugin.proposals().submit(
                DuelMode.TEAM, sides, player, plugin.menus().optionsFor(player.getUniqueId()));
        if (result.success()) {
            MenuUtil.send(player, result.message(), NamedTextColor.GREEN);
            player.closeInventory();
        } else {
            MenuUtil.send(player, result.message(), NamedTextColor.RED);
        }
    }
}
