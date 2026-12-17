package com.medikart.user;

import com.medikart.common.ApiPaths;
import com.medikart.common.error.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The account of the caller (report §10.2, "Account"): {@code POST}, {@code GET} and {@code PATCH}
 * {@code /users/me}. Who may call them is decided in {@code security.SecurityConfig}; the account is
 * always the one of the token, never one named in the request.
 */
@RestController
@RequestMapping(ApiPaths.BASE + "/users/me")
class UserController {

    private final UserService service;

    UserController(UserService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(
            summary = "Create the account, or read it (first login)",
            description = "Any valid Firebase token. Creates the patient account of the token's identity: phone or"
                    + " verified email come from the token, never from the body. Idempotent: if the account exists"
                    + " it is returned unchanged (200) and nothing of the body is stored. Role PATIENT, profile not"
                    + " completed. The consent version is required; its date is set by the server.")
    @ApiResponse(responseCode = "201", description = "Account created")
    @ApiResponse(responseCode = "200", description = "The account already existed")
    @ApiResponse(
            responseCode = "403",
            description =
                    "Deleted account (ACCOUNT_DELETED), or a sign-in method that cannot create a patient (FORBIDDEN)",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Another account uses this email (EMAIL_EXISTS) or this phone number (PHONE_EXISTS)",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(
            responseCode = "422",
            description = "Missing or invalid consentVersion, locale or timezone (VALIDATION_ERROR)",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    ResponseEntity<UserResponse> create(
            @AuthenticationPrincipal Jwt token,
            // Not required for Spring, so that no body gets the same 422 as a missing field
            @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true) @Valid @RequestBody(required = false)
                    CreateUserRequest request) {
        UserService.Registration registration = service.register(FirebaseIdentity.from(token), request);
        return ResponseEntity.status(registration.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(UserResponse.of(registration.user()));
    }

    @GetMapping
    @Operation(
            summary = "Read my account",
            description = "Existing, not deleted account (any role). The app calls it when it restores a session.")
    @ApiResponse(responseCode = "200", description = "My account")
    @ApiResponse(
            responseCode = "403",
            description = "No account yet (FORBIDDEN), or deleted account (ACCOUNT_DELETED)",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    UserResponse get(@AuthenticationPrincipal Jwt token) {
        return UserResponse.of(service.get(token.getSubject()));
    }

    @PatchMapping
    @Operation(
            summary = "Change my name, language or timezone",
            description = "Only the fields that are sent change. Giving a name completes the profile.")
    @ApiResponse(responseCode = "200", description = "The account after the change")
    @ApiResponse(
            responseCode = "422",
            description = "Invalid field, or no field at all (VALIDATION_ERROR, with details)",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(
            responseCode = "403",
            description = "No account yet (FORBIDDEN), or deleted account (ACCOUNT_DELETED)",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    UserResponse update(@AuthenticationPrincipal Jwt token, @Valid @RequestBody UpdateUserRequest request) {
        return UserResponse.of(service.updateProfile(token.getSubject(), request));
    }
}
