package dev.kessenmanage.proposal;

import dev.kessenmanage.duel.DuelMode;
import dev.kessenmanage.duel.DuelOptions;
import dev.kessenmanage.duel.DuelSide;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 決闘の形式や陣営を文章で表すためのヘルパー。
 */
public final class ProposalText {
    private ProposalText() {
    }

    /**
     * 参加人数と形式から表示用の決闘名を返す。
     */
    public static String modeLabel(DuelMode mode, int participantCount) {
        if (mode == DuelMode.TEAM) {
            return "チーム戦";
        }
        return participantCount <= 2 ? "1対1決闘" : "バトルロイヤル";
    }

    public static String modeLabel(DuelProposal proposal) {
        return modeLabel(proposal.mode(), proposal.participantCount());
    }

    /**
     * 装備オプションの表示用ラベル。
     */
    public static String equipmentLabel(DuelOptions options) {
        if (options != null && options.fixedLoadout()) {
            return "固定（固定装備のみで戦います）";
        }
        return "通常";
    }

    /**
     * 陣営の説明を 1 行ずつ返す。
     * チーム戦は「チーム名: A、B」、FFA は「参加者: A、B」の 1 行。
     */
    public static List<String> describeSides(DuelProposal proposal) {
        if (proposal.mode() == DuelMode.TEAM) {
            List<String> lines = new ArrayList<>();
            for (DuelSide side : proposal.sides()) {
                lines.add(side.name() + ": " + joinNames(proposal, side.members()));
            }
            return List.copyOf(lines);
        }
        return List.of("参加者: " + joinNames(proposal, proposal.participants()));
    }

    private static String joinNames(DuelProposal proposal, List<UUID> members) {
        List<String> names = new ArrayList<>(members.size());
        for (UUID member : members) {
            String name = proposal.nameOf(member);
            names.add(name == null ? member.toString() : name);
        }
        return String.join("、", names);
    }
}
