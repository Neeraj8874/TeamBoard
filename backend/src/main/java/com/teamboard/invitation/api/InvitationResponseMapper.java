package com.teamboard.invitation.api;

import com.teamboard.invitation.application.AcceptedInvitation;
import com.teamboard.invitation.application.InvitationView;
import org.mapstruct.Mapper;

/** Maps invitation read models to API responses. */
@Mapper
public interface InvitationResponseMapper {

  InvitationResponse toResponse(InvitationView invitation);

  AcceptedInvitationResponse toResponse(AcceptedInvitation accepted);
}
