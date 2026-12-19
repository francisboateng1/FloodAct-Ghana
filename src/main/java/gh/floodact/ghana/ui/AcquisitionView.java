package gh.floodact.ghana.ui;

import gh.floodact.ghana.core.AppContext;
import gh.floodact.ghana.domain.AcquisitionRecord;
import gh.floodact.ghana.domain.SatelliteProduct;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.function.Function;

public final class AcquisitionView extends BorderPane {
    private final AppContext context;
    private final TableView<SatelliteProduct> results=new TableView<>();
    private final TableView<AcquisitionRecord> downloads=new TableView<>();
    private final DatePicker from=new DatePicker(LocalDate.now().minusDays(14));
    private final DatePicker to=new DatePicker(LocalDate.now());
    private final Button search=Ui.primary("Search Sentinel-1");
    private final Button download=Ui.secondary("Download selected product");
    private final Button quicklook=Ui.secondary("Fetch satellite snapshot");
    private final Label status=Ui.muted("Searches use the public Copernicus catalogue. Product downloads require CDSE credentials.");
    private final Label snapshotStatus=Ui.muted("Select a product and fetch its provider quicklook when available.");
    private final javafx.scene.image.ImageView snapshot=new javafx.scene.image.ImageView();

    public AcquisitionView(AppContext context){
        this.context=context;setPadding(new Insets(20,26,24,26));Ui.configureTable(results);Ui.configureTable(downloads);results.setPrefHeight(340);downloads.setPrefHeight(180);
        results.getColumns().add(col("Product",SatelliteProduct::name));results.getColumns().add(col("Sensing start",SatelliteProduct::sensingStart));results.getColumns().add(col("Product type",SatelliteProduct::productType));results.getColumns().add(col("Size",p->formatBytes(p.contentBytes())));
        downloads.getColumns().add(colRecord("Product",AcquisitionRecord::name));downloads.getColumns().add(colRecord("Type",AcquisitionRecord::productType));downloads.getColumns().add(colRecord("Sensing start",AcquisitionRecord::sensingStart));downloads.getColumns().add(colRecord("Local path",AcquisitionRecord::localPath));
        search.setOnAction(e->search());download.setOnAction(e->downloadSelected());quicklook.setOnAction(e->fetchQuicklook());download.setDisable(true);quicklook.setDisable(true);
        results.getSelectionModel().selectedItemProperty().addListener((o,a,b)->{download.setDisable(b==null);quicklook.setDisable(b==null||b.quicklookAssetId()==null);snapshot.setImage(null);snapshotStatus.setText(b==null?"Select a product and fetch its provider quicklook when available.":b.quicklookAssetId()==null?"No quicklook asset is listed for this acquisition.":"A Copernicus quicklook asset is available. Fetch it to view the image snapshot.");});
        snapshot.setPreserveRatio(true);snapshot.setFitWidth(900);snapshot.setFitHeight(420);snapshot.setSmooth(true);
        HBox dateRow=new HBox(9,new Label("From"),from,new Label("To"),to,search,download,quicklook);dateRow.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        VBox snapshotPanel=new VBox(8,snapshotStatus,snapshot);
        VBox body=new VBox(14,Ui.pageHeading("Sentinel-1 data catalogue","Find Copernicus Sentinel-1 acquisitions intersecting Ghana's approximate national bounding box. Acquisition times are periodic, not continuous live video. A provider quicklook is a browse snapshot, not a flood classification.",null),Ui.panel("Acquisition search","Catalogue search metadata is public. Authentication is required for full product downloads. Quicklooks are available only when the provider exposes an image asset.",dateRow),status,Ui.panel("Catalogue results","Review sensing date, product type and product name before downloading.",results),Ui.panel("Satellite snapshot","Provider-supplied quicklook image; inspect its acquisition timestamp and product metadata before interpretation.",snapshotPanel),Ui.panel("Products downloaded to this computer","Files are stored under the FloodAct data directory.",downloads));setCenter(Ui.scroll(body));refreshDownloads();
    }

    private void search(){
        if(from.getValue()==null||to.getValue()==null||to.getValue().isBefore(from.getValue())){Ui.showError("Invalid date range","Choose a valid start and end date.");return;}
        search.setDisable(true);download.setDisable(true);status.setText("Searching Copernicus catalogue…");results.getItems().clear();
        context.workers().submit(()->{try{var found=context.copernicus().searchSentinel1(from.getValue(),to.getValue());Platform.runLater(()->{results.getItems().setAll(found);search.setDisable(false);status.setText(found.size()+" Sentinel-1 catalogue results returned. This confirms catalogue metadata only, not flooding.");});}
            catch(Exception ex){Platform.runLater(()->{search.setDisable(false);status.setText("Catalogue search failed: "+ex.getMessage());});}});
    }

    private void downloadSelected(){
        SatelliteProduct selected=results.getSelectionModel().getSelectedItem();if(selected==null)return;
        if(!Ui.confirm("Download Sentinel-1 product","Download the selected satellite product? Large products can take time and use substantial disk space."))return;
        search.setDisable(true);download.setDisable(true);status.setText("Downloading "+selected.name()+"…");
        Path folder=context.config().dataDirectory().resolve("products");
        context.workers().submit(()->{try{Path saved=context.copernicus().download(selected,folder);context.repository().saveAcquisition(selected.id(),selected.name(),"SENTINEL-1",selected.productType(),selected.sensingStart(),selected.contentBytes(),saved.toString());Platform.runLater(()->{search.setDisable(false);download.setDisable(results.getSelectionModel().getSelectedItem()==null);status.setText("Product downloaded and validated as a ZIP: "+saved);refreshDownloads();});}
            catch(Exception ex){Platform.runLater(()->{search.setDisable(false);download.setDisable(results.getSelectionModel().getSelectedItem()==null);status.setText("Download failed: "+ex.getMessage());});}});
    }

    private void fetchQuicklook(){
        SatelliteProduct selected=results.getSelectionModel().getSelectedItem();if(selected==null)return;
        if(selected.quicklookAssetId()==null){snapshotStatus.setText("No quicklook is available for this catalogue product.");return;}
        quicklook.setDisable(true);snapshotStatus.setText("Fetching provider quicklook snapshot…");
        Path folder=context.config().dataDirectory().resolve("snapshots");
        context.workers().submit(()->{try{Path image=context.copernicus().downloadQuicklook(selected,folder);Platform.runLater(()->{
            try{snapshot.setImage(new javafx.scene.image.Image(image.toUri().toString(),true));snapshotStatus.setText("Snapshot saved: "+image+" · Acquisition: "+selected.sensingStart());}
            catch(Exception ex){snapshotStatus.setText("Snapshot saved but could not be displayed: "+ex.getMessage());}
            quicklook.setDisable(results.getSelectionModel().getSelectedItem()==null||results.getSelectionModel().getSelectedItem().quicklookAssetId()==null);
        });}catch(Exception ex){Platform.runLater(()->{snapshotStatus.setText("Quicklook unavailable: "+ex.getMessage());quicklook.setDisable(results.getSelectionModel().getSelectedItem()==null||results.getSelectionModel().getSelectedItem().quicklookAssetId()==null);});}});
    }

    private void refreshDownloads(){try{downloads.getItems().setAll(context.repository().acquisitions());}catch(Exception ex){status.setText("Could not load saved acquisitions: "+ex.getMessage());}}
    private static String formatBytes(long bytes){if(bytes<=0)return "—";double size=bytes;String[] units={"B","KB","MB","GB","TB"};int i=0;while(size>=1024&&i<units.length-1){size/=1024;i++;}return String.format(java.util.Locale.US,"%.1f %s",size,units[i]);}
    private <T> TableColumn<SatelliteProduct,String> col(String name,Function<SatelliteProduct,String> f){TableColumn<SatelliteProduct,String> c=new TableColumn<>(name);c.setCellValueFactory(v->new ReadOnlyStringWrapper(f.apply(v.getValue())==null?"":f.apply(v.getValue())));return c;}
    private <T> TableColumn<AcquisitionRecord,String> colRecord(String name,Function<AcquisitionRecord,String> f){TableColumn<AcquisitionRecord,String> c=new TableColumn<>(name);c.setCellValueFactory(v->new ReadOnlyStringWrapper(f.apply(v.getValue())==null?"":f.apply(v.getValue())));return c;}
}
