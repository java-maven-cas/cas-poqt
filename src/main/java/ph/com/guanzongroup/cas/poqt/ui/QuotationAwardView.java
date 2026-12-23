package ph.com.guanzongroup.cas.poqt.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.json.simple.JSONObject;
import ph.com.guanzongroup.appdriver.agent.ShowMessageFX;
import ph.com.guanzongroup.cas.poqt.controller.QuotationAward;
import ph.com.guanzongroup.cas.poqt.controller.QuotationComparison;

/**
 * WI-0023 slice 3 (rules section 5; SQ-FR-013 to 015): the comparison and
 * award window, opened from the quotation Approval screen for a Confirmed
 * quotation. One row per quotation line, grouped by item; the lowest net price
 * of each item is bold and marked; the award starts on the lowest.
 */
final class QuotationAwardView {

    private static final String CSS = "/ph/com/guanzongroup/cas/poqt/css/";

    private QuotationAwardView() {
    }

    /**
     * Opens the comparison of a Confirmed quotation.
     *
     * @return true when the award was approved (the screen reloads)
     */
    static boolean show(Window foOwner, QuotationAward foAward, String fsTransNo, String fsModule) {
        JSONObject loJSON = foAward.loadForQuotation(fsTransNo);
        if (!"success".equals(loJSON.get("result"))) {
            ShowMessageFX.Warning(null, fsModule, String.valueOf(loJSON.get("message")));
            return false;
        }
        QuotationComparison loComparison = foAward.getComparison();
        List<QuotationComparison.Offer> laRows = new ArrayList<>();
        for (QuotationComparison.Item loItem : loComparison.getItems()) {
            laRows.addAll(loItem.getOffers());
        }

        TableView<QuotationComparison.Offer> loTable = new TableView<>(FXCollections.observableArrayList(laRows));
        loTable.getColumns().add(column("Award", 55, r -> r.isAwarded() ? "\u2714" : ""));
        loTable.getColumns().add(column("Item", 200, r -> r.getItem().getDescription()));
        loTable.getColumns().add(column("Quotation No", 105, QuotationComparison.Offer::getTransactionNo));
        loTable.getColumns().add(column("Supplier", 170, QuotationComparison.Offer::getSupplier));
        loTable.getColumns().add(right("Quantity", 70, r -> RequestQuotationsView.number(r.getQuantity())));
        loTable.getColumns().add(right("Unit Price", 90, r -> RequestQuotationsView.number(r.getUnitPrice())));
        loTable.getColumns().add(right("Disc. %", 60, r -> RequestQuotationsView.number(r.getDiscountRate())));
        loTable.getColumns().add(right("Disc. Amt", 80, r -> RequestQuotationsView.number(r.getDiscountAmount())));
        loTable.getColumns().add(right("Net Price", 90, r -> RequestQuotationsView.number(r.getNetPrice())
                + (r.isLowest() ? " \u2605" : "")));
        loTable.getColumns().add(column("Substitute", 130, QuotationComparison.Offer::getSubstitute));
        loTable.getColumns().add(column("Terms", 90, QuotationComparison.Offer::getTerm));
        loTable.getColumns().add(right("Freight", 80, r -> RequestQuotationsView.number(r.getFreight())));
        loTable.getColumns().add(column("Valid Until", 85, r -> RequestQuotationsView.date(r.getValidity())));
        loTable.getColumns().add(right("Quotation Total", 105, r -> RequestQuotationsView.number(r.getTotal())));
        loTable.setRowFactory(t -> new TableRow<QuotationComparison.Offer>() {
            @Override
            protected void updateItem(QuotationComparison.Offer foRow, boolean fbEmpty) {
                super.updateItem(foRow, fbEmpty);
                setStyle(!fbEmpty && foRow != null && foRow.isLowest() ? "-fx-font-weight: bold;" : "");
            }
        });

        Stage loStage = new Stage();
        boolean[] lbApproved = {false};
        Runnable loAward = () -> award(loTable, foAward, fsModule);
        loTable.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                loAward.run();
            }
        });

        Button loAwardButton = button("Award", "Award the selected line's item to its quotation (double-click a line)");
        loAwardButton.setOnAction(e -> loAward.run());
        Button loClear = button("Clear Award", "Award the selected line's item to no quotation");
        loClear.setOnAction(e -> {
            QuotationComparison.Offer loRow = loTable.getSelectionModel().getSelectedItem();
            if (loRow != null) {
                foAward.award(loRow.getItem().getKey(), "", "");
                loTable.refresh();
            }
        });
        Button loApprove = button("Approve Award", "Select the awarded quotations and cancel the others");
        loApprove.setId("btnApprove");
        loApprove.setOnAction(e -> {
            if (!ShowMessageFX.YesNo(null, fsModule, "Approve this award? The awarded quotations are selected"
                    + " and the quotations with no awarded item are cancelled.")) {
                return;
            }
            JSONObject loResult = foAward.approveAward();
            if (!"success".equals(loResult.get("result"))) {
                ShowMessageFX.Warning(null, fsModule, String.valueOf(loResult.get("message")));
                return;
            }
            ShowMessageFX.Information(null, fsModule, String.valueOf(loResult.get("message")));
            lbApproved[0] = true;
            loStage.close();
        });
        Button loClose = button("Close", null);
        loClose.setOnAction(e -> loStage.close());
        loClose.setCancelButton(true);

        Label loSource = new Label(foAward.getRequestNo().isEmpty()
                ? "Direct quotations quoting the items of " + fsTransNo
                : "Confirmed quotations of request " + foAward.getRequestNo());
        loSource.getStyleClass().add("footer-source");
        Label loLegend = new Label("\u2605 lowest net price (bold)   \u2714 awarded");
        Region loSpacer = new Region();
        HBox.setHgrow(loSpacer, Priority.ALWAYS);
        Region loDivider = new Region();
        loDivider.getStyleClass().add("footer-divider");
        HBox loFooter = new HBox(8, loSource, loLegend, loSpacer, loAwardButton, loClear, loApprove, loDivider, loClose);
        loFooter.getStyleClass().add("screen-footer");
        loFooter.setAlignment(Pos.CENTER_LEFT);
        loFooter.setPadding(new Insets(6, 8, 6, 8));

        BorderPane loRoot = new BorderPane(loTable);
        loRoot.getStyleClass().add("screen-body");
        BorderPane.setMargin(loTable, new Insets(8));
        loRoot.setBottom(loFooter);
        Scene loScene = new Scene(loRoot, 1360, 520);
        addCss(loScene, "StyleSheet.css");
        addCss(loScene, "Tables.css");
        loStage.setScene(loScene);
        loStage.setTitle("Compare and Award");
        loStage.initOwner(foOwner);
        loStage.initModality(Modality.WINDOW_MODAL);
        loStage.showAndWait();
        return lbApproved[0];
    }

    /** Awards the selected line's item; a line that is not the lowest asks why (SQ-BR-020). */
    private static void award(TableView<QuotationComparison.Offer> foTable, QuotationAward foAward, String fsModule) {
        QuotationComparison.Offer loRow = foTable.getSelectionModel().getSelectedItem();
        if (loRow == null) {
            ShowMessageFX.Warning(null, fsModule, "Please select a line first.");
            return;
        }
        String lsReason = "";
        if (!loRow.isLowest()) {
            lsReason = ShowMessageFX.InputText("Why is " + loRow.getItem().getDescription()
                    + " not awarded to the lowest net price?", fsModule, null);
            if (lsReason == null || lsReason.trim().isEmpty()) {
                return;
            }
        }
        JSONObject loJSON = foAward.award(loRow.getItem().getKey(), loRow.getTransactionNo(), lsReason);
        if (!"success".equals(loJSON.get("result"))) {
            ShowMessageFX.Warning(null, fsModule, String.valueOf(loJSON.get("message")));
            return;
        }
        foTable.refresh();
    }

    private static Button button(String fsText, String fsTip) {
        Button loButton = new Button(fsText);
        loButton.getStyleClass().add("button_process");
        if (fsTip != null) {
            loButton.setTooltip(new Tooltip(fsTip));
        }
        return loButton;
    }

    private static void addCss(Scene foScene, String fsFile) {
        java.net.URL loUrl = QuotationAwardView.class.getResource(CSS + fsFile);
        if (loUrl != null) {
            foScene.getStylesheets().add(loUrl.toExternalForm());
        }
    }

    private static TableColumn<QuotationComparison.Offer, String> right(String fsTitle, double fnWidth,
            Function<QuotationComparison.Offer, String> foValue) {
        TableColumn<QuotationComparison.Offer, String> loColumn = column(fsTitle, fnWidth, foValue);
        loColumn.setStyle("-fx-alignment: CENTER-RIGHT;");
        return loColumn;
    }

    private static TableColumn<QuotationComparison.Offer, String> column(String fsTitle, double fnWidth,
            Function<QuotationComparison.Offer, String> foValue) {
        TableColumn<QuotationComparison.Offer, String> loColumn = new TableColumn<>(fsTitle);
        loColumn.setPrefWidth(fnWidth);
        loColumn.setSortable(false);
        loColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(foValue.apply(c.getValue())));
        return loColumn;
    }
}
