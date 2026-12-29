package com.thinklab.domain.exception;

import com.thinklab.kit.web.GlobalExceptionHandler;
import io.micronaut.http.HttpHeaders;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ErrorContractTest {

    private GlobalExceptionHandler exceptionHandler;
    private HttpRequest<?> request;
    private HttpHeaders headers;

    @BeforeEach
    void setUp() {
        exceptionHandler = new GlobalExceptionHandler(List.of());
        request = Mockito.mock(HttpRequest.class);
        headers = Mockito.mock(HttpHeaders.class);
        Mockito.when(request.getPath()).thenReturn("/it-alerting/v1/test");
        Mockito.when(request.getAttribute(Mockito.eq("traceId"), Mockito.eq(String.class))).thenReturn(Optional.empty());
        Mockito.when(request.getHeaders()).thenReturn(headers);
        Mockito.when(headers.get("X-Trace-Id")).thenReturn(null);
    }

    private Map<String, Object> assertProblem(HttpResponse<Map<String, Object>> response, HttpStatus status, String code) {
        assertNotNull(response);
        assertEquals(status, response.getStatus());
        Map<String, Object> body = response.body();
        assertNotNull(body);
        assertEquals(status.getCode(), body.get("status"));
        assertEquals(code, body.get("error_code"));
        assertEquals("/it-alerting/v1/test", body.get("instance"));
        assertNotNull(body.get("timestamp"));
        assertNotNull(body.get("title"));
        assertNotNull(body.get("type"));
        return body;
    }

    @Test
    @DisplayName("AlertNotFoundException maps to 404 with ERR-ALR-00404")
    void notFound() {
        UUID id = UUID.randomUUID();

        Map<String, Object> body = assertProblem(exceptionHandler.handle(request, new AlertNotFoundException(id)),
                HttpStatus.NOT_FOUND, "ERR-ALR-00404");

        assertTrue(body.get("detail").toString().contains(id.toString()));
        assertEquals("https://api.thinklab.com/errors/err-alr-00404", body.get("type"));
    }

    @Test
    @DisplayName("DuplicateAlertException maps to 409 with ERR-ALR-00409")
    void conflict() {
        assertProblem(exceptionHandler.handle(request, new DuplicateAlertException("dup")), HttpStatus.CONFLICT, "ERR-ALR-00409");
    }

    @Test
    @DisplayName("InvalidAlertStatusException maps to 409 Conflict with ERR-ALR-00409 (AST-03)")
    void stateConflictIs409() {
        Map<String, Object> body = assertProblem(exceptionHandler.handle(request, new InvalidAlertStatusException("Illegal transition")),
                HttpStatus.CONFLICT, "ERR-ALR-00409");

        assertEquals("Illegal transition", body.get("detail"));
    }

    @Test
    @DisplayName("AlertAccessDeniedException maps to 403 with ERR-ALR-00403")
    void forbidden() {
        assertProblem(exceptionHandler.handle(request, new AlertAccessDeniedException("Staff only.")), HttpStatus.FORBIDDEN, "ERR-ALR-00403");
    }

    @Test
    @DisplayName("UpstreamUnavailableException maps to 502 with ERR-ALR-00502")
    void badGateway() {
        assertProblem(exceptionHandler.handle(request, new UpstreamUnavailableException("The health monitor could not be read.")), HttpStatus.BAD_GATEWAY, "ERR-ALR-00502");
    }

    @Test
    @DisplayName("AlertNotFoundException also accepts a message of its own")
    void withItsOwnMessage() {
        assertProblem(exceptionHandler.handle(request, new AlertNotFoundException("x")), HttpStatus.NOT_FOUND, "ERR-ALR-00404");
    }
}
