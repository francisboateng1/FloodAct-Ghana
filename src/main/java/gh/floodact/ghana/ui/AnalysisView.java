package gh.floodact.ghana.ui;

import gh.floodact.ghana.core.AppContext;
import gh.floodact.ghana.domain.FieldReport;
import gh.floodact.ghana.domain.Incident;
import gh.floodact.ghana.service.RiskAssessmentService;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

public final class AnalysisView extends BorderPane {
    private static final List<String> GHANA_REGIONS=List.of("Ahafo","Ashanti","Bono","Bono East","Central","Eastern","Greater Accra","North East","Northern","Oti","Savannah","Upper East","Upper West","Volta","Western","Western North");
    private final AppContext context;
    private final RiskAssessmentService service=new RiskAssessmentService();
    private final ComboBox<String> region=new ComboBox<>();
    private final Label level=new Label("Select a region to calculate local-record triage");
    private final Label score=new Label("—");
    private final Label evidence=Ui.muted("No analysis run yet.");
    private final TableView<RiskAssessmentService.Assessment> table=new TableView<>();
    private List<Incident> incidents=List.of();private List<FieldReport> reports=List.of();

    public AnalysisView(AppContext context){
        this.context=context;setPadding(new Insets(20,26,24,26));Ui.configureTable(table);table.setPrefHeight(430);
        table.getColumns().add(col("Region",RiskAssessmentService.Assessment::region));table.getColumns().add(col("Triage signal",RiskAssessmentService.Assessment::level));table.getColumns().add(col("Score / 100",a->Integer.toString(a.score())));table.getColumns().add(col("Incidents",a->Integer.toString(a.incidents())));table.getColumns().add(col("Field reports",a->Integer.toString(a.reports())));
        region.getItems().setAll(GHANA_REGIONS);Button evaluate=Ui.primary("Evaluate selected region");evaluate.setOnAction(e->evaluateSelected());
        GridPane chosen=new GridPane();chosen.setHgap(12);chosen.add(new Label("Region"),0,0);chosen.add(region,1,0);chosen.add(evaluate,2,0);
        VBox scoreCard=new VBox(7,level,score,evidence);scoreCard.getStyleClass().add("analysis-card");level.getStyleClass().add("analysis-level");score.getStyleClass().add("analysis-score");
        VBox body=new VBox(15,Ui.pageHeading("Risk triage","Summarise recent non-demo incident and field-report records. The score is a transparent local prioritisation aid, not a flood forecast.",null),Ui.panel("Regional triage",null,chosen),scoreCard,Ui.panel("All Ghana regions","Regions with no recent local records are shown with no recorded signal—not as safe.",table),Ui.panel("Limitations",null,Ui.muted("No rainfall forecast, river telemetry, hydrological model, terrain-derived exposure, satellite-derived flood extent or verified road/shelter status is included in this score. It must not generate an automatic public warning or evacuation route.")));
        setCenter(Ui.scroll(body));load();
    }

    private void load(){try{incidents=context.repository().incidents();reports=context.repository().reports();for(String custom:context.repository().regions())if(!region.getItems().contains(custom))region.getItems().add(custom);if(region.getValue()==null)region.setValue("Greater Accra");evaluateSelected();}catch(Exception ex){Ui.showError("Load analysis data",ex.getMessage());}}
    private void evaluateSelected(){
        String selected=region.getValue();if(selected==null)return;RiskAssessmentService.Assessment a=service.assess(selected,incidents,reports);level.setText(a.level());score.setText(a.score()+" / 100");evidence.setText(a.evidence()+"\n\n"+a.limitation());
        List<RiskAssessmentService.Assessment> all=new ArrayList<>();for(String r:region.getItems())all.add(service.assess(r,incidents,reports));table.getItems().setAll(all);
    }
    private <T> TableColumn<RiskAssessmentService.Assessment,String> col(String title,java.util.function.Function<RiskAssessmentService.Assessment,String> f){TableColumn<RiskAssessmentService.Assessment,String> c=new TableColumn<>(title);c.setCellValueFactory(v->new ReadOnlyStringWrapper(f.apply(v.getValue())));return c;}
}
