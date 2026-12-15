package dev.pdfix;

import java.util.*;

final class Index {
    record Entry(UUID id, long end) {}
    private final Map<UUID,Entry> active = new HashMap<>();
    private final NavigableSet<Entry> deadlines = new TreeSet<>(
        Comparator.comparingLong(Entry::end).thenComparing(Entry::id));

    int size() { return active.size(); }
    int queued() { return deadlines.size(); }
    void remove(UUID id) {
        Entry old = active.remove(id);
        if (old != null) deadlines.remove(old);
    }
    boolean put(UUID id, long end, int limit) {
        if (!active.containsKey(id) && size() >= limit) return false;
        remove(id);
        Entry next = new Entry(id, end);
        active.put(id, next);
        deadlines.add(next);
        return true;
    }
    Entry poll(long now) {
        if (deadlines.isEmpty() || deadlines.first().end > now) return null;
        Entry e = deadlines.pollFirst();
        active.remove(e.id);
        return e;
    }
    static long deadline(long old, long now, int duration, boolean refresh) {
        return old > now && !refresh ? old : now + duration;
    }
}
