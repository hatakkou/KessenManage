package dev.kessenmanage.config;

/**
 * 勝利報酬を受け取る範囲。
 */
public enum RewardRecipients {
    /** 勝利したチームのオンラインメンバー全員 (1対1・バトルロイヤルでは勝者のみ)。 */
    ALL_WINNERS,
    /** 決闘終了時に生き残っている勝利メンバーのみ。 */
    SURVIVORS
}
