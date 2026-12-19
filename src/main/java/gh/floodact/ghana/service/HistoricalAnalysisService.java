package gh.floodact.ghana.service;

import gh.floodact.ghana.domain.FieldReport;
import gh.floodact.ghana.domain.Incident;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Reproducible descriptive summaries of locally stored historical records; not a forecast. */
public final class HistoricalAnalysisService {
    private static final DateTimeFormatter MONTH_LABEL = DateTimeFormatter.ofPattern("MMM yyyy", Locale.US);

    public record MonthlyCount(YearMonth month, String label, int incidents, int reports) { }
    public record SeverityCount(String severity, int count) { }
    public record Summary(List<MonthlyCount> monthly, List<SeverityCount> severity,
                          int totalIncidents, int totalReports, int openIncidents,
                          int resolvedIncidents) { }

    public Summary summarise(String region, List<Incident> incidents, List<FieldReport> reports,
                             YearMonth endMonth, int monthCount) {
        if (endMonth == null) throw new IllegalArgumentException("An end month is required.");
        if (monthCount < 1 || monthCount > 36) throw new IllegalArgumentException("Choose between 1 and 36 months.");
        YearMonth firstMonth = endMonth.minusMonths(monthCount - 1L);
        Map<YearMonth, int[]> counts = new LinkedHashMap<>();
        for (int i = 0; i < monthCount; i++) counts.put(firstMonth.plusMonths(i), new int[2]);
        Map<String, Integer> severity = new LinkedHashMap<>();
        for (String key : List.of("LOW", "MODERATE", "HIGH", "CRITICAL")) severity.put(key, 0);

        int totalIncidents = 0, totalReports = 0, open = 0, resolved = 0;
        for (Incident incident : incidents) {
            if (incident.demo() || !matchesRegion(region, incident.region())) continue;
            YearMonth month = monthOf(incident.occurredAt());
            if ("DUPLICATE".equals(incident.status())) continue;
            if (month == null || month.isBefore(firstMonth) || month.isAfter(endMonth)) continue;
            counts.get(month)[0]++;
            totalIncidents++;
            severity.computeIfPresent(incident.severity(), (k, v) -> v + 1);
            if ("OPEN".equals(incident.status()) || "UNDER_REVIEW".equals(incident.status())) open++;
            if ("RESOLVED".equals(incident.status())) resolved++;
        }
        for (FieldReport report : reports) {
            if (report.demo() || !matchesRegion(region, report.region())) continue;
            YearMonth month = monthOf(report.capturedAt());
            if (month == null || month.isBefore(firstMonth) || month.isAfter(endMonth)) continue;
            counts.get(month)[1]++;
            totalReports++;
        }

        List<MonthlyCount> monthly = new ArrayList<>();
        counts.forEach((month, values) -> monthly.add(new MonthlyCount(month, MONTH_LABEL.format(month), values[0], values[1])));
        List<SeverityCount> severityCounts = severity.entrySet().stream()
                .map(entry -> new SeverityCount(entry.getKey(), entry.getValue())).toList();
        return new Summary(List.copyOf(monthly), severityCounts, totalIncidents, totalReports, open, resolved);
    }

    private static boolean matchesRegion(String selected, String actual) {
        return selected == null || selected.isBlank() || "All Ghana".equals(selected)
                || (actual != null && selected.trim().equalsIgnoreCase(actual.trim()));
    }

    private static YearMonth monthOf(String timestamp) {
        if (timestamp == null || timestamp.isBlank()) return null;
        try { return YearMonth.from(Instant.parse(timestamp).atZone(ZoneOffset.UTC)); }
        catch (Exception ignored) { return null; }
    }
}
