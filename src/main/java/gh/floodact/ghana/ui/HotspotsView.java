package gh.floodact.ghana.ui;

import gh.floodact.ghana.core.AppContext;
import gh.floodact.ghana.core.GhanaCoordinates;
import gh.floodact.ghana.domain.Hotspot;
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
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.function.Function;

public final class HotspotsView extends BorderPane {
    private final AppContext context;
    private final TableView<Hotspot> table=new TableView<>();

    public HotspotsView(AppContext context){
        this.context=context;setPadding(new Insets(20,26,24,26));Ui.configureTable(table);table.setPrefHeight(510);
        table.getColumns().add(column("Candidate",Hotspot::name));table.getColumns().add(column("Region",Hotspot::region));table.getColumns().add(column("District",Hotspot::district));table.getColumns().add(column("Community",Hotspot::community));table.getColumns().add(column("Capacity (indicative)",h->h.capacity()==null?"Not recorded":h.capacity().toString()));table.getColumns().add(column("Verification",h->h.demo()?"DEMO ONLY":h.verificationStatus()));table.getColumns().add(column("Reviewer",h->h.verifiedBy()==null?"—":h.verifiedBy()));
        Button add=Ui.primary("＋ Add candidate");add.setOnAction(e->addCandidate());Button review=Ui.secondary("Review selected");review.setOnAction(e->reviewCandidate());
        VBox body=new VBox(14,Ui.pageHeading("Safe-place candidates","Maintain candidate locations for formal assessment. A candidate is not a certified shelter and is never automatically recommended for evacuation.",add),warning(),new HBox(10,review),Ui.panel("Candidate register","New entries are always UNVERIFIED. DEMO ONLY samples cannot be edited.",table));setCenter(Ui.scroll(body));refresh();
    }
    private javafx.scene.Node warning(){return Ui.panel("Critical safety rule",null,Ui.muted("Structural integrity, flood depth, elevation, access roads, bridge status, capacity, sanitation, accessibility, power, water and live conditions require field verification and responsible-authority approval. A VERIFIED status in this local register is only an entered review record, not an official national certification."));}
    private void refresh(){try{table.getItems().setAll(context.repository().hotspots());}catch(Exception e){Ui.showError("Load candidates",e.getMessage());}}
    private void addCandidate(){
        Dialog<ButtonType>d=new Dialog<>();d.setTitle("Add candidate location");d.setHeaderText("New location candidate — automatically UNVERIFIED");d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL,ButtonType.OK);
        TextField name=new TextField(),region=new TextField(),district=new TextField(),community=new TextField(),lat=new TextField(),lon=new TextField(),capacity=new TextField();TextArea notes=new TextArea();notes.setWrapText(true);notes.setPrefRowCount(3);
        var g=Ui.formGrid();Ui.addField(g,0,"Candidate name",name);Ui.addField(g,1,"Region",region);Ui.addField(g,2,"District",district);Ui.addField(g,3,"Community",community);Ui.addField(g,4,"Latitude",lat);Ui.addField(g,5,"Longitude",lon);Ui.addField(g,6,"Indicative capacity",capacity);Ui.addField(g,7,"Evidence / limitations",notes);d.getDialogPane().setContent(Ui.scroll(g));
        d.showAndWait().filter(b->b==ButtonType.OK).ifPresent(b->{try{
            if(name.getText().isBlank()||region.getText().isBlank()||district.getText().isBlank()||community.getText().isBlank())throw new IllegalArgumentException("Name and administrative location are required.");
            double la=Double.parseDouble(lat.getText().trim()),lo=Double.parseDouble(lon.getText().trim());GhanaCoordinates.validatePair(la,lo);
            Integer cap=capacity.getText().isBlank()?null:Integer.valueOf(capacity.getText().trim());if(cap!=null&&cap<1)throw new IllegalArgumentException("Capacity must be a positive whole number.");
            context.repository().addHotspot(name.getText(),region.getText(),district.getText(),community.getText(),la,lo,cap,notes.getText());refresh();
        }catch(Exception ex){Ui.showError("Could not save candidate",ex.getMessage());}});
    }
    private void reviewCandidate(){
        Hotspot selected=table.getSelectionModel().getSelectedItem();if(selected==null){Ui.showInfo("Select a candidate","Choose a candidate location first.");return;}if(selected.demo()){Ui.showInfo("Demo record","Synthetic samples cannot be edited.");return;}
        Dialog<ButtonType>d=new Dialog<>();d.setTitle("Record assessment decision");d.setHeaderText(selected.name()+" · "+selected.community()+", "+selected.region());d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL,ButtonType.OK);
        ComboBox<String>status=new ComboBox<>();status.getItems().addAll("UNDER_REVIEW","VERIFIED","REJECTED");status.setValue("UNDER_REVIEW");TextField reviewer=new TextField();TextArea notes=new TextArea();notes.setWrapText(true);notes.setPrefRowCount(4);
        var g=Ui.formGrid();Ui.addField(g,0,"Decision",status);Ui.addField(g,1,"Reviewer",reviewer);Ui.addField(g,2,"Assessment evidence",notes);d.getDialogPane().setContent(Ui.scroll(g));
        d.showAndWait().filter(b->b==ButtonType.OK).ifPresent(b->{try{context.repository().reviewHotspot(selected.id(),status.getValue(),reviewer.getText(),notes.getText());refresh();}catch(Exception ex){Ui.showError("Review failed",ex.getMessage());}});
    }
    private <T> TableColumn<Hotspot,String> column(String title,Function<Hotspot,String> value){TableColumn<Hotspot,String> c=new TableColumn<>(title);c.setCellValueFactory(v->new ReadOnlyStringWrapper(value.apply(v.getValue())==null?"":value.apply(v.getValue())));return c;}
}
