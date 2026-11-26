package com.teamboard.org.application;

import com.teamboard.membership.domain.Role;
import com.teamboard.org.domain.Organization;

/**
 * An organization as seen by one of its members.
 *
 * @param organization the organization
 * @param role the member's role in it
 */
public record OrganizationMembershipView(Organization organization, Role role) {}
