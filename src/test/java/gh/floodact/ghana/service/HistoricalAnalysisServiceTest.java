package gh.floodact.ghana.service;

import gh.floodact.ghana.domain.FieldReport;
import gh.floodact.ghana.domain.Incident;
import org.junit.jupiter.api.Test;

import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HistoricalAnalysisServiceTest {
    private final HistoricalAnalysisService service = new HistoricalAnalysisService();

    @Test void buildsMonthlyLocalRecordTrendAndExcludesDemoSamples() {
        List<Incident> incidents = List.of(
                incident(1, "Greater Accra", "HIGH", "OPEN", "2026-09-12T10:00:00Z", false),
                incident(2, "Greater Accra", "CRITICAL", "RESOLVED", "2026-11-01T10:00:00Z", false),
                incident(3, "Greater Accra", "CRITICAL", "OPEN", "2026-11-02T10:00:00Z", true),
                incident(4, "Ashanti", "LOW", "OPEN", "2026-11-03T10:00:00Z", false));
        List<FieldReport> reports = List.of(
                report(1, "Greater Accra", "2026-10-14T10:00:00Z", false),
                report(2, "Greater Accra", "2026-11-03T10:00:00Z", true));

        var result = service.summarise("Greater Accra", incidents, reports, YearMonth.of(2026, 11), 3);

        assertEquals(3, result.monthly().size());
        assertEquals(1, result.monthly().get(0).incidents());
        assertEquals(1, result.monthly().get(1).reports());
        assertEquals(1, result.monthly().get(2).incidents());
        assertEquals(2, result.totalIncidents());
        assertEquals(1, result.totalReports());
        assertEquals(1, result.openIncidents());
        assertEquals(1, result.resolvedIncidents());
        assertEquals(1, result.severity().stream().filter(s -> s.severity().equals("HIGH")).findFirst().orElseThrow().count());
    }

    @Test void allGhanaAndMonthWindowAreApplied() {
        var result = service.summarise("All Ghana",
                List.of(incident(1, "Ashanti", "LOW", "OPEN", "2026-01-01T00:00:00Z", false),
                        incident(2, "Central", "MODERATE", "OPEN", "2026-03-01T00:00:00Z", false)),
                List.of(), YearMonth.of(2026, 3), 2);
        assertEquals(1, result.totalIncidents());
        assertEquals(2, result.monthly().size());
        assertEquals(1, result.monthly().get(1).incidents());
    }

    private static Incident incident(long id, String region, String severity, String status, String time, boolean demo) {
        return new Incident(id, "Incident " + id, region, "District", "Community", 5.6, -0.2,
                severity, status, "LOCAL", "Observation", time, demo);
    }

    private static FieldReport report(long id, String region, String time, boolean demo) {
        return new FieldReport(id, "Reporter", "", region, "District", "Community", 5.6, -0.2,
                "RAINFALL", "Reported rainfall", "MEDIUM", time, "LOCAL", demo);
    }
}
