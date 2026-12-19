package gh.floodact.ghana.ui;

import gh.floodact.ghana.core.AppContext;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextArea;
import javafx.stage.FileChooser;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser.ExtensionFilter;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

public final class ProcessingView extends BorderPane {
    private final AppContext context;
    private final TextField input=new TextField();
    private final TextField output=new TextField();
    private final TextField calibratedRaster=new TextField();
    private final TextField permanentWater=new TextField();
    private final TextField slopeRaster=new TextField();
    private final TextField maskOutput=new TextField();
    private final TextField gpkgOutput=new TextField();
    private final TextField threshold=new TextField("-17.5");
    private final TextField maxSlope=new TextField("5");
    private final TextField band=new TextField("1");
    private final Label status=Ui.muted("Select a downloaded Sentinel-1 product and configure SNAP/GDAL before processing.");
    private final Button snapButton=Ui.primary("Run SNAP preprocessing");
    private final Button maskButton=Ui.secondary("Create candidate mask");
    private final Button polygonButton=Ui.secondary("Polygonize to GeoPackage");

    public ProcessingView(AppContext context){
        this.context=context;setPadding(new Insets(20,26,24,26));
        Path folder=context.config().dataDirectory().resolve("processing");
        input.setText(context.config().dataDirectory().resolve("products").toString());output.setText(folder.resolve("s1-preprocessed.tif").toString());calibratedRaster.setText(folder.resolve("s1-preprocessed.tif").toString());maskOutput.setText(folder.resolve("water-candidates.tif").toString());gpkgOutput.setText(folder.resolve("water-candidates.gpkg").toString());
        Button browseInput=Ui.secondary("Browse");browseInput.setOnAction(e->choose(input,"Sentinel-1 ZIP product",new ExtensionFilter("ZIP products","*.zip")));
        Button browseOutput=Ui.secondary("Save as");browseOutput.setOnAction(e->chooseSave(output,"Output GeoTIFF",new ExtensionFilter("GeoTIFF","*.tif")));
        Button browseRaster=Ui.secondary("Browse");browseRaster.setOnAction(e->choose(calibratedRaster,"Calibrated dB GeoTIFF",new ExtensionFilter("GeoTIFF","*.tif","*.tiff")));
        Button browseWater=Ui.secondary("Optional");browseWater.setOnAction(e->chooseOptional(permanentWater,"Permanent-water mask",new ExtensionFilter("Raster files","*.tif","*.tiff")));
        Button browseSlope=Ui.secondary("Optional");browseSlope.setOnAction(e->chooseOptional(slopeRaster,"Slope raster in degrees",new ExtensionFilter("Raster files","*.tif","*.tiff")));
        Button browseMask=Ui.secondary("Save as");browseMask.setOnAction(e->chooseSave(maskOutput,"Candidate mask",new ExtensionFilter("GeoTIFF","*.tif")));
        Button browseGpkg=Ui.secondary("Save as");browseGpkg.setOnAction(e->chooseSave(gpkgOutput,"Candidate polygons",new ExtensionFilter("GeoPackage","*.gpkg")));
        snapButton.setOnAction(e->runSnap());maskButton.setOnAction(e->runMask());polygonButton.setOnAction(e->runPolygonize());

        GridPane snap=Ui.formGrid();Ui.addField(snap,0,"Input Sentinel-1 product",with(input,browseInput));Ui.addField(snap,1,"Output calibrated raster",with(output,browseOutput));
        GridPane gdal=Ui.formGrid();Ui.addField(gdal,0,"Calibrated dB raster",with(calibratedRaster,browseRaster));Ui.addField(gdal,1,"Permanent-water reference",with(permanentWater,browseWater));Ui.addField(gdal,2,"Slope raster (degrees)",with(slopeRaster,browseSlope));Ui.addField(gdal,3,"Low-backscatter threshold (dB)",threshold);Ui.addField(gdal,4,"Maximum slope (degrees)",maxSlope);Ui.addField(gdal,5,"Input raster band",band);Ui.addField(gdal,6,"Candidate mask output",with(maskOutput,browseMask));Ui.addField(gdal,7,"Polygon GeoPackage output",with(gpkgOutput,browseGpkg));
        VBox body=new VBox(15,Ui.pageHeading("Satellite processing lab","Run local SNAP/GDAL processes against real input files. Processing is complete only when the expected output file exists and passes basic validation.",null),safetyNotice(),Ui.panel("Stage 1 · Sentinel-1 preprocessing","The bundled graph is a starting GRD workflow. Validate it against your SNAP version and a known sample product before research use.",snap),snapButton,Ui.panel("Stage 2 · Low-backscatter candidates","This is a candidate mask only. A water-reference mask and slope raster are optional exclusions; reference-water pixels are assumed to be coded as 1 and non-water as 0.",gdal),new javafx.scene.layout.HBox(9,maskButton,polygonButton),status);
        setCenter(Ui.scroll(body));
    }

    private javafx.scene.Node safetyNotice(){return Ui.panel("Interpretation warning",null,Ui.muted("A dark SAR pixel is not automatically floodwater. Threshold output can include permanent water, radar shadow, smooth surfaces and other false positives. Use temporal change detection, permanent-water context, terrain constraints, independent evidence and field validation before any flood interpretation. The output must not be used alone to issue a warning."));}
    private static javafx.scene.Node with(TextField field,Button button){javafx.scene.layout.HBox row=new javafx.scene.layout.HBox(8,field,button);javafx.scene.layout.HBox.setHgrow(field,javafx.scene.layout.Priority.ALWAYS);return row;}
    private void choose(TextField target,String title,ExtensionFilter filter){FileChooser chooser=new FileChooser();chooser.setTitle(title);chooser.getExtensionFilters().add(filter);if(!target.getText().isBlank()){Path p=Path.of(target.getText());if(Files.isDirectory(p))chooser.setInitialDirectory(p.toFile());else if(p.getParent()!=null&&Files.isDirectory(p.getParent()))chooser.setInitialDirectory(p.getParent().toFile());}var file=chooser.showOpenDialog(getScene().getWindow());if(file!=null)target.setText(file.toPath().toString());}
    private void chooseOptional(TextField target,String title,ExtensionFilter filter){FileChooser chooser=new FileChooser();chooser.setTitle(title);chooser.getExtensionFilters().add(filter);var file=chooser.showOpenDialog(getScene().getWindow());target.setText(file==null?"":file.toPath().toString());}
    private void chooseSave(TextField target,String title,ExtensionFilter filter){FileChooser chooser=new FileChooser();chooser.setTitle(title);chooser.getExtensionFilters().add(filter);if(!target.getText().isBlank()){Path p=Path.of(target.getText());if(p.getParent()!=null&&Files.isDirectory(p.getParent()))chooser.setInitialDirectory(p.getParent().toFile());chooser.setInitialFileName(p.getFileName().toString());}var file=chooser.showSaveDialog(getScene().getWindow());if(file!=null)target.setText(file.toPath().toString());}

    private void runSnap(){
        try{Path in=Path.of(input.getText().trim()),out=Path.of(output.getText().trim());if(!Files.isRegularFile(in))throw new IllegalArgumentException("Choose an existing downloaded Sentinel-1 ZIP product.");if(!context.config().snapConfigured())throw new IllegalStateException("Set FLOODACT_SNAP_GPT (or snap.gpt in floodact.properties) to your SNAP gpt executable.");
            setBusy(true,"SNAP is processing the product. This can take several minutes…");context.workers().submit(()->{try{Path result=context.snap().process(in,out,Duration.ofHours(3));context.repository().audit("SYSTEM","SNAP_COMPLETE","PROCESSING",result.toString(),"Output file validated; algorithmic suitability still requires review.");Platform.runLater(()->{calibratedRaster.setText(result.toString());setBusy(false,"SNAP output created: "+result);});}catch(Exception ex){Platform.runLater(()->setBusy(false,"SNAP failed: "+ex.getMessage()));}});
        }catch(Exception ex){Ui.showError("Cannot start SNAP",ex.getMessage());}
    }
    private void runMask(){
        try{Path raster=Path.of(calibratedRaster.getText().trim()),mask=Path.of(maskOutput.getText().trim());Path water=permanentWater.getText().isBlank()?null:Path.of(permanentWater.getText().trim());Path slope=slopeRaster.getText().isBlank()?null:Path.of(slopeRaster.getText().trim());double db=Double.parseDouble(threshold.getText().trim()),max=Double.parseDouble(maxSlope.getText().trim());int b=Integer.parseInt(band.getText().trim());
            setBusy(true,"GDAL is creating a low-backscatter candidate mask…");context.workers().submit(()->{try{Path result=context.gdal().createCandidateMask(raster,water,slope,mask,db,max,b,Duration.ofHours(1));context.repository().audit("SYSTEM","CANDIDATE_MASK_COMPLETE","PROCESSING",result.toString(),"Exploratory threshold mask created; not flood confirmation.");Platform.runLater(()->setBusy(false,"Candidate mask created: "+result));}catch(Exception ex){Platform.runLater(()->setBusy(false,"Candidate mask failed: "+ex.getMessage()));}});
        }catch(Exception ex){Ui.showError("Cannot create mask",ex.getMessage());}
    }
    private void runPolygonize(){
        try{Path mask=Path.of(maskOutput.getText().trim()),gpkg=Path.of(gpkgOutput.getText().trim());setBusy(true,"GDAL is polygonizing candidate pixels…");context.workers().submit(()->{try{Path result=context.gdal().polygonize(mask,gpkg,Duration.ofMinutes(40));context.repository().audit("SYSTEM","POLYGONIZE_COMPLETE","PROCESSING",result.toString(),"Candidate polygons created; require geospatial and field validation.");Platform.runLater(()->setBusy(false,"Candidate polygons created: "+result));}catch(Exception ex){Platform.runLater(()->setBusy(false,"Polygonization failed: "+ex.getMessage()));}});}catch(Exception ex){Ui.showError("Cannot polygonize",ex.getMessage());}
    }
    private void setBusy(boolean busy,String message){snapButton.setDisable(busy);maskButton.setDisable(busy);polygonButton.setDisable(busy);status.setText(message);}
}
