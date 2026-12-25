package dev.thephonemod.net;

import dev.thephonemod.proto.Proto;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToLongFunction;

public final class CommentThreads {
    public static final int SHOWN_REPLIES = 2;

    private CommentThreads() {
    }

    public static Map<Long, Long> readParents(Proto.Reader r) throws IOException {
        Map<Long, Long> out = new HashMap<>();
        if (!r.more()) {
            return out;
        }

        for (int n = r.i(); n > 0; n--) {
            long id = r.l();
            long parent = r.l();
            if (parent != id) {
                out.put(id, parent);
            }
        }

        return out;
    }

    public static <T> List<Row<T>> rows(List<T> list, ToLongFunction<T> id, ToLongFunction<T> parent, Set<Long> expanded, int shown) {
        Map<Long, T> byId = new HashMap<>();

        for (T c : list) {
            byId.put(id.applyAsLong(c), c);
        }

        Map<Long, List<T>> kids = new LinkedHashMap<>();
        List<T> tops = new ArrayList<>();

        for (T c : list) {
            long root = root(c, byId, id, parent);
            if (root == id.applyAsLong(c)) {
                tops.add(c);
            } else {
                kids.computeIfAbsent(root, k -> new ArrayList<>()).add(c);
            }
        }

        List<Row<T>> rows = new ArrayList<>();

        for (T c : tops) {
            long cid = id.applyAsLong(c);
            rows.add(new Row<>(c, false, cid, 0));
            List<T> replies = kids.getOrDefault(cid, List.of());
            boolean all = expanded.contains(cid) || replies.size() <= shown;
            int n = all ? replies.size() : shown;

            for (int i = 0; i < n; i++) {
                rows.add(new Row<>(replies.get(i), true, cid, 0));
            }

            if (!all) {
                rows.add(new Row<>(null, true, cid, replies.size() - shown));
            }
        }

        return rows;
    }

    public static <T> long root(T c, Map<Long, T> byId, ToLongFunction<T> id, ToLongFunction<T> parent) {
        T at = c;

        for (int i = 0; i < 8; i++) {
            long p = parent.applyAsLong(at);
            T up = p == 0L ? null : byId.get(p);
            if (up == null || up == at) {
                break;
            }

            at = up;
        }

        return id.applyAsLong(at);
    }

    public record Row<T>(T comment, boolean reply, long thread, int more) {
    }
}
