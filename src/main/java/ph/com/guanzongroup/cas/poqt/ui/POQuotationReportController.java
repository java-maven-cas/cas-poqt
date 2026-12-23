package ph.com.guanzongroup.cas.poqt.ui;

import java.net.URL;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.ResourceBundle;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.AnchorPane;
import javax.swing.SwingUtilities;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.view.JasperViewer;
import ph.com.guanzongroup.appdriver.agent.ShowMessageFX;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenAccess;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenFooter;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenInterface;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.base.SQLUtil;
import ph.com.guanzongroup.cas.poqt.controller.QuotationReports;
import ph.com.guanzongroup.cas.poqt.ui.utility.JFXUtil;
import ph.com.guanzongroup.cas.poqt.ui.utility.ScreenShortcuts;

/**
 * WI-0023 slice 5 (SQ-FR-022, D12): the supplier quotation reports (register,
 * comparison, award summary, supplier price history by item), shown in the
 * report viewer.
 *
 * <p>
 * Access scope (SQ-BR-030, as the request report): a menu of an industry other
 * than the main or general one shows only its industry and category and the
 * user's branch; those filters are then locked and exact.</p>
 */
public class POQuotationReportController implements Initializable, ScreenInterface {

    static final String REGISTER = "Register";
    static final String COMPARISON = "Comparison (confirmed, not yet awarded)";
    static final String AWARD = "Award summary";
    static final String PRICES = "Supplier price history by item";
    static final String[] CHOICES = {REGISTER, COMPARISON, AWARD, PRICES};

    private final String pxeModuleName = "Supplier Quotation Reports";
    private GRiderCAS oApp;
    private Runnable poOnClose;
    private String psIndustryId = "";
    private String psCompanyId = "";
    private String psCategoryId = "";
    private boolean pbScopeLocked;

    @FXML
    private AnchorPane AnchorMain, apBrowse;
    @FXML
    private ComboBox<String> cmbReport;
    @FXML
    private DatePicker dpDateFrom, dpDateTo;
    @FXML
    private TextField tfSearchIndustry, tfSearchCategory, tfSearchBranch, tfSearchSupplier, tfSearchItem;
    @FXML
    private Label lblSource, lblDescription;
    @FXML
    private Button btnPrint, btnClose;

    @Override
    public void setGRider(GRiderCAS foValue) {
        oApp = foValue;
        JFXUtil.setApplicationDriver(foValue);
    }

    @Override
    public void setIndustryID(String fsValue) {
        psIndustryId = fsValue == null ? "" : fsValue;
    }

    @Override
    public void setCompanyID(String fsValue) {
        psCompanyId = fsValue == null ? "" : fsValue;
    }

    @Override
    public void setCategoryID(String fsValue) {
        psCategoryId = fsValue == null ? "" : fsValue;
    }

    @Override
    public void setOnClose(Runnable foOnClose) {
        poOnClose = foOnClose;
    }

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        cmbReport.setItems(FXCollections.observableArrayList(CHOICES));
        cmbReport.valueProperty().addListener((obs, oldValue, newValue) -> applyReportChoice());
        cmbReport.getSelectionModel().select(REGISTER);
        JFXUtil.setDatePickerFormat("MM/dd/yyyy", dpDateFrom, dpDateTo);
        ScreenShortcuts.on(AnchorMain).add(btnPrint, "Shortcut+P");

        Platform.runLater(() -> {
            try {
                LocalDate ldToday = toLocalDate(oApp.getServerDate());
                dpDateFrom.setValue(ldToday.withDayOfMonth(1));
                dpDateTo.setValue(ldToday);
                ScreenFooter.showCompany(lblSource, oApp, psCompanyId);
                if (isScoped(psIndustryId)) {
                    pbScopeLocked = true;
                    tfSearchIndustry.setText(lookup("SELECT sDescript FROM Industry WHERE sIndstCdx = " + SQLUtil.toSQL(psIndustryId)));
                    tfSearchCategory.setText(lookup("SELECT sDescript FROM Category WHERE sCategrCd = " + SQLUtil.toSQL(psCategoryId)));
                    tfSearchBranch.setText(oApp.getBranchName());
                    JFXUtil.setDisabled(true, tfSearchIndustry, tfSearchCategory, tfSearchBranch);
                }
            } catch (SQLException ex) {
                Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
                ShowMessageFX.Error(null, pxeModuleName, MiscUtil.getException(ex));
            }
        });

        //user access: hide the buttons of the actions this user may not use (keys as in QuotationScreens)
        ScreenAccess.of(oApp, this)
                .action("PRINT", btnPrint)
                .apply();
    }

    /** As the request report: the main and general industries see every industry. */
    static boolean isScoped(String fsIndustryId) {
        return !fsIndustryId.equals(System.getProperty("sys.main.industry"))
                && !fsIndustryId.equals(System.getProperty("sys.general.industry"));
    }

    @FXML
    private void cmdButton_Click(ActionEvent event) {
        String lsButton = ((Button) event.getSource()).getId();
        switch (lsButton) {
            case "btnPrint":
                showReport();
                break;
            case "btnClose":
                if (ShowMessageFX.YesNo(null, "Close Tab", "Are you sure you want to close this Tab?")) {
                    if (poOnClose != null) {
                        poOnClose.run();
                    } else if (AnchorMain.getScene() != null) {
                        ((javafx.stage.Stage) AnchorMain.getScene().getWindow()).close();
                    }
                }
                break;
            default:
                ShowMessageFX.Warning(null, pxeModuleName, "Button with name " + lsButton + " not registered.");
                break;
        }
    }

    private void applyReportChoice() {
        String lsChoice = cmbReport.getValue();
        tfSearchItem.setDisable(REGISTER.equals(lsChoice));
        lblDescription.setText(description(lsChoice));
    }

    static String description(String fsChoice) {
        if (COMPARISON.equals(fsChoice)) {
            return "The lines of confirmed quotations waiting for the award, per request (direct quotations: per industry,"
                    + " category and branch) and item, lowest net price first. The lowest is marked.";
        }
        if (AWARD.equals(fsChoice)) {
            return "The awarded lines of selected and posted quotations: awarded quantity and amount, what purchase"
                    + " orders (not cancelled or void) ordered, and what is left to order.";
        }
        if (PRICES.equals(fsChoice)) {
            return "The prices of confirmed quotations (confirmed, selected, posted or cancelled) per item, newest first.";
        }
        return "One row per quotation of the period, every status.";
    }

    private void showReport() {
        if (dpDateFrom.getValue() == null || dpDateTo.getValue() == null) {
            ShowMessageFX.Warning(null, pxeModuleName, "Please set the date range.");
            return;
        }
        if (dpDateFrom.getValue().isAfter(dpDateTo.getValue())) {
            ShowMessageFX.Warning(null, pxeModuleName, "The 'From' date cannot be after the 'To' date.");
            return;
        }
        String lsFrom = dpDateFrom.getValue().toString();
        String lsTo = dpDateTo.getValue().toString();
        QuotationReports.Filter loFilter = new QuotationReports.Filter(lsFrom, lsTo)
                .supplier(tfSearchSupplier.getText());
        if (pbScopeLocked) {
            loFilter.scope(psIndustryId, psCategoryId, oApp.getBranchCode());
        } else {
            loFilter.names(tfSearchIndustry.getText(), tfSearchCategory.getText(), tfSearchBranch.getText());
        }
        String lsChoice = cmbReport.getValue();
        if (!REGISTER.equals(lsChoice)) {
            loFilter.item(tfSearchItem.getText());
        }
        String lsCompany = lblSource.getText();
        String lsSubtitle = subtitle(lsFrom, lsTo, !REGISTER.equals(lsChoice));
        try {
            JasperPrint loPrint;
            int lnRows;
            if (COMPARISON.equals(lsChoice)) {
                List<QuotationReports.PriceLine> laRows = QuotationReports.comparison(oApp, loFilter);
                lnRows = laRows.size();
                loPrint = QuotationReports.fillComparison(lsCompany, lsSubtitle, laRows);
            } else if (AWARD.equals(lsChoice)) {
                List<QuotationReports.AwardLine> laRows = QuotationReports.awardSummary(oApp, loFilter);
                lnRows = laRows.size();
                loPrint = QuotationReports.fillAwardSummary(lsCompany, lsSubtitle, laRows);
            } else if (PRICES.equals(lsChoice)) {
                List<QuotationReports.PriceLine> laRows = QuotationReports.priceHistory(oApp, loFilter);
                lnRows = laRows.size();
                loPrint = QuotationReports.fillPriceHistory(lsCompany, lsSubtitle, laRows);
            } else {
                List<QuotationReports.RegisterLine> laRows = QuotationReports.register(oApp, loFilter);
                lnRows = laRows.size();
                loPrint = QuotationReports.fillRegister(lsCompany, lsSubtitle, laRows);
            }
            if (lnRows == 0) {
                ShowMessageFX.Information(null, pxeModuleName, "No record found.");
                return;
            }
            SwingUtilities.invokeLater(() -> JasperViewer.viewReport(loPrint, false));
        } catch (SQLException | JRException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
            ShowMessageFX.Error(null, pxeModuleName, MiscUtil.getException(ex));
        }
    }

    private String subtitle(String fsFrom, String fsTo, boolean fbItem) {
        DateTimeFormatter loOut = DateTimeFormatter.ofPattern("MMMM d, yyyy");
        StringBuilder loText = new StringBuilder("Quotations dated ")
                .append(LocalDate.parse(fsFrom).format(loOut)).append(" - ")
                .append(LocalDate.parse(fsTo).format(loOut));
        filter(loText, "Industry", tfSearchIndustry.getText());
        filter(loText, "Category", tfSearchCategory.getText());
        filter(loText, "Branch", tfSearchBranch.getText());
        filter(loText, "Supplier", tfSearchSupplier.getText());
        if (fbItem) {
            filter(loText, "Item", tfSearchItem.getText());
        }
        return loText.toString();
    }

    private static void filter(StringBuilder foText, String fsName, String fsValue) {
        if (fsValue != null && !fsValue.trim().isEmpty()) {
            foText.append("; ").append(fsName).append(": ").append(fsValue.trim());
        }
    }

    private String lookup(String fsSQL) throws SQLException {
        ResultSet loRS = oApp.executeQuery(fsSQL);
        if (loRS == null) {
            throw new SQLException("Unable to load the report filters.");
        }
        try {
            return loRS.next() ? loRS.getString(1) : "";
        } finally {
            MiscUtil.close(loRS);
        }
    }

    private static LocalDate toLocalDate(java.util.Date fdValue) {
        if (fdValue instanceof java.sql.Date) {
            return ((java.sql.Date) fdValue).toLocalDate();
        }
        return fdValue.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }
}
