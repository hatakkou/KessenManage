package dev.kessenmanage.duel;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * /kessen team &lt;players...&gt; vs &lt;players...&gt; [vs ...] の引数をチーム分けに変換する。
 */
public final class TeamParser {
    private static final String SEPARATOR = "vs";
    private static final String USAGE = "使い方: /kessen team <チーム1のプレイヤー...> vs <チーム2のプレイヤー...> [vs ...]";

    /**
     * パース結果。成功時は error が null、失敗時は teams が空。
     */
    public record Result(List<List<String>> teams, String error) {
        public boolean success() {
            return error == null;
        }

        static Result success(List<List<String>> teams) {
            return new Result(List.copyOf(teams), null);
        }

        static Result failure(String error) {
            return new Result(List.of(), error);
        }
    }

    private TeamParser() {
    }

    public static Result parse(List<String> args, int maxTeams) {
        if (args == null || args.isEmpty()) {
            return Result.failure(USAGE);
        }

        List<List<String>> teams = new ArrayList<>();
        List<String> current = new ArrayList<>();
        for (String raw : args) {
            if (raw == null || raw.isBlank()) {
                return Result.failure("空のプレイヤー名は指定できません。" + USAGE);
            }
            String token = raw.trim();
            if (token.equalsIgnoreCase(SEPARATOR)) {
                if (current.isEmpty()) {
                    return Result.failure("'" + SEPARATOR + "' の前と後にはプレイヤー名を指定してください。" + USAGE);
                }
                teams.add(List.copyOf(current));
                current.clear();
            } else {
                current.add(token);
            }
        }
        if (current.isEmpty()) {
            return Result.failure("'" + SEPARATOR + "' の後にはプレイヤー名を指定してください。" + USAGE);
        }
        teams.add(List.copyOf(current));

        if (teams.size() < 2) {
            return Result.failure("チーム戦には '" + SEPARATOR + "' で区切った 2 つ以上のチームが必要です。" + USAGE);
        }
        if (maxTeams > 0 && teams.size() > maxTeams) {
            return Result.failure("チームは最大 " + maxTeams + " チームまでです。");
        }

        Set<String> seen = new HashSet<>();
        for (List<String> team : teams) {
            for (String name : team) {
                if (!seen.add(name.toLowerCase(Locale.ROOT))) {
                    return Result.failure("同じプレイヤーを複数回指定することはできません: " + name);
                }
            }
        }

        return Result.success(teams);
    }
}
