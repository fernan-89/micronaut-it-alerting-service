package com.thinklab.infrastructure.adapter.out.integration;

import com.thinklab.kit.security.ServiceTokenProvider;
import io.micronaut.context.annotation.Requires;
import io.micronaut.http.HttpHeaders;
import io.micronaut.http.MutableHttpRequest;
import io.micronaut.http.annotation.ClientFilter;
import io.micronaut.http.annotation.RequestFilter;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;

/** The token of this service on the calls to it-on-call, which the filter of the kit does not name yet (kit ADR-010). */
@ClientFilter(serviceId = "it-on-call-service")
@Requires(property = "thinklab.security.enabled", value = "true")
public class NeighbourTokenFilter {

    private final ServiceTokenProvider tokens;

    public NeighbourTokenFilter(ServiceTokenProvider tokens) {
        this.tokens = tokens;
    }

    /** Getting a token can take a blocking HTTP call, which must never hold the event loop that makes the request. */
    @RequestFilter
    @ExecuteOn(TaskExecutors.BLOCKING)
    public void addServiceToken(MutableHttpRequest<?> request) {
        request.getHeaders().set(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.token());
    }
}
