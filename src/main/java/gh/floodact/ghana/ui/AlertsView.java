package gh.floodact.ghana.ui;

import gh.floodact.ghana.core.AppContext;
import gh.floodact.ghana.domain.AlertRecord;
import javafx.application.Platform;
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
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.function.Function;

public final class AlertsView extends BorderPane {
    private final AppContext context;
    private final TableView<AlertRecord> table=new TableView<>();
    private final Button authorise=Ui.secondary("Authorise selected draft");
    private final Button sms=Ui.primary("Submit SMS");
    private final Button call=Ui.secondary("Place voice call");
    private final Button webhook=Ui.secondary("Send partner webhook");
    private final javafx.scene.control.Label status=Ui.muted("No external message is sent unless a human authorises the draft and explicitly selects a channel.");

    public AlertsView(AppContext context){
        this.context=context;setPadding(new Insets(20,26,24,26));Ui.configureTable(table);table.setPrefHeight(430);
        table.getColumns().add(column("ID",a->Long.toString(a.id())));table.getColumns().add(column("Title",AlertRecord::title));table.getColumns().add(column("Region",AlertRecord::region));table.getColumns().add(column("Severity",AlertRecord::severity));table.getColumns().add(column("Status",AlertRecord::status));table.getColumns().add(column("Authorised by",a->a.authorisedBy()==null?"—":a.authorisedBy()));table.getColumns().add(column("Provider state",AlertRecord::deliveryState));table.getColumns().add(column("Recipient",a->a.recipient()==null?"—":a.recipient()));
        Button create=Ui.primary("＋ Draft alert");create.setOnAction(e->createDraft());authorise.setOnAction(e->authoriseSelected());sms.setOnAction(e->submit("SMS"));call.setOnAction(e->submit("VOICE"));webhook.setOnAction(e->submit("WEBHOOK"));
        table.getSelectionModel().selectedItemProperty().addListener((o,a,b)->updateButtons());
        VBox body=new VBox(14,Ui.pageHeading("Alerts & messaging","Prepare an alert, record the human authorisation decision, then explicitly submit it through a configured provider. This application is not an official warning authority.",create),safety(),Ui.panel("Alert register","This prototype permits one channel submission attempt per alert record. Provider acceptance does not prove that a handset, community or radio station received the message.",table),new HBox(9,authorise,sms,call,webhook),status);
        setCenter(Ui.scroll(body));refresh();updateButtons();
    }
    private javafx.scene.Node safety(){return Ui.panel("Human authorisation required",null,Ui.muted("Do not draft false or unverified warnings. Confirm the hazard, location, timing, source, audience, language and approved wording with the responsible authority before authorisation. SMS and voice calls require a valid E.164 recipient number; webhook destinations are configured separately."));}
    private void refresh(){try{table.getItems().setAll(context.repository().alerts());updateButtons();}catch(Exception ex){Ui.showError("Load alerts",ex.getMessage());}}
    private void updateButtons(){
        AlertRecord a=table.getSelectionModel().getSelectedItem();boolean selected=a!=null;
        boolean draft=selected&&"DRAFT".equals(a.status());
        boolean authorised=selected&&"AUTHORISED".equals(a.status());
        boolean canSubmit=authorised&&"NOT_SENT".equals(a.deliveryState());
        boolean validPhone=selected&&a.recipient()!=null&&a.recipient().matches("\\+[1-9][0-9]{7,14}");
        authorise.setDisable(!draft);
        // Never consume the one-time submission attempt for a locally detectable phone-number error.
        sms.setDisable(!canSubmit||!validPhone||!context.config().twilioConfigured());
        call.setDisable(!canSubmit||!validPhone||!context.config().twilioConfigured());
        webhook.setDisable(!canSubmit||!context.config().webhookConfigured());
    }

    private void createDraft(){
        Dialog<ButtonType>d=new Dialog<>();d.setTitle("Draft public safety message");d.setHeaderText("Create draft — nothing will be transmitted");d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL,ButtonType.OK);
        TextField title=new TextField(),region=new TextField(),district=new TextField();ComboBox<String>severity=new ComboBox<>();severity.getItems().addAll("LOW","MODERATE","HIGH","CRITICAL");severity.setValue("MODERATE");TextArea message=new TextArea();message.setWrapText(true);message.setPrefRowCount(5);
        GridPane g=Ui.formGrid();Ui.addField(g,0,"Alert title",title);Ui.addField(g,1,"Region",region);Ui.addField(g,2,"District",district);Ui.addField(g,3,"Severity",severity);Ui.addField(g,4,"Message",message);d.getDialogPane().setContent(Ui.scroll(g));
        d.showAndWait().filter(b->b==ButtonType.OK).ifPresent(b->{try{if(title.getText().isBlank()||region.getText().isBlank()||district.getText().isBlank()||message.getText().isBlank())throw new IllegalArgumentException("Complete all fields before saving a draft.");context.repository().createAlert(title.getText(),region.getText(),district.getText(),severity.getValue(),message.getText());refresh();status.setText("Draft saved locally. No message has been sent.");}catch(Exception ex){Ui.showError("Could not create draft",ex.getMessage());}});
    }

    private void authoriseSelected(){
        AlertRecord selected=table.getSelectionModel().getSelectedItem();if(selected==null||!"DRAFT".equals(selected.status()))return;
        Dialog<ButtonType>d=new Dialog<>();d.setTitle("Human authorisation");d.setHeaderText("You are authorising this message for possible transmission");d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL,ButtonType.OK);
        TextField authoriser=new TextField(),recipient=new TextField();recipient.setPromptText("+233XXXXXXXXX (needed for SMS/voice) ");
        GridPane g=Ui.formGrid();Ui.addField(g,0,"Authorising officer",authoriser);Ui.addField(g,1,"Recipient phone",recipient);d.getDialogPane().setContent(g);
        d.showAndWait().filter(b->b==ButtonType.OK).ifPresent(b->{try{
            String warning="Alert: "+selected.title()+"\nArea: "+selected.region()+", "+selected.district()+"\nSeverity: "+selected.severity()+"\n\n"+selected.message()+"\n\nAuthoriser: "+authoriser.getText()+"\n\nConfirm that the content and authority have been checked.";
            if(!Ui.confirm("Confirm authorisation",warning))return;
            context.repository().authoriseAlert(selected.id(),authoriser.getText(),recipient.getText());refresh();context.voiceAssistant().announce("An alert record has been authorised in the local workspace. No message has been sent.");status.setText("Human authorisation recorded. The alert has not yet been transmitted.");
        }catch(Exception ex){Ui.showError("Authorisation failed",ex.getMessage());}});
    }

    private void submit(String channel){
        AlertRecord selected=table.getSelectionModel().getSelectedItem();if(selected==null||!"AUTHORISED".equals(selected.status()))return;
        if(!Ui.confirm("Submit through "+channel,"Transmit the authorised alert to the configured "+channel+" provider now?\n\nThis is an external action. The provider may charge for messages or calls. A timeout can be ambiguous, so FloodAct will not automatically retry."))return;
        try{
            context.repository().claimAlertSubmission(selected.id(),channel);
        }catch(Exception ex){Ui.showError("Submission blocked",ex.getMessage());refresh();return;}
        setSubmitting(true,"Submitting to "+channel+" provider. Do not close FloodAct…");
        refresh();
        context.workers().submit(()->{try{
            String receipt=switch(channel){case "SMS"->context.sms().submit(selected);case "VOICE"->context.voiceCalls().submit(selected);case "WEBHOOK"->context.webhook().submit(selected);default->throw new IllegalArgumentException("Unsupported channel.");};
            context.repository().markAlertSubmitted(selected.id(),channel+": "+receipt);
            Platform.runLater(()->{setSubmitting(false,receipt);refresh();});
        }catch(Exception ex){
            String failure="Submission outcome is unconfirmed. Check the provider console or delivery callback before any manual recovery. Details: "+ex.getMessage();
            try{context.repository().markAlertSubmissionUnconfirmed(selected.id(),channel+": "+failure);}catch(Exception stateError){failure+=" Additionally, the local state update failed: "+stateError.getMessage();}
            String finalFailure=failure;Platform.runLater(()->{setSubmitting(false,finalFailure);refresh();});
        }});
    }
    private void setSubmitting(boolean busy,String message){authorise.setDisable(busy);sms.setDisable(busy);call.setDisable(busy);webhook.setDisable(busy);status.setText(message);}
    private <T> TableColumn<AlertRecord,String> column(String title,Function<AlertRecord,String> value){TableColumn<AlertRecord,String> c=new TableColumn<>(title);c.setCellValueFactory(v->new ReadOnlyStringWrapper(value.apply(v.getValue())==null?"":value.apply(v.getValue())));return c;}
}
