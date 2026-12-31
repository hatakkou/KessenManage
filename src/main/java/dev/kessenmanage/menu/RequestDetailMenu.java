package dev.kessenmanage.menu;

import dev.kessenmanage.KessenManagePlugin;
import dev.kessenmanage.duel.ActionResult;
import dev.kessenmanage.proposal.DuelProposal;
import dev.kessenmanage.proposal.ProposalText;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

/**
 * 決闘の申請 1 件の詳細画面。承認・拒否・辞退・取り下げを行う。
 */
public final class RequestDetailMenu extends KessenMenu {
    private final String code;

    public RequestDetailMenu(KessenManagePlugin plugin, Player viewer, String code) {
        super(plugin, viewer);
        this.code = code;
    }

    @Override
    protected int size() {
        return 27;
    }

    @Override
    protected Component title() {
        return Component.text("申請の詳細", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD);
    }

    @Override
    protected void render(Inventory inventory) {
        fillEmpty(inventory);
        DuelProposal proposal = plugin.proposals().find(code);
        inventory.setItem(26, MenuIcons.button(
                Material.BARRIER, Component.text("閉じる", NamedTextColor.RED), List.of(), false));
        inventory.setItem(22, MenuIcons.button(
                Material.ARROW,
                Component.text("申請一覧へ戻る", NamedTextColor.WHITE),
                List.of(),
                false));

        if (proposal == null) {
            inventory.setItem(13, MenuIcons.button(
                    Material.PAPER,
                    Component.text("申請が見つかりません", NamedTextColor.RED),
                    List.of(
                            Component.text("期限切れ、取り下げ、または拒否された可能性があります。", NamedTextColor.GRAY),
                            Component.text("ID: " + code, NamedTextColor.DARK_GRAY)),
                    false));
            return;
        }

        UUID viewerId = viewer.getUniqueId();
        boolean proposer = proposal.isProposer(viewerId);
        boolean participant = proposal.isParticipant(viewerId);
        boolean accepted = proposal.isAccepted(viewerId);

        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("申請者: " + proposal.proposerName(), NamedTextColor.GRAY));
        lore.add(Component.text("形式: " + ProposalText.modeLabel(proposal), NamedTextColor.YELLOW));
        lore.add(Component.text("装備: " + ProposalText.equipmentLabel(proposal.options()),
                proposal.options().fixedLoadout() ? NamedTextColor.LIGHT_PURPLE : NamedTextColor.GRAY));
        for (String line : ProposalText.describeSides(proposal)) {
            lore.add(Component.text(line, NamedTextColor.WHITE));
        }
        lore.add(Component.empty());
        lore.add(Component.text("承認状況:", NamedTextColor.GOLD));
        for (UUID participantId : proposal.participants()) {
            boolean participantAccepted = proposal.isAccepted(participantId);
            lore.add(Component.text("  ・" + proposal.nameOf(participantId) + ": "
                            + (participantAccepted ? "承認済み" : "承認待ち"),
                    participantAccepted ? NamedTextColor.GREEN : NamedTextColor.YELLOW));
        }
        long remaining = proposal.remainingSeconds(
                System.currentTimeMillis(), plugin.settings().requestTimeoutSeconds());
        lore.add(Component.empty());
        lore.add(Component.text("残り約 " + remaining + " 秒", NamedTextColor.DARK_GRAY));

        inventory.setItem(13, MenuIcons.button(
                Material.PAPER,
                Component.text("決闘申請 [ID: " + proposal.code() + "]", NamedTextColor.GOLD),
                lore,
                true));

        if (proposer) {
            inventory.setItem(11, MenuIcons.button(
                    Material.LIME_CONCRETE,
                    Component.text(participant ? "あなたは申請者（承認済み）" : "あなたは申請者です", NamedTextColor.GREEN),
                    List.of(Component.text("参加者の承認を待っています。", NamedTextColor.GRAY)),
                    false));
            inventory.setItem(15, MenuIcons.button(
                    Material.YELLOW_CONCRETE,
                    Component.text("申請を取り下げる", NamedTextColor.YELLOW),
                    List.of(Component.text("この申請をキャンセルします。", NamedTextColor.GRAY)),
                    false));
            return;
        }

        if (!participant) {
            inventory.setItem(11, MenuIcons.button(
                    Material.GRAY_CONCRETE,
                    Component.text("あなたはこの申請の参加者ではありません", NamedTextColor.GRAY),
                    List.of(Component.text("承認・拒否はできません。", NamedTextColor.DARK_GRAY)),
                    false));
            inventory.setItem(15, MenuIcons.button(
                    Material.YELLOW_CONCRETE,
                    Component.text("申請を取り下げる", NamedTextColor.YELLOW),
                    List.of(Component.text("申請者のみが取り下げられます。", NamedTextColor.GRAY)),
                    false));
            return;
        }

        if (!accepted) {
            inventory.setItem(11, MenuIcons.button(
                    Material.LIME_CONCRETE,
                    Component.text("承認する", NamedTextColor.GREEN, TextDecoration.BOLD),
                    List.of(
                            Component.text("この申請を承認します。", NamedTextColor.GRAY),
                            Component.text("全員の承認が揃うと決闘が始まります。", NamedTextColor.GRAY)),
                    true));
            inventory.setItem(15, MenuIcons.button(
                    Material.RED_CONCRETE,
                    Component.text("拒否する", NamedTextColor.RED, TextDecoration.BOLD),
                    List.of(Component.text("この申請を拒否して取り消します。", NamedTextColor.GRAY)),
                    false));
        } else {
            inventory.setItem(11, MenuIcons.button(
                    Material.LIGHT_BLUE_CONCRETE,
                    Component.text("承認済み", NamedTextColor.AQUA),
                    List.of(Component.text("他の参加者の承認を待っています。", NamedTextColor.GRAY)),
                    false));
            inventory.setItem(15, MenuIcons.button(
                    Material.RED_CONCRETE,
                    Component.text("承認を辞退する", NamedTextColor.RED),
                    List.of(Component.text("この申請から抜けて申請を取り消します。", NamedTextColor.GRAY)),
                    false));
        }
    }

    @Override
    public void handleClick(int slot, Player player) {
        if (slot == 26) {
            player.closeInventory();
            return;
        }
        if (slot == 22) {
            plugin.menus().openRequestList(player);
            return;
        }
        DuelProposal proposal = plugin.proposals().find(code);
        if (proposal == null) {
            if (slot == 11 || slot == 15) {
                MenuUtil.send(player, "この申請はすでに終了しています。", NamedTextColor.YELLOW);
                open();
            }
            return;
        }

        UUID viewerId = player.getUniqueId();
        boolean proposer = proposal.isProposer(viewerId);
        boolean participant = proposal.isParticipant(viewerId);

        if (slot == 11) {
            if (proposer || !participant) {
                return;
            }
            if (proposal.isAccepted(viewerId)) {
                MenuUtil.send(player, "あなたはすでにこの申請を承認しています。", NamedTextColor.YELLOW);
                open();
                return;
            }
            ActionResult result = plugin.proposals().accept(code, player);
            MenuUtil.send(player, result.message(), result.success() ? NamedTextColor.GREEN : NamedTextColor.RED);
            if (result.duelStarted() || plugin.duels().isParticipant(viewerId)) {
                player.closeInventory();
            } else {
                open();
            }
            return;
        }

        if (slot == 15) {
            ActionResult result = proposer
                    ? plugin.proposals().withdraw(code, player)
                    : plugin.proposals().deny(code, player);
            MenuUtil.send(player, result.message(), result.success() ? NamedTextColor.GREEN : NamedTextColor.RED);
            if (plugin.proposals().find(code) == null) {
                plugin.menus().openRequestList(player);
            } else {
                open();
            }
        }
    }
}
