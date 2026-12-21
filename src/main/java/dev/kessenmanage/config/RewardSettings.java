package dev.kessenmanage.config;

import java.util.List;

/**
 * 勝利報酬の設定。
 *
 * @param enabled    報酬を付与するか
 * @param recipients 報酬を受け取る範囲
 * @param items      付与するアイテム (上から順に付与)
 */
public record RewardSettings(boolean enabled, RewardRecipients recipients, List<RewardItemSpec> items) {
    public RewardSettings {
        if (recipients == null) {
            throw new NullPointerException("recipients");
        }
        items = items == null ? List.of() : List.copyOf(items);
    }

    public static RewardSettings disabled() {
        return new RewardSettings(false, RewardRecipients.ALL_WINNERS, List.of());
    }
}
