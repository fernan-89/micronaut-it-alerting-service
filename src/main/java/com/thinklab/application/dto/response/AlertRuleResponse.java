package com.thinklab.application.dto.response;

import io.micronaut.core.annotation.Nullable;
import io.micronaut.serde.annotation.Serdeable;

import java.time.Instant;
import java.util.UUID;

@Serdeable
public record AlertRuleResponse(UUID id, UUID organisationId, String name, String source, @Nullable UUID checkId, String impact, String urgency, UUID requesterId, String status,
                                @Nullable String notifyTarget, @Nullable String escalateTarget, @Nullable Integer escalateAfterMinutes, int reopenWithinMinutes,
                                String alertClass, @Nullable String component, @Nullable UUID onCallScheduleId, Instant createdAt, Instant updatedAt) {}
