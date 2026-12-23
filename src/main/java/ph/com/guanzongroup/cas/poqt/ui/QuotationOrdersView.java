package ph.com.guanzongroup.cas.poqt.ui;

import java.util.function.Function;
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
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import ph.com.guanzongroup.cas.poqt.controller.QuotationOrders;

/**
 * WI-0023 slice 4 (SQ-SF-014): the awarded, ordered and remaining quantity
 * of each awarded line of a Selected or Posted quotation. Ordered = PO lines
 * from this quotation on POs that are not cancelled or void.
 */
final class QuotationOrdersView {

    private static final String CSS = "/ph/com/guanzongroup/cas/poqt/css/";

    private QuotationOrdersView() {
    }

    static void show(Window foOwner, QuotationOrders foOrders) {
        TableView<QuotationOrders.Line> loTable = new TableView<>(FXCollections.observableArrayList(foOrders.getLines()));
        loTable.getColumns().add(column("No", 45, r -> String.valueOf(r.getEntryNo()), true));
        loTable.getColumns().add(column("Item", 260, QuotationOrders.Line::getDescription, false));
        loTable.getColumns().add(column("Stock ID", 120, QuotationOrders.Line::getStockId, false));
        loTable.getColumns().add(column("Awarded", 90, r -> RequestQuotationsView.number(r.getAwarded()), true));
        loTable.getColumns().add(column("Ordered", 90, r -> RequestQuotationsView.number(r.getOrdered()), true));
        loTable.getColumns().add(column("Remaining", 90, r -> RequestQuotationsView.number(r.getRemaining()), true));

        Stage loStage = new Stage();
        Label loSource = new Label("Quotation " + foOrders.getQuotationNo()
                + (foOrders.isFullyOrdered() ? ": fully ordered" : ": not fully ordered"));
        loSource.getStyleClass().add("footer-source");
        Region loSpacer = new Region();
        HBox.setHgrow(loSpacer, Priority.ALWAYS);
        Button loClose = new Button("Close");
        loClose.getStyleClass().add("button_process");
        loClose.setCancelButton(true);
        loClose.setOnAction(e -> loStage.close());
        HBox loFooter = new HBox(8, loSource, loSpacer, loClose);
        loFooter.getStyleClass().add("screen-footer");
        loFooter.setAlignment(Pos.CENTER_LEFT);
        loFooter.setPadding(new Insets(6, 8, 6, 8));

        BorderPane loRoot = new BorderPane(loTable);
        loRoot.getStyleClass().add("screen-body");
        BorderPane.setMargin(loTable, new Insets(8));
        loRoot.setBottom(loFooter);
        Scene loScene = new Scene(loRoot, 760, 360);
        addCss(loScene, "StyleSheet.css");
        addCss(loScene, "Tables.css");
        loStage.setScene(loScene);
        loStage.setTitle("Ordered Quantities");
        loStage.initOwner(foOwner);
        loStage.initModality(Modality.WINDOW_MODAL);
        loStage.showAndWait();
    }

    private static void addCss(Scene foScene, String fsFile) {
        java.net.URL loUrl = QuotationOrdersView.class.getResource(CSS + fsFile);
        if (loUrl != null) {
            foScene.getStylesheets().add(loUrl.toExternalForm());
        }
    }

    private static TableColumn<QuotationOrders.Line, String> column(String fsTitle, double fnWidth,
            Function<QuotationOrders.Line, String> foValue, boolean fbRight) {
        TableColumn<QuotationOrders.Line, String> loColumn = new TableColumn<>(fsTitle);
        loColumn.setPrefWidth(fnWidth);
        loColumn.setSortable(false);
        loColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(foValue.apply(c.getValue())));
        if (fbRight) {
            loColumn.setStyle("-fx-alignment: CENTER-RIGHT;");
        }
        return loColumn;
    }
}
