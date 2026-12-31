package dev.kessenmanage.proposal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.kessenmanage.duel.DuelMode;
import dev.kessenmanage.duel.DuelOptions;
import dev.kessenmanage.duel.DuelSide;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DuelProposalTest {
    private static final UUID ALICE = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID BOB = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID CAROL = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID DAVE = UUID.fromString("00000000-0000-0000-0000-000000000004");

    private static Map<UUID, String> names() {
        Map<UUID, String> names = new LinkedHashMap<>();
        names.put(ALICE, "Alice");
        names.put(BOB, "Bob");
        names.put(CAROL, "Carol");
        names.put(DAVE, "Dave");
        return names;
    }

    @Test
    void participantsMustAcceptForProposalToBeReady() {
        DuelProposal proposal = new DuelProposal(
                "ABC234",
                DuelMode.FFA,
                List.of(DuelSide.of("Alice", ALICE), DuelSide.of("Bob", BOB), DuelSide.of("Carol", CAROL)),
                names(),
                ALICE,
                "Alice",
                Set.of(ALICE),
                1000L,
                DuelOptions.defaults());

        assertEquals("ABC234", proposal.code());
        assertEquals(DuelMode.FFA, proposal.mode());
        assertEquals(3, proposal.participantCount());
        assertEquals(List.of(ALICE, BOB, CAROL), proposal.participants());
        assertEquals(ALICE, proposal.proposer());
        assertEquals("Alice", proposal.proposerName());
        assertTrue(proposal.isProposer(ALICE));
        assertFalse(proposal.isProposer(BOB));
        assertTrue(proposal.isParticipant(BOB));
        assertTrue(proposal.isInvolved(ALICE));
        assertTrue(proposal.involves(Set.of(BOB)));
        assertFalse(proposal.involves(Set.of(DAVE)));
        assertEquals("Bob", proposal.nameOf(BOB));
        assertEquals(1, proposal.acceptedCount());
        assertEquals(List.of(BOB, CAROL), proposal.pendingParticipants());
        assertFalse(proposal.isFullyAccepted());

        assertTrue(proposal.accept(BOB));
        assertFalse(proposal.accept(BOB), "accepting twice should return false");
        assertFalse(proposal.accept(DAVE), "non-participant cannot accept");
        assertEquals(List.of(ALICE, BOB), proposal.acceptedParticipants());
        assertEquals(List.of(CAROL), proposal.pendingParticipants());

        assertTrue(proposal.accept(CAROL));
        assertTrue(proposal.isFullyAccepted());
        assertEquals(3, proposal.acceptedCount());
        assertTrue(proposal.pendingParticipants().isEmpty());
    }

    @Test
    void proposerMayBeAnOrganizerOutsideParticipants() {
        DuelProposal proposal = new DuelProposal(
                "XYZ789",
                DuelMode.FFA,
                List.of(DuelSide.of("Bob", BOB), DuelSide.of("Carol", CAROL)),
                names(),
                ALICE,
                "Alice",
                Set.of(),
                5000L,
                DuelOptions.defaults());

        assertTrue(proposal.isProposer(ALICE));
        assertFalse(proposal.isParticipant(ALICE));
        assertTrue(proposal.isInvolved(ALICE), "proposer is involved even if not participating");
        assertTrue(proposal.isInvolved(BOB));
        assertFalse(proposal.isInvolved(DAVE));
        assertTrue(proposal.involves(Set.of(ALICE)));
        assertTrue(proposal.involves(Set.of(CAROL)));
        assertFalse(proposal.involves(Set.of(DAVE)));
        assertEquals(2, proposal.participantCount());
        assertEquals(List.of(BOB, CAROL), proposal.pendingParticipants());
    }

    @Test
    void remainingSecondsRoundsUpAndExpiresAtDeadline() {
        DuelProposal proposal = new DuelProposal(
                "TIME01",
                DuelMode.FFA,
                List.of(DuelSide.of("Alice", ALICE), DuelSide.of("Bob", BOB)),
                names(),
                ALICE,
                "Alice",
                Set.of(ALICE),
                10_000L,
                DuelOptions.defaults());

        assertEquals(60L, proposal.remainingSeconds(10_000L, 60));
        assertEquals(31L, proposal.remainingSeconds(39_000L, 60));
        assertEquals(1L, proposal.remainingSeconds(69_999L, 60));
        assertEquals(0L, proposal.remainingSeconds(70_000L, 60));
        assertEquals(0L, proposal.remainingSeconds(100_000L, 60));
    }

    @Test
    void teamSidesCanContainMultipleMembers() {
        DuelProposal proposal = new DuelProposal(
                "TEAM01",
                DuelMode.TEAM,
                List.of(DuelSide.of("赤", ALICE, BOB), DuelSide.of("青", CAROL)),
                names(),
                ALICE,
                "Alice",
                Set.of(ALICE),
                0L,
                DuelOptions.defaults());

        assertEquals(2, proposal.sides().size());
        assertEquals(List.of(ALICE, BOB, CAROL), proposal.participants());
        assertEquals(3, proposal.participantCount());
    }

    @Test
    void rejectsInvalidProposalData() {
        assertThrows(IllegalArgumentException.class, () -> new DuelProposal(
                "A", DuelMode.FFA, List.of(DuelSide.of("Alice", ALICE)), names(), ALICE, "Alice",
                Set.of(), 0L, DuelOptions.defaults()));
        assertThrows(IllegalArgumentException.class, () -> new DuelProposal(
                "A", DuelMode.FFA,
                List.of(DuelSide.of("Alice", ALICE, BOB), DuelSide.of("Carol", CAROL)),
                names(), ALICE, "Alice", Set.of(), 0L, DuelOptions.defaults()));
        assertThrows(IllegalArgumentException.class, () -> new DuelProposal(
                "A", DuelMode.FFA,
                List.of(DuelSide.of("Alice", ALICE), DuelSide.of("Alice2", ALICE)),
                names(), ALICE, "Alice", Set.of(), 0L, DuelOptions.defaults()));
        assertThrows(IllegalArgumentException.class, () -> new DuelProposal(
                "A", DuelMode.FFA,
                List.of(DuelSide.of("Alice", ALICE), DuelSide.of("Bob", BOB)),
                Map.of(ALICE, "Alice"), ALICE, "Alice", Set.of(), 0L, DuelOptions.defaults()));
        assertThrows(IllegalArgumentException.class, () -> new DuelProposal(
                "A", DuelMode.FFA,
                List.of(DuelSide.of("Alice", ALICE), DuelSide.of("Bob", BOB)),
                names(), ALICE, "Alice", Set.of(DAVE), 0L, DuelOptions.defaults()));
        assertThrows(IllegalArgumentException.class, () -> new DuelProposal(
                " ", DuelMode.FFA,
                List.of(DuelSide.of("Alice", ALICE), DuelSide.of("Bob", BOB)),
                names(), ALICE, "Alice", Set.of(), 0L, DuelOptions.defaults()));
        assertThrows(IllegalArgumentException.class, () -> new DuelProposal(
                "A", DuelMode.FFA,
                List.of(DuelSide.of("Alice", ALICE), DuelSide.of("Bob", BOB)),
                names(), ALICE, "  ", Set.of(), 0L, DuelOptions.defaults()));
        assertThrows(IllegalArgumentException.class, () -> new DuelProposal(
                "A", DuelMode.FFA,
                List.of(DuelSide.of("Alice", ALICE), DuelSide.of("Bob", BOB)),
                names(), ALICE, "Alice", Set.of(), -1L, DuelOptions.defaults()));
    }

    @Test
    void optionsAreRetained() {
        DuelProposal proposal = new DuelProposal(
                "OPT001",
                DuelMode.FFA,
                List.of(DuelSide.of("Alice", ALICE), DuelSide.of("Bob", BOB)),
                names(),
                ALICE,
                "Alice",
                Set.of(ALICE),
                0L,
                new DuelOptions(true));

        assertTrue(proposal.options().fixedLoadout());
    }

    @Test
    void acceptedSetIsCopied() {
        Set<UUID> accepted = new LinkedHashSet<>();
        accepted.add(ALICE);
        DuelProposal proposal = new DuelProposal(
                "COPY01",
                DuelMode.FFA,
                List.of(DuelSide.of("Alice", ALICE), DuelSide.of("Bob", BOB)),
                names(),
                ALICE,
                "Alice",
                accepted,
                0L,
                DuelOptions.defaults());

        accepted.add(BOB);

        assertFalse(proposal.isAccepted(BOB));
        assertEquals(1, proposal.acceptedCount());
    }
}
