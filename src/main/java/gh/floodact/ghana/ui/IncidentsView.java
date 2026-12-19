package gh.floodact.ghana.ui;

import gh.floodact.ghana.core.AppContext;
import gh.floodact.ghana.core.GhanaCoordinates;
import gh.floodact.ghana.domain.Incident;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.function.Function;

public final class IncidentsView extends BorderPane {
    private final AppContext context;
    private final TableView<Incident> table=new TableView<>();
    private final ObservableList<Incident> source;
    private final FilteredList<Incident> filtered;

    public IncidentsView(AppContext context){
        this.context=context;setPadding(new Insets(20,26,24,26));
        Ui.configureTable(table);table.setPrefHeight(570);
        table.getColumns().add(column("ID",i->Long.toString(i.id())));table.getColumns().add(column("Incident",Incident::title));table.getColumns().add(column("Region",Incident::region));table.getColumns().add(column("District",Incident::district));table.getColumns().add(column("Community",Incident::community));table.getColumns().add(column("Severity",Incident::severity));table.getColumns().add(column("Status",Incident::status));table.getColumns().add(column("Evidence",i->i.demo()?"DEMO ONLY":i.source()));
        source=FXCollections.observableArrayList();
        filtered=new FilteredList<>(source);table.setItems(filtered);
        TextField search=new TextField();search.setPromptText("Filter by title, region, district or community…");search.textProperty().addListener((obs,old,value)->filtered.setPredicate(i->value==null||value.isBlank()||(i.title()+" "+i.region()+" "+i.district()+" "+i.community()).toLowerCase().contains(value.toLowerCase())));
        Button add=Ui.primary("＋ Record incident");add.setOnAction(e->addIncident());Button update=Ui.secondary("Update selected status");update.setOnAction(e->updateStatus());
        HBox tools=new HBox(9,search,update);search.setPrefWidth(360);
        VBox content=new VBox(15,Ui.pageHeading("Incident register","Record and review observations. A locally entered incident is not automatically a confirmed flood event or an official warning.",add),tools,Ui.panel("All incident records","DEMO ONLY samples are immutable in the local interface and must not be treated as observations.",table));setCenter(Ui.scroll(content));refresh();
    }

    private void refresh(){try{source.setAll(context.repository().incidents());}catch(Exception e){Ui.showError("Load incidents",e.getMessage());}}
    private void addIncident(){
        Dialog<ButtonType>d=new Dialog<>();d.setTitle("Record an incident");d.setHeaderText("Create a local incident record");d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL,ButtonType.OK);
        TextField title=new TextField(),region=new TextField(),district=new TextField(),community=new TextField(),lat=new TextField(),lon=new TextField();
        ComboBox<String>severity=new ComboBox<>();severity.getItems().addAll("LOW","MODERATE","HIGH","CRITICAL");severity.setValue("MODERATE");TextArea description=new TextArea();description.setWrapText(true);description.setPrefRowCount(4);
        var g=Ui.formGrid();Ui.addField(g,0,"Incident title",title);Ui.addField(g,1,"Region",region);Ui.addField(g,2,"District",district);Ui.addField(g,3,"Community",community);Ui.addField(g,4,"Latitude (optional)",lat);Ui.addField(g,5,"Longitude (optional)",lon);Ui.addField(g,6,"Recorded severity",severity);Ui.addField(g,7,"Description / evidence",description);d.getDialogPane().setContent(Ui.scroll(g));
        d.showAndWait().filter(b->b==ButtonType.OK).ifPresent(b->{try{
            if(title.getText().isBlank()||region.getText().isBlank()||district.getText().isBlank()||community.getText().isBlank())throw new IllegalArgumentException("Title, region, district and community are required.");
            Double la=optional(lat.getText()),lo=optional(lon.getText());GhanaCoordinates.validatePair(la,lo);
            context.repository().addIncident(title.getText(),region.getText(),district.getText(),community.getText(),la,lo,severity.getValue(),description.getText());refresh();context.voiceAssistant().announce("A new local incident record was saved for "+community.getText()+".");
        }catch(Exception ex){Ui.showError("Could not save incident",ex.getMessage());}});
    }
    private void updateStatus(){
        Incident selected=table.getSelectionModel().getSelectedItem();if(selected==null){Ui.showInfo("Select a record","Choose an incident record first.");return;}
        if(selected.demo()){Ui.showInfo("Demo record","Synthetic samples cannot be edited.");return;}
        Dialog<ButtonType>d=new Dialog<>();d.setTitle("Update incident status");d.setHeaderText(selected.title());d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL,ButtonType.OK);
        ComboBox<String> status=new ComboBox<>();status.getItems().addAll("OPEN","UNDER_REVIEW","RESOLVED","DUPLICATE");status.setValue(selected.status());var grid=Ui.formGrid();Ui.addField(grid,0,"New status",status);d.getDialogPane().setContent(grid);
        d.showAndWait().filter(b->b==ButtonType.OK).ifPresent(b->{try{context.repository().updateIncidentStatus(selected.id(),status.getValue());refresh();}catch(Exception ex){Ui.showError("Update failed",ex.getMessage());}});
    }
    static Double optional(String value){if(value==null||value.isBlank())return null;return Double.valueOf(value.trim());}
    private <T> TableColumn<Incident,String> column(String title,Function<Incident,String> value){TableColumn<Incident,String> c=new TableColumn<>(title);c.setCellValueFactory(v->new ReadOnlyStringWrapper(value.apply(v.getValue())==null?"":value.apply(v.getValue())));return c;}
}
