package dev.kessenmanage.duel;

/**
 * 決闘の形式。
 */
public enum DuelMode {
    /** 全員がそれぞれの敵として戦う形式（1対1もこの形式で扱う）。 */
    FFA,
    /** 2つ以上のチームに分かれて戦う形式。 */
    TEAM
}
