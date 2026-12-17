package com.medikart.security;

import com.medikart.common.error.ErrorCode;
import com.medikart.common.error.ErrorResponseWriter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/**
 * 403 in the single error format (report §10.3): {@code ACCOUNT_DELETED} when the token is valid
 * and its account was deleted (plan 5.14), {@code FORBIDDEN} for every other refusal (wrong role,
 * no account yet).
 */
@Component
class ApiAccessDeniedHandler implements AccessDeniedHandler {

    private final ErrorResponseWriter writer;

    ApiAccessDeniedHandler(ErrorResponseWriter writer) {
        this.writer = writer;
    }

    @Override
    public void handle(
            HttpServletRequest request, HttpServletResponse response, AccessDeniedException accessDeniedException)
            throws IOException {
        Authentication caller = SecurityContextHolder.getContext().getAuthentication();
        if (caller instanceof AccountAuthentication account && account.accountDeleted()) {
            writer.write(response, ErrorCode.ACCOUNT_DELETED, "This account was deleted");
            return;
        }
        writer.write(response, ErrorCode.FORBIDDEN, "Access denied");
    }
}
