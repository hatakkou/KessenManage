package dev.kessenmanage.duel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * 進行中（カウントダウン中または決闘中）の決闘 1 回分の状態。
 * Bukkit に依存しないため単体テストできる。
 */
public final class DuelSession {
    public enum State {
        COUNTDOWN,
        ACTIVE
    }

    private final DuelMode mode;
    private final List<DuelSide> sides;
    private final List<UUID> participants;
    private final Map<UUID, Integer> sideByPlayer;
    private final Map<UUID, String> participantNames;
    private final DuelOptions options;
    private final Set<UUID> eliminated = new LinkedHashSet<>();
    private State state;

    public DuelSession(
            DuelMode mode,
            List<DuelSide> sides,
            Map<UUID, String> participantNames,
            DuelOptions options,
            State initialState
    ) {
        this.mode = Objects.requireNonNull(mode, "mode");
        Objects.requireNonNull(sides, "sides");
        Objects.requireNonNull(participantNames, "participantNames");
        this.options = Objects.requireNonNull(options, "options");
        this.state = Objects.requireNonNull(initialState, "initialState");

        if (sides.size() < 2) {
            throw new IllegalArgumentException("a duel needs at least two sides");
        }
        List<DuelSide> sideCopy = new ArrayList<>(sides.size());
        List<UUID> participantList = new ArrayList<>();
        Map<UUID, Integer> sideIndex = new LinkedHashMap<>();
        for (int sideIndexValue = 0; sideIndexValue < sides.size(); sideIndexValue++) {
            DuelSide side = Objects.requireNonNull(sides.get(sideIndexValue), "side");
            if (mode == DuelMode.FFA && side.members().size() != 1) {
                throw new IllegalArgumentException("FFA sides must contain exactly one player");
            }
            sideCopy.add(side);
            for (UUID member : side.members()) {
                if (sideIndex.putIfAbsent(member, sideIndexValue) != null) {
                    throw new IllegalArgumentException("duplicate participant: " + member);
                }
                participantList.add(member);
            }
        }

        Map<UUID, String> nameCopy = new LinkedHashMap<>();
        for (UUID participant : participantList) {
            String name = participantNames.get(participant);
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("missing participant name: " + participant);
            }
            nameCopy.put(participant, name);
        }

        this.sides = List.copyOf(sideCopy);
        this.participants = List.copyOf(participantList);
        this.sideByPlayer = Collections.unmodifiableMap(sideIndex);
        this.participantNames = Collections.unmodifiableMap(nameCopy);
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

    public DuelSide side(int sideIndex) {
        return sides.get(sideIndex);
    }

    public State state() {
        return state;
    }

    public boolean isCountdown() {
        return state == State.COUNTDOWN;
    }

    public boolean isActive() {
        return state == State.ACTIVE;
    }

    /**
     * カウントダウンを終えて決闘を開始する。
     */
    public void activate() {
        this.state = State.ACTIVE;
    }

    public List<UUID> participants() {
        return participants;
    }

    public int participantCount() {
        return participants.size();
    }

    public boolean isParticipant(UUID playerId) {
        return sideByPlayer.containsKey(playerId);
    }

    /**
     * プレイヤーが所属する陣営の番号。参加者でなければ -1。
     */
    public int sideIndexOf(UUID playerId) {
        Integer index = sideByPlayer.get(playerId);
        return index == null ? -1 : index;
    }

    public String nameOf(UUID playerId) {
        return participantNames.get(playerId);
    }

    public Map<UUID, String> participantNames() {
        return participantNames;
    }

    public boolean isEliminated(UUID playerId) {
        return eliminated.contains(playerId);
    }

    /**
     * 参加者を脱落させる。
     *
     * @return 新たに脱落した場合は true（参加者でない・すでに脱落済みなら false）
     */
    public boolean eliminate(UUID playerId) {
        if (!isParticipant(playerId)) {
            return false;
        }
        return eliminated.add(playerId);
    }

    /**
     * 指定した陣営でまだ脱落していないメンバー。
     */
    public List<UUID> aliveMembers(int sideIndex) {
        List<UUID> alive = new ArrayList<>();
        for (UUID member : sides.get(sideIndex).members()) {
            if (!eliminated.contains(member)) {
                alive.add(member);
            }
        }
        return List.copyOf(alive);
    }

    /**
     * 生存者が 1 人以上いる陣営の番号。
     */
    public List<Integer> aliveSideIndices() {
        List<Integer> aliveSides = new ArrayList<>();
        for (int index = 0; index < sides.size(); index++) {
            for (UUID member : sides.get(index).members()) {
                if (!eliminated.contains(member)) {
                    aliveSides.add(index);
                    break;
                }
            }
        }
        return List.copyOf(aliveSides);
    }

    /**
     * 生存者が残っている陣営の数。
     */
    public int aliveSideCount() {
        return aliveSideIndices().size();
    }

    /**
     * 生存者が 1 陣営だけならその番号、それ以外（複数または全滅）なら -1。
     */
    public int winnerSideIndex() {
        List<Integer> aliveSides = aliveSideIndices();
        return aliveSides.size() == 1 ? aliveSides.get(0) : -1;
    }

    /**
     * まだ脱落していない参加者。
     */
    public List<UUID> livingParticipants() {
        List<UUID> living = new ArrayList<>();
        for (UUID participant : participants) {
            if (!eliminated.contains(participant)) {
                living.add(participant);
            }
        }
        return List.copyOf(living);
    }
}
