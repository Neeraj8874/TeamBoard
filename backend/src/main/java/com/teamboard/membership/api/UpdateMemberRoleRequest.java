package com.teamboard.membership.api;

import com.teamboard.membership.domain.Role;
import jakarta.validation.constraints.NotNull;

/**
 * @param role the new role; OWNER is refused (ownership changes only by transfer)
 */
public record UpdateMemberRoleRequest(@NotNull Role role) {}
