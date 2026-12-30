package com.thinklab.domain.exception;

import com.thinklab.kit.domain.BusinessException;

/** Domain Exception: the health monitor or the incident service refused, or did not answer while the alerting was doing work of its own (the message is what it records). A monitor that is down is told to a caller as the kit's 503. The message names the service and never carries its answer. RFC 7807 mapping: HTTP 502 Bad Gateway. */
public class UpstreamUnavailableException extends BusinessException {

    private static final String ERROR_CODE = "ERR-ALR-00502";

    public UpstreamUnavailableException(String message) {
        super(ERROR_CODE, message);
    }
}
