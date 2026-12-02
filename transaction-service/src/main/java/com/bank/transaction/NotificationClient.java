package com.bank.transaction;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Fire-and-forget client: a notification failure never breaks a transfer. */
@Component
public class NotificationClient {
    private static final Logger log = LoggerFactory.getLogger(NotificationClient.class);

    public record NotifyRequest(Long userId, String message) {}

    private final RestClient client;

    public NotificationClient(@Value("${services.notification-url}") @NonNull String baseUrl) {
        this.client = RestClient.builder().baseUrl(baseUrl).build();
    }

    public void notify(Long userId, String message) {
        try {
            client.post().uri("/notify").body(new NotifyRequest(userId, message)).retrieve().toBodilessEntity();
        } catch (Exception e) {
            log.warn("Could not send notification to user {}: {}", userId, e.getMessage());
        }
    }
}
