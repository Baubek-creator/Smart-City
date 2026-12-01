package kz.shymkent.smartcity.user.application;

import kz.shymkent.smartcity.shared.security.Role;

import java.util.UUID;

/**
 * Minimal read model for picking a colleague to assign a task to (mini-project #4, task
 * control system). A full staff directory screen (search, invite, deactivate) is roadmap
 * Phase 4 and still "Not started" -- see CONTINUATION.md; this endpoint exists only to
 * make {@code POST /api/tasks/{id}/assign}'s required {@code assigneeId} discoverable
 * from the UI at all, since without it the Assign action would be un-demoable (no way
 * for a department head to know a colleague's user id).
 */
public record StaffDirectoryEntry(UUID userId, String fullName, String email, Role role, UUID departmentId) {
}
