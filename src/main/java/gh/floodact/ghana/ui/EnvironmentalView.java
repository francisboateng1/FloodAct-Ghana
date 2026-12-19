package gh.floodact.ghana.ui;

import gh.floodact.ghana.core.AppContext;
import gh.floodact.ghana.domain.FieldReport;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Function;

/** Displays community-reported environmental observations; no external sensors are implied. */
public final class EnvironmentalView extends javafx.scene.layout.BorderPane {
    private static final List<String> ENVIRONMENTAL_TYPES = List.of("RAINFALL", "RIVER_LEVEL", "WATERLOGGING", "DRAINAGE_BLOCKAGE");
    private final AppContext context;
    private final Runnable openReports;
    private final TableView<FieldReport> table = new TableView<>();
    private final ComboBox<String> region = new ComboBox<>();
    private final ComboBox<String> type = new ComboBox<>();
    private final javafx.scene.control.Label rainfall = new javafx.scene.control.Label("0");
    private final javafx.scene.control.Label river = new javafx.scene.control.Label("0");
    private final javafx.scene.control.Label surface = new javafx.scene.control.Label("0");
    private List<FieldReport> allReports = List.of();

    public EnvironmentalView(AppContext context, Runnable openReports) {
        this.context = context; this.openReports = openReports; setPadding(new Insets(20, 26, 24, 26)); Ui.configureTable(table); table.setPrefHeight(500);
        table.getColumns().add(column("Observation", r -> r.reportType().replace('_', ' ')));
        table.getColumns().add(column("Region", FieldReport::region)); table.getColumns().add(column("District", FieldReport::district));
        table.getColumns().add(column("Community", FieldReport::community)); table.getColumns().add(column("Description", FieldReport::description));
        table.getColumns().add(column("Reporter confidence", FieldReport::confidence));
        table.getColumns().add(column("Source", r -> r.demo() ? "DEMO ONLY" : "COMMUNITY REPORT"));
        table.getColumns().add(column("Captured (UTC)", FieldReport::capturedAt));
        region.getItems().add("All Ghana"); region.getItems().addAll(List.of("Ahafo", "Ashanti", "Bono", "Bono East", "Central", "Eastern", "Greater Accra", "North East", "Northern", "Oti", "Savannah", "Upper East", "Upper West", "Volta", "Western", "Western North"));
        type.getItems().add("All environmental types"); type.getItems().addAll(ENVIRONMENTAL_TYPES); region.setValue("All Ghana"); type.setValue("All environmental types");
        region.setOnAction(e -> filter()); type.setOnAction(e -> filter());
        GridPane filters = Ui.formGrid(); Ui.addField(filters, 0, "Region", region); Ui.addField(filters, 1, "Observation type", type);
        HBox cards = new HBox(12, metric("Rainfall reports", rainfall), metric("River-level reports", river), metric("Waterlogging / drainage", surface));
        javafx.scene.control.Button capture = Ui.primary("＋ Capture a report"); capture.setOnAction(e -> openReports.run());
        VBox body = new VBox(15, Ui.pageHeading("Environmental observations", "Review rainfall, river-level, waterlogging and drainage observations submitted by field teams or community reporters.", capture),
                Ui.panel("Data source and limitations", null, Ui.muted("These are locally entered field reports, not live sensor telemetry. FloodAct does not currently connect to Ghana Meteorological Agency feeds, river gauges, IoT devices, weather APIs or automated rainfall stations. Reporter confidence is self-reported and must be independently checked.")),
                Ui.panel("Filter observations", null, filters), cards, Ui.panel("Environmental evidence register", "DEMO ONLY examples are labelled and excluded from counts below. No record should be interpreted as a continuous measurement series.", table));
        setCenter(Ui.scroll(body)); load();
    }

    private VBox metric(String title, javafx.scene.control.Label value) {
        VBox box = new VBox(7, Ui.muted(title), value); box.getStyleClass().add("metric-card"); value.getStyleClass().add("metric-value"); return box;
    }

    private void load() {
        try { allReports = context.repository().reports(); for (String custom : context.repository().regions()) if (!region.getItems().contains(custom)) region.getItems().add(custom); filter(); }
        catch (Exception ex) { Ui.showError("Load environmental observations", ex.getMessage()); }
    }

    private void filter() {
        String selectedRegion = region.getValue(), selectedType = type.getValue();
        List<FieldReport> environmental = allReports.stream().filter(r -> ENVIRONMENTAL_TYPES.contains(r.reportType())).toList();
        table.getItems().setAll(environmental.stream().filter(r -> selectedRegion == null || "All Ghana".equals(selectedRegion) || r.region().equalsIgnoreCase(selectedRegion))
                .filter(r -> selectedType == null || "All environmental types".equals(selectedType) || r.reportType().equals(selectedType)).toList());
        List<FieldReport> scoped = environmental.stream().filter(r -> selectedRegion == null || "All Ghana".equals(selectedRegion) || r.region().equalsIgnoreCase(selectedRegion)).toList();
        long rainCount = scoped.stream().filter(r -> !r.demo() && "RAINFALL".equals(r.reportType())).count();
        long riverCount = scoped.stream().filter(r -> !r.demo() && "RIVER_LEVEL".equals(r.reportType())).count();
        long surfaceCount = scoped.stream().filter(r -> !r.demo() && ("WATERLOGGING".equals(r.reportType()) || "DRAINAGE_BLOCKAGE".equals(r.reportType()))).count();
        rainfall.setText(Long.toString(rainCount)); river.setText(Long.toString(riverCount)); surface.setText(Long.toString(surfaceCount));
    }

    private <T> TableColumn<FieldReport, String> column(String title, Function<FieldReport, String> value) {
        TableColumn<FieldReport, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue()) == null ? "" : value.apply(cell.getValue())));
        return column;
    }
}
