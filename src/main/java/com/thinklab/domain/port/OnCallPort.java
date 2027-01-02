package com.thinklab.domain.port;

import reactor.core.publisher.Mono;

import java.util.UUID;

/** Outbound Port to it-on-call (ADR-045). A failure is {@link com.thinklab.domain.exception.UpstreamUnavailableException}. */
public interface OnCallPort {

    /** Asks for the people of the schedule to be called about the incident: false when there is nobody to call, because somebody took it or the schedule is inactive. */
    Mono<Boolean> call(UUID organisationId, UUID scheduleId, UUID incidentId);
}
