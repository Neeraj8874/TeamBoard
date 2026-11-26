package com.teamboard.org.application;

import com.teamboard.org.domain.Organization;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Persistence port for organizations. The organization row <em>is</em> the tenant, so lookup by id
 * is the tenant-scoped lookup; RLS additionally limits visibility to members.
 */
public interface OrganizationRepository {

  void add(Organization organization);

  void update(Organization organization);

  Optional<Organization> findById(UUID orgId);

  /**
   * Deletes the organization; memberships, invitations, projects, tasks and comments go with it
   * (foreign keys cascade). Only possible inside the org's own tenant context (RLS).
   */
  void delete(UUID orgId);

  /** The organizations {@code userId} belongs to, with their role, by name. */
  Page<OrganizationMembershipView> findAllOf(UUID userId, Pageable pageable);
}
