package dev.kessenmanage.duel;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * 決闘の 1 陣営（1対1・バトルロイヤルではプレイヤー 1 人、チーム戦では 1 チーム）。
 *
 * @param name    表示名（プレイヤー名またはチーム名）
 * @param members 所属するプレイヤーの UUID（順序を保持）
 */
public record DuelSide(String name, List<UUID> members) {
    public DuelSide {
        Objects.requireNonNull(name, "name");
        name = name.trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("side name must not be blank");
        }
        Objects.requireNonNull(members, "members");
        if (members.isEmpty()) {
            throw new IllegalArgumentException("side members must not be empty");
        }
        members = List.copyOf(members);
    }

    public static DuelSide of(String name, UUID... members) {
        return new DuelSide(name, List.of(members));
    }
}
