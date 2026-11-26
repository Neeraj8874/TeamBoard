package com.teamboard.membership.api;

import com.teamboard.membership.application.MemberView;
import org.mapstruct.Mapper;

/** Maps member read models to API responses. */
@Mapper
public interface MemberResponseMapper {

  MemberResponse toResponse(MemberView member);
}
