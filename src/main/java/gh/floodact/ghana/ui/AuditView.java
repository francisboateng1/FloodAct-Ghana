package gh.floodact.ghana.ui;

import gh.floodact.ghana.core.AppContext;
import gh.floodact.ghana.service.CsvExporter;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.stage.FileChooser;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.nio.file.Path;

public final class AuditView extends BorderPane {
    private final AppContext context;
    private final TableView<String[]> table=new TableView<>();
    private final CsvExporter exporter=new CsvExporter();

    public AuditView(AppContext context){
        this.context=context;setPadding(new Insets(20,26,24,26));Ui.configureTable(table);table.setPrefHeight(500);
        table.getColumns().add(column("Time (UTC)",0));table.getColumns().add(column("Actor",1));table.getColumns().add(column("Action",2));table.getColumns().add(column("Entity",3));table.getColumns().add(column("ID",4));table.getColumns().add(column("Details",5));
        Button refresh=Ui.secondary("↻ Refresh audit");refresh.setOnAction(e->load());
        Button exportIncidents=Ui.primary("Export incidents CSV");exportIncidents.setOnAction(e->export("INCIDENTS"));Button exportReports=Ui.secondary("Export field reports");exportReports.setOnAction(e->export("REPORTS"));Button exportCandidates=Ui.secondary("Export candidates");exportCandidates.setOnAction(e->export("HOTSPOTS"));Button exportAlerts=Ui.secondary("Export alerts");exportAlerts.setOnAction(e->export("ALERTS"));Button exportAudit=Ui.secondary("Export audit log");exportAudit.setOnAction(e->export("AUDIT"));Button backup=Ui.secondary(context.database().isPostgres()?"Back up PostgreSQL database":"Back up local database");backup.setOnAction(e->backup());
        String backupDescription=context.database().isPostgres()?"Creates a PostgreSQL custom-format archive with pg_dump. The PostgreSQL client tools must be installed and pg_dump must be on PATH.":"Creates a consistent SQLite snapshot with VACUUM INTO.";
        VBox body=new VBox(14,Ui.pageHeading("Reports & audit","Review a traceable history of local actions, export your records and back up the active database.",refresh),Ui.panel("Data exports","CSV files are UTF-8 and can be opened in spreadsheet applications.",new HBox(8,exportIncidents,exportReports,exportCandidates,exportAlerts,exportAudit)),Ui.panel("Database backup",backupDescription,backup),Ui.panel("Recent audit events","Audit entries record local create, review, authorisation and provider-submission actions.",table));setCenter(Ui.scroll(body));load();
    }
    private void load(){try{table.getItems().setAll(context.repository().recentAudit(500));}catch(Exception ex){Ui.showError("Load audit log",ex.getMessage());}}
    private TableColumn<String[],String> column(String title,int index){TableColumn<String[],String> c=new TableColumn<>(title);c.setCellValueFactory(v->new ReadOnlyStringWrapper(index<v.getValue().length&&v.getValue()[index]!=null?v.getValue()[index]:""));return c;}
    private void export(String type){
        FileChooser chooser=new FileChooser();chooser.setTitle("Export "+type+" CSV");chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV files","*.csv"));chooser.setInitialFileName("floodact-"+type.toLowerCase()+".csv");var chosen=chooser.showSaveDialog(getScene().getWindow());if(chosen==null)return;
        try{Path path=Path.of(chosen.toURI());switch(type){case "INCIDENTS"->exporter.incidents(context.repository().incidents(),path);case "REPORTS"->exporter.reports(context.repository().reports(),path);case "HOTSPOTS"->exporter.hotspots(context.repository().hotspots(),path);case "ALERTS"->exporter.alerts(context.repository().alerts(),path);case "AUDIT"->exporter.audit(context.repository().recentAudit(2000),path);default->throw new IllegalArgumentException("Unknown export type.");}Ui.showInfo("Export complete","Saved to:\n"+path);}catch(Exception ex){Ui.showError("Export failed",ex.getMessage());}
    }
    private void backup(){
        FileChooser chooser=new FileChooser();chooser.setTitle(context.database().isPostgres()?"Back up FloodAct PostgreSQL database":"Back up FloodAct local database");if(context.database().isPostgres()){chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PostgreSQL custom archive","*.dump","*.backup"));chooser.setInitialFileName("floodact-backup.dump");}else{chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("SQLite database","*.db"));chooser.setInitialFileName("floodact-backup.db");}var chosen=chooser.showSaveDialog(getScene().getWindow());if(chosen==null)return;
        try{Path target=Path.of(chosen.toURI());context.database().backupTo(target);Ui.showInfo("Backup complete","Database snapshot created at:\n"+target);}catch(Exception ex){Ui.showError("Backup failed",ex.getMessage());}
    }
}
