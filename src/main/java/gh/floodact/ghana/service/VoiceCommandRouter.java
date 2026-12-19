package gh.floodact.ghana.service;

import gh.floodact.ghana.data.FloodRepository;

import java.util.Comparator;
import java.util.List;

import java.util.Locale;

/** Small, deterministic, offline command interpreter for the desktop voice assistant. */
public final class VoiceCommandRouter {
    public record Response(String text, String navigationKey) { }

    public Response handle(String utterance, FloodRepository repository) throws Exception {
        return handle(utterance, repository, "dashboard");
    }

    public Response handle(String utterance, FloodRepository repository, String currentPageKey) throws Exception {
        String text = normalize(utterance);
        if (text.isBlank()) return new Response("I did not catch that. Please speak again.", null);

        if (containsAny(text, "help", "what can you do", "voice commands", "what commands")) {
            return new Response("You can say open the dashboard, open the map, open incidents, open satellite catalogue, open processing lab, open environmental observations, open community reports, open candidate places, open alerts, open risk triage, open history, open audit or open settings. You can also say explain this page, guide me through the map, start guided tour, next section, previous section, how many incidents, how many reports, or what is the flood risk. I will move to the requested section and explain what its information means.", null);
        }

        if (containsAny(text, "explain this page", "explain the current page", "what is on this page", "what am i looking at", "what does this page show", "guide me through this page", "describe this screen", "explain the interface")) {
            return new Response(pageExplanation(currentPageKey), null);
        }

        if (containsAny(text, "start guided tour", "guide me through floodact", "take me through the system", "walk me through the system", "show me how to use floodact")) {
            return new Response("Starting the FloodAct workspace tour. I will explain each section in order. Say ‘next section’ to continue or ‘explain this page’ to hear this section again. " + pageExplanation("dashboard"), "dashboard");
        }
        if (containsAny(text, "next section", "next page", "continue tour", "continue the tour", "go to next section")) {
            String next = adjacentPage(currentPageKey, 1);
            return new Response("Next section: " + pageName(next) + ". " + pageExplanation(next), next);
        }
        if (containsAny(text, "previous section", "previous page", "go back one section", "go to previous section")) {
            String previous = adjacentPage(currentPageKey, -1);
            return new Response("Previous section: " + pageName(previous) + ". " + pageExplanation(previous), previous);
        }

        if (containsAny(text, "how many incidents", "incident count", "number of incidents", "count incidents")) {
            var m = repository.metrics();
            return new Response("The local workspace contains " + m.incidents() + " incident records. " + m.demoRecords() + " records across incidents, field reports and candidate places are labelled as demonstration data.", null);
        }
        if (containsAny(text, "how many reports", "how many field reports", "field report count", "number of field reports", "number of reports", "count field reports", "count reports")) {
            var m = repository.metrics();
            return new Response("There are " + m.fieldReports() + " field reports in the local workspace. Demonstration records are labelled and should not be treated as verified field observations.", null);
        }
        if (containsAny(text, "how many safe places", "candidate places", "safe place count", "how many shelters")) {
            var m = repository.metrics();
            return new Response("There are " + m.candidateHotspots() + " candidate safe-place records, and " + m.verifiedHotspots() + " are marked verified in the local database. A candidate location is not a guaranteed safe shelter; confirm current conditions with responsible local authorities before use.", "hotspots");
        }
        if (containsAny(text, "high risk", "critical incidents", "high severity", "risk status", "flood risk", "risk detected", "risk from my voice", "risk reported", "risk in ghana", "risk assessment")) {
            return new Response(riskSummary(repository), "analysis");
        }
        if (containsAny(text, "system status", "workspace status", "dashboard status", "how is the system")) {
            var m = repository.metrics();
            return new Response("The local workspace is available. It contains " + m.incidents() + " incident records, " + m.fieldReports() + " field reports, " + m.candidateHotspots() + " candidate safe places and " + m.pendingAlerts() + " draft or authorised alerts. External integrations must be checked separately; local readiness does not mean live feeds are connected.", "dashboard");
        }
        if (containsAny(text, "send alert", "send an alert", "issue warning", "issue a warning", "broadcast warning", "broadcast a warning", "evacuate people")) {
            return new Response("I can open the alerts workspace, but I will not send or authorise an emergency warning by voice alone. An authorised human operator must review the message, audience and evidence before transmission.", "alerts");
        }

        String page = navigationTarget(text);
        if (page != null) {
            boolean explain = containsAny(text, "explain", "guide me", "walk me through", "what does", "tell me about");
            return new Response(explain ? "Opening " + pageName(page) + ". " + pageExplanation(page) : "Opening " + pageName(page) + ". Say ‘explain this page’ and I will describe the information and what to do next.", page);
        }

        if (containsAny(text, "thank you", "thanks"))
            return new Response("You're welcome. Keep checking evidence and source timestamps before making an operational decision.", null);
        if (containsAny(text, "hello", "hi floodact", "hey floodact", "good morning", "good afternoon"))
            return new Response("Hello. FloodAct Ghana is ready. What would you like to review? Say help to hear the commands I understand.", null);

        return new Response("I heard: " + utterance.trim() + ". I can navigate the workspace and answer questions about saved local counts. Say help for examples. I do not invent live satellite observations, flood conditions or safe routes.", null);
    }


    private static String adjacentPage(String current, int direction) {
        String[] pages = {"dashboard", "map", "incidents", "acquisition", "processing", "environment", "reports", "hotspots", "alerts", "analysis", "history", "audit", "settings"};
        int index = 0;
        for (int i = 0; i < pages.length; i++) if (pages[i].equals(current)) { index = i; break; }
        return pages[Math.max(0, Math.min(pages.length - 1, index + direction))];
    }

    /** Spoken orientation for the currently visible workspace page. */
    static String pageExplanation(String key) {
        return switch (key == null ? "dashboard" : key) {
            case "map" -> "This is the Ghana situational map. The left panel lets you show or hide incident records, community reports and candidate places. Select a marker to inspect its source, location and verification status. Use the map style selector to switch between street, light, dark and aerial imagery basemaps. The aerial imagery is a background map, not a new Sentinel acquisition or a live flood layer. These markers are saved records; they are not a live flood extent or proof that a road or shelter is safe. Use the refresh button after records change.";
            case "incidents" -> "This is the incident register. It contains recorded flood and hazard events with location, severity, status and source details. Review whether each record is a demonstration entry, check its timestamp and evidence, and update its status only when you have supporting information. An incident record is not automatically a verified satellite detection.";
            case "acquisition" -> "This is the Sentinel satellite catalogue. Search for Sentinel-1 acquisitions covering Ghana and inspect acquisition time, product type, orbit and available preview assets. Product publication can be delayed after satellite acquisition. A quicklook is a browse image, not a flood classification. Download a suitable SAFE product before sending it to the processing lab.";
            case "processing" -> "This is the processing lab. It uses ESA SNAP GPT with the selected graph to preprocess a Sentinel-1 SAFE product, then optional GDAL steps can extract candidate water-change polygons. Check the graph, input product, coordinate reference system and processing log. A threshold result is a candidate requiring validation, not a confirmed flood boundary.";
            case "environment" -> "This page contains environmental observations such as rainfall, river conditions and drainage reports. Check the observation time, unit, station or reporting source, and whether the value is measured or reported. Do not compare readings from different units or periods without checking their metadata.";
            case "reports" -> "This is the community reports workspace. Reports capture what people observe on the ground, including location, time, description and supporting evidence. Check duplicates, reporter follow-up and verification status. Community reports are valuable signals but should be corroborated before an official warning.";
            case "hotspots" -> "This page lists candidate safe places and possible shelters. Candidate status does not mean the location is currently safe, accessible, open or adequately equipped. Check field verification time, capacity, access routes and confirmation from the responsible local authority before directing anyone there.";
            case "alerts" -> "This is the alerts and messaging workspace. Drafts must be checked against current evidence, target audience, location and validity period. Only an authorised operator should approve and send a warning. A successful API request does not by itself prove that every recipient received or understood the message.";
            case "analysis" -> "This is risk triage. It prioritises recent non-demonstration incidents and field reports using the displayed scoring rules and time window. Scores are decision-support indicators, not flood probabilities or hydrological forecasts. Open the underlying records to review evidence before acting.";
            case "history" -> "This is historical analysis. It helps compare recorded incidents and reports over time. Trends depend on reporting coverage and data quality; a quiet period may mean fewer reports rather than lower hazard. Check the selected dates and record sources before drawing conclusions.";
            case "audit" -> "This is reports and audit. Use it to export records, create backups and review recorded actions. Keep backup copies separate from the computer running FloodAct and periodically test that a backup can actually be restored.";
            case "settings" -> "This is system settings. It shows local storage and whether integrations have configuration values. Configured does not mean authenticated or operational. Check Copernicus credentials, SNAP GPT and graph paths, GDAL tools, database connectivity and alert-provider status. Never paste secrets into reports or commit them to source control.";
            default -> "This is the national dashboard. It gives a summary of records and the current workspace. Start by checking data freshness, demonstration labels, incident counts and pending alerts. Then open the map or risk triage to inspect the underlying evidence. Dashboard totals describe records in this workspace, not necessarily all flood activity in Ghana.";
        };
    }

    /** Summarises current non-demo evidence using the same transparent 72-hour triage as the UI. */
    private static String riskSummary(FloodRepository repository) throws Exception {
        List<gh.floodact.ghana.domain.Incident> incidents = repository.incidents();
        List<gh.floodact.ghana.domain.FieldReport> reports = repository.reports();
        RiskAssessmentService triage = new RiskAssessmentService();
        List<RiskAssessmentService.Assessment> assessments = repository.regions().stream()
                .map(region -> triage.assess(region, incidents, reports))
                .filter(a -> a.incidents() + a.reports() > 0)
                .sorted(Comparator.comparingInt(RiskAssessmentService.Assessment::score).reversed())
                .toList();
        if (assessments.isEmpty()) {
            return "I found no recent non-demonstration incident or field-report records in the local workspace. That means there is no local evidence to assess; it does not mean Ghana is safe. I am opening Risk Triage. This is not a live flood forecast or an official warning.";
        }
        StringBuilder answer = new StringBuilder("FloodAct's local-record triage covers observations from the last 72 hours and excludes demonstration data. ");
        int count = Math.min(3, assessments.size());
        for (int i = 0; i < count; i++) {
            RiskAssessmentService.Assessment a = assessments.get(i);
            if (i > 0) answer.append(" Next, ");
            answer.append(a.region()).append(" is ").append(a.level().toLowerCase(java.util.Locale.ROOT))
                    .append(" at ").append(a.score()).append(" out of 100, based on ")
                    .append(a.incidents()).append(" incident records and ")
                    .append(a.reports()).append(" field reports.");
        }
        answer.append(" This is a transparent prioritisation of saved local reports, not a hydrological forecast, satellite flood extent or official warning. Missing reports do not mean an area is safe. I am opening Risk Triage for the evidence.");
        return answer.toString();
    }

    static String normalize(String value) {
        if (value == null) return "";
        return value.toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N} ]", " ")
                .replaceAll("\\s+", " ").trim();
    }

    private static String navigationTarget(String text) {
        if (containsAny(text, "dashboard", "overview", "national overview")) return "dashboard";
        if (containsAny(text, "map", "situational map", "ghana map")) return "map";
        if (containsAny(text, "incident", "incidents", "incident register")) return "incidents";
        if (containsAny(text, "satellite", "sentinel", "acquisition", "catalogue")) return "acquisition";
        if (containsAny(text, "processing", "process satellite", "processing lab")) return "processing";
        if (containsAny(text, "environment", "environmental", "rainfall", "river level")) return "environment";
        if (containsAny(text, "community report", "field report", "reports")) return "reports";
        if (containsAny(text, "safe place", "hotspot", "shelter candidate", "candidate shelter")) return "hotspots";
        if (containsAny(text, "alert", "alerts", "messaging")) return "alerts";
        if (containsAny(text, "risk", "analysis", "triage")) return "analysis";
        if (containsAny(text, "history", "historical", "trend")) return "history";
        if (containsAny(text, "audit", "export", "backup")) return "audit";
        if (containsAny(text, "settings", "configuration", "integrations", "voice assistant")) return "settings";
        return null;
    }

    private static boolean containsAny(String value, String... candidates) {
        for (String candidate : candidates) {
            if (value.equals(candidate) || value.contains(candidate)) return true;
        }
        return false;
    }

    private static String pageName(String key) {
        return switch (key) {
            case "dashboard" -> "the national dashboard";
            case "map" -> "the situational map";
            case "incidents" -> "the incident register";
            case "acquisition" -> "the Sentinel satellite catalogue";
            case "processing" -> "the processing lab";
            case "environment" -> "environmental observations";
            case "reports" -> "community reports";
            case "hotspots" -> "candidate safe places";
            case "alerts" -> "alerts and messaging";
            case "analysis" -> "risk triage";
            case "history" -> "historical analysis";
            case "audit" -> "reports and audit";
            case "settings" -> "system settings";
            default -> "the selected workspace";
        };
    }
}
