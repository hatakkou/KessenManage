package dev.kessenmanage.announce;

import dev.kessenmanage.config.VictorySettings;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;

/**
 * 勝利タイトルが画面幅からはみ出さないよう、Minecraft 標準フォントの描画幅を計算して
 * 1 行または 2 行（タイトル＋サブタイトル）のレイアウトを組み立てる。
 *
 * <p>クライアントはタイトルを常に 4 倍、サブタイトルを常に 2 倍の拡大率で中央描画し、
 * サーバーから拡大率は変更できない。そのため最小 GUI 幅（320 論理ピクセル）に収まる
 * 文字幅を計算し、収まらない場合は以下の順で表示を切り替える。</p>
 * <ol>
 *   <li>設定どおりのタイトル＋サブタイトル（1 行）</li>
 *   <li>名前をタイトル、残りの見出しをサブタイトル（例: 「Alice」／「の勝利！！」）</li>
 *   <li>タイトル全体をサブタイトル枠へ移して 2 倍表示に自動縮小（例: 「.RagedRoom051473の勝利！！」を 1 行）</li>
 *   <li>残りの見出しをタイトル、名前をサブタイトル（例: 「の勝利！！」／「VeryLongPlayerName」）</li>
 *   <li>上記に当てはまらない書式は 2 行へ折り返し、それでも収まらない部分は「…」で省略</li>
 * </ol>
 */
public final class VictoryTitleFitter {
    /** 26.3 クライアントで保証される最小の GUI 論理幅 (Window#calculateScale)。 */
    static final int MIN_GUI_WIDTH = 320;
    /** 画面端の影・余白として左右に確保する論理ピクセル。 */
    static final int SIDE_MARGIN = 8;
    /** Hud#extractTitle の描画倍率。 */
    static final int TITLE_SCALE = 4;
    static final int SUBTITLE_SCALE = 2;
    /** タイトルに使えるフォント幅 (論理幅 304 / 4 = 76)。 */
    static final int MAX_TITLE_WIDTH = (MIN_GUI_WIDTH - SIDE_MARGIN * 2) / TITLE_SCALE;
    /** サブタイトルに使えるフォント幅 (論理幅 304 / 2 = 152)。 */
    static final int MAX_SUBTITLE_WIDTH = (MIN_GUI_WIDTH - SIDE_MARGIN * 2) / SUBTITLE_SCALE;

    private static final String BREAK_PUNCTUATION = "、。，．・！？!?,.;:：)）]］}｝」』】》〉";

    private VictoryTitleFitter() {
    }

    public static VictoryTitleLayout fit(VictorySettings victory, String winnerName) {
        String winner = winnerName == null ? "" : winnerName;
        Component title = VictorySettings.renderTemplate(victory.titleFormat(), winner, "");
        Component subtitle = VictorySettings.renderTemplate(victory.subtitleFormat(), winner, "");

        List<TitleText.Run> titleRuns = TitleText.flatten(title);
        List<TitleText.Run> subtitleRuns = TitleText.flatten(subtitle);

        if (TitleText.width(titleRuns) <= MAX_TITLE_WIDTH) {
            if (TitleText.width(subtitleRuns) <= MAX_SUBTITLE_WIDTH) {
                return new VictoryTitleLayout(title, subtitle);
            }
            List<TitleText.Run> fittedSubtitle = TitleText.ellipsize(subtitleRuns, MAX_SUBTITLE_WIDTH);
            return new VictoryTitleLayout(title, TitleText.toComponent(fittedSubtitle));
        }

        WinnerParts parts = locateWinner(victory, titleRuns, winner);
        if (parts != null) {
            List<TitleText.Run> prefixRaw = TitleText.slice(titleRuns, 0, parts.nameStart());
            List<TitleText.Run> nameRuns = TitleText.slice(titleRuns, parts.nameStart(), parts.nameEnd());
            List<TitleText.Run> suffixRaw = TitleText.slice(titleRuns, parts.nameEnd(), TitleText.plain(titleRuns).length());

            List<TitleText.Run> prefix = TitleText.trim(prefixRaw);
            List<TitleText.Run> suffix = TitleText.trim(suffixRaw);
            boolean prefixBlank = TitleText.plain(prefix).isEmpty();

            List<TitleText.Run> heading;
            if (prefix.isEmpty()) {
                heading = suffix;
            } else if (suffix.isEmpty()) {
                heading = prefix;
            } else {
                boolean hadSpace = endsWithWhitespace(prefixRaw) || startsWithWhitespace(suffixRaw);
                heading = TitleText.join(prefix, suffix, hadSpace);
            }

            boolean headingEmpty = TitleText.plain(heading).isEmpty();
            int headingWidth = TitleText.width(heading);
            int nameWidth = TitleText.width(nameRuns);

            // 名前が先頭にある書式（既定の "%winner%の勝利！！" など）:
            // 名前が 4 倍で収まるときは「名前」＋「残りの見出し」の順で 2 行にする。
            if (prefixBlank && nameWidth <= MAX_TITLE_WIDTH) {
                List<TitleText.Run> fittedSubtitle = combineIfFits(heading, subtitleRuns, MAX_SUBTITLE_WIDTH);
                if (fittedSubtitle != null) {
                    return new VictoryTitleLayout(
                            TitleText.toComponent(nameRuns),
                            TitleText.toComponent(fittedSubtitle));
                }
            }

            // 名前が 4 倍では収まらないがタイトル全体が 2 倍に収まる場合は、
            // タイトル全体をサブタイトル枠で自動縮小して 1 行で表示する。
            if (TitleText.width(titleRuns) <= MAX_SUBTITLE_WIDTH) {
                List<TitleText.Run> fittedSubtitle = combineIfFits(titleRuns, subtitleRuns, MAX_SUBTITLE_WIDTH);
                if (fittedSubtitle != null) {
                    return new VictoryTitleLayout(
                            Component.empty(),
                            TitleText.toComponent(fittedSubtitle));
                }
            }

            // 見出しを 4 倍で表示し、名前をサブタイトル (2 倍) に回す。
            if (!headingEmpty && headingWidth <= MAX_TITLE_WIDTH) {
                List<TitleText.Run> fittedSubtitle = combineIfFits(nameRuns, subtitleRuns, MAX_SUBTITLE_WIDTH);
                if (fittedSubtitle != null) {
                    return new VictoryTitleLayout(
                            TitleText.toComponent(heading),
                            TitleText.toComponent(fittedSubtitle));
                }
                // 名前がサブタイトルにも収まらない場合は末尾を省略する。
                List<TitleText.Run> truncatedName = TitleText.ellipsize(nameRuns, MAX_SUBTITLE_WIDTH);
                return new VictoryTitleLayout(
                        TitleText.toComponent(heading),
                        TitleText.toComponent(truncatedName));
            }
        }

        return wrapTwoLines(titleRuns, subtitleRuns, parts);
    }

    /**
     * 1 行目 (タイトル) と 2 行目 (サブタイトル) がどちらも収まるように全体を折り返す。
     * 2 行に収まらない場合は 1 行目を最大幅まで使い、2 行目の末尾を「…」で省略する。
     */
    private static VictoryTitleLayout wrapTwoLines(
            List<TitleText.Run> titleRuns,
            List<TitleText.Run> subtitleRuns,
            WinnerParts parts
    ) {
        String plain = TitleText.plain(titleRuns);
        List<Integer> boundaries = codePointBoundaries(plain);

        int maxEnd = 0;
        for (int boundary : boundaries) {
            if (boundary == 0) {
                continue;
            }
            if (TitleText.width(TitleText.slice(titleRuns, 0, boundary)) <= MAX_TITLE_WIDTH) {
                maxEnd = boundary;
            } else {
                break;
            }
        }

        int minEnd = plain.length();
        for (int boundary : boundaries) {
            if (TitleText.width(TitleText.slice(titleRuns, boundary, plain.length())) <= MAX_SUBTITLE_WIDTH) {
                minEnd = boundary;
                break;
            }
        }

        int chosen;
        if (minEnd <= maxEnd && maxEnd > 0) {
            // 全文を 2 行に収められる: 適切な区切り位置のうち、より後ろで品質の高いものを選ぶ。
            int low = Math.max(1, minEnd);
            int bestQuality = Integer.MIN_VALUE;
            chosen = maxEnd;
            for (int boundary : boundaries) {
                if (boundary < low || boundary > maxEnd || boundary >= plain.length() || boundary == 0) {
                    continue;
                }
                int quality = breakQuality(plain, boundary, parts);
                if (quality > bestQuality || (quality == bestQuality && boundary > chosen)) {
                    bestQuality = quality;
                    chosen = boundary;
                }
            }
        } else {
            // 収まらない分は 2 行目末尾を省略するため、1 行目を最大幅まで使う。
            chosen = maxEnd > 0 ? maxEnd : boundaries.get(Math.min(1, boundaries.size() - 1));
        }

        List<TitleText.Run> line1 = TitleText.trim(TitleText.slice(titleRuns, 0, chosen));
        List<TitleText.Run> line2 = TitleText.trim(TitleText.slice(titleRuns, chosen, plain.length()));
        if (line1.isEmpty()) {
            line1 = TitleText.slice(titleRuns, 0, chosen);
        }

        List<TitleText.Run> fittedLine2;
        if (TitleText.width(line2) <= MAX_SUBTITLE_WIDTH) {
            List<TitleText.Run> combined = TitleText.join(line2, subtitleRuns, true);
            fittedLine2 = TitleText.width(combined) <= MAX_SUBTITLE_WIDTH ? combined : line2;
        } else {
            fittedLine2 = TitleText.ellipsize(line2, MAX_SUBTITLE_WIDTH);
        }

        return new VictoryTitleLayout(TitleText.toComponent(line1), TitleText.toComponent(fittedLine2));
    }

    /**
     * 1 つ目の要素に 2 つ目（元のサブタイトル）をスペース区切りで付けられるなら付ける。
     * 付けると幅を超える場合は 1 つ目だけを返し、それも収まらなければ null を返す。
     */
    private static List<TitleText.Run> combineIfFits(
            List<TitleText.Run> primary,
            List<TitleText.Run> secondary,
            int maxWidth
    ) {
        List<TitleText.Run> combined = TitleText.join(primary, secondary, true);
        if (TitleText.width(combined) <= maxWidth) {
            return combined;
        }
        if (TitleText.width(primary) <= maxWidth) {
            return primary;
        }
        return null;
    }

    /**
     * %winner% が 1 回だけ現れる書式で、描画済みタイトル内の名前の位置 (UTF-16 インデックス) を返す。
     * 見つからない・複数回現れる場合は null。
     */
    private static WinnerParts locateWinner(
            VictorySettings victory,
            List<TitleText.Run> titleRuns,
            String winner
    ) {
        String template = victory.titleFormat();
        String sentinel = findSentinel(template, winner);
        if (sentinel == null) {
            return null;
        }
        Component marked = VictorySettings.renderTemplate(template, sentinel, "");
        String markedPlain = TitleText.plain(TitleText.flatten(marked));
        int first = markedPlain.indexOf(sentinel);
        if (first < 0 || markedPlain.indexOf(sentinel, first + sentinel.length()) >= 0) {
            return null;
        }

        String expectedPrefix = markedPlain.substring(0, first);
        String expectedSuffix = markedPlain.substring(first + sentinel.length());
        String actualPlain = TitleText.plain(titleRuns);
        if (actualPlain.length() != expectedPrefix.length() + winner.length() + expectedSuffix.length()) {
            return null;
        }
        if (!actualPlain.startsWith(expectedPrefix)
                || !actualPlain.startsWith(winner, expectedPrefix.length())
                || !actualPlain.endsWith(expectedSuffix)) {
            return null;
        }
        return new WinnerParts(expectedPrefix.length(), expectedPrefix.length() + winner.length());
    }

    private static String findSentinel(String template, String winner) {
        for (int codePoint = 0xE000; codePoint <= 0xF8FF; codePoint++) {
            String candidate = new String(Character.toChars(codePoint));
            if (!template.contains(candidate) && !winner.contains(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private static boolean endsWithWhitespace(List<TitleText.Run> runs) {
        String plain = TitleText.plain(runs);
        return !plain.isEmpty() && TitleText.isWhitespace(plain.codePointBefore(plain.length()));
    }

    private static boolean startsWithWhitespace(List<TitleText.Run> runs) {
        String plain = TitleText.plain(runs);
        return !plain.isEmpty() && TitleText.isWhitespace(plain.codePointAt(0));
    }

    private static List<Integer> codePointBoundaries(String text) {
        List<Integer> boundaries = new ArrayList<>();
        boundaries.add(0);
        for (int i = 0; i < text.length(); ) {
            i += Character.charCount(text.codePointAt(i));
            boundaries.add(i);
        }
        return boundaries;
    }

    private static int breakQuality(String plain, int index, WinnerParts parts) {
        int previous = plain.codePointBefore(index);
        int quality = 1;
        if (parts != null && (index == parts.nameStart() || index == parts.nameEnd())) {
            quality = 2;
        }
        if (TitleText.isWhitespace(previous) || BREAK_PUNCTUATION.indexOf(previous) >= 0) {
            quality = 3;
        }
        return quality;
    }

    private record WinnerParts(int nameStart, int nameEnd) {
    }
}
