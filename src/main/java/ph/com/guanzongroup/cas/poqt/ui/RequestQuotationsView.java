package ph.com.guanzongroup.cas.poqt.ui;

import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.json.simple.JSONObject;
import ph.com.guanzongroup.appdriver.agent.ShowMessageFX;
import ph.com.guanzongroup.cas.poqt.controller.LinkedQuotation;
import ph.com.guanzongroup.cas.poqt.controller.POQuotationRequest;
import ph.com.guanzongroup.cas.poqt.ui.utility.CustomCommonUtil;

/**
 * WI-0022 request screens: the overdue flag (IR-FR-013) and the list of
 * supplier quotations made from the request (IR-FR-021, IR-SF-016).
 */
final class RequestQuotationsView {

    static final String OVERDUE_TEXT = "OVERDUE";
    private static final String CSS = "/ph/com/guanzongroup/cas/poqt/css/";

    private RequestQuotationsView() {
    }

    /** Shows OVERDUE when the loaded request is confirmed and past its expected purchase date. */
    static void showOverdue(POQuotationRequest foRequest, Label foLabel) {
        try {
            foLabel.setText(foRequest.isOverdue() ? OVERDUE_TEXT : "");
        } catch (SQLException ex) {
            Logger.getLogger(RequestQuotationsView.class.getName()).log(Level.WARNING, "Overdue check", ex);
            foLabel.setText("");
        }
    }

    /** Opens the quotations of the loaded request in a window over the screen. */
    static void show(Window foOwner, POQuotationRequest foRequest, String fsModule) {
        JSONObject loJSON = foRequest.loadLinkedQuotations();
        if (!"success".equals(loJSON.get("result"))) {
            ShowMessageFX.Warning(null, fsModule, String.valueOf(loJSON.get("message")));
            return;
        }
        List<LinkedQuotation> laRows = foRequest.getLinkedQuotations();
        if (laRows.isEmpty()) {
            ShowMessageFX.Information(null, fsModule, "No supplier quotation was made from this request yet.");
            return;
        }
        TableView<LinkedQuotation> loTable = new TableView<>(FXCollections.observableArrayList(laRows));
        loTable.getColumns().add(column("Quotation No", 110, LinkedQuotation::getTransactionNo));
        loTable.getColumns().add(column("Date", 85, r -> date(r.getTransactionDate())));
        loTable.getColumns().add(column("Supplier", 190, LinkedQuotation::getSupplier));
        loTable.getColumns().add(column("Status", 95, LinkedQuotation::getStatusName));
        loTable.getColumns().add(column("Valid Until", 85, r -> date(r.getValidity())));
        loTable.getColumns().add(column("Item", 260, LinkedQuotation::getItem));
        TableColumn<LinkedQuotation, String> loQty = column("Quantity", 80, r -> number(r.getQuantity()));
        TableColumn<LinkedQuotation, String> loPrice = column("Unit Price", 95, r -> number(r.getUnitPrice()));
        loQty.setStyle("-fx-alignment: CENTER-RIGHT;");
        loPrice.setStyle("-fx-alignment: CENTER-RIGHT;");
        loTable.getColumns().add(loQty);
        loTable.getColumns().add(loPrice);
        loTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        Stage loStage = new Stage();
        Button loClose = new Button("Close");
        loClose.getStyleClass().add("button_process");
        loClose.setOnAction(e -> loStage.close());
        loClose.setCancelButton(true);
        Region loSpacer = new Region();
        HBox.setHgrow(loSpacer, javafx.scene.layout.Priority.ALWAYS);
        HBox loFooter = new HBox(8, loSpacer, loClose);
        loFooter.getStyleClass().add("screen-footer");
        loFooter.setAlignment(Pos.CENTER_RIGHT);
        loFooter.setPadding(new Insets(6, 8, 6, 8));

        BorderPane loRoot = new BorderPane(loTable);
        loRoot.getStyleClass().add("screen-body");
        BorderPane.setMargin(loTable, new Insets(8));
        loRoot.setBottom(loFooter);
        Scene loScene = new Scene(loRoot, 1040, 420);
        addCss(loScene, "StyleSheet.css");
        addCss(loScene, "Tables.css");
        loStage.setScene(loScene);
        loStage.setTitle("Quotations of request " + foRequest.Master().getTransactionNo());
        loStage.initOwner(foOwner);
        loStage.initModality(Modality.WINDOW_MODAL);
        loStage.showAndWait();
    }

    private static void addCss(Scene foScene, String fsFile) {
        java.net.URL loUrl = RequestQuotationsView.class.getResource(CSS + fsFile);
        if (loUrl != null) {
            foScene.getStylesheets().add(loUrl.toExternalForm());
        }
    }

    private static TableColumn<LinkedQuotation, String> column(String fsTitle, double fnWidth,
            Function<LinkedQuotation, String> foValue) {
        TableColumn<LinkedQuotation, String> loColumn = new TableColumn<>(fsTitle);
        loColumn.setPrefWidth(fnWidth);
        loColumn.setSortable(false);
        loColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(foValue.apply(c.getValue())));
        return loColumn;
    }

    static String date(Date fdDate) {
        return fdDate == null ? "" : new SimpleDateFormat("MM/dd/yyyy").format(fdDate);
    }

    static String number(double fnValue) {
        return CustomCommonUtil.setIntegerValueToDecimalFormat(fnValue, false);
    }
}
