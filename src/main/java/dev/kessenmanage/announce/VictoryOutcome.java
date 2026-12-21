package dev.kessenmanage.announce;

import java.util.List;
import java.util.UUID;

/**
 * 決闘の勝利結果。
 *
 * @param winnerName       勝者名（チーム戦ではチーム名）
 * @param loserNames       敗者名（チーム戦ではチーム名、複数なら「、」区切り）
 * @param anchorIds        勝利演出の中心となるプレイヤー（生存している勝利メンバー）
 * @param rewardRecipientIds 報酬を受け取るプレイヤー
 */
public record VictoryOutcome(
        String winnerName,
        String loserNames,
        List<UUID> anchorIds,
        List<UUID> rewardRecipientIds
) {
    public VictoryOutcome {
        if (winnerName == null || winnerName.isBlank()) {
            throw new IllegalArgumentException("winnerName must not be blank");
        }
        loserNames = loserNames == null ? "" : loserNames;
        anchorIds = anchorIds == null ? List.of() : List.copyOf(anchorIds);
        rewardRecipientIds = rewardRecipientIds == null ? List.of() : List.copyOf(rewardRecipientIds);
    }
}
