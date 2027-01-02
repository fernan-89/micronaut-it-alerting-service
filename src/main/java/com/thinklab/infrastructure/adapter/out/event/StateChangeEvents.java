package com.thinklab.infrastructure.adapter.out.event;

import com.thinklab.kit.events.OutboxEvent;
import com.thinklab.kit.events.OutboxStore;
import io.micronaut.core.annotation.Nullable;
import io.micronaut.serde.ObjectMapper;
import io.micronaut.serde.annotation.Serdeable;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * Tells the platform when an alert is opened, changes status or ends (ADR-046). It carries what the thing is and how it stands, and never a word that somebody wrote.
 * The change itself is already stored: an event that cannot be kept is logged and never fails the request.
 */
@Singleton
public class StateChangeEvents {

    static final String SUBJECT = "thinklab.it-alerting.alert.state-changed";
    private static final Set<String> ENDS = Set.of("RESOLVED");
    private static final Logger log = LoggerFactory.getLogger(StateChangeEvents.class);

    private final OutboxStore outbox;
    private final ObjectMapper json;

    public StateChangeEvents(OutboxStore outbox, ObjectMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    /** @param from the status before, or null when it was just opened; the same as {@code to} says nothing */
    public Mono<Void> publish(UUID organisationId, UUID id, Enum<?> from, Enum<?> to) {
        if (from == to) {
            return Mono.empty();
        }
        String phase = from == null ? "opened" : ENDS.contains(to.name()) ? "closed" : "changed";
        StateChanged event = new StateChanged(UUID.randomUUID(), organisationId, "alert." + phase, id, from == null ? null : from.name(), to.name(), null, Instant.now());
        return Mono.fromCallable(() -> new OutboxEvent(event.eventId(), SUBJECT, json.writeValueAsString(event), event.occurredAt(), null, 0))
                .flatMap(outbox::append)
                .onErrorResume(failure -> {
                    log.warn("[EVENTS] The event {} of alert {} could not be kept: {}", event.type(), id, failure.getMessage());
                    return Mono.empty();
                })
                .then();
    }

    @Serdeable
    record StateChanged(UUID eventId, UUID organisationId, String type, UUID id, @Nullable String from, String status, @Nullable String priority, Instant occurredAt) {
    }
}
