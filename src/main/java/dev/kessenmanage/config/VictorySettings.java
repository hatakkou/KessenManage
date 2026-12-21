package dev.kessenmanage.config;

import java.time.Duration;
import java.util.Objects;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.title.Title;

/**
 * 決闘勝利時のタイトル・チャット・効果音の設定。
 *
 * @param radius           タイトルと効果音を届ける半径 (ブロック)
 * @param titleFormat      画面中央に表示するタイトルの書式 (%winner%)
 * @param subtitleFormat   サブタイトルの書式 (%winner%)
 * @param broadcastFormat  全員のチャットに流す書式 (%winner% / %loser%)
 * @param drawFormat       引き分け時に全員のチャットに流す書式
 * @param fadeInTicks      タイトルのフェードイン時間 (tick)
 * @param stayTicks        タイトルの表示時間 (tick)
 * @param fadeOutTicks     タイトルのフェードアウト時間 (tick)
 * @param soundKey         効果音のキー
 * @param soundVolume      効果音の音量
 * @param soundPitch       効果音のピッチ
 */
public record VictorySettings(
        int radius,
        String titleFormat,
        String subtitleFormat,
        String broadcastFormat,
        String drawFormat,
        int fadeInTicks,
        int stayTicks,
        int fadeOutTicks,
        Key soundKey,
        float soundVolume,
        float soundPitch
) {
    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();
    private static final long MILLIS_PER_TICK = 50L;

    public VictorySettings {
        Objects.requireNonNull(titleFormat, "titleFormat");
        Objects.requireNonNull(subtitleFormat, "subtitleFormat");
        Objects.requireNonNull(broadcastFormat, "broadcastFormat");
        Objects.requireNonNull(drawFormat, "drawFormat");
        Objects.requireNonNull(soundKey, "soundKey");
    }

    /**
     * %winner% / %loser% を MiniMessage のプレースホルダーに変換して描画する。
     * 値は unparsed として埋め込むため、プレイヤー名などがタグとして解釈されることはない。
     */
    public static Component renderTemplate(String template, String winner, String loser) {
        String compiled = template
                .replace("%winner%", "<winner>")
                .replace("%loser%", "<loser>");
        return MINI_MESSAGE.deserialize(
                compiled,
                Placeholder.unparsed("winner", winner == null ? "" : winner),
                Placeholder.unparsed("loser", loser == null ? "" : loser));
    }

    public Component title(String winnerName) {
        return renderTemplate(titleFormat, winnerName, "");
    }

    public Component subtitle(String winnerName) {
        return renderTemplate(subtitleFormat, winnerName, "");
    }

    public Component broadcast(String winnerName, String loserNames) {
        return renderTemplate(broadcastFormat, winnerName, loserNames);
    }

    public Component drawMessage() {
        return renderTemplate(drawFormat, "", "");
    }

    public Title.Times times() {
        return Title.Times.times(
                Duration.ofMillis(fadeInTicks * MILLIS_PER_TICK),
                Duration.ofMillis(stayTicks * MILLIS_PER_TICK),
                Duration.ofMillis(fadeOutTicks * MILLIS_PER_TICK));
    }

    public Sound sound() {
        return Sound.sound(soundKey, Sound.Source.MASTER, soundVolume, soundPitch);
    }
}
