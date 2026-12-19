package gh.floodact.ghana.ui;

import gh.floodact.ghana.core.AppContext;
import gh.floodact.ghana.domain.FieldReport;
import gh.floodact.ghana.domain.Incident;
import gh.floodact.ghana.service.HistoricalAnalysisService;
import javafx.geometry.Insets;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

public final class HistoricalAnalysisView extends javafx.scene.layout.BorderPane {
    private static final List<String> GHANA_REGIONS = List.of("Ahafo", "Ashanti", "Bono", "Bono East", "Central", "Eastern", "Greater Accra", "North East", "Northern", "Oti", "Savannah", "Upper East", "Upper West", "Volta", "Western", "Western North");
    private final AppContext context;
    private final HistoricalAnalysisService service = new HistoricalAnalysisService();
    private final ComboBox<String> region = new ComboBox<>();
    private final ComboBox<Integer> months = new ComboBox<>();
    private final Label totals = new Label("—");
    private final Label active = new Label("—");
    private final Label resolved = new Label("—");
    private final LineChart<String, Number> trend;
    private final PieChart severity = new PieChart();
    private List<Incident> incidents = List.of();
    private List<FieldReport> reports = List.of();

    public HistoricalAnalysisView(AppContext context) {
        this.context = context;
        setPadding(new Insets(20, 26, 24, 26));
        CategoryAxis x = new CategoryAxis(); x.setLabel("Month (UTC)");
        NumberAxis y = new NumberAxis(); y.setLabel("Local record count"); y.setForceZeroInRange(true);
        trend = new LineChart<>(x, y); trend.setTitle("Incidents and field reports over time"); trend.setAnimated(false); trend.setCreateSymbols(true); trend.setMinHeight(360);
        severity.setTitle("Incident severity in selected period"); severity.setAnimated(false); severity.setLabelsVisible(true); severity.setMinHeight(320);
        region.getItems().add("All Ghana"); region.getItems().addAll(GHANA_REGIONS); region.setValue("All Ghana");
        months.getItems().addAll(3, 6, 12, 18, 24, 36); months.setValue(12);
        Button refresh = Ui.primary("Refresh analysis"); refresh.setOnAction(e -> loadAndAnalyse());
        GridPane filters = Ui.formGrid(); Ui.addField(filters, 0, "Geographic scope", region); Ui.addField(filters, 1, "Time window (months)", months);
        HBox cards = new HBox(12, metric("Records in period", totals), metric("Open / under review", active), metric("Resolved incidents", resolved));
        HBox charts = new HBox(14, Ui.panel("Monthly trend", "Counts are grouped by UTC month. Months with no records remain visible as zero.", trend), Ui.panel("Severity profile", "Incident records are grouped by entered severity; severity is not a calibrated hazard level.", severity));
        HBox.setHgrow(charts.getChildren().get(0), Priority.ALWAYS); HBox.setHgrow(charts.getChildren().get(1), Priority.ALWAYS);
        VBox body = new VBox(15, Ui.pageHeading("Historical analysis", "Explore how locally recorded incidents and community observations change over time. Historical counts describe this workspace only; they are not a forecast.", refresh), Ui.panel("Analysis scope", null, filters), cards, charts,
                Ui.panel("Interpretation", null, Ui.muted("Synthetic DEMO ONLY entries are excluded. Records are local to the selected database and may be incomplete. An increase in reports can reflect more reporting activity, not necessarily more flooding. No rainfall archive, river-gauge history, satellite time series, or national dataset is included.")));
        setCenter(Ui.scroll(body)); loadAndAnalyse();
    }

    private VBox metric(String title, Label value) {
        VBox box = new VBox(7, Ui.muted(title), value); box.getStyleClass().add("metric-card"); value.getStyleClass().add("metric-value"); HBox.setHgrow(box, Priority.ALWAYS); return box;
    }

    private void loadAndAnalyse() {
        try {
            incidents = context.repository().incidents(); reports = context.repository().reports();
            for (String name : context.repository().regions()) if (!region.getItems().contains(name)) region.getItems().add(name);
            YearMonth end = YearMonth.now(ZoneOffset.UTC);
            HistoricalAnalysisService.Summary summary = service.summarise(region.getValue(), incidents, reports, end, months.getValue());
            totals.setText(Integer.toString(summary.totalIncidents() + summary.totalReports()));
            active.setText(Integer.toString(summary.openIncidents())); resolved.setText(Integer.toString(summary.resolvedIncidents()));
            XYChart.Series<String, Number> incidentSeries = new XYChart.Series<>(); incidentSeries.setName("Incidents");
            XYChart.Series<String, Number> reportSeries = new XYChart.Series<>(); reportSeries.setName("Field reports");
            summary.monthly().forEach(point -> {
                incidentSeries.getData().add(new XYChart.Data<>(point.label(), point.incidents()));
                reportSeries.getData().add(new XYChart.Data<>(point.label(), point.reports()));
            });
            trend.getData().setAll(incidentSeries, reportSeries);
            List<PieChart.Data> slices = new ArrayList<>();
            summary.severity().stream().filter(item -> item.count() > 0).forEach(item -> slices.add(new PieChart.Data(item.severity() + " · " + item.count(), item.count())));
            severity.getData().setAll(slices);
            if (slices.isEmpty()) severity.setTitle("No incident records in selected period");
            else severity.setTitle("Incident severity in selected period");
        } catch (Exception ex) { Ui.showError("Historical analysis failed", ex.getMessage()); }
    }
}
