package com.medikart.user;

import java.time.Instant;

/**
 * Push token of a device (ERD E2), embedded in {@code users.deviceTokens[]} (at most 5, unique
 * token in the array: enforced by the service that writes them).
 *
 * @param token FCM token
 * @param platform platform of the device
 * @param appVersion app version, may be null
 * @param updatedAt last refresh; tokens older than 60 days are purged
 */
public record DeviceToken(String token, Platform platform, String appVersion, Instant updatedAt) {}
