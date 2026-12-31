package dev.kessenmanage.duel;

import dev.kessenmanage.KessenManagePlugin;
import dev.kessenmanage.announce.VictoryOutcome;
import dev.kessenmanage.config.ArenaSpawn;
import dev.kessenmanage.config.KessenSettings;
import dev.kessenmanage.config.RewardRecipients;
import dev.kessenmanage.menu.KessenMenu;
import dev.kessenmanage.proposal.ProposalText;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

/**
 * 決闘の開始・カウントダウン・脱落判定・勝利演出までを管理する。
 */
public final class DuelManager {
    private static final Sound COUNTDOWN_SOUND = Sound.sound(
            Key.key("minecraft:block.note_block.hat"), Sound.Source.MASTER, 1.0f, 1.0f);
    private static final Sound START_SOUND = Sound.sound(
            Key.key("minecraft:block.bell.use"), Sound.Source.MASTER, 1.0f, 1.2f);

    private final KessenManagePlugin plugin;
    private DuelSession session;
    private ScheduledTask countdownTask;
    private int countdownSecondsLeft;

    public DuelManager(KessenManagePlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * 現在進行中（カウントダウン中を含む）の決闘。なければ null。
     */
    public DuelSession session() {
        return session;
    }

    public boolean hasSession() {
        return session != null;
    }

    public boolean isParticipant(UUID playerId) {
        return session != null && session.isParticipant(playerId);
    }

    /**
     * 指定した陣営構成で決闘を開始する。
     * FFA では各陣営は 1 人、TEAM では各陣営が 1 チームとして扱う。
     */
    public ActionResult startDuel(DuelMode mode, List<DuelSide> sides, DuelOptions options) {
        if (session != null) {
            return ActionResult.fail("現在別の決闘が行われているため開始できません。");
        }
        if (mode == null) {
            return ActionResult.fail("決闘の形式が指定されていません。");
        }
        if (sides == null || sides.size() < 2) {
            return ActionResult.fail("決闘には少なくとも 2 人（チーム戦では 2 チーム）の参加者が必要です。");
        }

        KessenSettings settings = plugin.settings();
        if (mode == DuelMode.TEAM && sides.size() > settings.maxTeams()) {
            return ActionResult.fail("チームは最大 " + settings.maxTeams() + " チームまでです。");
        }
        DuelOptions effectiveOptions = options == null ? DuelOptions.defaults() : options;
        if (effectiveOptions.fixedLoadout() && !plugin.loadout().hasItems()) {
            return ActionResult.fail("固定装備が設定されていないため開始できません。");
        }

        List<DuelSide> normalizedSides = new ArrayList<>(sides.size());
        Map<UUID, String> names = new LinkedHashMap<>();
        Set<UUID> seen = new HashSet<>();
        for (int index = 0; index < sides.size(); index++) {
            DuelSide side = sides.get(index);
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
                sideName = settings.teamNames().get(index % settings.teamNames().size());
            }
            normalizedSides.add(new DuelSide(sideName, members));
        }

        if (effectiveOptions.fixedLoadout()) {
            List<UUID> applied = new ArrayList<>(names.size());
            for (UUID participant : names.keySet()) {
                Player player = Bukkit.getPlayer(participant);
                if (player == null || !plugin.loadout().applyTo(player)) {
                    plugin.loadout().restoreAll(applied);
                    return ActionResult.fail("固定装備を適用できませんでした: " + names.get(participant));
                }
                applied.add(participant);
            }
        }

        DuelSession.State initialState = settings.countdownSeconds() > 0
                ? DuelSession.State.COUNTDOWN
                : DuelSession.State.ACTIVE;
        DuelSession newSession = new DuelSession(mode, normalizedSides, names, effectiveOptions, initialState);

        this.session = newSession;
        this.countdownSecondsLeft = settings.countdownSeconds();

        plugin.proposals().cancelInvolving(new LinkedHashSet<>(names.keySet()), "他の決闘が開始された");
        closeMenusOfParticipants(newSession);
        teleportToArena(newSession);
        announceMatchup(newSession);
        warnIfPvpDisabled(newSession);

        if (newSession.isActive()) {
            activate(newSession);
        } else {
            startCountdown(newSession);
        }
        return ActionResult.ok("決闘を開始しました。");
    }

    private void closeMenusOfParticipants(DuelSession target) {
        for (UUID participant : target.participants()) {
            Player player = Bukkit.getPlayer(participant);
            if (player == null) {
                continue;
            }
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof KessenMenu) {
                player.closeInventory();
            }
        }
    }

    private void teleportToArena(DuelSession target) {
        KessenSettings settings = plugin.settings();
        if (!settings.arenaEnabled() || settings.arenaSpawns().isEmpty()) {
            return;
        }
        List<ArenaSpawn> spawns = settings.arenaSpawns();
        for (int sideIndex = 0; sideIndex < target.sides().size(); sideIndex++) {
            ArenaSpawn spawn = spawns.get(sideIndex % spawns.size());
            World world = Bukkit.getWorld(spawn.world());
            if (world == null) {
                plugin.getLogger().warning("アリーナのワールド '" + spawn.world()
                        + "' が見つからないため、テレポートをスキップします。");
                continue;
            }
            Location location = spawn.toLocation(world);
            for (UUID member : target.side(sideIndex).members()) {
                Player player = Bukkit.getPlayer(member);
                if (player == null) {
                    continue;
                }
                if (!player.teleport(location)) {
                    plugin.getLogger().warning("プレイヤー '" + player.getName() + "' をアリーナへテレポートできませんでした。");
                }
                player.setFallDistance(0.0f);
            }
        }
    }

    private void announceMatchup(DuelSession target) {
        if (target.mode() == DuelMode.TEAM) {
            List<String> descriptions = new ArrayList<>();
            for (DuelSide side : target.sides()) {
                List<String> memberNames = new ArrayList<>();
                for (UUID member : side.members()) {
                    memberNames.add(target.nameOf(member));
                }
                descriptions.add(side.name() + " [" + String.join("、", memberNames) + "]");
            }
            sendToParticipants(target, Component.text("チーム分け: ", NamedTextColor.GOLD)
                    .append(Component.text(String.join(" vs ", descriptions), NamedTextColor.WHITE)));
        } else {
            List<String> names = new ArrayList<>();
            for (UUID participant : target.participants()) {
                names.add(target.nameOf(participant));
            }
            sendToParticipants(target, Component.text("決闘参加者: ", NamedTextColor.GOLD)
                    .append(Component.text(String.join("、", names), NamedTextColor.WHITE)));
        }
    }

    @SuppressWarnings("removal")
    private void warnIfPvpDisabled(DuelSession target) {
        boolean pvpDisabled = false;
        for (UUID participant : target.participants()) {
            Player player = Bukkit.getPlayer(participant);
            if (player != null && Boolean.FALSE.equals(player.getWorld().getGameRuleValue(GameRule.PVP))) {
                pvpDisabled = true;
                break;
            }
        }
        if (pvpDisabled) {
            sendToParticipants(target, Component.text(
                    "注意: このワールドではPvPが無効になっているため、決闘でダメージを与えられません。",
                    NamedTextColor.YELLOW));
        }
    }

    private void startCountdown(DuelSession target) {
        showCountdown(target, countdownSecondsLeft);
        countdownTask = plugin.getServer().getGlobalRegionScheduler().runAtFixedRate(
                plugin,
                task -> tickCountdown(target),
                20L,
                20L);
    }

    private void showCountdown(DuelSession target, int seconds) {
        Title title = Title.title(
                Component.text(Integer.toString(seconds), NamedTextColor.GOLD, TextDecoration.BOLD),
                Component.text("決闘開始まで", NamedTextColor.GRAY),
                Title.Times.times(Duration.ZERO, Duration.ofMillis(900), Duration.ofMillis(150)));
        for (UUID participant : target.participants()) {
            Player player = Bukkit.getPlayer(participant);
            if (player != null) {
                player.showTitle(title);
                player.playSound(COUNTDOWN_SOUND);
            }
        }
    }

    private void tickCountdown(DuelSession target) {
        if (this.session != target || !target.isCountdown()) {
            cancelCountdownTask();
            return;
        }
        countdownSecondsLeft--;
        if (countdownSecondsLeft <= 0) {
            cancelCountdownTask();
            activate(target);
        } else {
            showCountdown(target, countdownSecondsLeft);
        }
    }

    private void activate(DuelSession target) {
        if (this.session != target) {
            return;
        }
        target.activate();
        Title title = Title.title(
                Component.text("決闘開始！", NamedTextColor.GOLD, TextDecoration.BOLD),
                Component.empty(),
                Title.Times.times(Duration.ZERO, Duration.ofMillis(700), Duration.ofMillis(200)));
        for (UUID participant : target.participants()) {
            Player player = Bukkit.getPlayer(participant);
            if (player != null) {
                player.showTitle(title);
                player.playSound(START_SOUND);
            }
        }
    }

    private void cancelCountdownTask() {
        if (countdownTask != null) {
            countdownTask.cancel();
            countdownTask = null;
        }
    }

    /**
     * 進行中の決闘を勝者なしで中止する。
     */
    public ActionResult stopDuel() {
        DuelSession current = session;
        if (current == null) {
            return ActionResult.fail("現在進行中の決闘はありません。");
        }
        clearCurrentSession();
        sendToParticipants(current, Component.text("決闘は中止されました。", NamedTextColor.YELLOW));
        return ActionResult.ok("決闘を中止しました。");
    }

    /**
     * 指定したプレイヤーの所属陣営を勝者として決闘を終了する。
     */
    public ActionResult forceWin(Player winner) {
        DuelSession current = session;
        if (current == null) {
            return ActionResult.fail("現在進行中の決闘はありません。");
        }
        int sideIndex = current.sideIndexOf(winner.getUniqueId());
        if (sideIndex < 0) {
            return ActionResult.fail(winner.getName() + " は現在の決闘に参加していません。");
        }
        finishDuel(current, sideIndex, winner.getUniqueId());
        return ActionResult.ok(winner.getName() + " の勝利として決闘を終了しました。");
    }

    /**
     * 決闘参加者が死亡したときの処理。
     */
    public void handleDeath(Player victim) {
        DuelSession current = session;
        if (current == null || !current.isParticipant(victim.getUniqueId())) {
            return;
        }
        if (current.isCountdown()) {
            clearCurrentSession();
            sendToParticipants(current, Component.text(
                    "参加者が倒れたため、決闘は中止されました。", NamedTextColor.YELLOW));
            return;
        }
        if (!current.eliminate(victim.getUniqueId())) {
            return;
        }
        Component message;
        if (current.mode() == DuelMode.TEAM) {
            int sideIndex = current.sideIndexOf(victim.getUniqueId());
            message = Component.text(victim.getName(), NamedTextColor.WHITE)
                    .append(Component.text("（" + current.side(sideIndex).name() + "）", NamedTextColor.GRAY))
                    .append(Component.text(" が脱落した！", NamedTextColor.YELLOW));
        } else {
            message = Component.text(victim.getName() + " が脱落した！", NamedTextColor.YELLOW);
        }
        sendToParticipants(current, message);
        evaluateElimination(current);
    }

    /**
     * 決闘参加者が退出したときの処理。
     */
    public void handleQuit(Player player) {
        DuelSession current = session;
        if (current == null || !current.isParticipant(player.getUniqueId())) {
            return;
        }
        if (current.isCountdown()) {
            clearCurrentSession();
            sendToParticipants(current, Component.text(
                    "参加者が退出したため、決闘は中止されました。", NamedTextColor.YELLOW));
            return;
        }
        if (current.eliminate(player.getUniqueId())) {
            sendToParticipants(current, Component.text(
                    player.getName() + " が退出したため脱落した！", NamedTextColor.YELLOW));
            evaluateElimination(current);
        }
    }

    private void evaluateElimination(DuelSession current) {
        if (this.session != current) {
            return;
        }
        List<Integer> aliveSides = current.aliveSideIndices();
        if (aliveSides.size() == 1) {
            finishDuel(current, aliveSides.get(0), null);
        } else if (aliveSides.isEmpty()) {
            finishDraw(current);
        }
    }

    private void finishDuel(DuelSession finished, int winningSideIndex, UUID forcedWinner) {
        if (this.session != finished) {
            return;
        }
        clearCurrentSession();

        KessenSettings settings = plugin.settings();
        DuelSide winningSide = finished.side(winningSideIndex);
        List<UUID> aliveWinners = finished.aliveMembers(winningSideIndex);

        LinkedHashSet<UUID> anchorIds = new LinkedHashSet<>(onlinePlayerIds(aliveWinners));
        if (anchorIds.isEmpty() && forcedWinner != null && Bukkit.getPlayer(forcedWinner) != null) {
            anchorIds.add(forcedWinner);
        }
        if (anchorIds.isEmpty()) {
            anchorIds.addAll(onlinePlayerIds(winningSide.members()));
        }

        LinkedHashSet<UUID> rewardIds = new LinkedHashSet<>();
        if (settings.reward().recipients() == RewardRecipients.SURVIVORS) {
            rewardIds.addAll(onlinePlayerIds(aliveWinners));
            if (rewardIds.isEmpty() && forcedWinner != null && Bukkit.getPlayer(forcedWinner) != null) {
                rewardIds.add(forcedWinner);
            }
            if (rewardIds.isEmpty()) {
                rewardIds.addAll(onlinePlayerIds(winningSide.members()));
            }
        } else {
            rewardIds.addAll(onlinePlayerIds(winningSide.members()));
            if (rewardIds.isEmpty() && forcedWinner != null && Bukkit.getPlayer(forcedWinner) != null) {
                rewardIds.add(forcedWinner);
            }
        }

        List<String> loserNames = new ArrayList<>();
        for (int sideIndex = 0; sideIndex < finished.sides().size(); sideIndex++) {
            if (sideIndex != winningSideIndex) {
                loserNames.add(finished.side(sideIndex).name());
            }
        }

        VictoryOutcome outcome = new VictoryOutcome(
                winningSide.name(),
                String.join("、", loserNames),
                List.copyOf(anchorIds),
                List.copyOf(rewardIds));
        plugin.announcer().announceVictory(outcome);
    }

    private void finishDraw(DuelSession finished) {
        if (this.session != finished) {
            return;
        }
        clearCurrentSession();
        plugin.announcer().announceDraw();
    }

    private void clearCurrentSession() {
        DuelSession current = this.session;
        this.session = null;
        this.countdownSecondsLeft = 0;
        cancelCountdownTask();
        if (current != null && current.options().fixedLoadout()) {
            plugin.loadout().restoreAll(current.participants());
        }
    }

    /**
     * プラグイン無効化時に、通知なしで進行中の決闘を破棄する。
     */
    public void shutdown() {
        clearCurrentSession();
    }

    private static List<UUID> onlinePlayerIds(List<UUID> ids) {
        LinkedHashSet<UUID> result = new LinkedHashSet<>();
        for (UUID id : ids) {
            if (Bukkit.getPlayer(id) != null) {
                result.add(id);
            }
        }
        return List.copyOf(result);
    }

    private static void sendToParticipants(DuelSession target, Component message) {
        for (UUID participant : target.participants()) {
            Player player = Bukkit.getPlayer(participant);
            if (player != null) {
                player.sendMessage(message);
            }
        }
    }

    /**
     * コマンドやメニューに表示する現在の決闘の状況。
     */
    public List<String> statusLines() {
        DuelSession current = session;
        if (current == null) {
            return List.of("現在、決闘は行われていません。");
        }
        List<String> lines = new ArrayList<>();
        if (current.isCountdown()) {
            lines.add("状態: カウントダウン中（残り約" + Math.max(countdownSecondsLeft, 1) + "秒）");
        } else {
            lines.add("状態: 決闘中");
        }
        lines.add("形式: " + ProposalText.modeLabel(current.mode(), current.participantCount()));
        if (current.options().fixedLoadout()) {
            lines.add("装備: 固定（固定装備のみ）");
        }
        for (int sideIndex = 0; sideIndex < current.sides().size(); sideIndex++) {
            DuelSide side = current.side(sideIndex);
            if (current.mode() == DuelMode.TEAM) {
                List<String> memberStatuses = new ArrayList<>();
                for (UUID member : side.members()) {
                    memberStatuses.add(current.nameOf(member)
                            + (current.isEliminated(member) ? "（脱落）" : "（生存）"));
                }
                lines.add("  " + side.name() + ": " + String.join("、", memberStatuses));
            } else {
                UUID member = side.members().get(0);
                lines.add("  " + side.name() + ": " + (current.isEliminated(member) ? "脱落" : "生存"));
            }
        }
        return List.copyOf(lines);
    }
}
