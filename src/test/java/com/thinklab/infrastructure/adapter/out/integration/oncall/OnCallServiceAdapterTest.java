package com.thinklab.infrastructure.adapter.out.integration.oncall;

import com.thinklab.domain.exception.UpstreamUnavailableException;
import com.thinklab.infrastructure.adapter.out.integration.NeighbourTokenFilter;
import com.thinklab.infrastructure.adapter.out.integration.oncall.OnCallServiceAdapter.IncidentCallApiRequest;
import com.thinklab.infrastructure.adapter.out.integration.oncall.OnCallServiceAdapter.IncidentCallApiResponse;
import com.thinklab.kit.security.ServiceTokenProvider;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The incident goes to it-on-call as the service identity, and what it answers never leaks (ADR-045). */
class OnCallServiceAdapterTest {

    private final UUID tenant = UUID.randomUUID();
    private final UUID schedule = UUID.randomUUID();
    private final UUID incident = UUID.randomUUID();
    private final OnCallApiClient client = mock(OnCallApiClient.class);
    private final OnCallServiceAdapter adapter = new OnCallServiceAdapter(client);

    private void answers(Mono<IncidentCallApiResponse> answer) {
        when(client.call(tenant.toString(), "system:alerting", new IncidentCallApiRequest(schedule, incident))).thenReturn(answer);
    }

    private static HttpClientResponseException refused(HttpStatus status) {
        return new HttpClientResponseException("secret detail", HttpResponse.status(status).body("secret detail"));
    }

    @Test
    @DisplayName("a call that began, or that was already open, is true; a conflict is false: there is nobody to call")
    void calls() {
        answers(Mono.just(new IncidentCallApiResponse(UUID.randomUUID())));
        StepVerifier.create(adapter.call(tenant, schedule, incident)).expectNext(true).verifyComplete();

        answers(Mono.error(refused(HttpStatus.CONFLICT)));
        StepVerifier.create(adapter.call(tenant, schedule, incident)).expectNext(false).verifyComplete();
    }

    @Test
    @DisplayName("any other refusal names the status, and an unreachable service says so: neither repeats the answer")
    void failures() {
        answers(Mono.error(refused(HttpStatus.NOT_FOUND)));
        StepVerifier.create(adapter.call(tenant, schedule, incident)).expectErrorSatisfies(error -> {
            assertInstanceOf(UpstreamUnavailableException.class, error);
            assertEquals("The on-call service did not take the incident (HTTP 404).", error.getMessage());
        }).verify();

        answers(Mono.error(new IllegalStateException("secret detail")));
        StepVerifier.create(adapter.call(tenant, schedule, incident)).expectErrorSatisfies(error ->
                assertEquals("The on-call service did not take the incident.", error.getMessage())).verify();
    }

    @Test
    @DisplayName("the call carries the token of this service")
    void token() {
        ServiceTokenProvider tokens = mock(ServiceTokenProvider.class);
        when(tokens.token()).thenReturn("t0ken");
        var request = HttpRequest.GET("/");

        new NeighbourTokenFilter(tokens).addServiceToken(request);

        assertEquals("Bearer t0ken", request.getHeaders().get("Authorization"));
    }
}
