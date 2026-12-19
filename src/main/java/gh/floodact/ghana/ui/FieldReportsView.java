package gh.floodact.ghana.ui;

import gh.floodact.ghana.core.AppContext;
import gh.floodact.ghana.core.GhanaCoordinates;
import gh.floodact.ghana.domain.FieldReport;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

import java.util.function.Function;

public final class FieldReportsView extends BorderPane {
    private final AppContext context;
    private final TableView<FieldReport> table=new TableView<>();

    public FieldReportsView(AppContext context){
        this.context=context;setPadding(new Insets(20,26,24,26));Ui.configureTable(table);table.setPrefHeight(560);
        table.getColumns().add(column("Reporter",FieldReport::reporter));table.getColumns().add(column("Region",FieldReport::region));table.getColumns().add(column("District",FieldReport::district));table.getColumns().add(column("Community",FieldReport::community));table.getColumns().add(column("Type",FieldReport::reportType));table.getColumns().add(column("Confidence",FieldReport::confidence));table.getColumns().add(column("Sync",r->r.demo()?"DEMO ONLY":r.syncStatus()));table.getColumns().add(column("Captured (UTC)",FieldReport::capturedAt));
        Button add=Ui.primary("＋ Capture report");add.setOnAction(e->addReport());
        VBox body=new VBox(15,Ui.pageHeading("Community field reports","Capture observations from communities and field teams. Reports are stored locally and can be exported for review; this build does not sync to a central mobile service.",add),Ui.panel("Saved reports","Confidence is the reporter's selected confidence, not a verified truth score. DEMO ONLY rows are synthetic.",table));setCenter(Ui.scroll(body));refresh();
    }
    private void refresh(){try{table.getItems().setAll(context.repository().reports());}catch(Exception e){Ui.showError("Load reports",e.getMessage());}}
    private void addReport(){
        Dialog<ButtonType>d=new Dialog<>();d.setTitle("Capture field report");d.setHeaderText("Save a community observation locally");d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL,ButtonType.OK);
        TextField reporter=new TextField(),contact=new TextField(),region=new TextField(),district=new TextField(),community=new TextField(),lat=new TextField(),lon=new TextField();
        ComboBox<String>type=new ComboBox<>();type.getItems().addAll("WATERLOGGING","RIVER_LEVEL","DRAINAGE_BLOCKAGE","ROAD_CLOSURE","RAINFALL","INFRASTRUCTURE_DAMAGE","OTHER");type.setValue("WATERLOGGING");
        ComboBox<String>confidence=new ComboBox<>();confidence.getItems().addAll("LOW","MEDIUM","HIGH");confidence.setValue("LOW");TextArea description=new TextArea();description.setWrapText(true);description.setPrefRowCount(4);
        var g=Ui.formGrid();Ui.addField(g,0,"Reporter",reporter);Ui.addField(g,1,"Contact (optional)",contact);Ui.addField(g,2,"Region",region);Ui.addField(g,3,"District",district);Ui.addField(g,4,"Community",community);Ui.addField(g,5,"Latitude (optional)",lat);Ui.addField(g,6,"Longitude (optional)",lon);Ui.addField(g,7,"Observation type",type);Ui.addField(g,8,"Reporter confidence",confidence);Ui.addField(g,9,"Description",description);d.getDialogPane().setContent(Ui.scroll(g));
        d.showAndWait().filter(b->b==ButtonType.OK).ifPresent(b->{try{
            if(reporter.getText().isBlank()||region.getText().isBlank()||district.getText().isBlank()||community.getText().isBlank()||description.getText().isBlank())throw new IllegalArgumentException("Reporter, location and description are required.");
            Double la=IncidentsView.optional(lat.getText()),lo=IncidentsView.optional(lon.getText());GhanaCoordinates.validatePair(la,lo);
            context.repository().addReport(reporter.getText(),contact.getText(),region.getText(),district.getText(),community.getText(),la,lo,type.getValue(),description.getText(),confidence.getValue());refresh();context.voiceAssistant().announce("A new field report was saved for "+community.getText()+".");
        }catch(Exception ex){Ui.showError("Could not save report",ex.getMessage());}});
    }
    private <T> TableColumn<FieldReport,String> column(String title,Function<FieldReport,String> value){TableColumn<FieldReport,String> c=new TableColumn<>(title);c.setCellValueFactory(v->new ReadOnlyStringWrapper(value.apply(v.getValue())==null?"":value.apply(v.getValue())));return c;}
}
