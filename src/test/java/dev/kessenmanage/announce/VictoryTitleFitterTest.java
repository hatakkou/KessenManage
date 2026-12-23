package dev.kessenmanage.announce;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.kessenmanage.config.VictorySettings;
import java.util.List;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

class VictoryTitleFitterTest {
    private static final String DEFAULT_TITLE = "%winner%の勝利！！";

    private static VictorySettings victory(String titleFormat, String subtitleFormat) {
        return new VictorySettings(
                200,
                titleFormat,
                subtitleFormat,
                "%winner%が%loser%に決闘に勝った！",
                "決闘は引き分けに終わった！",
                10,
                70,
                20,
                Key.key("ui.toast.challenge_complete"),
                1.0f,
                1.0f);
    }

    private static VictorySettings defaultVictory() {
        return victory(DEFAULT_TITLE, "");
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    private static void assertFits(VictoryTitleLayout layout) {
        assertNotNull(layout);
        assertNotNull(layout.title());
        assertNotNull(layout.subtitle());
        assertTrue(TitleText.width(layout.title()) <= VictoryTitleFitter.MAX_TITLE_WIDTH,
                () -> "title exceeds max width: " + TitleText.width(layout.title()) + " / "
                        + plain(layout.title()));
        assertTrue(TitleText.width(layout.subtitle()) <= VictoryTitleFitter.MAX_SUBTITLE_WIDTH,
                () -> "subtitle exceeds max width: " + TitleText.width(layout.subtitle()) + " / "
                        + plain(layout.subtitle()));
    }

    @Test
    void shortNameUsesConfiguredSingleLineTitle() {
        VictoryTitleLayout layout = VictoryTitleFitter.fit(defaultVictory(), "Alice");

        assertEquals("Aliceの勝利！！", plain(layout.title()));
        assertEquals("", plain(layout.subtitle()));
        assertEquals(Component.empty(), layout.subtitle());
        assertFits(layout);
    }

    @Test
    void mediumNameMovesNameToTitleAndHeadingToSubtitle() {
        VictorySettings victory = defaultVictory();

        VictoryTitleLayout steve = VictoryTitleFitter.fit(victory, "Steve");
        assertEquals("Steveの勝利！！", plain(steve.title()));
        assertEquals("", plain(steve.subtitle()));
        assertFits(steve);

        VictoryTitleLayout player = VictoryTitleFitter.fit(victory, "Player");
        assertEquals("Player", plain(player.title()));
        assertEquals("の勝利！！", plain(player.subtitle()));
        assertFits(player);

        VictoryTitleLayout longer = VictoryTitleFitter.fit(victory, "Player12345");
        assertEquals("Player12345", plain(longer.title()));
        assertEquals("の勝利！！", plain(longer.subtitle()));
        assertFits(longer);
    }

    @Test
    void longNameShrinksWholeTitleToSubtitle() {
        VictoryTitleLayout layout = VictoryTitleFitter.fit(defaultVictory(), "ABCDEFGHIJKLMNOP");

        assertEquals(Component.empty(), layout.title());
        assertEquals("ABCDEFGHIJKLMNOPの勝利！！", plain(layout.subtitle()));
        assertFits(layout);
    }

    @Test
    void bedrockStyleLongNameShrinksWholeTitleToSubtitle() {
        String name = ".ABCDEFGHIJKLMNOP";
        VictoryTitleLayout layout = VictoryTitleFitter.fit(defaultVictory(), name);

        assertEquals(Component.empty(), layout.title());
        assertEquals(name + "の勝利！！", plain(layout.subtitle()));
        assertFits(layout);
    }

    @Test
    void japaneseTeamNameSplitsIntoNameTitleAndHeadingSubtitle() {
        VictoryTitleLayout layout = VictoryTitleFitter.fit(defaultVictory(), "赤チーム");

        assertEquals("赤チーム", plain(layout.title()));
        assertEquals("の勝利！！", plain(layout.subtitle()));
        assertFits(layout);
    }

    @Test
    void longJapaneseNameShrinksWholeTitleToSubtitle() {
        String name = "決闘大好き決闘太郎";
        VictoryTitleLayout layout = VictoryTitleFitter.fit(defaultVictory(), name);

        assertEquals(Component.empty(), layout.title());
        assertEquals(name + "の勝利！！", plain(layout.subtitle()));
        assertFits(layout);
    }

    @Test
    void veryLongNameIsEllipsizedOnSubtitle() {
        VictoryTitleLayout layout = VictoryTitleFitter.fit(defaultVictory(), "A".repeat(30));

        assertEquals("の勝利！！", plain(layout.title()));
        assertEquals("A".repeat(23) + TitleText.ELLIPSIS, plain(layout.subtitle()));
        assertTrue(plain(layout.subtitle()).endsWith(TitleText.ELLIPSIS));
        assertFits(layout);
    }

    @Test
    void boldVeryLongNameEllipsisStillFitsSubtitle() {
        VictorySettings victory = victory("<bold>%winner%</bold>の勝利！！", "");
        VictoryTitleLayout layout = VictoryTitleFitter.fit(victory, "A".repeat(30));

        assertEquals("の勝利！！", plain(layout.title()));
        assertTrue(plain(layout.subtitle()).endsWith(TitleText.ELLIPSIS));
        assertFits(layout);
        assertEquals(150, TitleText.width(layout.subtitle()));
    }

    @Test
    void styledNameKeepsColorOnTitleAndSubtitleLayouts() {
        VictorySettings victory = victory("<green>%winner%</green>の勝利！！", "");

        VictoryTitleLayout titleCase = VictoryTitleFitter.fit(victory, "Player12345");
        assertEquals("Player12345", plain(titleCase.title()));
        assertEquals("の勝利！！", plain(titleCase.subtitle()));
        assertTrue(TitleText.flatten(titleCase.title()).stream()
                .filter(run -> !run.text().isEmpty())
                .allMatch(run -> NamedTextColor.GREEN.equals(run.style().color())));
        assertTrue(TitleText.flatten(titleCase.subtitle()).stream()
                .allMatch(run -> run.style().color() == null));
        assertFits(titleCase);

        VictoryTitleLayout subtitleCase = VictoryTitleFitter.fit(victory, "ABCDEFGHIJKLMNOP");
        assertEquals("", plain(subtitleCase.title()));
        assertEquals("ABCDEFGHIJKLMNOPの勝利！！", plain(subtitleCase.subtitle()));
        assertTrue(TitleText.flatten(subtitleCase.subtitle()).stream()
                .anyMatch(run -> NamedTextColor.GREEN.equals(run.style().color())
                        && run.text().equals("ABCDEFGHIJKLMNOP")));
        assertFits(subtitleCase);
    }

    @Test
    void placeholderValueIsMeasuredAsLiteralTextAndNotParsed() {
        String name = "<red>Alice</red>";
        VictoryTitleLayout layout = VictoryTitleFitter.fit(defaultVictory(), name);

        assertEquals(Component.empty(), layout.title());
        assertEquals(name + "の勝利！！", plain(layout.subtitle()));
        assertTrue(TitleText.flatten(layout.subtitle()).stream()
                .allMatch(run -> !NamedTextColor.RED.equals(run.style().color())));
        assertFits(layout);
    }

    @Test
    void customPrefixTemplateShrinksLongCombinedTitle() {
        VictorySettings victory = victory("優勝：%winner%", "");
        VictoryTitleLayout layout = VictoryTitleFitter.fit(victory, "ABCDEFGHIJKLMNOP");

        assertEquals(Component.empty(), layout.title());
        assertEquals("優勝：ABCDEFGHIJKLMNOP", plain(layout.subtitle()));
        assertFits(layout);
    }

    @Test
    void longSuffixTemplateWrapsAcrossTwoLinesWithoutLosingText() {
        String format = "%winner%は決闘大会で見事に優勝を果たしました！";
        String name = "Alice";
        String fullPlain = plain(VictorySettings.renderTemplate(format, name, ""));
        VictoryTitleLayout layout = VictoryTitleFitter.fit(victory(format, ""), name);

        assertEquals(fullPlain, plain(layout.title()) + plain(layout.subtitle()));
        assertTrue(plain(layout.title()).startsWith("Alice"));
        assertFits(layout);
    }

    @Test
    void fixedLongTitleWithoutPlaceholderWrapsAtLargestFittingPrefix() {
        VictorySettings victory = victory("<gold>優勝おめでとうございます！</gold>", "");
        VictoryTitleLayout layout = VictoryTitleFitter.fit(victory, "Alice");

        assertEquals("優勝おめでとうご", plain(layout.title()));
        assertEquals("ざいます！", plain(layout.subtitle()));
        assertFits(layout);
    }

    @Test
    void longFixedTitleThatCannotFitTwoLinesIsEllipsized() {
        String text = "優".repeat(40);
        VictoryTitleLayout layout = VictoryTitleFitter.fit(victory(text, ""), "Alice");

        assertEquals("優".repeat(8), plain(layout.title()));
        assertTrue(plain(layout.subtitle()).endsWith(TitleText.ELLIPSIS));
        assertFits(layout);
    }

    @Test
    void subtitleTooLongIsEllipsizedWhenTitleFits() {
        VictorySettings victory = victory("<gold>勝利</gold>", "<gray>%winner%</gray>");
        VictoryTitleLayout layout = VictoryTitleFitter.fit(victory, "A".repeat(30));

        assertEquals("勝利", plain(layout.title()));
        assertTrue(plain(layout.subtitle()).endsWith(TitleText.ELLIPSIS));
        assertFits(layout);
    }

    @Test
    void fallbackKeepsConfiguredSubtitleWhenItFits() {
        VictorySettings victory = victory(DEFAULT_TITLE, "<gray>MVP</gray>");

        VictoryTitleLayout medium = VictoryTitleFitter.fit(victory, "Player12345");
        assertEquals("Player12345", plain(medium.title()));
        assertEquals("の勝利！！ MVP", plain(medium.subtitle()));
        assertFits(medium);

        VictoryTitleLayout longName = VictoryTitleFitter.fit(victory, "ABCDEFGHIJKLMNOP");
        assertEquals("", plain(longName.title()));
        assertEquals("ABCDEFGHIJKLMNOPの勝利！！", plain(longName.subtitle()));
        assertFits(longName);
    }

    @Test
    void fallbackDropsConfiguredSubtitleWhenThereIsNoRoom() {
        String longSubtitle = "M".repeat(30);
        VictorySettings victory = victory(DEFAULT_TITLE, "<gray>%s</gray>".formatted(longSubtitle));

        VictoryTitleLayout longName = VictoryTitleFitter.fit(victory, "ABCDEFGHIJKLMNOP");
        assertEquals("", plain(longName.title()));
        assertEquals("ABCDEFGHIJKLMNOPの勝利！！", plain(longName.subtitle()));
        assertFits(longName);

        VictoryTitleLayout medium = VictoryTitleFitter.fit(victory, "Player12345");
        assertEquals("Player12345", plain(medium.title()));
        assertEquals("の勝利！！", plain(medium.subtitle()));
        assertFits(medium);
    }

    @Test
    void singlePlaceholderTemplateWrapsInsteadOfDroppingLongName() {
        VictorySettings victory = victory("%winner%", "");
        String name = "A".repeat(30);
        VictoryTitleLayout layout = VictoryTitleFitter.fit(victory, name);

        assertEquals("A".repeat(12), plain(layout.title()));
        assertEquals("A".repeat(18), plain(layout.subtitle()));
        assertFits(layout);
    }

    @Test
    void fontMetricsMatchVanillaAdvances() {
        assertEquals(4, TitleText.width(Component.text(" ")));
        assertEquals(6, TitleText.width(Component.text("A")));
        assertEquals(7, TitleText.width(Component.text("A", Style.style(TextDecoration.BOLD))));
        assertEquals(45, TitleText.width(Component.text("の勝利！！")));
        assertEquals(50, TitleText.width(Component.text("の勝利！！", Style.style(TextDecoration.BOLD))));
        assertEquals(6, TitleText.width(Component.text("e\u0301")));
        assertEquals(9, TitleText.width(Component.text("\uD83D\uDE00")));
        assertEquals(0, TitleText.width(Component.empty()));
        assertEquals(0, TitleText.width(Component.text("")));
    }

    @Test
    void fittedLayoutsStayWithinWidthLimitsForManyFormatsAndNames() {
        List<String> formats = List.of(
                DEFAULT_TITLE,
                "<green>%winner%</green>の勝利！！",
                "優勝：%winner%",
                "%winner%は決闘大会で見事に優勝を果たしました！",
                "<gold>優勝おめでとうございます！</gold>",
                "%winner%",
                "%winner% vs %winner%",
                "%winner% の勝利！！");
        List<String> subtitleFormats = List.of("", "<gray>MVP</gray>", "<gray>%winner% が勝者</gray>");
        List<String> names = List.of(
                "",
                "Al",
                "Alice",
                "Player",
                "Player12345",
                "ABCDEFGHIJKLMNOP",
                ".ABCDEFGHIJKLMNOP",
                "赤チーム",
                "決闘大好き決闘太郎",
                "A".repeat(30),
                "A".repeat(60));

        for (String format : formats) {
            for (String subtitleFormat : subtitleFormats) {
                VictorySettings victory = victory(format, subtitleFormat);
                for (String name : names) {
                    VictoryTitleLayout layout = VictoryTitleFitter.fit(victory, name);
                    assertFits(layout);
                    if (!name.isEmpty()) {
                        assertTrue(!plain(layout.title()).isEmpty() || !plain(layout.subtitle()).isEmpty(),
                                () -> "layout lost all text for format=" + format + " name=" + name);
                    }
                }
            }
        }
    }
}
