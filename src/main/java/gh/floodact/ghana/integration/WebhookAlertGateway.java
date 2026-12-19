package gh.floodact.ghana.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import gh.floodact.ghana.core.AppConfig;
import gh.floodact.ghana.domain.AlertRecord;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;

/** Signed partner webhook adapter. It requires a real, HTTPS partner endpoint and shared secret. */
public final class WebhookAlertGateway {
    private final AppConfig config;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
    private final ObjectMapper json = new ObjectMapper();
    public WebhookAlertGateway(AppConfig config) { this.config = config; }

    public String submit(AlertRecord alert) throws Exception {
        TwilioSmsGateway.requireAuthorised(alert);
        if (!config.webhookConfigured()) throw new IllegalStateException("Partner webhook URL and signing secret are not configured.");
        URI uri = URI.create(config.alertWebhookUrl());
        if (!"https".equalsIgnoreCase(uri.getScheme())) throw new IllegalArgumentException("Partner alert webhook must use HTTPS.");
        String payload = json.writeValueAsString(Map.of(
                "event", "floodact.alert.authorised", "alertId", alert.id(), "title", alert.title(),
                "region", alert.region(), "district", alert.district(), "severity", alert.severity(),
                "message", alert.message(), "authorisedBy", alert.authorisedBy(), "createdAt", alert.createdAt()));
        String signature = hmac(payload, config.alertWebhookSecret());
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .header("X-FloodAct-Signature", "sha256=" + signature)
                .header("User-Agent", "FloodAct-Ghana/3.0")
                .POST(HttpRequest.BodyPublishers.ofString(payload)).build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) throw new IllegalStateException("Partner webhook returned HTTP " + response.statusCode() + ": " + TwilioSmsGateway.truncate(response.body()));
        return "Partner endpoint accepted the webhook (HTTP " + response.statusCode() + "). Partner-side execution is not confirmed.";
    }

    private static String hmac(String payload, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }
}
