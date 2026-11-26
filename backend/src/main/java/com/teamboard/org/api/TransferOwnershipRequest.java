package com.teamboard.org.api;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * @param newOwnerId an existing member of the org, who becomes its OWNER
 */
public record TransferOwnershipRequest(@NotNull UUID newOwnerId) {}
