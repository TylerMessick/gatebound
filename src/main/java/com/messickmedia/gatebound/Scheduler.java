package com.messickmedia.gatebound;

import java.util.ArrayList;
import java.util.List;

/** Runs server tasks a number of ticks later. */
public final class Scheduler {
    private Scheduler() {}

    private static final class Task {
        int left;
        final Runnable run;

        Task(int left, Runnable run) {
            this.left = left;
            this.run = run;
        }
    }

    private static final List<Task> TASKS = new ArrayList<>();

    public static void in(int ticks, Runnable run) {
        TASKS.add(new Task(ticks, run));
    }

    static void tick() {
        List<Task> due = new ArrayList<>();
        TASKS.removeIf(t -> {
            if (--t.left > 0) return false;
            due.add(t);
            return true;
        });
        due.forEach(t -> t.run.run());
    }

    static void clear() {
        TASKS.clear();
    }
}
