package gh.floodact.ghana.data;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FloodRepositoryTest {
    @TempDir Path temporaryDirectory;
    private Database database;
    private FloodRepository repository;

    @BeforeEach void initialise() throws Exception {
        database = new Database(temporaryDirectory);
        database.initialize();
        repository = new FloodRepository(database);
    }

    @Test void firstLaunchSeedsOnlyClearlyMarkedDemoRecords() throws Exception {
        var metrics = repository.metrics();
        assertEquals(3, metrics.incidents());
        assertEquals(1, metrics.fieldReports());
        assertEquals(2, metrics.candidateHotspots());
        assertEquals(6, metrics.demoRecords());
        assertEquals(0, metrics.verifiedHotspots());
    }

    @Test void incidentCreationAndStatusChangeAreAudited() throws Exception {
        long id = repository.addIncident("Drainage overflow", "Greater Accra", "Accra Metropolitan",
                "Odorkor", 5.57, -0.24, "HIGH", "Observed by named field team; review pending.");
        repository.updateIncidentStatus(id, "UNDER_REVIEW");
        var saved = repository.incidents().stream().filter(x -> x.id() == id).findFirst().orElseThrow();
        assertEquals("UNDER_REVIEW", saved.status());
        assertTrue(repository.recentAudit(20).stream().anyMatch(row -> row[2].equals("STATUS_CHANGE") && row[4].equals(Long.toString(id))));
    }

    @Test void alertRequiresAuthorisationAndOnlyAllowsOneProviderAttempt() throws Exception {
        long id = repository.createAlert("Exercise message", "Central", "Cape Coast Metropolitan",
                "MODERATE", "Drill-only content. Do not distribute as a public warning.");
        assertThrows(IllegalStateException.class, () -> repository.claimAlertSubmission(id, "SMS"));
        repository.authoriseAlert(id, "Exercise controller", "+233201234567");
        repository.claimAlertSubmission(id, "SMS");
        assertThrows(IllegalStateException.class, () -> repository.claimAlertSubmission(id, "SMS"));
        repository.markAlertSubmitted(id, "Twilio accepted test request");
        assertThrows(IllegalStateException.class, () -> repository.claimAlertSubmission(id, "VOICE"));
        var alert = repository.alerts().stream().filter(x -> x.id() == id).findFirst().orElseThrow();
        assertEquals("SUBMITTED_TO_PROVIDER", alert.deliveryState());
    }

    @Test void userSettingsRoundTripAcrossRepositoryConnections() throws Exception {
        assertEquals("0.75", repository.setting("voice.volume", "0.75"));
        repository.saveSetting("voice.volume", "0.40");
        assertEquals("0.40", repository.setting("voice.volume", "0.75"));
        assertEquals("fallback", repository.setting("not-configured", "fallback"));
    }

    @Test void backupCreatesAConsistentIndependentDatabaseSnapshot() throws Exception {
        Path backup = temporaryDirectory.resolve("backups").resolve("floodact-backup.db");
        database.backupTo(backup);
        assertTrue(java.nio.file.Files.size(backup) > 0);
        Database restored = new Database(temporaryDirectory.resolve("restore"));
        java.nio.file.Files.copy(backup, restored.file());
        assertEquals(3, new FloodRepository(restored).metrics().incidents());
    }
}
