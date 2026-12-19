package gh.floodact.ghana.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.control.ScrollPane;

public final class Ui {
    private Ui() { }
    public static Label title(String text){Label l=new Label(text);l.getStyleClass().add("page-title");return l;}
    public static Label subtitle(String text){Label l=new Label(text);l.getStyleClass().add("page-subtitle");l.setWrapText(true);return l;}
    public static Label muted(String text){Label l=new Label(text);l.getStyleClass().add("muted");l.setWrapText(true);return l;}
    public static VBox panel(String heading,String helper,Node content){
        VBox box=new VBox(12);box.getStyleClass().add("panel");
        if(heading!=null&&!heading.isBlank()){Label h=new Label(heading);h.getStyleClass().add("panel-title");box.getChildren().add(h);}
        if(helper!=null&&!helper.isBlank())box.getChildren().add(muted(helper));
        if(content!=null)box.getChildren().add(content);return box;
    }
    public static Button primary(String text){Button b=new Button(text);b.getStyleClass().add("button-primary");return b;}
    public static Button secondary(String text){Button b=new Button(text);b.getStyleClass().add("button-secondary");return b;}
    public static Button danger(String text){Button b=new Button(text);b.getStyleClass().add("button-danger");return b;}
    public static Label badge(String text,String style){Label l=new Label(text);l.getStyleClass().addAll("badge",style);return l;}
    public static HBox pageHeading(String heading,String description,Node action){
        VBox labels=new VBox(5,title(heading),subtitle(description));HBox row=new HBox(18,labels);row.setAlignment(Pos.CENTER_LEFT);row.setPadding(new Insets(0,0,10,0));
        if(action!=null){Region spacer=new Region();HBox.setHgrow(spacer,Priority.ALWAYS);row.getChildren().addAll(spacer,action);}return row;
    }
    public static void showError(String title,String message){Alert a=new Alert(Alert.AlertType.ERROR);a.setTitle(title);a.setHeaderText(title);a.setContentText(message==null?"Unknown error":message);a.showAndWait();}
    public static void showInfo(String title,String message){Alert a=new Alert(Alert.AlertType.INFORMATION);a.setTitle(title);a.setHeaderText(title);a.setContentText(message);a.showAndWait();}
    public static boolean confirm(String title,String message){Alert a=new Alert(Alert.AlertType.CONFIRMATION);a.setTitle(title);a.setHeaderText(title);a.setContentText(message);return a.showAndWait().filter(b->b==ButtonType.OK).isPresent();}
    public static GridPane formGrid(){GridPane g=new GridPane();g.setHgap(12);g.setVgap(10);g.setPadding(new Insets(12));ColumnConstraints a=new ColumnConstraints();a.setMinWidth(135);ColumnConstraints b=new ColumnConstraints();b.setHgrow(Priority.ALWAYS);g.getColumnConstraints().addAll(a,b);return g;}
    public static void addField(GridPane g,int row,String label,Node node){g.add(new Label(label),0,row);g.add(node,1,row);if(node instanceof Region r)r.setMaxWidth(Double.MAX_VALUE);}
    public static ScrollPane scroll(Node node){ScrollPane p=new ScrollPane(node);p.setFitToWidth(true);p.getStyleClass().add("content-scroll");return p;}
    public static void configureTable(javafx.scene.control.TableView<?> table){table.setColumnResizePolicy(javafx.scene.control.TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);table.setPlaceholder(muted("No records to display."));}
}
