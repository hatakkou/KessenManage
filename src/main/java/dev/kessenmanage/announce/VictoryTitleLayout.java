package dev.kessenmanage.announce;

import java.util.Objects;
import net.kyori.adventure.text.Component;

/**
 * 勝利時に表示するタイトルとサブタイトルの組み合わせ。
 */
public record VictoryTitleLayout(Component title, Component subtitle) {
    public VictoryTitleLayout {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(subtitle, "subtitle");
    }
}
