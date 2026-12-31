package dev.kessenmanage.proposal;

import dev.kessenmanage.KessenManagePlugin;
import dev.kessenmanage.config.KessenSettings;
import dev.kessenmanage.duel.ActionResult;
import dev.kessenmanage.duel.DuelMode;
import dev.kessenmanage.duel.DuelOptions;
import dev.kessenmanage.duel.DuelSide;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * 決闘の申請（参加者全員の承認で決闘を開始する仕組み）を管理する。
 */
public final class ProposalManager {
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 6;
    private static final Sound NOTIFY_SOUND = Sound.sound(
            Key.key("minecraft:entity.experience_orb.pickup"), Sound.Source.MASTER, 0.8f, 1.4f);

    private final KessenManagePlugin plugin;
    private final Map<String, DuelProposal> proposals = new LinkedHashMap<>();
    private final Random random = new SecureRandom();
    private ScheduledTask expiryTask;

    public ProposalManager(KessenManagePlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * 新しい決闘の申請を作成し、承認待ちの参加者に通知する。
     */
    public ActionResult submit(DuelMode mode, List<DuelSide> sides, Player proposer, DuelOptions options) {
        if (plugin.duels().hasSession()) {
            return ActionResult.fail("現在別の決闘が行われているため、申請できません。");
        }
        if (mode == null || sides == null || sides.size() < 2) {
            return ActionResult.fail("申請するには少なくとも 2 人（チーム戦では 2 チーム）の参加者が必要です。");
        }
        DuelOptions effectiveOptions = options == null ? DuelOptions.defaults() : options;
        if (effectiveOptions.fixedLoadout() && !plugin.loadout().hasItems()) {
            return ActionResult.fail("固定装備が設定されていないため申請できません。");
        }

        KessenSettings settings = plugin.settings();
        if (mode == DuelMode.TEAM && sides.size() > settings.maxTeams()) {
            return ActionResult.fail("チームは最大 " + settings.maxTeams() + " チームまでです。");
        }

        List<DuelSide> normalizedSides = new ArrayList<>(sides.size());
        Map<UUID, String> names = new LinkedHashMap<>();
        Set<UUID> seen = new HashSet<>();
        for (int sideIndex = 0; sideIndex < sides.size(); sideIndex++) {
            DuelSide side = sides.get(sideIndex);
            if (side == null || side.members().isEmpty()) {
                return ActionResult.fail("メンバーが設定されていない陣営があります。");
            }
            if (mode == DuelMode.FFA && side.members().size() != 1) {
                return ActionResult.fail("1対1・バトルロイヤルでは各陣営は 1 人である必要があります。");
            }
            List<UUID> members = new ArrayList<>(side.members().size());
            String sideName = side.name();
            for (UUID member : side.members()) {
                if (member == null) {
                    return ActionResult.fail("参加者に不正なプレイヤーが含まれています。");
                }
                Player player = Bukkit.getPlayer(member);
                if (player == null) {
                    return ActionResult.fail("参加者にオフラインのプレイヤーが含まれています。");
                }
                if (!seen.add(member)) {
                    return ActionResult.fail("同じプレイヤーを複数回指定することはできません: " + player.getName());
                }
                members.add(member);
                names.put(member, player.getName());
                if (mode == DuelMode.FFA) {
                    sideName = player.getName();
                }
            }
            if (mode == DuelMode.TEAM && sideName.isBlank()) {
                sideName = settings.teamNames().get(sideIndex % settings.teamNames().size());
            }
            normalizedSides.add(new DuelSide(sideName, members));
        }

        UUID proposerId = proposer.getUniqueId();
        if (!names.containsKey(proposerId) && !proposer.hasPermission("kessen.start")) {
            return ActionResult.fail("申請するには自分も決闘に参加してください。");
        }

        Set<UUID> accepted = new LinkedHashSet<>();
        if (names.containsKey(proposerId)) {
            accepted.add(proposerId);
        }

        String code = generateCode();
        DuelProposal proposal = new DuelProposal(
                code,
                mode,
                normalizedSides,
                names,
                proposerId,
                proposer.getName(),
                accepted,
                System.currentTimeMillis(),
                effectiveOptions);
        proposals.put(code, proposal);
        ensureExpiryTask();

        for (UUID pendingId : proposal.pendingParticipants()) {
            Player pending = Bukkit.getPlayer(pendingId);
            if (pending != null) {
                pending.sendMessage(buildNotification(proposal));
                pending.playSound(NOTIFY_SOUND);
            }
        }
        return ActionResult.ok("決闘の申請を送信しました（ID: " + code + "）。参加者の承認を待っています。");
    }

    /**
     * 申請を承認する。全員の承認が揃ったら決闘を開始する。
     */
    public ActionResult accept(String rawCode, Player player) {
        DuelProposal proposal = find(rawCode);
        if (proposal == null) {
            return ActionResult.fail("そのIDの申請は見つかりませんでした。");
        }
        UUID playerId = player.getUniqueId();
        if (!proposal.isParticipant(playerId)) {
            return ActionResult.fail("この申請の対象者ではありません。");
        }
        if (proposal.isAccepted(playerId)) {
            return ActionResult.fail("あなたは既にこの申請を承認しています。");
        }
        if (!proposal.accept(playerId)) {
            return ActionResult.fail("この申請を承認できませんでした。");
        }

        int acceptedCount = proposal.acceptedCount();
        int total = proposal.participantCount();
        UUID proposerId = proposal.proposer();
        if (!proposerId.equals(playerId)) {
            Player proposer = Bukkit.getPlayer(proposerId);
            if (proposer != null) {
                proposer.sendMessage(Component.text(
                        player.getName() + " が申請を承認しました (" + acceptedCount + "/" + total + ")",
                        NamedTextColor.GRAY));
            }
        }

        if (!proposal.isFullyAccepted()) {
            return ActionResult.ok("申請を承認しました。他の参加者の承認を待っています ("
                    + acceptedCount + "/" + total + ")。");
        }

        proposals.remove(proposal.code());

        for (UUID participant : proposal.participants()) {
            if (Bukkit.getPlayer(participant) == null) {
                sendToInvolved(
                        proposal,
                        cancelMessage(proposal, "参加者がオフラインになった"),
                        playerId);
                return ActionResult.fail("参加者がオフラインになったため、申請を取り消しました。");
            }
        }

        sendToInvolved(
                proposal,
                Component.text("全員の承認が完了しました。決闘を開始します！", NamedTextColor.GREEN),
                playerId);
        ActionResult startResult = plugin.duels().startDuel(
                proposal.mode(), proposal.sides(), proposal.options());
        if (!startResult.success()) {
            sendToInvolved(
                    proposal,
                    Component.text("決闘を開始できませんでした: " + startResult.message(), NamedTextColor.RED),
                    playerId);
            return ActionResult.fail(startResult.message());
        }
        return ActionResult.started("申請を承認しました。全員の承認が完了したため、決闘を開始します！");
    }

    /**
     * 申請を拒否する（承認済みの場合は辞退、申請者の場合は取り下げと同じ）。
     */
    public ActionResult deny(String rawCode, Player player) {
        DuelProposal proposal = find(rawCode);
        if (proposal == null) {
            return ActionResult.fail("そのIDの申請は見つかりませんでした。");
        }
        UUID playerId = player.getUniqueId();
        if (!proposal.isInvolved(playerId)) {
            return ActionResult.fail("この申請の関係者ではありません。");
        }
        if (proposal.isProposer(playerId)) {
            return withdraw(rawCode, player);
        }

        boolean wasAccepted = proposal.isAccepted(playerId);
        proposals.remove(proposal.code());
        String action = wasAccepted ? "辞退した" : "拒否した";
        sendToInvolved(
                proposal,
                Component.text(player.getName() + " が申請を" + action + "ため、申請 (ID: "
                        + proposal.code() + ") は取り消されました。", NamedTextColor.YELLOW),
                playerId);
        return ActionResult.ok(wasAccepted ? "申請を辞退しました。" : "申請を拒否しました。");
    }

    /**
     * 申請者が申請を取り下げる。
     */
    public ActionResult withdraw(String rawCode, Player player) {
        DuelProposal proposal = find(rawCode);
        if (proposal == null) {
            return ActionResult.fail("そのIDの申請は見つかりませんでした。");
        }
        UUID playerId = player.getUniqueId();
        if (!proposal.isProposer(playerId)) {
            return ActionResult.fail("申請者のみが取り下げることができます。");
        }
        proposals.remove(proposal.code());
        sendToInvolved(
                proposal,
                Component.text("申請者 " + player.getName() + " が申請 (ID: " + proposal.code()
                        + ") を取り下げました。", NamedTextColor.YELLOW),
                playerId);
        return ActionResult.ok("申請を取り下げました。");
    }

    /**
     * 指定したプレイヤーが関わっている申請をすべて取り消す。
     *
     * @param playerIds 対象プレイヤー
     * @param reason    「〜ため取り消されました」の「〜」部分（例: 他の決闘が開始された）
     */
    public void cancelInvolving(Collection<UUID> playerIds, String reason) {
        if (playerIds == null || playerIds.isEmpty() || proposals.isEmpty()) {
            return;
        }
        for (DuelProposal proposal : new ArrayList<>(proposals.values())) {
            if (proposal.involves(playerIds)) {
                proposals.remove(proposal.code());
                sendToInvolved(proposal, cancelMessage(proposal, reason), null);
            }
        }
    }

    /**
     * 期限切れの申請を取り消す。
     */
    public void expire(long nowMillis) {
        if (proposals.isEmpty()) {
            return;
        }
        int timeoutSeconds = plugin.settings().requestTimeoutSeconds();
        for (DuelProposal proposal : new ArrayList<>(proposals.values())) {
            if (proposal.remainingSeconds(nowMillis, timeoutSeconds) <= 0L) {
                proposals.remove(proposal.code());
                sendToInvolved(proposal, cancelMessage(proposal, "期限切れになった"), null);
            }
        }
    }

    /**
     * プレイヤーが退出したとき、そのプレイヤーが関わっている申請を取り消す。
     */
    public void handleQuit(Player player) {
        if (proposals.isEmpty()) {
            return;
        }
        UUID playerId = player.getUniqueId();
        for (DuelProposal proposal : new ArrayList<>(proposals.values())) {
            if (proposal.isInvolved(playerId)) {
                proposals.remove(proposal.code());
                sendToInvolved(
                        proposal,
                        Component.text(player.getName() + " が退出したため、決闘の申請 (ID: "
                                + proposal.code() + ") は取り消されました。", NamedTextColor.YELLOW),
                        playerId);
            }
        }
    }

    /**
     * プラグイン無効化時に通知なしで申請を破棄する。
     */
    public void clear() {
        proposals.clear();
        if (expiryTask != null) {
            expiryTask.cancel();
            expiryTask = null;
        }
    }

    /**
     * 申請の期限切れを確認する定期タスクを、最初の申請時に開始する。
     * （onEnable 中はプラグインがまだ有効扱いになっていないため、申請時に遅延して開始する）
     */
    private void ensureExpiryTask() {
        if (expiryTask != null && !expiryTask.isCancelled()) {
            return;
        }
        expiryTask = plugin.getServer().getGlobalRegionScheduler().runAtFixedRate(
                plugin,
                task -> expire(System.currentTimeMillis()),
                20L,
                20L);
    }

    public DuelProposal find(String rawCode) {
        if (rawCode == null) {
            return null;
        }
        return proposals.get(rawCode.trim().toUpperCase(Locale.ROOT));
    }

    /**
     * 指定したプレイヤーが申請者または参加者として関わっている申請（新しい順）。
     */
    public List<DuelProposal> proposalsFor(UUID playerId) {
        List<DuelProposal> result = new ArrayList<>();
        for (DuelProposal proposal : proposals.values()) {
            if (proposal.isInvolved(playerId)) {
                result.add(proposal);
            }
        }
        result.sort(Comparator.comparingLong(DuelProposal::createdAtMillis).reversed());
        return List.copyOf(result);
    }

    /**
     * 指定したプレイヤーに承認待ちで届いている申請の数。
     */
    public int pendingIncomingCount(UUID playerId) {
        int count = 0;
        for (DuelProposal proposal : proposals.values()) {
            if (!proposal.isProposer(playerId)
                    && proposal.isParticipant(playerId)
                    && !proposal.isAccepted(playerId)) {
                count++;
            }
        }
        return count;
    }

    public List<String> pendingIncomingCodes(UUID playerId) {
        List<String> codes = new ArrayList<>();
        for (DuelProposal proposal : proposals.values()) {
            if (!proposal.isProposer(playerId)
                    && proposal.isParticipant(playerId)
                    && !proposal.isAccepted(playerId)) {
                codes.add(proposal.code());
            }
        }
        return List.copyOf(codes);
    }

    public List<String> involvedCodes(UUID playerId) {
        List<String> codes = new ArrayList<>();
        for (DuelProposal proposal : proposals.values()) {
            if (proposal.isInvolved(playerId)) {
                codes.add(proposal.code());
            }
        }
        return List.copyOf(codes);
    }

    public List<String> proposerCodes(UUID playerId) {
        List<String> codes = new ArrayList<>();
        for (DuelProposal proposal : proposals.values()) {
            if (proposal.isProposer(playerId)) {
                codes.add(proposal.code());
            }
        }
        return List.copyOf(codes);
    }

    private String generateCode() {
        for (int attempt = 0; attempt < 1000; attempt++) {
            StringBuilder builder = new StringBuilder(CODE_LENGTH);
            for (int index = 0; index < CODE_LENGTH; index++) {
                builder.append(CODE_CHARS.charAt(random.nextInt(CODE_CHARS.length())));
            }
            String code = builder.toString();
            if (!proposals.containsKey(code)) {
                return code;
            }
        }
        throw new IllegalStateException("Could not generate a unique proposal code");
    }

    private Component buildNotification(DuelProposal proposal) {
        long remaining = proposal.remainingSeconds(
                System.currentTimeMillis(), plugin.settings().requestTimeoutSeconds());
        List<Component> lines = new ArrayList<>();
        lines.add(Component.text("【決闘申請】", NamedTextColor.GOLD, TextDecoration.BOLD)
                .append(Component.text(ProposalText.modeLabel(proposal), NamedTextColor.YELLOW,
                        TextDecoration.BOLD))
                .append(Component.text(" の申請が届いています！", NamedTextColor.WHITE)));
        lines.add(Component.text("申請者: ", NamedTextColor.GRAY)
                .append(Component.text(proposal.proposerName(), NamedTextColor.WHITE)));
        for (String line : ProposalText.describeSides(proposal)) {
            lines.add(Component.text(line, NamedTextColor.GRAY));
        }
        boolean fixedLoadout = proposal.options().fixedLoadout();
        lines.add(Component.text("装備: ", NamedTextColor.GRAY)
                .append(Component.text(
                        ProposalText.equipmentLabel(proposal.options()),
                        fixedLoadout ? NamedTextColor.LIGHT_PURPLE : NamedTextColor.WHITE)));

        Component buttons = Component.text("[承認]", NamedTextColor.GREEN, TextDecoration.BOLD)
                .clickEvent(ClickEvent.runCommand("/kessen accept " + proposal.code()))
                .hoverEvent(HoverEvent.showText(
                        Component.text("この申請を承認して決闘を開始する", NamedTextColor.GRAY)))
                .append(Component.text("  ", NamedTextColor.WHITE))
                .append(Component.text("[拒否]", NamedTextColor.RED, TextDecoration.BOLD)
                        .clickEvent(ClickEvent.runCommand("/kessen deny " + proposal.code()))
                        .hoverEvent(HoverEvent.showText(
                                Component.text("この申請を拒否する", NamedTextColor.GRAY))))
                .append(Component.text("  残り約" + remaining + "秒 (ID: " + proposal.code() + ")",
                        NamedTextColor.DARK_GRAY));
        lines.add(buttons);

        Component message = Component.empty();
        for (int index = 0; index < lines.size(); index++) {
            if (index > 0) {
                message = message.append(Component.newline());
            }
            message = message.append(lines.get(index));
        }
        return message;
    }

    private static Component cancelMessage(DuelProposal proposal, String reason) {
        return Component.text("決闘の申請 (ID: " + proposal.code() + ") は" + reason
                + "ため取り消されました。", NamedTextColor.YELLOW);
    }

    private static void sendToInvolved(DuelProposal proposal, Component message, UUID exclude) {
        Set<UUID> targets = new LinkedHashSet<>();
        targets.add(proposal.proposer());
        targets.addAll(proposal.participants());
        for (UUID targetId : targets) {
            if (targetId.equals(exclude)) {
                continue;
            }
            Player target = Bukkit.getPlayer(targetId);
            if (target != null) {
                target.sendMessage(message);
            }
        }
    }
}
