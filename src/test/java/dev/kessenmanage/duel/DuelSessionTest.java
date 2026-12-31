package dev.kessenmanage.duel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DuelSessionTest {
    private static final UUID ALICE = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID BOB = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID CAROL = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID DAVE = UUID.fromString("00000000-0000-0000-0000-000000000004");
    private static final UUID EVE = UUID.fromString("00000000-0000-0000-0000-000000000005");

    private static Map<UUID, String> names(UUID... ids) {
        String[] all = {"Alice", "Bob", "Carol", "Dave", "Eve"};
        Map<UUID, String> names = new java.util.LinkedHashMap<>();
        for (UUID id : ids) {
            for (int index = 0; index < all.length; index++) {
                UUID candidate = UUID.fromString("00000000-0000-0000-0000-00000000000" + (index + 1));
                if (candidate.equals(id)) {
                    names.put(id, all[index]);
                }
            }
        }
        return names;
    }

    @Test
    void ffaDuelHasWinnerWhenOnlyOneParticipantRemains() {
        DuelSession session = new DuelSession(
                DuelMode.FFA,
                List.of(DuelSide.of("Alice", ALICE), DuelSide.of("Bob", BOB), DuelSide.of("Carol", CAROL)),
                names(ALICE, BOB, CAROL),
                DuelOptions.defaults(),
                DuelSession.State.COUNTDOWN);

        assertTrue(session.isCountdown());
        assertFalse(session.isActive());
        assertEquals(3, session.participantCount());
        assertEquals(List.of(0, 1, 2), session.aliveSideIndices());
        assertEquals(-1, session.winnerSideIndex());
        assertEquals(List.of(ALICE, BOB, CAROL), session.livingParticipants());

        session.eliminate(BOB);
        assertTrue(session.isEliminated(BOB));
        assertFalse(session.eliminate(BOB), "eliminating twice should return false");
        assertEquals(List.of(0, 2), session.aliveSideIndices());
        assertEquals(2, session.aliveSideCount());
        assertEquals(-1, session.winnerSideIndex());

        session.eliminate(CAROL);
        assertEquals(List.of(0), session.aliveSideIndices());
        assertEquals(0, session.winnerSideIndex());
        assertEquals(List.of(ALICE), session.livingParticipants());

        session.eliminate(ALICE);
        assertTrue(session.aliveSideIndices().isEmpty());
        assertEquals(-1, session.winnerSideIndex(), "nobody alive means a draw, not a winner");
        assertFalse(session.eliminate(EVE), "non-participant cannot be eliminated");
    }

    @Test
    void teamDuelNeedsWholeTeamEliminatedToLose() {
        DuelSession session = new DuelSession(
                DuelMode.TEAM,
                List.of(DuelSide.of("赤", ALICE, BOB), DuelSide.of("青", CAROL, DAVE)),
                names(ALICE, BOB, CAROL, DAVE),
                DuelOptions.defaults(),
                DuelSession.State.ACTIVE);

        assertTrue(session.isActive());
        assertEquals(4, session.participantCount());
        assertEquals(0, session.sideIndexOf(ALICE));
        assertEquals(1, session.sideIndexOf(DAVE));
        assertEquals(-1, session.sideIndexOf(EVE));

        session.eliminate(ALICE);
        assertEquals(List.of(BOB), session.aliveMembers(0));
        assertEquals(List.of(0, 1), session.aliveSideIndices());
        assertEquals(-1, session.winnerSideIndex());

        session.eliminate(DAVE);
        session.eliminate(CAROL);
        assertEquals(List.of(0), session.aliveSideIndices());
        assertEquals(0, session.winnerSideIndex());
        assertEquals(List.of(BOB), session.aliveMembers(0));
        assertEquals(List.of(), session.aliveMembers(1));
    }

    @Test
    void activateSwitchesStateToActive() {
        DuelSession session = new DuelSession(
                DuelMode.FFA,
                List.of(DuelSide.of("Alice", ALICE), DuelSide.of("Bob", BOB)),
                names(ALICE, BOB),
                DuelOptions.defaults(),
                DuelSession.State.COUNTDOWN);

        session.activate();

        assertTrue(session.isActive());
        assertFalse(session.isCountdown());
    }

    @Test
    void rejectsInvalidSideConfigurations() {
        assertThrows(IllegalArgumentException.class, () -> new DuelSession(
                DuelMode.FFA,
                List.of(DuelSide.of("Alice", ALICE)),
                names(ALICE),
                DuelOptions.defaults(),
                DuelSession.State.ACTIVE));
        assertThrows(IllegalArgumentException.class, () -> new DuelSession(
                DuelMode.FFA,
                List.of(DuelSide.of("Alice", ALICE, BOB), DuelSide.of("Carol", CAROL)),
                names(ALICE, BOB, CAROL),
                DuelOptions.defaults(),
                DuelSession.State.ACTIVE));
        assertThrows(IllegalArgumentException.class, () -> new DuelSession(
                DuelMode.FFA,
                List.of(DuelSide.of("Alice", ALICE), DuelSide.of("Alice2", ALICE)),
                names(ALICE),
                DuelOptions.defaults(),
                DuelSession.State.ACTIVE));
    }

    @Test
    void rejectsMissingParticipantName() {
        assertThrows(IllegalArgumentException.class, () -> new DuelSession(
                DuelMode.FFA,
                List.of(DuelSide.of("Alice", ALICE), DuelSide.of("Bob", BOB)),
                Map.of(ALICE, "Alice"),
                DuelOptions.defaults(),
                DuelSession.State.ACTIVE));
    }

    @Test
    void optionsAreRetained() {
        DuelSession session = new DuelSession(
                DuelMode.FFA,
                List.of(DuelSide.of("Alice", ALICE), DuelSide.of("Bob", BOB)),
                names(ALICE, BOB),
                new DuelOptions(true),
                DuelSession.State.ACTIVE);

        assertTrue(session.options().fixedLoadout());
    }

    @Test
    void sideNamesAreTrimmedAndMembersAreCopied() {
        DuelSide side = DuelSide.of(" 赤 ", ALICE);

        assertEquals("赤", side.name());
        assertEquals(List.of(ALICE), side.members());
    }
}
