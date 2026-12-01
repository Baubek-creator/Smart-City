package kz.shymkent.smartcity.task.domain;

import kz.shymkent.smartcity.shared.exception.ConflictException;
import kz.shymkent.smartcity.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TaskTransitionTest {

    private static Task assigned() {
        var task = new Task(UUID.randomUUID(), "t", "d", UUID.randomUUID());
        task.assign(UUID.randomUUID());
        return task;
    }

    @Test
    void finishedTaskCannotBeReopenedOrAssigned() {
        var task = assigned();
        task.changeStatus(TaskStatus.IN_PROGRESS, null);
        task.changeStatus(TaskStatus.RESOLVED, "done");
        assertThrows(ConflictException.class, () -> task.changeStatus(TaskStatus.ASSIGNED, "x"));
        assertThrows(ConflictException.class, () -> task.assign(UUID.randomUUID()));
    }

    @Test
    void resultIsRequiredWhenAResidentWaits() {
        var task = assigned();
        task.changeStatus(TaskStatus.IN_PROGRESS, null);
        assertThrows(ValidationException.class, () -> task.changeStatus(TaskStatus.RESOLVED, ""));
    }

    @Test
    void changingTheAssigneeKeepsProgress() {
        var task = assigned();
        task.changeStatus(TaskStatus.IN_PROGRESS, null);
        task.assign(UUID.randomUUID());
        assertEquals(TaskStatus.IN_PROGRESS, task.getStatus());
    }

    @Test
    void unassignedTaskClosesWithItsComplaint() {
        var task = new Task(UUID.randomUUID(), "t", "d", UUID.randomUUID());
        assertFalse(task.follow(TaskStatus.IN_PROGRESS));
        assertTrue(task.follow(TaskStatus.RESOLVED));
        assertEquals(TaskStatus.CLOSED, task.getStatus());
    }

    @Test
    void anotherDepartmentStartsFromScratch() {
        var task = assigned();
        var department = UUID.randomUUID();
        task.moveToDepartment(department);
        assertEquals(department, task.getDepartmentId());
        assertNull(task.getAssigneeId());
        assertEquals(TaskStatus.UNASSIGNED, task.getStatus());
    }
}
