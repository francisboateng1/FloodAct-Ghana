package gh.floodact.ghana.ui;

import com.fasterxml.jackson.databind.ObjectMapper;
import gh.floodact.ghana.core.AppContext;
import gh.floodact.ghana.domain.FieldReport;
import gh.floodact.ghana.domain.Hotspot;
import gh.floodact.ghana.domain.Incident;
import javafx.concurrent.Worker;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class MapView extends BorderPane {
    private final AppContext context;
    private final WebView webView=new WebView();
    private final WebEngine engine=webView.getEngine();
    private final Label status=Ui.muted("Loading map view…");
    private final ObjectMapper json=new ObjectMapper();

    public MapView(AppContext context){
        this.context=context;setPadding(new Insets(20,26,22,26));
        Button refresh=Ui.secondary("↻ Refresh saved records");refresh.setOnAction(e->refreshMarkers());
        VBox top=new VBox(8,Ui.pageHeading("Situational map","Explore incident records, community reports and candidate locations. Switch basemaps, filter records and inspect each marker.",refresh),status);
        setTop(top);setCenter(webView);webView.setMinHeight(600);webView.setPrefHeight(760);webView.setContextMenuEnabled(false);
        engine.getLoadWorker().stateProperty().addListener((obs,old,state)->{
            if(state==Worker.State.SUCCEEDED){status.setText("Map ready · basemap requires internet · markers are local records, not live flood extent.");refreshMarkers();}
            else if(state==Worker.State.FAILED){status.setText("Map view could not load. Check internet access; local records remain saved.");}
        });
        var resource=getClass().getResource("/maps/ghana-map.html");
        if(resource==null){status.setText("Map resource is missing from the application package.");}
        else engine.load(resource.toExternalForm());
    }

    private void refreshMarkers(){
        try{
            List<Map<String,Object>> markers=new ArrayList<>();
            for(Incident i:context.repository().incidents())if(i.latitude()!=null&&i.longitude()!=null){
                Map<String,Object> m=new LinkedHashMap<>();m.put("lat",i.latitude());m.put("lon",i.longitude());m.put("kind","incident");m.put("title",i.title());m.put("place",i.community()+", "+i.region());m.put("status",i.demo()?"DEMO ONLY":i.severity()+" · "+i.status());markers.add(m);
            }
            for(FieldReport r:context.repository().reports())if(r.latitude()!=null&&r.longitude()!=null){
                Map<String,Object> m=new LinkedHashMap<>();m.put("lat",r.latitude());m.put("lon",r.longitude());m.put("kind","report");m.put("title",r.reportType());m.put("place",r.community()+", "+r.region());m.put("status",r.demo()?"DEMO ONLY":r.confidence()+" confidence · "+r.syncStatus());markers.add(m);
            }
            for(Hotspot h:context.repository().hotspots()){
                Map<String,Object> m=new LinkedHashMap<>();m.put("lat",h.latitude());m.put("lon",h.longitude());m.put("kind","candidate");m.put("title",h.name());m.put("place",h.community()+", "+h.region());m.put("status",h.demo()?"DEMO ONLY":h.verificationStatus()+" · candidate only");markers.add(m);
            }
            if(engine.getLoadWorker().getState()==Worker.State.SUCCEEDED){
                String payload=json.writeValueAsString(markers);
                engine.executeScript("window.setFloodActMarkers("+payload+");");
                status.setText(markers.size()+" local records plotted · no marker represents a live sensor feed or confirmed flood boundary.");
            }
        }catch(Exception ex){status.setText("Could not refresh map records: "+ex.getMessage());}
    }
}
