/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/javafx/FXMLController.java to edit this template
 */
package ph.com.guanzongroup.cas.poqt.ui;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenSignals;
import ph.com.guanzongroup.cas.poqt.ui.utility.MonitorPick;
import ph.com.guanzongroup.cas.poqt.ui.utility.EnterSearch;
import ph.com.guanzongroup.cas.poqt.ui.utility.ScreenShortcuts;
import ph.com.guanzongroup.cas.poqt.ui.utility.SearchFields;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenFooter;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenAccess;

import ph.com.guanzongroup.appdriver.agent.screen.ScreenInterface;
import ph.com.guanzongroup.cas.poqt.ui.model.ModelPOQuotationRequestSupplier_Detail;
import ph.com.guanzongroup.cas.poqt.ui.model.ModelPOQuotationRequest_Detail;
import ph.com.guanzongroup.cas.poqt.ui.model.ModelPOQuotationRequest_Main;
import ph.com.guanzongroup.cas.poqt.ui.utility.CustomCommonUtil;
import ph.com.guanzongroup.cas.poqt.ui.utility.JFXUtil;
import java.net.URL;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.Pagination;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TablePosition;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import static javafx.scene.input.KeyCode.DOWN;
import static javafx.scene.input.KeyCode.ENTER;
import static javafx.scene.input.KeyCode.F3;
import static javafx.scene.input.KeyCode.TAB;
import static javafx.scene.input.KeyCode.UP;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.HBox;
import javafx.scene.control.ComboBox;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import ph.com.guanzongroup.appdriver.agent.ShowMessageFX;
import ph.com.guanzongroup.appdriver.base.CommonUtils;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.base.SQLUtil;
import ph.com.guanzongroup.appdriver.constant.EditMode;
import org.json.simple.JSONObject;
import org.json.simple.parser.ParseException;
import java.text.SimpleDateFormat;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.concurrent.atomic.AtomicReference;
import javafx.scene.control.CheckBox;
import javafx.scene.control.TabPane;
import javafx.scene.input.KeyCode;
import ph.com.guanzongroup.cas.poqt.services.QuotationControllers;
import ph.com.guanzongroup.cas.poqt.status.POQuotationRequestStatus;

/**
 * FXML Controller class
 *
 * @author Team 2 : Arsiela & Aldrich
 */
public class POQuotationRequest_ApprovalController implements Initializable, ScreenInterface {

    private GRiderCAS oApp;
    private JSONObject poJSON;
    private static final int ROWS_PER_PAGE = 50;
    int pnSupplier = 0;
    int pnDetail = 0;
    int pnMain = 0;
    private String pxeModuleName = JFXUtil.getFormattedClassTitle(this.getClass());
    static QuotationControllers poController;
    public int pnEditMode;
    private String psIndustryId = "";
    private String psCompanyId = "";
    private String psCategoryId = "";
    private String psTransactionNo = "";
    private boolean pbEntered = false;

    private ObservableList<ModelPOQuotationRequest_Main> main_data = FXCollections.observableArrayList();
    private ObservableList<ModelPOQuotationRequest_Detail> details_data = FXCollections.observableArrayList();
    private ObservableList<ModelPOQuotationRequestSupplier_Detail> supplier_data = FXCollections.observableArrayList();

    private FilteredList<ModelPOQuotationRequest_Main> filteredData;

    private final Map<String, List<String>> highlightedRowsMain = new HashMap<>();

    AtomicReference<Object> lastFocusedTextField = new AtomicReference<>();
    AtomicReference<Object> previousSearchedTextField = new AtomicReference<>();

    JFXUtil.ReloadableTableTask loadTableDetail, loadTableMain, loadTableSupplier;

    @FXML
    private AnchorPane apMainAnchor, apBrowse, apButton, apTransactionInfo, apMaster, apDetail, apSupplier;
    @FXML
    private Label lblStockPosition, lblServed; //WI-0022: the item's stock position and served quantity
    @FXML
    private Label lblSource, lblStatus, lblStatusSupplier;
    @FXML
    private TextField tfSearchBranch, tfSearchDepartment, tfSearchCategory, tfSearchReferenceNo, tfTransactionNo, tfBranch, tfDepartment, tfDestination, tfReferenceNo, tfCategory, tfBrand, tfModel, tfBarcode, tfDescription, tfCost, tfQuantity, tfSupplier, tfAddress, tfContactNumber, tfTerm, tfCompany;
    @FXML
    private TextField tfInventoryType; //WI-0022 (IR-FR-002)
    @FXML
    private DatePicker dpSearchTransactionDate, dpTransactionDate, dpExpectedDate;
    @FXML
    private HBox hbButtons, hboxid;
    @FXML
    private Button btnUpdate, btnSearch, btnSave, btnCancel, btnApprove, btnDisapprove, btnExport, btnHistory, btnRetrieve, btnClose, btnReturn;
    @FXML
    private Button btnQuotations; //WI-0022 (IR-FR-021)
    @FXML
    private Button btnMarkSent; //WI-0023 (D6, SQ-BR-004)
    @FXML
    private Label lblOverdue; //WI-0022 aging alert (IR-FR-013)
    @FXML
    private TabPane tabPane;
    @FXML
    private TextArea taRemarks;
    @FXML
    private TableView tblViewTransDetails, tblViewSupplier, tblViewMainList;
    @FXML
    private TableColumn tblRowNoDetail, tblBarcodeDetail, tblDescriptionDetail, tblCostDetail, tblQuantityDetail, tblTotalDetail, tblRowNoSupplier, tblCompany, tblSupplier, tblStatus, tblRowNo, tblBranch, tblDepartment, tblDate, tblReferenceNo;
    @FXML
    private CheckBox cbReverse;
    @FXML
    private Pagination pgPagination;
    @FXML
    private TableView tblAttachments; //WI-0022 (IR-SF-017): the Attachments tab, view only
    @FXML
    private TableColumn tblRowNoAttachment, tblFileNameAttachment;
    @FXML
    private TextField tfAttachmentNo;
    @FXML
    private ComboBox cmbAttachmentType;
    @FXML
    private StackPane stackPane1;
    @FXML
    private ImageView imageView;
    @FXML
    private Button btnDownloadAttachment, btnArrowLeft, btnArrowRight;

    private RequestAttachmentsPane poAttachments;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        poController = new QuotationControllers(oApp, null);
        poJSON = new JSONObject();
        poJSON = poController.POQuotationRequest().InitTransaction(); // Initialize transaction
        if (!"success".equals((String) poJSON.get("result"))) {
            System.err.println((String) poJSON.get("message"));
            ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
        }
        initLoadTable();
        initTextFields();
        initDatePickers();
        initMainGrid();
        initDetailsGrid();
        initSupplierGrid();
        initTableOnClick();
        //WI-0022 (IR-BR-029): attachments are viewed here, not added or removed
        poAttachments = new RequestAttachmentsPane(pxeModuleName, () -> poController.POQuotationRequest(),
                tblAttachments, tblRowNoAttachment, tblFileNameAttachment, tfAttachmentNo, cmbAttachmentType,
                stackPane1, imageView, null, null, btnDownloadAttachment, btnArrowLeft, btnArrowRight);
        clearTextFields();
        Platform.runLater(() -> {
            poController.POQuotationRequest().Master().setIndustryId(psIndustryId);
            poController.POQuotationRequest().Master().setCategoryCode(psCategoryId);
            poController.POQuotationRequest().setIndustryId(psIndustryId);
            poController.POQuotationRequest().setCompanyId(psCompanyId);
            poController.POQuotationRequest().setCategoryId(psCategoryId);
//            poController.POQuotationRequest().initFields();
            poController.POQuotationRequest().setWithUI(true);
            loadRecordSearch();
            loadRecordMaster();
        });

        pgPagination.setPageCount(1);

        pnEditMode = EditMode.UNKNOWN;
        initButton(pnEditMode);
        //user access: hide the buttons of the actions this user may not use
        ScreenAccess.of(oApp, this)
                .action("UPDATE", btnUpdate)
                .action("APPROVE", btnApprove)
                .action("DISAPPROVE", btnDisapprove)
                .action("EXPORT", btnExport, btnMarkSent) //WI-0023: sending the request to a supplier
                .apply();
        JFXUtil.initKeyClickObject(apMainAnchor, lastFocusedTextField, previousSearchedTextField); // for btnSearch Reference
        initTabPane();
        initScreenConventions();
    }

    @Override
    public void setGRider(GRiderCAS foValue) {
        oApp = foValue;
        JFXUtil.setApplicationDriver(foValue);
    }

    @Override
    public void setIndustryID(String fsValue) {
        psIndustryId = fsValue;
    }

    @Override
    public void setCompanyID(String fsValue) {
        psCompanyId = fsValue;
    }

    @Override
    public void setCategoryID(String fsValue) {
        psCategoryId = fsValue;
    }

    @FXML
    private void cmdCheckBox_Click(ActionEvent event) {
        poJSON = new JSONObject();
        Object source = event.getSource();
        if (source instanceof CheckBox) {
            CheckBox checkedBox = (CheckBox) source;
            switch (checkedBox.getId()) {
                case "cbReverse": // this is the id
                    if (poController.POQuotationRequest().POQuotationRequestSupplierList(pnSupplier).getEditMode() == EditMode.ADDNEW) {
                        if (!checkedBox.isSelected()) {
                            poController.POQuotationRequest().POQuotationRequestSupplierList().remove(pnSupplier);
                        }
                    } else {
                        poController.POQuotationRequest().POQuotationRequestSupplierList(pnSupplier).isReverse(checkedBox.isSelected());
                    }
                    loadTableSupplier.reload();
                    break;
            }
        }
    }

    @FXML
    private void cmdButton_Click(ActionEvent event) {
        try {
            poJSON = new JSONObject();
            String tabText = "";

            Object source = event.getSource();
            if (source instanceof Button) {
                Button clickedButton = (Button) source;
                String lsButton = clickedButton.getId();
                switch (lsButton) {
                    case "btnClose":
                        if (ShowMessageFX.OkayCancel(null, "Close Tab", "Are you sure you want to close this Tab?") == true) {
                            closeScreen();
                        } else {
                            return;
                        }
                        break;
                    case "btnUpdate":
                        poJSON = poController.POQuotationRequest().OpenTransaction(poController.POQuotationRequest().Master().getTransactionNo());
                        poJSON = poController.POQuotationRequest().UpdateTransaction();
                        if ("error".equals((String) poJSON.get("result"))) {
                            ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                            return;
                        }
                        poController.POQuotationRequest().loadPOQuotationRequestSupplierList();
                        pnEditMode = poController.POQuotationRequest().getEditMode();
                        break;
                    case "btnSearch":
                        JFXUtil.initiateBtnSearch(pxeModuleName, lastFocusedTextField, previousSearchedTextField, apBrowse, apMaster, apDetail, apSupplier);
                        break;
                    case "btnCancel":
                        if (ShowMessageFX.OkayCancel(null, pxeModuleName, "Do you want to disregard changes?") == true) {
                            JFXUtil.disableAllHighlightByColor(tblViewMainList, "#A7C7E7", highlightedRowsMain);
                            break;
                        } else {
                            return;
                        }
                    case "btnQuotations": //WI-0022 (IR-FR-021)
                        if (pnEditMode != EditMode.READY && pnEditMode != EditMode.UPDATE) {
                            ShowMessageFX.Warning(null, pxeModuleName, "Please load a request first.");
                            return;
                        }
                        RequestQuotationsView.show(btnClose.getScene().getWindow(), poController.POQuotationRequest(), pxeModuleName);
                        break;
                    case "btnHistory":
                        if (pnEditMode != EditMode.READY && pnEditMode != EditMode.UPDATE) {
                            ShowMessageFX.Warning("No transaction status history to load!", pxeModuleName, null);
                            return;
                        }
                        try {
                            poController.POQuotationRequest().ShowStatusHistory();
                        } catch (NullPointerException npe) {
                            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(npe), npe);
                            ShowMessageFX.Error("No transaction status history to load!", pxeModuleName, null);
                        } catch (Exception ex) {
                            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
                            ShowMessageFX.Error(MiscUtil.getException(ex), pxeModuleName, null);
                        }
                        break;
                    case "btnRetrieve":
                        retrievePOQuotationRequest();
                        break;
                    case "btnMarkSent": //WI-0023 (D6): no email yet; the user sends it, then marks it
                        if (pnSupplier < 0) {
                            ShowMessageFX.Warning(null, pxeModuleName, "Please select a supplier first.");
                            return;
                        }
                        if (ShowMessageFX.YesNo(null, pxeModuleName, "Mark the selected supplier as sent?") == true) {
                            poJSON = poController.POQuotationRequest().markSupplierSent(pnSupplier);
                            if (!"success".equals((String) poJSON.get("result"))) {
                                ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                return;
                            }
                            ShowMessageFX.Information(null, pxeModuleName, (String) poJSON.get("message"));
                            loadTableSupplier.reload();
                        } else {
                            return;
                        }
                        break;
                    case "btnExport":
                        if (ShowMessageFX.OkayCancel(null, pxeModuleName, "Are you sure you want to export the transaction?") == true) {
                            poJSON = poController.POQuotationRequest().exportFile();
                            if (!"success".equals((String) poJSON.get("result"))) {
                                ShowMessageFX.Information(null, pxeModuleName, (String) poJSON.get("message"));
                                return;
                            } else {
                                ShowMessageFX.Information(null, pxeModuleName, (String) poJSON.get("message"));
                            }
                        } else {
                            return;
                        }
                        break;
                    case "btnSave":
                        //Validator
                        poJSON = new JSONObject();
                        if (ShowMessageFX.YesNo(null, "Close Tab", "Are you sure you want to save the transaction?") == true) {
                            poJSON = ScreenSignals.changed(poController.POQuotationRequest().SaveTransaction());
                            if (!"success".equals((String) poJSON.get("result"))) {
                                ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                poController.POQuotationRequest().AddDetail();
                                return;
                            } else {
                                ShowMessageFX.Information(null, pxeModuleName, (String) poJSON.get("message"));

                                // Approval Prompt
                                JSONObject loJSON;
                                loJSON = poController.POQuotationRequest().OpenTransaction(psTransactionNo);
                                if ("success".equals(loJSON.get("result"))) {
                                    if (POQuotationRequestStatus.isPendingConfirmation(poController.POQuotationRequest().Master().getTransactionStatus())) {
                                        if (ShowMessageFX.YesNo(null, pxeModuleName, "Do you want to approve this transaction?")) {
                                            loJSON = ScreenSignals.changed(poController.POQuotationRequest().ApproveTransaction(""));
                                            if ("success".equals((String) loJSON.get("result"))) {
                                                ShowMessageFX.Information((String) loJSON.get("message"), pxeModuleName, null);
                                                JFXUtil.highlightByKey(tblViewMainList, String.valueOf(pnMain + 1), "#C1E1C1", highlightedRowsMain);
                                            } else {
                                                ShowMessageFX.Information((String) loJSON.get("message"), pxeModuleName, null);
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            return;
                        }
                        break;
                    case "btnReturn":
                        poJSON = new JSONObject();
                        if (ShowMessageFX.YesNo(null, pxeModuleName, "Are you sure you want to return transaction?") == true) {
                            poJSON = ScreenSignals.changed(poController.POQuotationRequest().ReturnTransaction(""));
                            if ("error".equals((String) poJSON.get("result"))) {
                                ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                return;
                            } else {
                                ShowMessageFX.Information(null, pxeModuleName, (String) poJSON.get("message"));
                                JFXUtil.disableAllHighlightByColor(tblViewMainList, "#A7C7E7", highlightedRowsMain);
                                JFXUtil.highlightByKey(tblViewMainList, String.valueOf(pnMain + 1), "#FAC898", highlightedRowsMain);
                            }
                        } else {
                            return;
                        }
                        break;
                    case "btnApprove":
                        poJSON = new JSONObject();
                        if (ShowMessageFX.YesNo(null, pxeModuleName, "Are you sure you want to approve transaction?") == true) {
                            poJSON = ScreenSignals.changed(poController.POQuotationRequest().ApproveTransaction(""));
                            if ("error".equals((String) poJSON.get("result"))) {
                                ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                return;
                            } else {
                                ShowMessageFX.Information(null, pxeModuleName, (String) poJSON.get("message"));
                                JFXUtil.disableAllHighlightByColor(tblViewMainList, "#A7C7E7", highlightedRowsMain);
                                JFXUtil.highlightByKey(tblViewMainList, String.valueOf(pnMain + 1), "#C1E1C1", highlightedRowsMain);
                            }
                        } else {
                            return;
                        }
                        break;
                    case "btnDisapprove":
                        poJSON = new JSONObject();
                        //WI-0022 (IR-BR-016): disapproving voids the request; the reason is required
                        String lsReason = ShowMessageFX.InputText("Reason for the disapproval:", pxeModuleName, null);
                        if (lsReason != null && !lsReason.trim().isEmpty()) {
                            poJSON = ScreenSignals.changed(poController.POQuotationRequest().DisApprovedTransaction(lsReason));
                            if ("error".equals((String) poJSON.get("result"))) {
                                ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                return;
                            } else {
                                ShowMessageFX.Information(null, pxeModuleName, (String) poJSON.get("message"));
                                JFXUtil.disableAllHighlightByColor(tblViewMainList, "#A7C7E7", highlightedRowsMain);
                                JFXUtil.highlightByKey(tblViewMainList, String.valueOf(pnMain + 1), "#FAA0A0", highlightedRowsMain);
                            }
                        } else {
                            return;
                        }
                        break;
                    default:
                        ShowMessageFX.Warning(null, pxeModuleName, "Button with name " + lsButton + " not registered.");
                        break;
                }

                if (JFXUtil.isObjectEqualTo(lsButton, "btnSave", "btnApprove", "btnDisapprove", "btnReturn", "btnVoid", "btnCancel")) {
                    poController.POQuotationRequest().resetMaster();
                    poController.POQuotationRequest().Detail().clear();
                    poController.POQuotationRequest().resetOthers();
                    pnEditMode = EditMode.UNKNOWN;
                    clearTextFields();

                    poController.POQuotationRequest().Master().setIndustryId(psIndustryId);
                    poController.POQuotationRequest().setCompanyId(psCompanyId);
                    poController.POQuotationRequest().Master().setCategoryCode(psCategoryId);
//                    poController.POQuotationRequest().initFields();
                }
                String currentTitle = tabPane.getSelectionModel().getSelectedItem().getText();
                switch (currentTitle) {
                    case "Quotation Request Supplier":
                        JFXUtil.clickTabByTitleText(tabPane, "Quotation Request Supplier");
                        break;
                }
                if (JFXUtil.isObjectEqualTo(lsButton, "btnSave", "btnCancel")) {
                    JFXUtil.clickTabByTitleText(tabPane, "Information");
                }

                if (JFXUtil.isObjectEqualTo(lsButton, "btnExport", "btnAddAttachment", "btnRemoveAttachment",
                        "btnArrowRight", "btnArrowLeft", "btnRetrieve")) {
                } else {
                    loadRecordMaster();
                    loadTableDetail.reload();
                }
                initButton(pnEditMode);

                if (lsButton.equals("btnUpdate")) {
                    moveNext(false, false);
                }
            }
        } catch (CloneNotSupportedException | SQLException | GuanzonException | ParseException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
            ShowMessageFX.Error(null, pxeModuleName, MiscUtil.getException(ex));
        }
    }

    public void retrievePOQuotationRequest() {
        try {
            poJSON = new JSONObject();
            poController.POQuotationRequest().setTransactionStatus(POQuotationRequestStatus.FOR_APPROVAL + POQuotationRequestStatus.CONFIRMED); //WI-0022: the approval queue and the confirmed requests (supplier list)

            SimpleDateFormat sdfFormat = new SimpleDateFormat(SQLUtil.FORMAT_SHORT_DATE);
            String inputText = JFXUtil.isObjectEqualTo(dpSearchTransactionDate.getEditor().getText(), "") ? "01/01/1900" : dpSearchTransactionDate.getEditor().getText();
            String lsSelectedDate = sdfFormat.format(SQLUtil.toDate(JFXUtil.convertToIsoFormat(inputText), SQLUtil.FORMAT_SHORT_DATE));
            LocalDate selectedDate = LocalDate.parse(lsSelectedDate, DateTimeFormatter.ofPattern(SQLUtil.FORMAT_SHORT_DATE));

            poJSON = poController.POQuotationRequest().loadPOQuotationRequestList(tfSearchBranch.getText(), tfSearchDepartment.getText(),
                    tfSearchCategory.getText(), java.sql.Date.valueOf(selectedDate),
                    tfSearchReferenceNo.getText(), true);
            if (!"success".equals((String) poJSON.get("result"))) {
                ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
            } else {
                poController.POQuotationRequest().loadPOQuotationRequestSupplierList();
                loadTableMain.reload();
            }
        } catch (SQLException | GuanzonException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, null, ex);
            ShowMessageFX.Error(null, pxeModuleName, MiscUtil.getException(ex));
        }
    }

    ChangeListener<Boolean> txtArea_Focus = JFXUtil.FocusListener(TextArea.class,
            (lsID, lsValue) -> {
                /*Lost Focus*/
                lsValue = lsValue.trim();
                switch (lsID) {
                    case "taRemarks"://Remarks
                        poJSON = poController.POQuotationRequest().Master().setRemarks(lsValue);
                        if ("error".equals((String) poJSON.get("result"))) {
                            System.err.println((String) poJSON.get("message"));
                            ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                            return;
                        }
                        break;
                }
                loadRecordMaster();
            });

    ChangeListener<Boolean> txtDetail_Focus = JFXUtil.FocusListener(TextField.class,
            (lsID, lsValue) -> {
                /*Lost Focus*/
//                switch (lsID) {
//                    case "tfBrand":
//                        //if value is blank then reset
//                        if (lsValue.equals("")) {
//                            poController.POQuotationRequest().Detail(pnDetail).setBrandId("");
//                        }
//                        break;
//                    case "tfBarcode":
//                        //if value is blank then reset
//                        if (lsValue.equals("")) {
//                            poJSON = poController.POQuotationRequest().Detail(pnDetail).setStockId("");
//                        }
//                        break;
//                    case "tfDescription":
//                        //if value is blank then reset
//                        if (lsValue.equals("")) {
//                            poJSON = poController.POQuotationRequest().Detail(pnDetail).setStockId("");
//                        }
//                        if (pbEntered) {
//                            moveNext(false, true);
//                            pbEntered = false;
//                        }
//                        break;
//                }
//                JFXUtil.runWithDelay(0.50, () -> {
//                    loadTableDetail.reload();
//                });
            });
    ChangeListener<Boolean> txtMaster_Focus = JFXUtil.FocusListener(TextField.class,
            (lsID, lsValue) -> {
//                try {
                /*Lost Focus*/
                switch (lsID) {
                    case "tfSupplier":
                        //WI-0023: a saved invitation is not cleared (untick it instead)
                        if (lsValue.isEmpty() && !poController.POQuotationRequest().isSavedInvitation(pnSupplier)) {
                            poJSON = poController.POQuotationRequest().POQuotationRequestSupplierList(pnSupplier).setSupplierId("");
                        }
                        break;
                    case "tfTerm":
                        if (lsValue.isEmpty()) {
                            poJSON = poController.POQuotationRequest().POQuotationRequestSupplierList(pnSupplier).setTerm("");
                        }
                        break;
                    case "tfCompany":
                        if (lsValue.isEmpty() && !poController.POQuotationRequest().isSavedInvitation(pnSupplier)) {
                            poJSON = poController.POQuotationRequest().POQuotationRequestSupplierList(pnSupplier).setCompanyId("");
                        }
                        break;
                }

//                } catch (SQLException | GuanzonException ex) {
//                    Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
//                }
            });

    ChangeListener<Boolean> txtField_Focus = JFXUtil.FocusListener(TextField.class,
            (lsID, lsValue) -> {
                if (lsValue == null) {
                    return;
                }
                /*Lost Focus*/
                switch (lsID) {
                    case "tfSearchBranch":
                        if (lsValue.equals("")) {
                            poController.POQuotationRequest().setSearchBranch("");
                        }
                        loadRecordSearch();
                        break;
                    case "tfSearchDepartment":
                        if (lsValue.equals("")) {
                            poController.POQuotationRequest().setSearchDepartment("");
                        }
                        loadRecordSearch();
                        break;
                    case "tfSearchCategory":
                        if (lsValue.equals("")) {
                            poController.POQuotationRequest().setSearchCategory("");
                        }
                        loadRecordSearch();
                        break;
                }
            });

    public void moveNextSupplier(boolean isUp, boolean continueNext) {
        try {
            if (continueNext) {
                apSupplier.requestFocus();
                pnSupplier = isUp ? Integer.parseInt(supplier_data.get(JFXUtil.moveToPreviousRow(tblViewSupplier)).getIndex07())
                        : Integer.parseInt(supplier_data.get(JFXUtil.moveToNextRow(tblViewSupplier)).getIndex07());
            }
            loadRecordSupplier();
            JFXUtil.requestFocusNullField(new Object[][]{ // alternative to if , else if
                {poController.POQuotationRequest().POQuotationRequestSupplierList(pnSupplier).Supplier().getClientId(), tfSupplier}, // if null or empty, then requesting focus to the txtfield
                {poController.POQuotationRequest().POQuotationRequestSupplierList(pnSupplier).Term().getTermId(), tfTerm},
                {poController.POQuotationRequest().POQuotationRequestSupplierList(pnSupplier).Company().getCompanyId(), tfCompany}
            }, tfSupplier); // default
        } catch (SQLException | GuanzonException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, null, ex);
            ShowMessageFX.Error(null, pxeModuleName, MiscUtil.getException(ex));
        }
    }

    public void moveNext(boolean isUp, boolean continueNext) {
        try {
            if (continueNext) {
                apDetail.requestFocus();
                pnDetail = isUp ? Integer.parseInt(details_data.get(JFXUtil.moveToPreviousRow(tblViewTransDetails)).getIndex07())
                        : Integer.parseInt(details_data.get(JFXUtil.moveToNextRow(tblViewTransDetails)).getIndex07());
            }
            loadRecordDetail();
            JFXUtil.requestFocusNullField(new Object[][]{ // alternative to if , else if
                {poController.POQuotationRequest().Detail(pnDetail).Brand().getBrandId(), tfBrand}, // if null or empty, then requesting focus to the txtfield
                {poController.POQuotationRequest().Detail(pnDetail).Inventory().Model().getModelId(), tfModel},
                {poController.POQuotationRequest().Detail(pnDetail).Inventory().getBarCode(), tfBarcode}
            }, tfBrand); // default
        } catch (SQLException | GuanzonException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, null, ex);
            ShowMessageFX.Error(null, pxeModuleName, MiscUtil.getException(ex));
        }
    }

    private void txtField_KeyPressed(KeyEvent event) {
        try {
            TextField txtField = (TextField) event.getSource();
            String lsID = (((TextField) event.getSource()).getId());
            String lsValue = (txtField.getText() == null ? "" : txtField.getText());
            poJSON = new JSONObject();

            switch (event.getCode()) {
                case TAB:
                case ENTER:
                    pbEntered = true;
                    CommonUtils.SetNextFocus(txtField);
                    event.consume();
                    break;
                case UP:
                    switch (lsID) {
                        case "tfBrand":
                        case "tfBarcode":
                        case "tfDescription":
                            moveNext(true, true);
                            event.consume();
                            break;
                        case "tfCompany":
                        case "tfSupplier":
                        case "tfTerm":
                            moveNextSupplier(true, true);
                            event.consume();
                            break;
                    }
                    break;
                case DOWN:
                    switch (lsID) {
                        case "tfBrand":
                        case "tfBarcode":
                        case "tfDescription":
                            moveNext(false, true);
                            event.consume();
                            break;
                        case "tfCompany":
                        case "tfSupplier":
                        case "tfTerm":
                            moveNextSupplier(true, true);
                            event.consume();
                            break;
                        default:
                            break;
                    }
                    break;
                case F3:
                    switch (lsID) {
                        case "tfSearchBranch":
                            poJSON = poController.POQuotationRequest().SearchBranch(lsValue, false, true);
                            if ("error".equals(poJSON.get("result"))) {
                                ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                txtField.setText("");
                                break;
                            }
                            loadRecordSearch();
                            retrievePOQuotationRequest();
                            return;
                        case "tfSearchDepartment":
                            poJSON = poController.POQuotationRequest().SearchDepartment(lsValue, false, true);
                            if ("error".equals(poJSON.get("result"))) {
                                ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                txtField.setText("");
                                break;
                            }
                            loadRecordSearch();
                            retrievePOQuotationRequest();
                            return;
                        case "tfSearchCategory":
                            poJSON = poController.POQuotationRequest().SearchCategory(lsValue, false, true);
                            if ("error".equals(poJSON.get("result"))) {
                                ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                txtField.setText("");
                                break;
                            }
                            loadRecordSearch();
                            retrievePOQuotationRequest();
                            return;
                        case "tfSearchReferenceNo":
                            retrievePOQuotationRequest();
                            return;
                        case "tfSupplier":
                            poJSON = poController.POQuotationRequest().SearchSupplier(lsValue, false, pnSupplier);
                            if ("error".equals(poJSON.get("result"))) {
                                txtField.setText("");
                                int lnReturned = Integer.parseInt(String.valueOf(poJSON.get("row")));
                                JFXUtil.runWithDelay(0.70, () -> {
                                    int lnTempRow = JFXUtil.getDetailTempRow(supplier_data, lnReturned, 7);
                                    pnSupplier = lnTempRow;
                                    loadTableSupplier.reload();
                                });
                                ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                break;
                            } else {
                                int lnReturned = Integer.parseInt(String.valueOf(poJSON.get("row")));
                                JFXUtil.runWithDelay(0.80, () -> {
                                    pnSupplier = lnReturned;
                                    loadTableSupplier.reload();
                                });
                                loadTableSupplier.reload();
                                JFXUtil.textFieldMoveNext(tfTerm);
                            }
                            break;
                        case "tfTerm":
                            poJSON = poController.POQuotationRequest().SearchTerm(lsValue, false, pnSupplier);
                            if ("error".equals(poJSON.get("result"))) {
                                ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                txtField.setText("");
                                break;
                            } else {
                                loadTableSupplier.reload();
                                JFXUtil.textFieldMoveNext(tfCompany);
                            }
                            break;
                        case "tfCompany":
                            poJSON = poController.POQuotationRequest().SearchCompany(lsValue, false, pnSupplier);
                            if ("error".equals(poJSON.get("result"))) {
                                txtField.setText("");
                                int lnReturned = Integer.parseInt(String.valueOf(poJSON.get("row")));
                                JFXUtil.runWithDelay(0.70, () -> {
                                    int lnTempRow = JFXUtil.getDetailTempRow(supplier_data, lnReturned, 7);
                                    pnSupplier = lnTempRow;
                                    loadTableSupplier.reload();
                                });
                                ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                break;
                            } else {
                                int lnReturned = Integer.parseInt(String.valueOf(poJSON.get("row")));

                                pnSupplier = lnReturned;
                                loadTableSupplier.reload();
                                JFXUtil.runWithDelay(0.70, () -> {
                                    int lnTempRow = JFXUtil.getDetailTempRow(supplier_data, pnSupplier + 1, 7);
                                    if (lnTempRow == supplier_data.size() - 2) { //check if there is existing supplierid and companyid in 
                                        moveNextSupplier(false, true);
                                    }
                                });
                            }
                            break;
                    }
                    break;
                default:
                    break;
            }
        } catch (GuanzonException | SQLException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
            ShowMessageFX.Error(null, pxeModuleName, MiscUtil.getException(ex));
        }
    }

    boolean pbSuccess = true;

    private void datepicker_Action(ActionEvent event) {
        poJSON = new JSONObject();
        JFXUtil.setJSONSuccess(poJSON, "success");

//        try {
        Object source = event.getSource();
        if (source instanceof DatePicker) {
            DatePicker datePicker = (DatePicker) source;
            String inputText = datePicker.getEditor().getText();
            SimpleDateFormat sdfFormat = new SimpleDateFormat(SQLUtil.FORMAT_SHORT_DATE);

            if (JFXUtil.isObjectEqualTo(inputText, null, "", "01/01/1900")) {
                return;
            }
            switch (datePicker.getId()) {
                case "dpSearchTransactionDate":
                    retrievePOQuotationRequest();
                    break;
                default:
                    break;
            }
        }
//        } catch (SQLException ex) {
//            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
//        }
    }

    public void initTabPane() {
        tabPane.getSelectionModel().selectedItemProperty().addListener((obs, oldTab, newTab) -> {
//            try {
            if (newTab != null) {
                String tabTitle = newTab.getText();
                switch (tabTitle) {
                    case "Information":
                        break;
                    case "Quotation Request Supplier":
                        JFXUtil.clearTextFields(apSupplier);
                        loadTableSupplier.reload();
                        break;
                }
            }
//            } catch (SQLException | GuanzonException ex) {
//                Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
//            }
        });
    }

    public void loadRecordSearch() {
        //footer: the company this screen works with (standard for every transaction screen)
        ScreenFooter.showCompany(lblSource, oApp, psCompanyId);
        tfSearchBranch.setText(poController.POQuotationRequest().getSearchBranch());
        tfSearchDepartment.setText(poController.POQuotationRequest().getSearchDepartment());
        tfSearchCategory.setText(poController.POQuotationRequest().getSearchCategory());
        JFXUtil.updateCaretPositions(apBrowse);
    }

    public void loadRecordSupplier() {
        try {
            System.out.println("pnSupplier : " + pnSupplier);

            if (pnSupplier < 0 || pnSupplier > poController.POQuotationRequest().getPOQuotationRequestSupplierCount() - 1) {
                return;
            }
            String lsSupplierStatus = poController.POQuotationRequest().POQuotationRequestSupplierList(pnSupplier).isSent() ? "SENT" : "OPEN";
            Platform.runLater(() -> {
                lblStatusSupplier.setText(lsSupplierStatus);
            });
            boolean lbShow = poController.POQuotationRequest().POQuotationRequestSupplierList(pnSupplier).getEditMode() == EditMode.UPDATE;
            JFXUtil.setDisabled(lbShow, tfSupplier);
            tfCompany.setText(poController.POQuotationRequest().POQuotationRequestSupplierList(pnSupplier).Company().getCompanyName());
            tfSupplier.setText(poController.POQuotationRequest().POQuotationRequestSupplierList(pnSupplier).Supplier().getCompanyName());
            tfAddress.setText(poController.POQuotationRequest().POQuotationRequestSupplierList(pnSupplier).Address().getAddress());
            tfContactNumber.setText(poController.POQuotationRequest().POQuotationRequestSupplierList(pnSupplier).Contact().getMobileNo());
            cbReverse.setSelected(poController.POQuotationRequest().POQuotationRequestSupplierList(pnSupplier).isReverse());
            tfTerm.setText(poController.POQuotationRequest().POQuotationRequestSupplierList(pnSupplier).Term().getDescription());
            JFXUtil.updateCaretPositions(apSupplier);
        } catch (SQLException | GuanzonException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
            ShowMessageFX.Error(null, pxeModuleName, MiscUtil.getException(ex));
        }
    }

    public void loadRecordDetail() {
        try {
            if (pnDetail < 0 || pnDetail > poController.POQuotationRequest().getDetailCount() - 1) {
                return;
            }
            String lsBrand = "";
            if (!JFXUtil.isObjectEqualTo(poController.POQuotationRequest().Detail(pnDetail).Brand().getDescription(), null, "")) {
                lsBrand = poController.POQuotationRequest().Detail(pnDetail).Brand().getDescription();
            } else {
                lsBrand = poController.POQuotationRequest().Detail(pnDetail).Inventory().Brand().getDescription();
            }
            String lsModel = "";
            if (!JFXUtil.isObjectEqualTo(poController.POQuotationRequest().Detail(pnDetail).Model().getDescription(), null, "")) {
                lsModel = poController.POQuotationRequest().Detail(pnDetail).Model().getDescription();
            } else {
                lsModel = poController.POQuotationRequest().Detail(pnDetail).Inventory().Model().getDescription();
            }
            tfBrand.setText(lsBrand);
            tfModel.setText(lsModel);
            tfBarcode.setText(poController.POQuotationRequest().Detail(pnDetail).Inventory().getBarCode());
            tfDescription.setText(poController.POQuotationRequest().Detail(pnDetail).getDescription());
            tfCost.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poController.POQuotationRequest().Detail(pnDetail).getUnitPrice(), true));
            tfQuantity.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poController.POQuotationRequest().Detail(pnDetail).getQuantity(), false));
            RequestItemInfo.show(poController.POQuotationRequest(), pnDetail, lblStockPosition, lblServed);
            JFXUtil.updateCaretPositions(apDetail);
        } catch (SQLException | GuanzonException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
            ShowMessageFX.Error(null, pxeModuleName, MiscUtil.getException(ex));
        }
    }

    public void loadRecordMaster() {
        try {
            JFXUtil.setStatusValue(lblStatus, POQuotationRequestStatus.class, pnEditMode == EditMode.UNKNOWN ? "-1" : poController.POQuotationRequest().Master().getTransactionStatus());
            RequestQuotationsView.showOverdue(poController.POQuotationRequest(), lblOverdue);

            // Transaction Date
            tfTransactionNo.setText(poController.POQuotationRequest().Master().getTransactionNo());
            String lsTransactionDate = CustomCommonUtil.formatDateToShortString(poController.POQuotationRequest().Master().getTransactionDate());
            dpTransactionDate.setValue(CustomCommonUtil.parseDateStringToLocalDate(lsTransactionDate, "yyyy-MM-dd"));

            String lsExpectedDate = CustomCommonUtil.formatDateToShortString(poController.POQuotationRequest().Master().getExpectedPurchaseDate());
            dpExpectedDate.setValue(JFXUtil.isObjectEqualTo(lsExpectedDate, "1900-01-01") ? null : CustomCommonUtil.parseDateStringToLocalDate(lsExpectedDate, "yyyy-MM-dd"));

            tfBranch.setText(poController.POQuotationRequest().Master().Branch().getBranchName());
            tfReferenceNo.setText(poController.POQuotationRequest().Master().getReferenceNo());
            tfDepartment.setText(poController.POQuotationRequest().Master().Department().getDescription());
            tfDestination.setText(poController.POQuotationRequest().Master().Destination().getBranchName());
            tfCategory.setText(poController.POQuotationRequest().Master().Category2().getDescription());
            tfInventoryType.setText(poController.POQuotationRequest().Master().InventoryType().getDescription());

            taRemarks.setText(poController.POQuotationRequest().Master().getRemarks());
            JFXUtil.updateCaretPositions(apMaster);
        } catch (SQLException | GuanzonException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
            ShowMessageFX.Error(null, pxeModuleName, MiscUtil.getException(ex));
        }
    }

    /**
     * Opens a transaction picked in cas-app's system monitor: loads the list
     * (as Retrieve does), selects the transaction's row and opens it as a click
     * on the row would. Runs after initialize()'s own setup.
     */
    public void retrieveBySystemMonitor(String fsTransNo) {
        Platform.runLater(() -> {
            retrievePOQuotationRequest();
            int lnIndex = -1;
            for (int lnCtr = 0; lnCtr < poController.POQuotationRequest().getPOQuotationRequestCount(); lnCtr++) {
                if (fsTransNo.equals(poController.POQuotationRequest().POQuotationRequestList(lnCtr).getTransactionNo())) {
                    lnIndex = lnCtr;
                    break;
                }
            }
            MonitorPick.whenListed(tblViewMainList, lnIndex, this::loadTableDetailFromMain,
                    () -> ShowMessageFX.Information(null, pxeModuleName, "Transaction " + fsTransNo
                            + " is not in this screen's list (it may have been processed already)."));
        });
    }

    public void loadTableDetailFromMain() {
        try {
            poJSON = new JSONObject();

            ModelPOQuotationRequest_Main selected = (ModelPOQuotationRequest_Main) tblViewMainList.getSelectionModel().getSelectedItem();
            if (selected != null) {
                int pnRowMain = Integer.parseInt(selected.getIndex01()) - 1;
                pnMain = pnRowMain;
                JFXUtil.disableAllHighlightByColor(tblViewMainList, "#A7C7E7", highlightedRowsMain);
                JFXUtil.highlightByKey(tblViewMainList, String.valueOf(pnRowMain + 1), "#A7C7E7", highlightedRowsMain);
                psTransactionNo = poController.POQuotationRequest().POQuotationRequestList(pnMain).getTransactionNo();
                poJSON = poController.POQuotationRequest().OpenTransaction(psTransactionNo);
                if ("error".equals((String) poJSON.get("result"))) {
                    ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                    return;
                } else {
                    poController.POQuotationRequest().loadPOQuotationRequestSupplierList();
                }
            }
            JFXUtil.clearTextFields(apSupplier);
            Platform.runLater(() -> {
                loadTableDetail.reload();
                String currentTitle = tabPane.getSelectionModel().getSelectedItem().getText();
                switch (currentTitle) {
                    case "Quotation Request Supplier":
                        loadTableSupplier.reload();
                        break;
                }
            });
        } catch (CloneNotSupportedException | SQLException | GuanzonException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
            ShowMessageFX.Error(null, pxeModuleName, MiscUtil.getException(ex));
        }
    }

    public int getDetailSupplierRow(int lnpn) {
        int result = 0;
        for (int lnCtr = 0; lnCtr < details_data.size(); lnCtr++) {
            if (details_data.get(lnCtr).getIndex07().equals(String.valueOf(lnpn))) {
                result = Integer.parseInt(details_data.get(lnCtr).getIndex01());
                result = result - 1;
                break;
            }
        }
        return result;
    }

    public void initLoadTable() {
        loadTableSupplier = new JFXUtil.ReloadableTableTask(
                tblViewSupplier,
                supplier_data,
                () -> {
                    Platform.runLater(() -> {
                        int lnCtr;
                        supplier_data.clear();
                        try {
                            if ((pnEditMode == EditMode.ADDNEW || pnEditMode == EditMode.UPDATE)
                                    && POQuotationRequestStatus.CONFIRMED.equals(poController.POQuotationRequest().Master().getTransactionStatus())) {
                                poController.POQuotationRequest().ReloadSupplier();
                            }
                            int lnRowCount = 0;
                            String lsCompany = "";
                            for (lnCtr = 0; lnCtr < poController.POQuotationRequest().getPOQuotationRequestSupplierCount(); lnCtr++) {
                                if (poController.POQuotationRequest().POQuotationRequestSupplierList(lnCtr).isReverse()) {
                                    lnRowCount += 1;
                                    if (poController.POQuotationRequest().POQuotationRequestSupplierList(lnCtr).Company().getCompanyName() != null) {
                                        lsCompany = poController.POQuotationRequest().POQuotationRequestSupplierList(lnCtr).Company().getCompanyName();
                                    }
                                    String lsSupplierStatus = poController.POQuotationRequest().POQuotationRequestSupplierList(lnCtr).isSent() ? "SENT" : "OPEN";
                                    supplier_data.add(
                                            new ModelPOQuotationRequestSupplier_Detail(String.valueOf(lnRowCount),
                                                    String.valueOf(poController.POQuotationRequest().POQuotationRequestSupplierList(lnCtr).Supplier().getCompanyName()),
                                                    String.valueOf(lsCompany),
                                                    String.valueOf(lsSupplierStatus),
                                                    "",
                                                    "",
                                                    String.valueOf(lnCtr)
                                            ));
                                }
                                lsCompany = "";
                            }
                            int lnTempRow = JFXUtil.getDetailRow(supplier_data, pnSupplier, 7); //this method is only used when Reverse is applied
                            if (lnTempRow < 0 || lnTempRow
                                    >= supplier_data.size()) {
                                if (!supplier_data.isEmpty()) {
                                    /* FOCUS ON FIRST ROW */
                                    JFXUtil.selectAndFocusRow(tblViewSupplier, 0);
                                    int lnRow = Integer.parseInt(supplier_data.get(0).getIndex07());
                                    pnSupplier = lnRow;
                                    loadRecordSupplier();
                                }
                            } else {
                                /* FOCUS ON THE ROW THAT pnRowDetail POINTS TO */
                                JFXUtil.selectAndFocusRow(tblViewSupplier, lnTempRow);
                                int lnRow = Integer.parseInt(supplier_data.get(tblViewSupplier.getSelectionModel().getSelectedIndex()).getIndex07());
                                pnSupplier = lnRow;
                                loadRecordSupplier();
                            }
                        } catch (SQLException | GuanzonException | CloneNotSupportedException ex) {
                            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
                            ShowMessageFX.Error(null, pxeModuleName, MiscUtil.getException(ex));
                        }
                    });
                });

        loadTableDetail = new JFXUtil.ReloadableTableTask(
                tblViewTransDetails,
                details_data,
                () -> {
                    pbEntered = false;
                    Platform.runLater(() -> {
                        int lnCtr;
                        details_data.clear();
                        try {
                            if ((pnEditMode == EditMode.ADDNEW || pnEditMode == EditMode.UPDATE)
                                    && !poController.POQuotationRequest().Master().getTransactionStatus().equals(POQuotationRequestStatus.CONFIRMED)) {
                                poController.POQuotationRequest().ReloadDetail();
                            }
                            String lsBarcode = "";
                            String lsDescription = "";
                            int lnRowCount = 0;
                            for (lnCtr = 0; lnCtr < poController.POQuotationRequest().getDetailCount(); lnCtr++) {
                                if (poController.POQuotationRequest().Detail(lnCtr).isReverse()
                                        && ((poController.POQuotationRequest().Detail(lnCtr).getDescription() != null && !"".equals(poController.POQuotationRequest().Detail(lnCtr).getDescription()))
                                        || (poController.POQuotationRequest().Detail(lnCtr).getStockId() != null && !"".equals(poController.POQuotationRequest().Detail(lnCtr).getStockId())))) {
                                    if (poController.POQuotationRequest().Detail(lnCtr).getStockId() != null) {
                                        lsBarcode = poController.POQuotationRequest().Detail(lnCtr).Inventory().getBarCode();
                                        lsDescription = poController.POQuotationRequest().Detail(lnCtr).getDescription();
                                    }
                                    lnRowCount += 1;
                                    double lnTotal = poController.POQuotationRequest().Detail(lnCtr).getQuantity() * poController.POQuotationRequest().Detail(lnCtr).getUnitPrice();
                                    details_data.add(
                                            new ModelPOQuotationRequest_Detail(
                                                    String.valueOf(lnRowCount),
                                                    String.valueOf(lsBarcode),
                                                    lsDescription,
                                                    String.valueOf(CustomCommonUtil.setIntegerValueToDecimalFormat(poController.POQuotationRequest().Detail(lnCtr).getUnitPrice(), true)),
                                                    String.valueOf(CustomCommonUtil.setIntegerValueToDecimalFormat(poController.POQuotationRequest().Detail(lnCtr).getQuantity(), false)),
                                                    CustomCommonUtil.setIntegerValueToDecimalFormat(String.valueOf(lnTotal), true), String.valueOf(lnCtr)
                                            ));
                                    lsBarcode = "";
                                    lsDescription = "";
                                }
                            }

                            int lnTempRow = JFXUtil.getDetailRow(details_data, pnDetail, 7); //this method is only used when Reverse is applied
                            if (lnTempRow < 0 || lnTempRow
                                    >= details_data.size()) {
                                if (!details_data.isEmpty()) {
                                    /* FOCUS ON FIRST ROW */
                                    JFXUtil.selectAndFocusRow(tblViewTransDetails, 0);
                                    int lnRow = Integer.parseInt(details_data.get(0).getIndex07());
                                    pnDetail = lnRow;
                                    loadRecordDetail();
                                }
                            } else {
                                /* FOCUS ON THE ROW THAT pnRowDetail POINTS TO */
                                JFXUtil.selectAndFocusRow(tblViewTransDetails, lnTempRow);
                                int lnRow = Integer.parseInt(details_data.get(tblViewTransDetails.getSelectionModel().getSelectedIndex()).getIndex07());
                                pnDetail = lnRow;
                                loadRecordDetail();
                            }
                            loadRecordMaster();
                        } catch (SQLException | GuanzonException | CloneNotSupportedException ex) {
                            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
                            ShowMessageFX.Error(null, pxeModuleName, MiscUtil.getException(ex));
                        }
                    });
                });

        loadTableMain = new JFXUtil.ReloadableTableTask(
                tblViewMainList,
                main_data,
                () -> {
                    Platform.runLater(() -> {
                        main_data.clear();
                        JFXUtil.disableAllHighlight(tblViewMainList, highlightedRowsMain);
                        if (poController.POQuotationRequest().getPOQuotationRequestCount() > 0) {
                            //pending
                            //retreiving using column index
                            for (int lnCtr = 0; lnCtr <= poController.POQuotationRequest().getPOQuotationRequestCount() - 1; lnCtr++) {
                                try {
                                    main_data.add(new ModelPOQuotationRequest_Main(String.valueOf(lnCtr + 1),
                                            String.valueOf(poController.POQuotationRequest().POQuotationRequestList(lnCtr).Branch().getBranchName()),
                                            String.valueOf(poController.POQuotationRequest().POQuotationRequestList(lnCtr).Department().getDescription()),
                                            String.valueOf(poController.POQuotationRequest().POQuotationRequestList(lnCtr).getTransactionDate()),
                                            String.valueOf(poController.POQuotationRequest().POQuotationRequestList(lnCtr).getTransactionNo())
                                    ));
                                } catch (GuanzonException | SQLException ex) {
                                    Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
                                    ShowMessageFX.Error(null, pxeModuleName, MiscUtil.getException(ex));
                                }

                                if (poController.POQuotationRequest().POQuotationRequestList(lnCtr).getTransactionStatus().equals(POQuotationRequestStatus.CONFIRMED)) {
                                    JFXUtil.highlightByKey(tblViewMainList, String.valueOf(lnCtr + 1), "#C1E1C1", highlightedRowsMain);
                                }
                            }
                        }

                        if (pnMain < 0 || pnMain
                                >= main_data.size()) {
                            if (!main_data.isEmpty()) {
                                /* FOCUS ON FIRST ROW */
                                JFXUtil.selectAndFocusRow(tblViewMainList, 0);
                                pnMain = tblViewMainList.getSelectionModel().getSelectedIndex();
                            }
                        } else {
                            /* FOCUS ON THE ROW THAT pnRowDetail POINTS TO */
                            JFXUtil.selectAndFocusRow(tblViewMainList, pnMain);
                        }
                        JFXUtil.loadTab(pgPagination, main_data.size(), ROWS_PER_PAGE, tblViewMainList, filteredData);
                    });
                });
    }

    public void initDatePickers() {
        JFXUtil.setDatePickerFormat("MM/dd/yyyy", dpTransactionDate, dpExpectedDate, dpSearchTransactionDate);
        JFXUtil.setActionListener(this::datepicker_Action, dpTransactionDate, dpExpectedDate, dpSearchTransactionDate);
    }

    public void initTextFields() {
        JFXUtil.setFocusListener(txtField_Focus, tfSearchBranch, tfSearchDepartment, tfSearchCategory);
        JFXUtil.setFocusListener(txtArea_Focus, taRemarks);
        JFXUtil.setFocusListener(txtMaster_Focus, tfTransactionNo, tfBranch, tfDepartment, tfDestination, tfReferenceNo, tfCategory,
                tfSupplier, tfTerm, tfCompany);
        JFXUtil.setFocusListener(txtDetail_Focus, tfBrand, tfModel, tfBarcode, tfDescription, tfCost, tfQuantity);
        JFXUtil.setKeyPressedListener(this::txtField_KeyPressed, apBrowse, apMaster, apDetail, apSupplier);
        JFXUtil.setCheckboxHoverCursor(apSupplier);
    }

    public void initTableOnClick() {
        tblViewSupplier.setOnMouseClicked(event -> {
            if (supplier_data.size() > 0) {
                if (event.getClickCount() == 1) {  // Detect single click (or use another condition for double click)
                    int lnRow = Integer.parseInt(supplier_data.get(tblViewSupplier.getSelectionModel().getSelectedIndex()).getIndex07());
                    pnSupplier = lnRow;
                    moveNextSupplier(false, false);
                }
            }
        });
        tblViewTransDetails.setOnMouseClicked(event -> {
            if (details_data.size() > 0) {
                if (event.getClickCount() == 1) {  // Detect single click (or use another condition for double click)
                    int lnRow = Integer.parseInt(details_data.get(tblViewTransDetails.getSelectionModel().getSelectedIndex()).getIndex07());
                    pnDetail = lnRow;
                    moveNext(false, false);
                }
            }
        });

        tblViewMainList.setOnMouseClicked(event -> {
            pnMain = tblViewMainList.getSelectionModel().getSelectedIndex();
            if (pnMain >= 0) {
                if (event.getClickCount() == 2) {
                    loadTableDetailFromMain();
                    pnEditMode = poController.POQuotationRequest().getEditMode();
                    initButton(pnEditMode);
                }
            }
        });

        JFXUtil.setKeyEventFilter(this::tableKeyEvents, tblViewTransDetails, tblViewSupplier);
        JFXUtil.adjustColumnForScrollbar(tblViewTransDetails, tblViewMainList, tblViewSupplier); // need to use computed-size in min-width of the column to work
        JFXUtil.applyRowHighlighting(tblViewMainList, item -> ((ModelPOQuotationRequest_Main) item).getIndex01(), highlightedRowsMain);
    }

    private void initButton(int fnValue) {
        boolean lbShow1 = (fnValue == EditMode.UPDATE);
        boolean lbShow3 = (fnValue == EditMode.READY);
        boolean lbShow4 = (fnValue == EditMode.UNKNOWN || fnValue == EditMode.READY);
        // Manage visibility and managed state of other buttons
        //Update 
        JFXUtil.setButtonsVisibility(lbShow1, btnSearch, btnSave, btnCancel);

        //Ready
        JFXUtil.setButtonsVisibility(lbShow3, btnUpdate, btnHistory, btnQuotations, btnApprove, btnDisapprove);

        //Unkown || Ready
        JFXUtil.setDisabled(!lbShow1, apMaster);
        JFXUtil.setDisabled(true, apSupplier);
        if (fnValue == EditMode.UPDATE) {
            if (poController.POQuotationRequest().Master().getTransactionStatus().equals(POQuotationRequestStatus.CONFIRMED)) {
                JFXUtil.setDisabled(false, apSupplier);
            }
        }

        JFXUtil.setDisabled(true, apDetail);
        JFXUtil.setButtonsVisibility(lbShow4, btnClose);
        JFXUtil.setButtonsVisibility((poController.POQuotationRequest().getPOQuotationRequestSupplierCount() > 0 && lbShow3), btnExport);
        //WI-0023 (D6): the suppliers of a confirmed request are marked as sent
        JFXUtil.setButtonsVisibility(poController.POQuotationRequest().getPOQuotationRequestSupplierCount() > 0 && lbShow3
                && POQuotationRequestStatus.CONFIRMED.equals(poController.POQuotationRequest().Master().getTransactionStatus()), btnMarkSent);
        JFXUtil.setButtonsVisibility(false, btnReturn); //WI-0022: a request is no longer returned (disapprove voids it)
        //WI-0022: approve / disapprove only a confirmation waiting for approval
        if (fnValue == EditMode.READY && !POQuotationRequestStatus.isPendingConfirmation(poController.POQuotationRequest().Master().getTransactionStatus())) {
            JFXUtil.setButtonsVisibility(false, btnApprove, btnDisapprove);
        }
        if (fnValue == EditMode.READY && POQuotationRequestStatus.isPendingConfirmation(poController.POQuotationRequest().Master().getTransactionStatus())) {
            JFXUtil.setButtonsVisibility(false, btnUpdate);
        }
        switch (poController.POQuotationRequest().Master().getTransactionStatus()) {
            case POQuotationRequestStatus.CONFIRMED:
                JFXUtil.setButtonsVisibility(false, btnApprove, btnDisapprove);
                if (fnValue == EditMode.UPDATE) {
                    JFXUtil.setDisabled(true, apMaster, apDetail);
                    JFXUtil.setDisabled(false, taRemarks, apSupplier);
                }
                break;
            case POQuotationRequestStatus.CANCELLED:
                JFXUtil.setButtonsVisibility(false, btnApprove, btnDisapprove, btnUpdate);
                JFXUtil.setButtonsVisibility(false, btnReturn);
                break;
        }
        //WI-0022: the loaded request's attachments (view only on this screen)
        poAttachments.refresh(false);
    }

    public void initSupplierGrid() {
        JFXUtil.setColumnCenter(tblRowNoSupplier);
        JFXUtil.setColumnLeft(tblCompany, tblSupplier, tblStatus);
        JFXUtil.setColumnsIndexAndDisableReordering(tblViewSupplier);

        tblViewSupplier.setItems(supplier_data);
    }

    public void initDetailsGrid() {
        JFXUtil.setColumnCenter(tblRowNoDetail, tblRowNoSupplier);
        JFXUtil.setColumnLeft(tblBarcodeDetail, tblDescriptionDetail, tblSupplier, tblStatus);
        JFXUtil.setColumnRight(tblCostDetail, tblQuantityDetail, tblTotalDetail);
        JFXUtil.setColumnsIndexAndDisableReordering(tblViewTransDetails);

        tblViewTransDetails.setItems(details_data);
        tblViewTransDetails.autosize();
    }

    public void initMainGrid() {
        JFXUtil.setColumnCenter(tblRowNo, tblDate, tblReferenceNo);
        JFXUtil.setColumnLeft(tblBranch, tblDepartment);
        JFXUtil.setColumnsIndexAndDisableReordering(tblViewMainList);

        filteredData = new FilteredList<>(main_data, b -> true);
        tblViewMainList.setItems(filteredData);
    }

    private void tableKeyEvents(KeyEvent event) {
        TableView<?> currentTable = (TableView<?>) event.getSource();
        TablePosition<?, ?> focusedCell = currentTable.getFocusModel().getFocusedCell();
        if (focusedCell == null) {
            return;
        }
        boolean moveDown = event.getCode() == KeyCode.TAB || event.getCode() == KeyCode.DOWN;
        boolean moveUp = event.getCode() == KeyCode.UP;
        int newIndex = 0;

        if (moveDown || moveUp) {
            switch (currentTable.getId()) {
                case "tblViewTransDetails":
                    if (details_data.isEmpty()) {
                        return;
                    }
                    newIndex = moveDown ? Integer.parseInt(details_data.get(JFXUtil.moveToNextRow(currentTable)).getIndex07())
                            : Integer.parseInt(details_data.get(JFXUtil.moveToPreviousRow(currentTable)).getIndex07());
                    pnDetail = newIndex;
                    loadRecordDetail();
                    break;
                case "tblViewSupplier":
                    if (supplier_data.isEmpty()) {
                        return;
                    }
                    newIndex = moveDown ? Integer.parseInt(supplier_data.get(JFXUtil.moveToNextRow(currentTable)).getIndex07())
                            : Integer.parseInt(supplier_data.get(JFXUtil.moveToPreviousRow(currentTable)).getIndex07());
                    pnSupplier = newIndex;
                    loadRecordSupplier();
                    break;
            }
            event.consume();
        }
    }

    public void clearTextFields() {
        JFXUtil.setValueToNull(previousSearchedTextField, lastFocusedTextField);
        JFXUtil.clearTextFields(apMaster, apDetail, apBrowse, apSupplier);
        lblStockPosition.setText("");
        lblServed.setText("");
    }

    // =====================================================================
    // cas-app: Close button and tab closing
    // =====================================================================
    /** What the Close button does (cas-app: remove the tab); default: close the window. */
    private Runnable poOnClose;

    @Override
    public void setOnClose(Runnable foOnClose) {
        poOnClose = foOnClose;
    }

    /** Closes this screen (integsys: unloadForm). */
    private void closeScreen() {
        if (poOnClose != null) {
            poOnClose.run();
        } else if (apMainAnchor.getScene() != null && apMainAnchor.getScene().getWindow() != null) {
            ((javafx.stage.Stage) apMainAnchor.getScene().getWindow()).close();
        }
    }

    /** cas-app asks before closing this screen's tab while a record is new or being edited. */
    @Override
    public boolean hasUnsavedChanges() {
        return pnEditMode == EditMode.ADDNEW || pnEditMode == EditMode.UPDATE;
    }

    /**
     * cas-app conventions (same as cas-po's PO screens): search fields show a
     * magnifier; Enter searches what was typed (F3 always searches); Enter in
     * Remarks moves on, Ctrl+Enter starts a new line; keyboard shortcuts.
     */
    private void initScreenConventions() {
        SearchFields.mark(tfCompany, tfSearchBranch, tfSearchCategory, tfSearchDepartment, tfSearchReferenceNo, tfSupplier, tfTerm);
        EnterSearch.on(tfCompany, tfSearchBranch, tfSearchCategory, tfSearchDepartment, tfSearchReferenceNo, tfSupplier, tfTerm);
        ScreenShortcuts.tabOutOf(taRemarks);
        ScreenShortcuts.on(apMainAnchor)
                .add(btnUpdate, "Shortcut+E")
                .add(btnSave, "Shortcut+S")
                .add(btnCancel, "ESCAPE")
                .add(btnRetrieve, "Shortcut+R")
                .add(btnApprove, "F10");
    }
}
