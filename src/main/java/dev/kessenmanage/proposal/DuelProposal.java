package dev.kessenmanage.proposal;

import dev.kessenmanage.duel.DuelMode;
import dev.kessenmanage.duel.DuelOptions;
import dev.kessenmanage.duel.DuelSide;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * 参加者の承認を待っている決闘の申請 1 件分。
 * Bukkit に依存しないため単体テストできる。
 */
public final class DuelProposal {
    private final String code;
    private final DuelMode mode;
    private final List<DuelSide> sides;
    private final List<UUID> participants;
    private final Map<UUID, String> names;
    private final UUID proposer;
    private final String proposerName;
    private final Set<UUID> accepted;
    private final long createdAtMillis;
    private final DuelOptions options;

    public DuelProposal(
            String code,
            DuelMode mode,
            List<DuelSide> sides,
            Map<UUID, String> names,
            UUID proposer,
            String proposerName,
            Set<UUID> accepted,
            long createdAtMillis,
            DuelOptions options
    ) {
        Objects.requireNonNull(code, "code");
        if (code.isBlank()) {
            throw new IllegalArgumentException("code must not be blank");
        }
        this.code = code;
        this.mode = Objects.requireNonNull(mode, "mode");
        this.options = Objects.requireNonNull(options, "options");
        Objects.requireNonNull(sides, "sides");
        Objects.requireNonNull(names, "names");
        this.proposer = Objects.requireNonNull(proposer, "proposer");
        if (proposerName == null || proposerName.isBlank()) {
            throw new IllegalArgumentException("proposerName must not be blank");
        }
        this.proposerName = proposerName.trim();
        Objects.requireNonNull(accepted, "accepted");
        if (createdAtMillis < 0L) {
            throw new IllegalArgumentException("createdAtMillis must not be negative");
        }
        this.createdAtMillis = createdAtMillis;

        if (sides.size() < 2) {
            throw new IllegalArgumentException("a proposal needs at least two sides");
        }
        List<DuelSide> sideCopy = new ArrayList<>(sides.size());
        List<UUID> participantList = new ArrayList<>();
        Set<UUID> seen = new LinkedHashSet<>();
        for (DuelSide side : sides) {
            Objects.requireNonNull(side, "side");
            if (mode == DuelMode.FFA && side.members().size() != 1) {
                throw new IllegalArgumentException("FFA sides must contain exactly one player");
            }
            sideCopy.add(side);
            for (UUID member : side.members()) {
                if (!seen.add(member)) {
                    throw new IllegalArgumentException("duplicate participant: " + member);
                }
                participantList.add(member);
            }
        }

        Map<UUID, String> nameCopy = new LinkedHashMap<>();
        for (UUID participant : participantList) {
            String name = names.get(participant);
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("missing participant name: " + participant);
            }
            nameCopy.put(participant, name);
        }

        Set<UUID> acceptedCopy = new LinkedHashSet<>();
        for (UUID acceptedPlayer : accepted) {
            if (!seen.contains(acceptedPlayer)) {
                throw new IllegalArgumentException("accepted player is not a participant: " + acceptedPlayer);
            }
            acceptedCopy.add(acceptedPlayer);
        }

        this.sides = List.copyOf(sideCopy);
        this.participants = List.copyOf(participantList);
        this.names = Collections.unmodifiableMap(nameCopy);
        this.accepted = acceptedCopy;
    }

    public String code() {
        return code;
    }

    public DuelMode mode() {
        return mode;
    }

    public DuelOptions options() {
        return options;
    }

    public List<DuelSide> sides() {
        return sides;
    }

    public List<UUID> participants() {
        return participants;
    }

    public int participantCount() {
        return participants.size();
    }

    public UUID proposer() {
        return proposer;
    }

    public String proposerName() {
        return proposerName;
    }

    public long createdAtMillis() {
        return createdAtMillis;
    }

    public Map<UUID, String> names() {
        return names;
    }

    /**
     * 参加者（または申請者）の表示名。該当しない場合は null。
     */
    public String nameOf(UUID playerId) {
        String name = names.get(playerId);
        if (name != null) {
            return name;
        }
        return proposer.equals(playerId) ? proposerName : null;
    }

    public boolean isProposer(UUID playerId) {
        return proposer.equals(playerId);
    }

    public boolean isParticipant(UUID playerId) {
        return names.containsKey(playerId);
    }

    /**
     * 申請者または参加者としてこの申請に関わっているか。
     */
    public boolean isInvolved(UUID playerId) {
        return isProposer(playerId) || isParticipant(playerId);
    }

    /**
     * 申請者または参加者のどちらかが指定したプレイヤー集合に含まれるか。
     */
    public boolean involves(Collection<UUID> playerIds) {
        if (playerIds.contains(proposer)) {
            return true;
        }
        for (UUID participant : participants) {
            if (playerIds.contains(participant)) {
                return true;
            }
        }
        return false;
    }

    public boolean isAccepted(UUID playerId) {
        return accepted.contains(playerId);
    }

    /**
     * 参加者を 1 人承認済みにする。
     *
     * @return 新たに承認された場合は true
     */
    public boolean accept(UUID playerId) {
        if (!isParticipant(playerId)) {
            return false;
        }
        return accepted.add(playerId);
    }

    public int acceptedCount() {
        return accepted.size();
    }

    public boolean isFullyAccepted() {
        for (UUID participant : participants) {
            if (!accepted.contains(participant)) {
                return false;
            }
        }
        return true;
    }

    public List<UUID> pendingParticipants() {
        List<UUID> pending = new ArrayList<>();
        for (UUID participant : participants) {
            if (!accepted.contains(participant)) {
                pending.add(participant);
            }
        }
        return List.copyOf(pending);
    }

    public List<UUID> acceptedParticipants() {
        List<UUID> acceptedList = new ArrayList<>();
        for (UUID participant : participants) {
            if (accepted.contains(participant)) {
                acceptedList.add(participant);
            }
        }
        return List.copyOf(acceptedList);
    }

    /**
     * 期限までの残り秒数（切り上げ、期限切れなら 0）。
     */
    public long remainingSeconds(long nowMillis, int timeoutSeconds) {
        long deadline = createdAtMillis + timeoutSeconds * 1000L;
        long remainingMillis = deadline - nowMillis;
        if (remainingMillis <= 0L) {
            return 0L;
        }
        return (remainingMillis + 999L) / 1000L;
    }
}
