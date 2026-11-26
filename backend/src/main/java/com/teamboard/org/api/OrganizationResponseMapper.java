package com.teamboard.org.api;

import com.teamboard.org.application.OrganizationMembershipView;
import com.teamboard.org.application.PermissionsView;
import com.teamboard.org.domain.Organization;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** Maps organization models to API responses. */
@Mapper
public interface OrganizationResponseMapper {

  OrganizationResponse toResponse(Organization organization);

  @Mapping(target = "id", source = "organization.id")
  @Mapping(target = "name", source = "organization.name")
  @Mapping(target = "slug", source = "organization.slug")
  MyOrganizationResponse toResponse(OrganizationMembershipView view);

  PermissionsResponse toResponse(PermissionsView view);
}
