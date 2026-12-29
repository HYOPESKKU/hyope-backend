package com.hyope.hyopeserver.entity.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 근거 문장의 종류와 보관 기간. 기관과 협약할 때 확정한다. */
@Getter
@RequiredArgsConstructor
public enum EvidenceKind {
    GENERAL(30), CRISIS(90), ABUSE(90);

    private final int retentionDays;
}
