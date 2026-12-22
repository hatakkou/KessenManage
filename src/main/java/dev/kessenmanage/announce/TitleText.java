package dev.kessenmanage.announce;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;

/**
 * Adventure の Component を文字列とスタイルの断片に分解し、
 * Minecraft 標準フォントの描画幅計算・切り出し・省略表示を行うユーティリティ。
 */
final class TitleText {
    static final String ELLIPSIS = "…";

    /**
     * バニラ 26.3 の ascii.png (コードポイント 32〜126) から求めたグリフ送り幅。
     * 半角スペースは SpaceProvider の 4、それ以外は (右端の描画列 + 1) + 影余白 1。
     */
    private static final int[] ASCII_ADVANCES = {
            4, 2, 4, 6, 6, 6, 6, 2, 4, 4, 4, 6, 2, 6, 2, 6, // 32..47
            6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 2, 2, 5, 6, 5, 6, // 48..63
            7, 6, 6, 6, 6, 6, 6, 6, 6, 4, 6, 6, 6, 6, 6, 6, // 64..79
            6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 4, 6, 4, 6, 6, // 80..95
            3, 6, 6, 6, 6, 6, 5, 6, 6, 2, 6, 5, 3, 6, 6, 6, // 96..111
            6, 6, 6, 6, 4, 6, 6, 6, 6, 6, 6, 4, 2, 4, 7      // 112..126
    };

    /** bold の「…」でも収まるよう、省略記号に確保する最大幅 (9 + bold 1)。 */
    private static final int ELLIPSIS_MAX_WIDTH = 10;

    private TitleText() {
    }

    record Run(String text, Style style) {
        Run {
            Objects.requireNonNull(text, "text");
            Objects.requireNonNull(style, "style");
        }
    }

    /**
     * Component ツリーを描画順のテキスト断片へ平坦化し、各文字に継承済みのスタイルを付ける。
     */
    static List<Run> flatten(Component component) {
        List<Run> runs = new ArrayList<>();
        collect(component, Style.empty(), runs);
        return List.copyOf(runs);
    }

    private static void collect(Component component, Style parentStyle, List<Run> out) {
        Style style = parentStyle.merge(component.style());
        if (component instanceof TextComponent text && !text.content().isEmpty()) {
            out.add(new Run(text.content(), style));
        }
        for (Component child : component.children()) {
            collect(child, style, out);
        }
    }

    static String plain(List<Run> runs) {
        if (runs.size() == 1) {
            return runs.get(0).text();
        }
        StringBuilder builder = new StringBuilder();
        for (Run run : runs) {
            builder.append(run.text());
        }
        return builder.toString();
    }

    static int width(Component component) {
        return width(flatten(component));
    }

    /**
     * バニラの Font#width と同じく、送り幅の合計を切り上げたピクセル数を返す。
     */
    static int width(List<Run> runs) {
        double total = 0.0;
        for (Run run : runs) {
            boolean bold = isBold(run.style());
            String text = run.text();
            for (int i = 0; i < text.length(); ) {
                int codePoint = text.codePointAt(i);
                i += Character.charCount(codePoint);
                total += advance(codePoint, bold);
            }
        }
        return (int) Math.ceil(total);
    }

    static double advance(int codePoint, boolean bold) {
        double base;
        if (codePoint == '\n' || codePoint == '\r' || isZeroWidth(codePoint)) {
            base = 0.0;
        } else if (codePoint >= 32 && codePoint <= 126) {
            base = ASCII_ADVANCES[codePoint - 32];
        } else if (codePoint == 0x00A0) {
            base = 4.0;
        } else if ((codePoint >= 0x00A1 && codePoint <= 0x024F)
                || (codePoint >= 0x1E00 && codePoint <= 0x1EFF)) {
            // nonlatin_european / accented ビットマップフォントの代表値
            base = 6.0;
        } else {
            // unifont の全角グリフ (16x16 を 8px に縮小した送り幅 9)
            base = 9.0;
        }
        if (bold && base > 0.0) {
            // ASCII は +1、unifont は +0.5。はみ出し防止のため大きい方を採用する
            base += 1.0;
        }
        return base;
    }

    private static boolean isZeroWidth(int codePoint) {
        int type = Character.getType(codePoint);
        return type == Character.NON_SPACING_MARK
                || type == Character.ENCLOSING_MARK
                || type == Character.FORMAT
                || (codePoint >= 0xFE00 && codePoint <= 0xFE0F);
    }

    private static boolean isBold(Style style) {
        return style.decoration(TextDecoration.BOLD) == TextDecoration.State.TRUE;
    }

    static boolean isWhitespace(int codePoint) {
        return Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint);
    }

    static List<Run> slice(List<Run> runs, int start, int end) {
        String plain = plain(runs);
        if (start < 0 || end > plain.length() || start > end) {
            throw new IndexOutOfBoundsException("start=" + start + ", end=" + end + ", length=" + plain.length());
        }
        if (start == end) {
            return List.of();
        }
        List<Run> result = new ArrayList<>();
        int position = 0;
        for (Run run : runs) {
            int runStart = position;
            int runEnd = position + run.text().length();
            position = runEnd;
            if (runEnd <= start) {
                continue;
            }
            if (runStart >= end) {
                break;
            }
            int from = Math.max(start, runStart);
            int to = Math.min(end, runEnd);
            result.add(new Run(run.text().substring(from - runStart, to - runStart), run.style()));
        }
        return List.copyOf(result);
    }

    static List<Run> join(List<Run> first, List<Run> second, boolean withSpace) {
        if (first.isEmpty()) {
            return second;
        }
        if (second.isEmpty()) {
            return first;
        }
        List<Run> result = new ArrayList<>(first.size() + second.size() + 1);
        result.addAll(first);
        if (withSpace) {
            result.add(new Run(" ", Style.empty()));
        }
        result.addAll(second);
        return List.copyOf(result);
    }

    static List<Run> trim(List<Run> runs) {
        String plain = plain(runs);
        int start = 0;
        while (start < plain.length()) {
            int codePoint = plain.codePointAt(start);
            if (!isWhitespace(codePoint)) {
                break;
            }
            start += Character.charCount(codePoint);
        }
        int end = plain.length();
        while (end > start) {
            int codePoint = plain.codePointBefore(end);
            if (!isWhitespace(codePoint)) {
                break;
            }
            end -= Character.charCount(codePoint);
        }
        return slice(runs, start, end);
    }

    static List<Run> trimEnd(List<Run> runs) {
        String plain = plain(runs);
        int end = plain.length();
        while (end > 0) {
            int codePoint = plain.codePointBefore(end);
            if (!isWhitespace(codePoint)) {
                break;
            }
            end -= Character.charCount(codePoint);
        }
        return slice(runs, 0, end);
    }

    /**
     * 幅が maxWidth を超える場合、末尾を「…」に置き換えて収める。
     */
    static List<Run> ellipsize(List<Run> runs, int maxWidth) {
        if (runs.isEmpty() || width(runs) <= maxWidth) {
            return runs;
        }
        int limit = maxWidth - ELLIPSIS_MAX_WIDTH;
        int keepEnd = 0;
        double accumulated = 0.0;
        outer:
        for (Run run : runs) {
            boolean bold = isBold(run.style());
            String text = run.text();
            for (int i = 0; i < text.length(); ) {
                int codePoint = text.codePointAt(i);
                int next = i + Character.charCount(codePoint);
                double nextTotal = accumulated + advance(codePoint, bold);
                if (Math.ceil(nextTotal) > limit) {
                    break outer;
                }
                accumulated = nextTotal;
                keepEnd += next - i;
                i = next;
            }
        }
        List<Run> kept = trimEnd(slice(runs, 0, keepEnd));
        Style ellipsisStyle = kept.isEmpty() ? runs.get(0).style() : kept.get(kept.size() - 1).style();
        return join(kept, List.of(new Run(ELLIPSIS, ellipsisStyle)), false);
    }

    static Component toComponent(List<Run> runs) {
        if (runs.isEmpty()) {
            return Component.empty();
        }
        Component result = Component.empty();
        for (Run run : runs) {
            if (!run.text().isEmpty()) {
                result = result.append(Component.text(run.text(), run.style()));
            }
        }
        return result;
    }
}
