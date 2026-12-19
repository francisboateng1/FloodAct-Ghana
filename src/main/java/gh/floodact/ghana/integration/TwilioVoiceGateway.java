package gh.floodact.ghana.integration;

import gh.floodact.ghana.core.AppConfig;
import gh.floodact.ghana.domain.AlertRecord;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

/** Places an automated voice call using inline TwiML. It does not provide a full interactive IVR. */
public final class TwilioVoiceGateway {
    private final AppConfig config;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();
    public TwilioVoiceGateway(AppConfig config) { this.config = config; }

    public String submit(AlertRecord alert) throws Exception {
        TwilioSmsGateway.requireAuthorised(alert);
        if (!config.twilioConfigured()) throw new IllegalStateException("Twilio is not configured.");
        if (alert.recipient() == null || !alert.recipient().matches("\\+[1-9][0-9]{7,14}")) throw new IllegalArgumentException("Recipient must be an E.164 phone number.");
        String spoken = "FloodAct Ghana message. Severity " + alert.severity() + ". Area " + alert.region() + ", " + alert.district() + ". " + alert.message() + ". Follow instructions from authorised local emergency services.";
        String twiml = "<Response><Say language=\"en-US\">" + xml(spoken) + "</Say></Response>";
        String url = "https://api.twilio.com/2010-04-01/Accounts/" + config.twilioAccountSid() + "/Calls.json";
        String body = "To=" + TwilioSmsGateway.encode(alert.recipient()) + "&From=" + TwilioSmsGateway.encode(config.twilioFromNumber())
                + "&Twiml=" + TwilioSmsGateway.encode(twiml);
        String auth = Base64.getEncoder().encodeToString((config.twilioAccountSid() + ":" + config.twilioAuthToken()).getBytes(StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(45))
                .header("Authorization", "Basic " + auth).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) throw new IllegalStateException("Twilio call submission failed (HTTP " + response.statusCode() + "): " + TwilioSmsGateway.truncate(response.body()));
        return "Twilio accepted the voice-call request (HTTP " + response.statusCode() + "). Call completion and recipient acknowledgement are not confirmed.";
    }

    private static String xml(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;");
    }
}
