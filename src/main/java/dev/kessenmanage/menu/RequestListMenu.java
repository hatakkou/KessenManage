package dev.kessenmanage.menu;

import dev.kessenmanage.KessenManagePlugin;
import dev.kessenmanage.proposal.DuelProposal;
import dev.kessenmanage.proposal.ProposalText;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

/**
 * 自分が関わっている決闘の申請（届いた申請・自分が送った申請）の一覧。
 */
public final class RequestListMenu extends KessenMenu {
    private static final int PAGE_SIZE = 36;
    private static final int LIST_START = 9;
    private static final int LIST_END = 44;

    private int page;

    public RequestListMenu(KessenManagePlugin plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected int size() {
        return 54;
    }

    @Override
    protected Component title() {
        return Component.text("決闘の申請一覧", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD);
    }

    @Override
    protected void render(Inventory inventory) {
        fillEmpty(inventory);
        UUID viewerId = viewer.getUniqueId();
        List<DuelProposal> proposals = plugin.proposals().proposalsFor(viewerId);
        int pageCount = Math.max(1, (proposals.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        if (page >= pageCount) {
            page = pageCount - 1;
        }
        if (page < 0) {
            page = 0;
        }

        int incoming = plugin.proposals().pendingIncomingCount(viewerId);
        inventory.setItem(4, MenuIcons.button(
                Material.PAPER,
                Component.text("申請一覧 (" + proposals.size() + " 件)", NamedTextColor.GOLD),
                List.of(
                        Component.text("あなた宛ての承認待ち: " + incoming + " 件", NamedTextColor.YELLOW),
                        Component.text("申請をクリックすると詳細を確認できます。", NamedTextColor.GRAY),
                        Component.text("詳細画面から承認・拒否・辞退・取り下げができます。", NamedTextColor.GRAY)),
                false));
        inventory.setItem(8, MenuIcons.button(
                Material.BARRIER, Component.text("閉じる", NamedTextColor.RED), List.of(), false));

        if (proposals.isEmpty()) {
            inventory.setItem(22, MenuIcons.button(
                    Material.PAPER,
                    Component.text("申請はありません", NamedTextColor.GRAY),
                    List.of(
                            Component.text("「決闘の書」でプレイヤーを右クリックするか、", NamedTextColor.DARK_GRAY),
                            Component.text("メインメニューから対戦相手を選んで申請できます。", NamedTextColor.DARK_GRAY)),
                    false));
        } else {
            int startIndex = page * PAGE_SIZE;
            int endIndex = Math.min(startIndex + PAGE_SIZE, proposals.size());
            for (int index = startIndex; index < endIndex; index++) {
                DuelProposal proposal = proposals.get(index);
                int slot = LIST_START + (index - startIndex);
                boolean pendingForViewer = proposal.isParticipant(viewerId)
                        && !proposal.isAccepted(viewerId)
                        && !proposal.isProposer(viewerId);
                inventory.setItem(slot, buildEntryIcon(proposal, viewerId, pendingForViewer));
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
        inventory.setItem(48, MenuIcons.button(
                Material.ARROW,
                Component.text("メインメニューへ戻る", NamedTextColor.WHITE),
                List.of(),
                false));
    }

    private org.bukkit.inventory.ItemStack buildEntryIcon(
            DuelProposal proposal, UUID viewerId, boolean pendingForViewer) {
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("申請者: " + proposal.proposerName(), NamedTextColor.GRAY));
        for (String line : ProposalText.describeSides(proposal)) {
            lore.add(Component.text(line, NamedTextColor.GRAY));
        }
        if (proposal.isProposer(viewerId)) {
            lore.add(Component.text("あなたが申請者です", NamedTextColor.AQUA));
        } else if (proposal.isParticipant(viewerId)) {
            lore.add(Component.text(
                    proposal.isAccepted(viewerId) ? "あなた: 承認済み" : "あなた: 承認待ち（要対応）",
                    proposal.isAccepted(viewerId) ? NamedTextColor.GREEN : NamedTextColor.YELLOW));
        } else {
            lore.add(Component.text("あなたは参加者ではありません", NamedTextColor.GRAY));
        }
        if (proposal.options().fixedLoadout()) {
            lore.add(Component.text("装備: 固定（固定装備のみ）", NamedTextColor.LIGHT_PURPLE));
        }
        lore.add(Component.text("承認状況: " + proposal.acceptedCount() + " / " + proposal.participantCount(),
                NamedTextColor.GRAY));
        long remaining = proposal.remainingSeconds(
                System.currentTimeMillis(), plugin.settings().requestTimeoutSeconds());
        lore.add(Component.text("残り約 " + remaining + " 秒", NamedTextColor.DARK_GRAY));
        lore.add(Component.text("クリックで詳細を開く", NamedTextColor.GREEN));

        Component name = Component.text(
                "申請 " + ProposalText.modeLabel(proposal) + " [ID: " + proposal.code() + "]",
                NamedTextColor.GOLD);
        Player proposer = Bukkit.getPlayer(proposal.proposer());
        if (proposer != null) {
            return MenuIcons.playerHead(proposer, name, lore, pendingForViewer);
        }
        return MenuIcons.button(Material.PAPER, name, lore, pendingForViewer);
    }

    @Override
    public void handleClick(int slot, Player player) {
        UUID viewerId = viewer.getUniqueId();
        List<DuelProposal> proposals = plugin.proposals().proposalsFor(viewerId);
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
            case 48 -> {
                plugin.menus().openMain(player);
                return;
            }
            case 53 -> {
                int pageCount = Math.max(1, (proposals.size() + PAGE_SIZE - 1) / PAGE_SIZE);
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
        int index = page * PAGE_SIZE + (slot - LIST_START);
        if (index < 0 || index >= proposals.size()) {
            return;
        }
        plugin.menus().openRequestDetail(player, proposals.get(index).code());
    }
}
