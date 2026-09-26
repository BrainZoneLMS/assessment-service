package com.brainzone.assessment.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

public record EnrollmentCheckResponse(
    Boolean isEnrolled,
    String enrollmentStatus,
    BigDecimal progressPercent,
    Boolean isUnlocked,
    String lockedReason,
    Instant enrolledAt
) {}