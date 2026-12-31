package dev.kessenmanage.duel;

/**
 * 決闘ごとの追加オプション。
 *
 * @param fixedLoadout true のとき、決められた固定装備だけで戦う
 */
public record DuelOptions(boolean fixedLoadout) {
    private static final DuelOptions DEFAULT = new DuelOptions(false);

    public static DuelOptions defaults() {
        return DEFAULT;
    }
}
