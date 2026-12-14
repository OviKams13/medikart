package com.medikart.security;

import com.medikart.common.error.ErrorCode;
import com.medikart.common.error.ErrorResponseWriter;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

/**
 * What a bearer token that could not be authenticated answers. A bad token is 401 (the entry
 * point). A token that could not be <em>checked</em> (Google's keys unreachable, database down:
 * {@link AuthenticationServiceException}) is 500 {@code INTERNAL_ERROR}, because the app logs out
 * on a persistent 401 (EF-07). Without this class Spring Security rethrows the latter, and the
 * answer is not in the single error format (plan 4.9).
 */
@Component
class ApiAuthenticationFailureHandler implements AuthenticationFailureHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiAuthenticationFailureHandler.class);

    private final ApiAuthenticationEntryPoint entryPoint;
    private final ErrorResponseWriter writer;

    ApiAuthenticationFailureHandler(ApiAuthenticationEntryPoint entryPoint, ErrorResponseWriter writer) {
        this.entryPoint = entryPoint;
        this.writer = writer;
    }

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
            throws IOException, ServletException {
        if (exception instanceof AuthenticationServiceException) {
            log.error("The token could not be checked", exception);
            writer.write(response, ErrorCode.INTERNAL_ERROR, "Internal server error");
        } else {
            entryPoint.commence(request, response, exception);
        }
    }
}
