package gh.floodact.ghana.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import gh.floodact.ghana.data.Database;
import gh.floodact.ghana.data.FloodRepository;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class VoiceCommandRouterTest {
    private final VoiceCommandRouter router = new VoiceCommandRouter();

    @Test void mapsSpokenNavigationPhrases() throws Exception {
        assertEquals("dashboard", router.handle("Open the dashboard", null).navigationKey());
        assertEquals("map", router.handle("show me the Ghana map", null).navigationKey());
        assertEquals("acquisition", router.handle("open the Sentinel satellite catalogue", null).navigationKey());
        assertEquals("hotspots", router.handle("show candidate safe places", null).navigationKey());
        assertEquals("settings", router.handle("open voice assistant settings", null).navigationKey());
    }

    @Test void providesHelpWithoutDatabaseAccess() throws Exception {
        VoiceCommandRouter.Response response = router.handle("what can you do", null);
        assertNull(response.navigationKey());
        assertTrue(response.text().toLowerCase().contains("dashboard"));
        assertTrue(response.text().toLowerCase().contains("alerts"));
    }

    @Test void neverAuthorisesOrTransmitsAnAlertFromSpeechAlone() throws Exception {
        VoiceCommandRouter.Response response = router.handle("send an alert now", null);
        assertEquals("alerts", response.navigationKey());
        assertTrue(response.text().toLowerCase().contains("will not send"));
        assertTrue(response.text().toLowerCase().contains("human"));
    }

    @Test void answersRiskQuestionsFromRecentNonDemoEvidence(@TempDir Path temp) throws Exception {
        Database database = new Database(temp);
        database.initialize();
        FloodRepository repository = new FloodRepository(database);
        repository.addIncident("Verified drainage overflow", "Greater Accra", "Accra Metropolitan",
                "Dansoman", 5.535, -0.220, "HIGH", "Field team confirmed overflow at the drainage channel.");

        VoiceCommandRouter.Response response = router.handle("give me the flood risk detected by my voice", repository);

        assertEquals("analysis", response.navigationKey());
        assertTrue(response.text().contains("Greater Accra"));
        assertTrue(response.text().contains("1 incident records"));
        assertTrue(response.text().contains("last 72 hours"));
        assertTrue(response.text().contains("not a hydrological forecast"));
    }

    @Test void doesNotTreatDemoSeedDataAsCurrentRiskEvidence(@TempDir Path temp) throws Exception {
        Database database = new Database(temp);
        database.initialize();
        VoiceCommandRouter.Response response = router.handle("what is the flood risk", new FloodRepository(database));

        assertTrue(response.text().contains("no recent non-demonstration"));
        assertTrue(response.text().contains("does not mean Ghana is safe"));
    }

    @Test void explainsTheCurrentlyVisiblePageWithoutDatabaseAccess() throws Exception {
        VoiceCommandRouter.Response response = router.handle("explain this page", null, "map");
        assertNull(response.navigationKey());
        assertTrue(response.text().contains("situational map"));
        assertTrue(response.text().contains("basemaps"));
        assertTrue(response.text().contains("not a live flood extent"));
    }

    @Test void guidedTourAdvancesThroughTheWorkspace() throws Exception {
        VoiceCommandRouter.Response start = router.handle("start guided tour", null, "dashboard");
        assertEquals("dashboard", start.navigationKey());
        assertTrue(start.text().contains("workspace tour"));
        VoiceCommandRouter.Response next = router.handle("next section", null, "dashboard");
        assertEquals("map", next.navigationKey());
        assertTrue(next.text().contains("situational map"));
    }

    @Test void navigatesAndExplainsARequestedPage() throws Exception {
        VoiceCommandRouter.Response response = router.handle("guide me through the map", null, "dashboard");
        assertEquals("map", response.navigationKey());
        assertTrue(response.text().contains("Opening the situational map"));
        assertTrue(response.text().toLowerCase().contains("select a marker"));
    }

    @Test void handlesEmptyOrUnknownSpeech() throws Exception {
        assertTrue(router.handle("   ", null).text().toLowerCase().contains("did not catch"));
        assertTrue(router.handle("tell me a joke", null).text().toLowerCase().contains("i heard"));
    }
}
