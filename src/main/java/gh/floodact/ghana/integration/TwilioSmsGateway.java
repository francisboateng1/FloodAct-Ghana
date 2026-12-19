package gh.floodact.ghana.integration;

import gh.floodact.ghana.core.AppConfig;
import gh.floodact.ghana.domain.AlertRecord;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

/** Submits only human-authorised alerts. Provider acceptance is not proof of handset delivery. */
public final class TwilioSmsGateway {
    private final AppConfig config;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();
    public TwilioSmsGateway(AppConfig config) { this.config = config; }

    public String submit(AlertRecord alert) throws Exception {
        requireAuthorised(alert);
        if (!config.twilioConfigured()) throw new IllegalStateException("Twilio is not configured.");
        if (alert.recipient() == null || !alert.recipient().matches("\\+[1-9][0-9]{7,14}")) {
            throw new IllegalArgumentException("Recipient must be an E.164 phone number, including country code.");
        }
        String url = "https://api.twilio.com/2010-04-01/Accounts/" + config.twilioAccountSid() + "/Messages.json";
        String message = "FLOODACT GHANA | " + alert.severity() + " | " + alert.region() + " / " + alert.district() + " | " + alert.message();
        String body = "To=" + encode(alert.recipient()) + "&From=" + encode(config.twilioFromNumber()) + "&Body=" + encode(message);
        HttpResponse<String> response = http.send(request(url, body), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("Twilio SMS submission failed (HTTP " + response.statusCode() + "): " + truncate(response.body()));
        }
        return "Twilio accepted the SMS request (HTTP " + response.statusCode() + "). Check its delivery callback/status; handset delivery is not confirmed here.";
    }

    static void requireAuthorised(AlertRecord alert) {
        if (alert == null || !"AUTHORISED".equals(alert.status())) throw new IllegalStateException("Only a human-authorised alert can be transmitted.");
    }
    private HttpRequest request(String url, String body) {
        String auth = Base64.getEncoder().encodeToString((config.twilioAccountSid() + ":" + config.twilioAuthToken()).getBytes(StandardCharsets.UTF_8));
        return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(45))
                .header("Authorization", "Basic " + auth)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
    }
    static String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8); }
    static String truncate(String value) { return value == null ? "" : value.substring(0, Math.min(500, value.length())); }
}
