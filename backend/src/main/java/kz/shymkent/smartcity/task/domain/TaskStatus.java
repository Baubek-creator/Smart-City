package kz.shymkent.smartcity.task.domain;

import java.util.Set;

/** Moves a person may request. Assignment, transfer and closing with the complaint have their own methods on Task. */
public enum TaskStatus {
    UNASSIGNED,
    ASSIGNED,
    IN_PROGRESS,
    BLOCKED,
    RESOLVED,
    CLOSED;

    public Set<TaskStatus> next() {
        return switch (this) {
            case ASSIGNED -> Set.of(IN_PROGRESS, BLOCKED);
            case IN_PROGRESS -> Set.of(BLOCKED, RESOLVED);
            case BLOCKED -> Set.of(IN_PROGRESS);
            case RESOLVED -> Set.of(CLOSED);
            case UNASSIGNED, CLOSED -> Set.of();
        };
    }

    public boolean isFinished() {
        return this == RESOLVED || this == CLOSED;
    }
}
