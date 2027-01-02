package com.thinklab.infrastructure.adapter.out.integration.oncall;

import com.thinklab.domain.exception.UpstreamUnavailableException;
import com.thinklab.domain.port.OnCallPort;
import io.micronaut.core.annotation.Introspected;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Header;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import io.micronaut.serde.annotation.Serdeable;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.util.UUID;

/** Adapter to it-on-call (ADR-045), as the service identity {@code system:alerting}. A failure says which status and never repeats its answer. */
@Singleton
public class OnCallServiceAdapter implements OnCallPort {

    private static final Logger log = LoggerFactory.getLogger(OnCallServiceAdapter.class);
    static final String EXECUTOR = "system:alerting";

    private final OnCallApiClient client;

    public OnCallServiceAdapter(OnCallApiClient client) {
        this.client = client;
    }

    @Override
    public Mono<Boolean> call(UUID organisationId, UUID scheduleId, UUID incidentId) {
        return client.call(organisationId.toString(), EXECUTOR, new IncidentCallApiRequest(scheduleId, incidentId))
                .map(call -> true)
                .onErrorResume(OnCallServiceAdapter::isConflict, conflict -> Mono.just(false))
                .onErrorMap(OnCallServiceAdapter::unavailable);
    }

    private static boolean isConflict(Throwable error) {
        return error instanceof HttpClientResponseException http && http.getStatus() == HttpStatus.CONFLICT;
    }

    private static UpstreamUnavailableException unavailable(Throwable error) {
        String status = error instanceof HttpClientResponseException http ? " (HTTP " + http.getStatus().getCode() + ")" : "";
        log.warn("[INTEGRATION] The on-call service did not take the incident{}: {}", status, error.getClass().getSimpleName());
        return new UpstreamUnavailableException("The on-call service did not take the incident" + status + ".");
    }

    @Serdeable
    @Introspected
    public record IncidentCallApiRequest(UUID scheduleId, UUID incidentId) {}

    @Serdeable
    @Introspected
    public record IncidentCallApiResponse(UUID id) {}
}

@Client(id = "it-on-call-service", path = "/it-on-call/v1")
interface OnCallApiClient {

    @Post("/incident-call/initiate")
    Mono<OnCallServiceAdapter.IncidentCallApiResponse> call(@Header("X-Tenant-Id") String tenant, @Header("X-Executor") String executor,
                                                            @Body OnCallServiceAdapter.IncidentCallApiRequest request);
}
