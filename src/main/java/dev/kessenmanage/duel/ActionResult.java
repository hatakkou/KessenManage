package dev.kessenmanage.duel;

/**
 * コマンドや GUI 操作の結果。
 *
 * @param success     成功したか
 * @param message     実行者に見せるメッセージ
 * @param duelStarted この操作で決闘が開始されたか
 */
public record ActionResult(boolean success, String message, boolean duelStarted) {
    public static ActionResult ok(String message) {
        return new ActionResult(true, message, false);
    }

    public static ActionResult started(String message) {
        return new ActionResult(true, message, true);
    }

    public static ActionResult fail(String message) {
        return new ActionResult(false, message, false);
    }
}
