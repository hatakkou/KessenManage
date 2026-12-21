package dev.kessenmanage.duel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class TeamParserTest {
    @Test
    void parsesTwoTeamsSeparatedByVs() {
        TeamParser.Result result = TeamParser.parse(List.of("Alice", "Bob", "vs", "Carol"), 4);

        assertTrue(result.success());
        assertEquals(List.of(List.of("Alice", "Bob"), List.of("Carol")), result.teams());
    }

    @Test
    void parsesUpToFourTeamsAndIsCaseInsensitiveForSeparator() {
        TeamParser.Result result = TeamParser.parse(
                List.of("A", "VS", "B", "vs", "C", "Vs", "D"), 4);

        assertTrue(result.success());
        assertEquals(List.of(List.of("A"), List.of("B"), List.of("C"), List.of("D")), result.teams());
    }

    @Test
    void rejectsExceedingMaxTeams() {
        TeamParser.Result result = TeamParser.parse(
                List.of("A", "vs", "B", "vs", "C"), 2);

        assertFalse(result.success());
        assertNotNull(result.error());
        assertTrue(result.teams().isEmpty());
    }

    @Test
    void rejectsDuplicatePlayersIgnoringCase() {
        TeamParser.Result result = TeamParser.parse(
                List.of("Alice", "vs", "alice"), 4);

        assertFalse(result.success());
        assertTrue(result.error().contains("alice"));
    }

    @Test
    void rejectsDuplicateWithinSameTeam() {
        TeamParser.Result result = TeamParser.parse(
                List.of("Alice", "Bob", "alice", "vs", "Carol"), 4);

        assertFalse(result.success());
    }

    @Test
    void rejectsMissingSeparator() {
        TeamParser.Result result = TeamParser.parse(List.of("Alice", "Bob"), 4);

        assertFalse(result.success());
    }

    @Test
    void rejectsLeadingTrailingOrConsecutiveSeparators() {
        assertFalse(TeamParser.parse(List.of("vs", "Alice"), 4).success());
        assertFalse(TeamParser.parse(List.of("Alice", "vs"), 4).success());
        assertFalse(TeamParser.parse(List.of("Alice", "vs", "vs", "Bob"), 4).success());
    }

    @Test
    void rejectsEmptyArgumentsAndBlankNames() {
        assertFalse(TeamParser.parse(List.of(), 4).success());
        assertFalse(TeamParser.parse(null, 4).success());
        assertFalse(TeamParser.parse(List.of("Alice", "  ", "vs", "Bob"), 4).success());
    }

    @Test
    void trimsNames() {
        TeamParser.Result result = TeamParser.parse(List.of(" Alice ", "vs", " Bob "), 4);

        assertTrue(result.success());
        assertEquals(List.of(List.of("Alice"), List.of("Bob")), result.teams());
    }
}
