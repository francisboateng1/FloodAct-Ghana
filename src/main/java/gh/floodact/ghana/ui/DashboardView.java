package gh.floodact.ghana.ui;

import gh.floodact.ghana.core.AppContext;
import gh.floodact.ghana.data.FloodRepository;
import gh.floodact.ghana.domain.Incident;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.function.Function;

public final class DashboardView extends BorderPane {
    public DashboardView(AppContext context,MainShell shell){
        setPadding(new Insets(20,26,26,26));
        try{
            FloodRepository.DashboardMetrics metrics=context.repository().metrics();
            VBox content=new VBox(18);
            HBox warning=new HBox(12);warning.getStyleClass().add("demo-banner");warning.setAlignment(Pos.CENTER_LEFT);
            Label tag=new Label("DEMO SAMPLES");tag.getStyleClass().add("demo-banner-strong");
            Label text=new Label("This workspace starts with synthetic records to demonstrate workflows. It is not connected to live sensors and does not describe current flood conditions.");text.setWrapText(true);warning.getChildren().addAll(tag,text);
            GridPane cards=new GridPane();cards.setHgap(13);cards.setVgap(13);
            cards.add(metric("Incident records",Long.toString(metrics.incidents()),"Local register · includes samples","metric-blue"),0,0);
            cards.add(metric("High / critical",Long.toString(metrics.highSeverity()),"Recorded severity · not a warning","metric-red"),1,0);
            cards.add(metric("Field reports",Long.toString(metrics.fieldReports()),"Saved locally on this device","metric-teal"),2,0);
            cards.add(metric("Candidate places",Long.toString(metrics.candidateHotspots()),metrics.verifiedHotspots()+" non-demo records verified","metric-amber"),3,0);
            for(int i=0;i<4;i++)GridPane.setHgrow(cards.getChildren().get(i),Priority.ALWAYS);
            VBox recent=new VBox(12);recent.getStyleClass().add("panel");
            HBox header=new HBox(10,new Label("Recent incident records"));header.getChildren().getFirst().getStyleClass().add("panel-title");Region spacer=new Region();HBox.setHgrow(spacer,Priority.ALWAYS);Button all=Ui.secondary("Open register →");all.setOnAction(e->shell.navigate("incidents"));header.getChildren().addAll(spacer,all);
            TableView<Incident> table=new TableView<>();Ui.configureTable(table);table.setPrefHeight(265);
            table.getColumns().add(column("Incident",Incident::title));table.getColumns().add(column("Region",Incident::region));table.getColumns().add(column("Community",Incident::community));table.getColumns().add(column("Severity",Incident::severity));table.getColumns().add(column("Evidence",i->i.demo()?"DEMO ONLY":i.source()));
            table.getItems().setAll(context.repository().incidents().stream().limit(8).toList());recent.getChildren().addAll(header,table);
            GridPane actions=new GridPane();actions.setHgap(12);actions.setVgap(12);
            actions.add(action("Capture a community report","Record local observations and keep them on this device.","Open reports",()->shell.navigate("reports")),0,0);
            actions.add(action("Find Sentinel-1 acquisitions","Search Copernicus catalogue metadata for Ghana.","Open catalogue",()->shell.navigate("acquisition")),1,0);
            actions.add(action("Review candidate locations","Check evidence and record formal verification decisions.","Open candidates",()->shell.navigate("hotspots")),2,0);
            for(int i=0;i<3;i++)GridPane.setHgrow(actions.getChildren().get(i),Priority.ALWAYS);
            content.getChildren().addAll(Ui.pageHeading("National overview","A local decision-support workspace for observing, reviewing and coordinating flood-related information.",Ui.badge("LOCAL DATABASE READY","badge-success")),warning,cards,recent,new Label("QUICK ACTIONS"),actions);
            setCenter(Ui.scroll(content));
        }catch(Exception ex){setCenter(new Label("Could not load dashboard: "+ex.getMessage()));}
    }
    private VBox metric(String name,String value,String hint,String style){VBox box=new VBox(7);box.getStyleClass().addAll("metric-card",style);Label n=new Label(name);n.getStyleClass().add("metric-label");Label v=new Label(value);v.getStyleClass().add("metric-value");Label h=new Label(hint);h.getStyleClass().add("metric-hint");h.setWrapText(true);box.getChildren().addAll(n,v,h);return box;}
    private VBox action(String title,String description,String link,Runnable run){VBox box=new VBox(9);box.getStyleClass().add("action-card");Label t=new Label(title);t.getStyleClass().add("panel-title");Label d=Ui.muted(description);Button b=Ui.secondary(link+" →");b.setOnAction(e->run.run());box.getChildren().addAll(t,d,b);return box;}
    private TableColumn<Incident,String> column(String title,Function<Incident,String> value){TableColumn<Incident,String> c=new TableColumn<>(title);c.setCellValueFactory(v->new ReadOnlyStringWrapper(value.apply(v.getValue())==null?"":value.apply(v.getValue())));return c;}
}
