package com.teamboard.membership.application;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lists an org's members. Authorization (MEMBER_READ) happens before this is called. */
@Service
public class MemberQueryService {

  private final MembershipRepository memberships;

  public MemberQueryService(MembershipRepository memberships) {
    this.memberships = memberships;
  }

  @Transactional(readOnly = true)
  public Page<MemberView> listMembers(UUID orgId, Pageable pageable) {
    return memberships.findMembers(orgId, pageable);
  }
}
