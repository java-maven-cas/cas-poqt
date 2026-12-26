/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package ph.com.guanzongroup.cas.poqt.ui;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenSignals;
import java.util.List;
import ph.com.guanzongroup.cas.poqt.controller.QuotationSuggestions;
import ph.com.guanzongroup.cas.poqt.ui.utility.AutoSuggest;
import ph.com.guanzongroup.cas.poqt.ui.utility.SuggestPick;
import ph.com.guanzongroup.cas.poqt.utility.Suggestion;
import ph.com.guanzongroup.cas.poqt.ui.utility.EnterSearch;
import ph.com.guanzongroup.cas.poqt.ui.utility.ScreenShortcuts;
import ph.com.guanzongroup.cas.poqt.ui.utility.TableKeys;
import ph.com.guanzongroup.cas.poqt.ui.utility.SearchFields;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenFooter;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenAccess;

import ph.com.guanzongroup.appdriver.agent.screen.ScreenInterface;
import ph.com.guanzongroup.cas.poqt.ui.utility.CustomCommonUtil;
import ph.com.guanzongroup.cas.poqt.ui.utility.JFXUtil;
import java.net.URL;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ResourceBundle;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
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
import ph.com.guanzongroup.appdriver.agent.ShowMessageFX;
import ph.com.guanzongroup.appdriver.base.CommonUtils;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.base.SQLUtil;
import ph.com.guanzongroup.appdriver.constant.EditMode;
import org.json.simple.parser.ParseException;
import java.text.SimpleDateFormat;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicReference;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import ph.com.guanzongroup.appdriver.agent.ShowDialogFX;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.constant.UserRight;
import org.json.simple.JSONObject;
import ph.com.guanzongroup.cas.poqt.services.QuotationControllers;
import ph.com.guanzongroup.cas.poqt.status.POQuotationRequestStatus;
import ph.com.guanzongroup.cas.poqt.ui.model.ModelPOQuotationRequest_Detail;

/**
 *
 * @author Team 2
 */
public class POQuotationRequest_EntryController implements Initializable, ScreenInterface {

    private GRiderCAS oApp;
    private JSONObject poJSON;
    int pnDetail = 0;
    boolean lsIsSaved = false;
    private String pxeModuleName = JFXUtil.getFormattedClassTitle(this.getClass());
    static QuotationControllers poController;
    public int pnEditMode;
    private boolean pbKeyPressed = false;

    private String psIndustryId = "";
    private String psCompanyId = "";
    private String psCategoryId = "";

    private ObservableList<ModelPOQuotationRequest_Detail> details_data = FXCollections.observableArrayList();

    AtomicReference<Object> lastFocusedTextField = new AtomicReference<>();
    AtomicReference<Object> previousSearchedTextField = new AtomicReference<>();
    private boolean pbEntered = false;

    JFXUtil.ReloadableTableTask loadTableDetail;

    @FXML
    private AnchorPane apMainAnchor, apBrowse, apButton, apTransactionInfo, apMaster, apDetail;
    @FXML
    private Label lblStockPosition; //WI-0022: the item's stock position and served quantity
    @FXML
    private Label lblSource, lblStatus;
    @FXML
    private HBox hbButtons, hboxid;
    @FXML
    private Button btnBrowse, btnNew, btnUpdate, btnSearch, btnSave, btnCancel, btnVoid, btnHistory, btnClose;
    @FXML
    private TextField tfTransactionNo, tfReferenceNo, tfDepartment, tfDestination, tfCategory, tfBrand, tfModel, tfBarcode, tfDescription, tfCost, tfQuantity;
    @FXML
    private TextField tfInventoryType; //WI-0022 (IR-FR-002)
    @FXML
    private DatePicker dpTransactionDate, dpExpectedDate;
    @FXML
    private TextArea taRemarks;
    @FXML
    private CheckBox cbReverse;
    @FXML
    private TableView tblViewTransDetails;
    @FXML
    private TableColumn tblRowNoDetail, tblBarcodeDetail, tblDescriptionDetail, tblCostDetail, tblQuantityDetail, tblTotalDetail;
    @FXML
    private TableView tblAttachments; //WI-0022 (IR-SF-017): the Attachments tab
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
    private Button btnAddAttachment, btnRemoveAttachment, btnDownloadAttachment, btnArrowLeft, btnArrowRight;

    private RequestAttachmentsPane poAttachments;

    @Override
    public void initialize(URL url, ResourceBundle rb) {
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
        initDetailsGrid();
        initTableOnClick();
        //WI-0022 (IR-BR-029): files added / removed only while an open request is edited
        poAttachments = new RequestAttachmentsPane(pxeModuleName, () -> poController.POQuotationRequest(),
                tblAttachments, tblRowNoAttachment, tblFileNameAttachment, tfAttachmentNo, cmbAttachmentType,
                stackPane1, imageView, btnAddAttachment, btnRemoveAttachment, btnDownloadAttachment,
                btnArrowLeft, btnArrowRight);
        clearTextFields();
        pnEditMode = poController.POQuotationRequest().getEditMode();
        initButton(pnEditMode);
        //user access: hide the buttons of the actions this user may not use
        ScreenAccess.of(oApp, this)
                .action("NEW", btnNew)
                .action("UPDATE", btnUpdate)
                .action("VOID", btnVoid)
                .action("ATTACH", btnAddAttachment, btnRemoveAttachment) //WI-0022
                .apply();

        Platform.runLater(() -> {
            poController.POQuotationRequest().Master().setIndustryId(psIndustryId);
//            poController.POQuotationRequest().Master().setCompanyId(psCompanyId);
            poController.POQuotationRequest().Master().setCategoryCode(psCategoryId);
            poController.POQuotationRequest().setIndustryId(psIndustryId);
            poController.POQuotationRequest().setCompanyId(psCompanyId);
            poController.POQuotationRequest().setCategoryId(psCategoryId);
            poController.POQuotationRequest().setWithUI(true);
            loadRecordSearch();

            btnNew.fire();
        });
        JFXUtil.initKeyClickObject(apMainAnchor, lastFocusedTextField, previousSearchedTextField); // for btnSearch Reference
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
                    if (poController.POQuotationRequest().Detail(pnDetail).getEditMode() == EditMode.ADDNEW) {
                        if (!checkedBox.isSelected()) {
                            poController.POQuotationRequest().Detail().remove(pnDetail);
                        }
                    } else {
                        poController.POQuotationRequest().Detail(pnDetail).isReverse(checkedBox.isSelected());
                    }

                    loadTableDetail.reload();
                    break;
            }
        }
    }

    @FXML
    private void cmdButton_Click(ActionEvent event) {
        poJSON = new JSONObject();

        try {
            Object source = event.getSource();
            if (source instanceof Button) {
                Button clickedButton = (Button) source;
                String lsButton = clickedButton.getId();
                switch (lsButton) {
                    case "btnBrowse":
                        poController.POQuotationRequest().setTransactionStatus(POQuotationRequestStatus.OPEN);
                        poJSON = poController.POQuotationRequest().searchTransaction();
                        if ("error".equalsIgnoreCase((String) poJSON.get("result"))) {
                            ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                            tfTransactionNo.requestFocus();
                            return;
                        }
                        pnEditMode = poController.POQuotationRequest().getEditMode();
                        break;
                    case "btnClose":
                        if (ShowMessageFX.OkayCancel(null, "Close Tab", "Are you sure you want to close this Tab?") == true) {
                            closeScreen();
                        } else {
                            return;
                        }
                        break;
                    case "btnNew":
                        //Clear data
                        poController.POQuotationRequest().resetMaster();
                        poController.POQuotationRequest().Detail().clear();
                        clearTextFields();

                        poJSON = poController.POQuotationRequest().NewTransaction();
                        if ("error".equals((String) poJSON.get("result"))) {
                            ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                            return;
                        }
                        poController.POQuotationRequest().initFields();
                        pnEditMode = poController.POQuotationRequest().getEditMode();
                        break;
                    case "btnUpdate":
                        poJSON = poController.POQuotationRequest().OpenTransaction(poController.POQuotationRequest().Master().getTransactionNo());
                        poJSON = poController.POQuotationRequest().UpdateTransaction();
                        if ("error".equals((String) poJSON.get("result"))) {
                            ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                            return;
                        }
                        pnEditMode = poController.POQuotationRequest().getEditMode();
                        break;
                    case "btnSearch":
                        JFXUtil.initiateBtnSearch(pxeModuleName, lastFocusedTextField, previousSearchedTextField, apMaster, apDetail);
                        break;
                    case "btnCancel":
                        if (ShowMessageFX.OkayCancel(null, pxeModuleName, "Do you want to disregard changes?") == true) {
                            //Clear data
                            poController.POQuotationRequest().resetMaster();
                            poController.POQuotationRequest().Detail().clear();
                            clearTextFields();

                            poController.POQuotationRequest().Master().setIndustryId(psIndustryId);
                            poController.POQuotationRequest().setCompanyId(psCompanyId);
                            poController.POQuotationRequest().Master().setCategoryCode(psCategoryId);
//                            poController.POQuotationRequest().initFields();
                            pnEditMode = EditMode.UNKNOWN;

                            break;
                        } else {
                            return;
                        }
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
                    case "btnSave":
                        //Validator
                        poJSON = new JSONObject();
                        if (ShowMessageFX.YesNo(null, pxeModuleName, "Are you sure you want to save the transaction?") == true) {
                            poJSON = ScreenSignals.changed(poController.POQuotationRequest().SaveTransaction());
                            if (!"success".equals((String) poJSON.get("result"))) {
                                ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                poController.POQuotationRequest().AddDetail();
                                return;
                            } else {
                                ShowMessageFX.Information(null, pxeModuleName, (String) poJSON.get("message"));
                                // Confirmation Prompt
                                JSONObject loJSON = poController.POQuotationRequest().OpenTransaction(poController.POQuotationRequest().Master().getTransactionNo());
                                if ("success".equals(loJSON.get("result"))) {
                                    if (poController.POQuotationRequest().Master().getTransactionStatus().equals(POQuotationRequestStatus.OPEN)) {
                                        if (ShowMessageFX.YesNo(null, pxeModuleName, "Do you want to confirm this transaction?")) {
                                            loJSON = ScreenSignals.changed(poController.POQuotationRequest().ConfirmTransaction(""));
                                            if ("success".equals((String) loJSON.get("result"))) {
                                                ShowMessageFX.Information((String) loJSON.get("message"), pxeModuleName, null);
                                            } else {
                                                ShowMessageFX.Information((String) loJSON.get("message"), pxeModuleName, null);
                                            }
                                        }
                                    }
                                }
                                btnNew.fire();
                            }
                        } else {
                            return;
                        }
                        break;

                    case "btnVoid":
                        poJSON = new JSONObject();
                        if (ShowMessageFX.YesNo(null, pxeModuleName, "Are you sure you want to void transaction?") == true) {
                            if (POQuotationRequestStatus.CONFIRMED.equals(poController.POQuotationRequest().Master().getTransactionStatus())) {
                                poJSON = ScreenSignals.changed(poController.POQuotationRequest().CancelTransaction(""));
                            } else {
                                poJSON = ScreenSignals.changed(poController.POQuotationRequest().VoidTransaction(""));
                            }
                            if ("error".equals((String) poJSON.get("result"))) {
                                ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                return;
                            } else {
                                ShowMessageFX.Information(null, pxeModuleName, (String) poJSON.get("message"));
                            }

                            btnNew.fire();
                        } else {
                            return;
                        }
                        break;
                    default:
                        ShowMessageFX.Warning(null, pxeModuleName, "Button with name " + lsButton + " not registered.");
                        break;
                }

                if (lsButton.equals("btnPrint")) { //|| lsButton.equals("btnCancel")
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

    /**
     * WI-0022 (IR-FR-002): picks the inventory type. Items of another type
     * cannot stay, so a change removes the stock items, after asking.
     *
     * @return false when nothing was picked or the user kept the old type
     */
    private boolean searchInventoryType(String fsValue) {
        try {
            String lsOld = poController.POQuotationRequest().Master().getInventoryTypeId();
            poJSON = poController.POQuotationRequest().SearchInventoryType(fsValue, false);
            if (!JFXUtil.isJSONSuccess(poJSON)) {
                ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                return false;
            }
            String lsNew = poController.POQuotationRequest().Master().getInventoryTypeId();
            if (!lsNew.equals(lsOld) && lsOld != null && !lsOld.isEmpty()
                    && poController.POQuotationRequest().getDetailCount() > 0
                    && poController.POQuotationRequest().checkExistStockInventory()) {
                if (!ShowMessageFX.YesNo(null, pxeModuleName,
                        "Are you sure you want to change the inventory type?\nPlease note that doing so will delete all transaction details.\n\nDo you wish to proceed?")) {
                    poController.POQuotationRequest().Master().setInventoryTypeId(lsOld);
                    return false;
                }
                poController.POQuotationRequest().removeWithInvDetails();
                loadTableDetail.reload();
            }
            return true;
        } catch (SQLException | GuanzonException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
            ShowMessageFX.Error(null, pxeModuleName, MiscUtil.getException(ex));
            return false;
        }
    }
    public void loadRecordMaster() {
        try {
            boolean lbShow = (JFXUtil.isObjectEqualTo(pnEditMode, EditMode.UPDATE, EditMode.ADDNEW));
            JFXUtil.setDisabled(!lbShow, dpTransactionDate);

            JFXUtil.setStatusValue(lblStatus, POQuotationRequestStatus.class, pnEditMode == EditMode.UNKNOWN ? "-1" : poController.POQuotationRequest().Master().getTransactionStatus());

            // Transaction Date
            tfTransactionNo.setText(poController.POQuotationRequest().Master().getTransactionNo());
            String lsTransactionDate = CustomCommonUtil.formatDateToShortString(poController.POQuotationRequest().Master().getTransactionDate());
            dpTransactionDate.setValue(CustomCommonUtil.parseDateStringToLocalDate(lsTransactionDate, "yyyy-MM-dd"));

            String lsExpectedDate = CustomCommonUtil.formatDateToShortString(poController.POQuotationRequest().Master().getExpectedPurchaseDate());
            dpExpectedDate.setValue(JFXUtil.isObjectEqualTo(lsExpectedDate, "1900-01-01") ? null : CustomCommonUtil.parseDateStringToLocalDate(lsExpectedDate, "yyyy-MM-dd"));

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

    public void loadRecordDetail() {
        try {
            boolean lbShow = (poController.POQuotationRequest().Detail(pnDetail).getEditMode() == EditMode.UPDATE);
            JFXUtil.setDisabled(lbShow, tfBrand, tfModel, tfBarcode, tfDescription);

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
            RequestItemInfo.show(poController.POQuotationRequest(), pnDetail, lblStockPosition, null);

            cbReverse.setSelected(poController.POQuotationRequest().Detail(pnDetail).isReverse());
            JFXUtil.updateCaretPositions(apDetail);
        } catch (SQLException | GuanzonException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
            ShowMessageFX.Error(null, pxeModuleName, MiscUtil.getException(ex));
        }
    }

    private void tableKeyEvents(KeyEvent event) {
        //only the row keys belong to the table; the others (Ctrl+O, Ctrl+E, Ctrl+S, Esc) go on to the
        //screen shortcuts (user test 2026-12-23, GN-18: they did nothing after a click in the table)
        if (!TableKeys.isRowMove(event.getCode())) {
            return;
        }
        if (details_data.size() > 0) {
            TableView currentTable = (TableView) event.getSource();
            TablePosition focusedCell = currentTable.getFocusModel().getFocusedCell();
            int lnRow = 0;
            if (focusedCell != null) {
                switch (event.getCode()) {
                    case TAB:
                    case DOWN:
                        lnRow = Integer.parseInt(details_data.get(JFXUtil.moveToNextRow(currentTable)).getIndex07());
                        pnDetail = lnRow;
                        break;
                    case UP:
                        lnRow = Integer.parseInt(details_data.get(JFXUtil.moveToPreviousRow(currentTable)).getIndex07());
                        pnDetail = lnRow;
                        break;

                    default:
                        break;
                }
                loadRecordDetail();
                event.consume();
            }
        }
    }

    public void initTableOnClick() {
        tblViewTransDetails.setOnMouseClicked(event -> {
            if (details_data.size() > 0) {
                if (event.getClickCount() == 1) {  // Detect single click (or use another condition for double click)
                    int lnRow = Integer.parseInt(details_data.get(tblViewTransDetails.getSelectionModel().getSelectedIndex()).getIndex07());
                    pnDetail = lnRow;
                    moveNext(false, false);
                }
            }
        });

        tblViewTransDetails.addEventFilter(KeyEvent.KEY_PRESSED, this::tableKeyEvents);
        JFXUtil.adjustColumnForScrollbar(tblViewTransDetails); // need to use computed-size in min-width of the column to work
    }

    public void initLoadTable() {
        loadTableDetail = new JFXUtil.ReloadableTableTask(
                tblViewTransDetails,
                details_data,
                () -> {
                    pbEntered = false;
                    Platform.runLater(() -> {
                        int lnCtr;
                        details_data.clear();
                        try {
                            if (pnEditMode == EditMode.ADDNEW || pnEditMode == EditMode.UPDATE) {
                                poController.POQuotationRequest().ReloadDetail();
                            }
                            String lsBarcode = "";
                            String lsDescription = "";
                            int lnRowCount = 0;
                            for (lnCtr = 0; lnCtr < poController.POQuotationRequest().getDetailCount(); lnCtr++) {
                                if (poController.POQuotationRequest().Detail(lnCtr).isReverse()) {
                                    if (poController.POQuotationRequest().Detail(lnCtr).getStockId() != null) {
                                        lsBarcode = poController.POQuotationRequest().Detail(lnCtr).Inventory().getBarCode();
                                        lsDescription = poController.POQuotationRequest().Detail(lnCtr).getDescription();
                                    }
                                    lnRowCount += 1;
                                    double lnTotal = poController.POQuotationRequest().Detail(lnCtr).getQuantity() * poController.POQuotationRequest().Detail(lnCtr).getUnitPrice(); //Inventory().getCost()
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
                            int lnTempRow = JFXUtil.getDetailRow(details_data, pnDetail, 7); //this method is used only when Reverse is applied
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
    }
    ChangeListener<Boolean> txtArea_Focus = JFXUtil.FocusListener(TextArea.class,
            (lsID, lsValue) -> {
                /*Lost Focus*/
                lsValue = lsValue.trim();
                switch (lsID) {
                    case "taRemarks"://Remarks
                        poJSON = poController.POQuotationRequest().Master().setRemarks(lsValue);
                        if ("error".equals((String) poJSON.get("result"))) {
                            ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                            return;
                        }
                        break;
                }
                loadRecordMaster();
            });

//    public int checkSimilar(String lsValue) {
//        int lnCtr = 0;
//        int lnResult = 0;
//        for (lnCtr = 0; lnCtr < poController.POQuotationRequest().getDetailCount(); lnCtr++) {
//            if (poController.POQuotationRequest().Detail(pnDetail).getDescription().equals(lsValue)) {
//                lnResult = lnCtr;
//            }
//        }
//        JFXUtil.selectAndFocusRow(tblViewTransDetails, checkSimilar(poController.POQuotationRequest().Detail(pnDetail).getDescription()));
//        return lnResult;
//    }
    ChangeListener<Boolean> txtDetail_Focus = JFXUtil.FocusListener(TextField.class,
            (lsID, lsValue) -> {
                /*Lost Focus*/
                switch (lsID) {
                    case "tfBrand":
                        //if value is blank then reset
                        if (lsValue.equals("")) {
                            poController.POQuotationRequest().Detail(pnDetail).setBrandId("");
                        }
                        break;
                    case "tfModel":
                        //if value is blank then reset
                        if (lsValue.equals("")) {
                            poController.POQuotationRequest().Detail(pnDetail).setModelId("");
                        }
                        break;
                    case "tfBarcode":
                        //if value is blank then reset
                        if (lsValue.equals("")) {
                            poJSON = poController.POQuotationRequest().Detail(pnDetail).setStockId("");
                        }
                        break;
                    case "tfDescription":
                        //if value is blank then reset
                        if (lsValue.equals("")) {
                            poJSON = poController.POQuotationRequest().Detail(pnDetail).setStockId("");
                            poJSON = poController.POQuotationRequest().Detail(pnDetail).setDescription("");
                        } else {
                            if (!lsValue.equals(poController.POQuotationRequest().Detail(pnDetail).getDescription())) {
                                try {
                                    poJSON = poController.POQuotationRequest().SearchInventory(lsValue, false, pnDetail);
                                    if ("error".equals(poJSON.get("result"))) {
                                        int lnTempRow = JFXUtil.getDetailTempRow(details_data, Integer.parseInt(String.valueOf(poJSON.get("row"))) + 1, 7);
                                        pnDetail = lnTempRow;
                                        ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                    } else {
                                        int lnReturned = Integer.parseInt(String.valueOf(poJSON.get("row")));
                                        JFXUtil.runWithDelay(0.80, () -> {
                                            pnDetail = lnReturned;
                                            loadTableDetail.reload();
                                        });
                                        if (!JFXUtil.isObjectEqualTo(poController.POQuotationRequest().Detail(pnDetail).getDescription(), null, "")) {
                                            JFXUtil.textFieldMoveNext(tfQuantity);
                                        }
                                    }
                                } catch (GuanzonException | SQLException ex) {
                                    Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
                                    ShowMessageFX.Error(null, pxeModuleName, MiscUtil.getException(ex));
                                }
                            }
                        }
                        break;
                    case "tfQuantity":
                        lsValue = JFXUtil.removeComma(lsValue);
                        poJSON = poController.POQuotationRequest().Detail(pnDetail).setQuantity(Double.valueOf(lsValue));
                        if (!JFXUtil.isJSONSuccess(poJSON)) {
                            ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                            return;
                        }
                        if (pbEntered) {
                            moveNext(false, true);
                            pbEntered = false;
                        }
                        break;
                }
                JFXUtil.runWithDelay(0.50, () -> {
                    loadTableDetail.reload();
                });
            });
    ChangeListener<Boolean> txtMaster_Focus = JFXUtil.FocusListener(TextField.class,
            (lsID, lsValue) -> {
                /*Lost Focus*/
                switch (lsID) {
                    case "tfReferenceNo":
                        poJSON = poController.POQuotationRequest().Master().setReferenceNo(lsValue);
                        if (!JFXUtil.isJSONSuccess(poJSON)) {
                            ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                        }
                        break;
                    case "tfInventoryType":
                        if (lsValue.isEmpty()) {
                            poJSON = poController.POQuotationRequest().Master().setInventoryTypeId("");
                        }
                        break;
                    case "tfDepartment":
                        if (lsValue.isEmpty()) {
                            poJSON = poController.POQuotationRequest().Master().setDepartmentId("");
                        }
                        break;
                    case "tfDestination":
                        if (lsValue.isEmpty()) {
                            poJSON = poController.POQuotationRequest().Master().setDestination("");
                        }
                        break;
                    case "tfCategory":
                        if (lsValue.isEmpty()) {
                            if (pnEditMode == EditMode.ADDNEW || pnEditMode == EditMode.UPDATE) {
                                if (poController.POQuotationRequest().Master().getCategoryLevel2() != null && !"".equals(poController.POQuotationRequest().Master().getCategoryLevel2())) {
                                    if (poController.POQuotationRequest().getDetailCount() > 0) {
                                        if (poController.POQuotationRequest().checkExistStockInventory()) {
                                            if (!pbKeyPressed) {
                                                if (ShowMessageFX.YesNo(null, pxeModuleName,
                                                        "Are you sure you want to change the category?\nPlease note that doing so will delete all transaction details.\n\nDo you wish to proceed?") == true) {
                                                    poController.POQuotationRequest().removeWithInvDetails();
                                                    loadTableDetail.reload();
                                                } else {
                                                    loadRecordMaster();
                                                    return;
                                                }
                                            } else {
                                                loadRecordMaster();
                                                return;
                                            }
                                        }
                                    }
                                }
                            }

                            poJSON = poController.POQuotationRequest().Master().setCategoryLevel2("");
                        }
                        break;
                }
                loadRecordMaster();
            });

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
                {poController.POQuotationRequest().Detail(pnDetail).Inventory().getBarCode(), tfBarcode},}, tfQuantity); // default
            if (!JFXUtil.isObjectEqualTo(poController.POQuotationRequest().Detail(pnDetail).getDescription(), null, "")) {
                tfQuantity.requestFocus();
            }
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
                    if (tfQuantity.isFocused()) {
                        pbEntered = true;
                    }
                    CommonUtils.SetNextFocus(txtField);
                    event.consume();
                    break;
                case UP:
                    switch (lsID) {
                        case "tfBrand":
                        case "tfBarcode":
                        case "tfDescription":
                        case "tfQuantity":
                            moveNext(true, true);
                            event.consume();
                            break;
                    }
                    break;
                case DOWN:
                    switch (lsID) {
                        case "tfBrand":
                        case "tfBarcode":
                        case "tfDescription":
                        case "tfQuantity":
                            moveNext(false, true);
                            event.consume();
                            break;
                        default:
                            break;
                    }
                    break;
                case F3:
                    switch (lsID) {
                        case "tfDestination":
                            poJSON = poController.POQuotationRequest().SearchDestination(lsValue, false);
                            if ("error".equals(poJSON.get("result"))) {
                                ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                txtField.setText("");
                                break;
                            } else {
                                JFXUtil.textFieldMoveNext(tfDepartment);
                            }
                            loadRecordMaster();
                            return;
                        case "tfDepartment":
                            poJSON = poController.POQuotationRequest().SearchDepartment(lsValue, false, false);
                            if ("error".equals(poJSON.get("result"))) {
                                ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                txtField.setText("");
                                break;
                            } else {
                                JFXUtil.textFieldMoveNext(tfCategory);
                            }
                            loadRecordMaster();
                            return;
                        case "tfCategory":
                            if (pnEditMode == EditMode.ADDNEW || pnEditMode == EditMode.UPDATE) {
                                if (poController.POQuotationRequest().Master().getCategoryLevel2() != null && !"".equals(poController.POQuotationRequest().Master().getCategoryLevel2())) {
                                    if (poController.POQuotationRequest().getDetailCount() > 0) {
                                        if (poController.POQuotationRequest().checkExistStockInventory()) {
                                            pbKeyPressed = true;
                                            if (ShowMessageFX.YesNo(null, pxeModuleName,
                                                    "Are you sure you want to change the category?\nPlease note that doing so will delete all transaction details.\n\nDo you wish to proceed?") == true) {
                                                poController.POQuotationRequest().removeWithInvDetails();
                                                loadTableDetail.reload();
                                            } else {
                                                return;
                                            }
                                            pbKeyPressed = false;
                                        }
                                    }
                                }
                            }

                            poJSON = poController.POQuotationRequest().SearchCategory(lsValue, false, false);
                            if ("error".equals(poJSON.get("result"))) {
                                ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                txtField.setText("");
                                break;
                            } else {
                                JFXUtil.textFieldMoveNext(dpExpectedDate);
                            }
                            loadRecordMaster();
                            return;
                        case "tfInventoryType": //WI-0022 (IR-FR-002)
                            if (searchInventoryType(lsValue)) {
                                JFXUtil.textFieldMoveNext(tfCategory);
                            } else {
                                txtField.setText("");
                            }
                            loadRecordMaster();
                            return;
                        case "tfBrand":
                            poJSON = poController.POQuotationRequest().SearchBrand(lsValue, false, pnDetail);
                            if ("error".equals(poJSON.get("result"))) {
                                ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                txtField.setText("");
                                break;
                            } else {
                                loadTableDetail.reload();
                                JFXUtil.textFieldMoveNext(tfModel);
                            }
                            loadRecordMaster();
                            return;
                        case "tfModel":
                            poJSON = poController.POQuotationRequest().SearchModel(lsValue, false, pnDetail);
                            if ("error".equals(poJSON.get("result"))) {
                                ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                txtField.setText("");
                                break;
                            } else {
                                loadTableDetail.reload();
                                JFXUtil.textFieldMoveNext(tfBarcode);
                            }
                            return;
                        case "tfBarcode":
                            poJSON = poController.POQuotationRequest().SearchInventory(lsValue, true, pnDetail);
                            if ("error".equals(poJSON.get("result"))) {
                                txtField.setText("");
                                int lnReturned = Integer.parseInt(String.valueOf(poJSON.get("row"))) + 1;
                                JFXUtil.runWithDelay(0.70, () -> {
                                    int lnTempRow = JFXUtil.getDetailTempRow(details_data, lnReturned, 7);
                                    pnDetail = lnTempRow;
                                    loadTableDetail.reload();
                                });
                                ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                break;
                            } else {
                                int lnReturned = Integer.parseInt(String.valueOf(poJSON.get("row")));
                                JFXUtil.runWithDelay(0.80, () -> {
//                                    int lnTempRow = JFXUtil.getDetailTempRow(details_data, lnReturned, 7);
                                    pnDetail = lnReturned;
                                    loadTableDetail.reload();
                                });
                                loadTableDetail.reload();
                                if (!JFXUtil.isObjectEqualTo(poController.POQuotationRequest().Detail(pnDetail).getDescription(), null, "")) {
                                    JFXUtil.textFieldMoveNext(tfQuantity);
                                }
                            }
                            break;
                        case "tfDescription":
                            poJSON = poController.POQuotationRequest().SearchInventory(lsValue, false, pnDetail);
                            if ("error".equals(poJSON.get("result"))) {
                                txtField.setText("");
                                int lnReturned = Integer.parseInt(String.valueOf(poJSON.get("row"))) + 1;
                                JFXUtil.runWithDelay(0.70, () -> {
                                    int lnTempRow = JFXUtil.getDetailTempRow(details_data, lnReturned, 7);
                                    pnDetail = lnTempRow;
                                    loadTableDetail.reload();
                                });
                                ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                break;
                            } else {
                                int lnReturned = Integer.parseInt(String.valueOf(poJSON.get("row")));
                                JFXUtil.runWithDelay(0.80, () -> {
//                                    int lnTempRow = JFXUtil.getDetailTempRow(details_data, lnReturned, 7);
                                    pnDetail = lnReturned;
                                    loadTableDetail.reload();
                                });
                                loadTableDetail.reload();
                                if (!JFXUtil.isObjectEqualTo(poController.POQuotationRequest().Detail(pnDetail).getDescription(), null, "")) {
                                    JFXUtil.textFieldMoveNext(tfQuantity);
                                }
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

        try {
            Object source = event.getSource();
            if (source instanceof DatePicker) {
                DatePicker datePicker = (DatePicker) source;
                String inputText = datePicker.getEditor().getText();
                SimpleDateFormat sdfFormat = new SimpleDateFormat(SQLUtil.FORMAT_SHORT_DATE);

                if (JFXUtil.isObjectEqualTo(inputText, null, "", "01/01/1900")) {
                    switch (datePicker.getId()) {
                        case "dpExpectedDate":
                            poJSON = poController.POQuotationRequest().Master().setExpectedPurchaseDate(null);
                            break;
                    }
                    return;
                }

                String lsServerDate = sdfFormat.format(oApp.getServerDate());
                String lsTransDate = sdfFormat.format(poController.POQuotationRequest().Master().getTransactionDate());
                String lsSelectedDate = sdfFormat.format(SQLUtil.toDate(JFXUtil.convertToIsoFormat(inputText), SQLUtil.FORMAT_SHORT_DATE));
                LocalDate currentDate = LocalDate.parse(lsServerDate, DateTimeFormatter.ofPattern(SQLUtil.FORMAT_SHORT_DATE));
                LocalDate selectedDate = LocalDate.parse(lsSelectedDate, DateTimeFormatter.ofPattern(SQLUtil.FORMAT_SHORT_DATE));
                LocalDate transactionDate = LocalDate.parse(lsTransDate, DateTimeFormatter.ofPattern(SQLUtil.FORMAT_SHORT_DATE));

                switch (datePicker.getId()) {
                    case "dpTransactionDate":
                        if (poController.POQuotationRequest().getEditMode() == EditMode.ADDNEW
                                || poController.POQuotationRequest().getEditMode() == EditMode.UPDATE) {
                            if (selectedDate.isAfter(currentDate)) {
                                poJSON.put("result", "error");
                                poJSON.put("message", "Future dates are not allowed.");
                                pbSuccess = false;
                            }

                            if (pbSuccess && ((poController.POQuotationRequest().getEditMode() == EditMode.UPDATE && !lsTransDate.equals(lsSelectedDate))
                                    || !lsServerDate.equals(lsSelectedDate))) {
                                if (oApp.getUserLevel() <= UserRight.ENCODER) {
                                    if (ShowMessageFX.YesNo(null, pxeModuleName, "Change in Transaction Date Detected\n\n"
                                            + "If YES, please seek approval to proceed with the new selected date.\n"
                                            + "If NO, the previous transaction date will be retained.") == true) {
                                        poJSON = ShowDialogFX.getUserApproval(oApp);
                                        if (!"success".equals((String) poJSON.get("result"))) {
                                            pbSuccess = false;
                                        } else {
                                            if (Integer.parseInt(poJSON.get("nUserLevl").toString()) <= UserRight.ENCODER) {
                                                poJSON.put("result", "error");
                                                poJSON.put("message", "User is not an authorized approving officer.");
                                                pbSuccess = false;
                                            }
                                        }
                                    } else {
                                        pbSuccess = false;
                                    }
                                }
                            }

                            if (pbSuccess) {
                                poController.POQuotationRequest().Master().setTransactionDate((SQLUtil.toDate(lsSelectedDate, SQLUtil.FORMAT_SHORT_DATE)));
                            } else {
                                if ("error".equals((String) poJSON.get("result"))) {
                                    ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                }
                            }

                            pbSuccess = false; //Set to false to prevent multiple message box: Conflict with server date vs transaction date validation
                            loadRecordMaster();
                            pbSuccess = true; //Set to original value
                        }
                        break;
                    case "dpExpectedDate":
                        if (poController.POQuotationRequest().getEditMode() == EditMode.ADDNEW
                                || poController.POQuotationRequest().getEditMode() == EditMode.UPDATE) {
                            if (selectedDate.isBefore(transactionDate)) {
                                JFXUtil.setJSONError(poJSON, "Expected Purchase Date cannot be before the transaction date.");
                                pbSuccess = false;
                            } else {
                                poController.POQuotationRequest().Master().setExpectedPurchaseDate((SQLUtil.toDate(lsSelectedDate, SQLUtil.FORMAT_SHORT_DATE)));
                            }
                            if (pbSuccess) {
                            } else {
                                if ("error".equals((String) poJSON.get("result"))) {
                                    ShowMessageFX.Warning(null, pxeModuleName, (String) poJSON.get("message"));
                                }
                            }
                            pbSuccess = false; //Set to false to prevent multiple message box: Conflict with server date vs transaction date validation
                            loadRecordMaster();
                            pbSuccess = true; //Set to original value
                        }
                        break;
                    default:
                        break;
                }
            }
        } catch (SQLException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
            ShowMessageFX.Error(null, pxeModuleName, MiscUtil.getException(ex));
        }
    }

    public void initDatePickers() {
        JFXUtil.setDatePickerFormat("MM/dd/yyyy", dpTransactionDate, dpExpectedDate);
        JFXUtil.setActionListener(this::datepicker_Action, dpTransactionDate, dpExpectedDate);
    }

    public void initTextFields() {
        JFXUtil.setFocusListener(txtArea_Focus, taRemarks);
        JFXUtil.setFocusListener(txtMaster_Focus, tfReferenceNo, tfInventoryType, tfDepartment, tfDestination, tfCategory);
        JFXUtil.setFocusListener(txtDetail_Focus, tfBrand, tfModel, tfBarcode, tfDescription, tfCost, tfQuantity);

        JFXUtil.setKeyPressedListener(this::txtField_KeyPressed, apBrowse, apMaster, apDetail);
        JFXUtil.setCheckboxHoverCursor(apDetail);
        JFXUtil.setCommaFormatter(tfQuantity);
    }

    private void initButton(int fnValue) {
        boolean lbShow = (fnValue == EditMode.ADDNEW || fnValue == EditMode.UPDATE);
        boolean lbShow2 = fnValue == EditMode.READY;
        boolean lbShow3 = (fnValue == EditMode.READY || fnValue == EditMode.UNKNOWN);

        // Manage visibility and managed state of other buttons
        JFXUtil.setButtonsVisibility(!lbShow, btnNew);
        JFXUtil.setButtonsVisibility(lbShow, btnSearch, btnSave, btnCancel);
        JFXUtil.setButtonsVisibility(lbShow2, btnUpdate, btnHistory, btnVoid);
        JFXUtil.setButtonsVisibility(lbShow3, btnBrowse, btnClose);

        JFXUtil.setDisabled(!lbShow, taRemarks, apMaster, apDetail);
        //WI-0022: the loaded request's attachments; Add / Remove while it is open and edited
        poAttachments.refresh(lbShow);
    }

    public void initDetailsGrid() {
        JFXUtil.setColumnCenter(tblRowNoDetail);
        JFXUtil.setColumnLeft(tblBarcodeDetail, tblDescriptionDetail);
        JFXUtil.setColumnRight(tblCostDetail, tblQuantityDetail, tblTotalDetail);
        JFXUtil.setColumnsIndexAndDisableReordering(tblViewTransDetails);

        tblViewTransDetails.setItems(details_data);
        tblViewTransDetails.autosize();
    }

    public void loadRecordSearch() {
        //footer: the company this screen works with (standard for every transaction screen)
        ScreenFooter.showCompany(lblSource, oApp, psCompanyId);
    }

    public void clearTextFields() {
        JFXUtil.setValueToNull(previousSearchedTextField, lastFocusedTextField);
        JFXUtil.clearTextFields(apMaster, apDetail, apBrowse);
        lblStockPosition.setText("");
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

    private QuotationSuggestions poSuggest;

    /** WI-0022 (all industries): brands of the request's industry; General when not set. */
    private String industryOrGeneral() {
        String lsIndustry = poController.POQuotationRequest().Master().getIndustryId();
        return lsIndustry == null || lsIndustry.isEmpty() ? "09" : lsIndustry;
    }

    /** Items of the request's category (and the row's brand / model when set); none before a category is set. */
    private List<Suggestion> suggestItems(String fsText) throws Exception {
        String lsCategory2 = poController.POQuotationRequest().Master().getCategoryLevel2();
        if (lsCategory2 == null || lsCategory2.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        return poSuggest.inventory(fsText, poController.POQuotationRequest().Master().getCategoryCode(), lsCategory2,
                poController.POQuotationRequest().Detail(pnDetail).getBrandId(),
                poController.POQuotationRequest().Detail(pnDetail).getModelId(),
                poController.POQuotationRequest().Master().getInventoryTypeId()); //WI-0022: the request's inventory type
    }

    /**
     * cas-app conventions (same as cas-po's PO screens): search fields show a
     * magnifier; Enter searches what was typed (F3 always searches); Enter in
     * Remarks moves on, Ctrl+Enter starts a new line; keyboard shortcuts.
     */
    private void initScreenConventions() {
        //auto-suggest: picking a row runs the field's own search (F3) for that record
        poSuggest = new QuotationSuggestions(oApp);
        AutoSuggest.attach(tfDestination, t -> poSuggest.branch(t), r -> SuggestPick.pick(tfDestination, r, false));
        AutoSuggest.attach(tfDepartment, t -> poSuggest.department(t), r -> SuggestPick.pick(tfDepartment, r, false));
        AutoSuggest.attach(tfCategory, t -> poSuggest.category(t, poController.POQuotationRequest().Master().getIndustryId(), true),
                r -> SuggestPick.pick(tfCategory, r, false));
        AutoSuggest.attach(tfBrand, t -> poSuggest.brand(t, industryOrGeneral()), r -> SuggestPick.pick(tfBrand, r, false));
        AutoSuggest.attach(tfModel, t -> poSuggest.model(t, poController.POQuotationRequest().Detail(pnDetail).getBrandId()),
                r -> SuggestPick.pick(tfModel, r, false));
        AutoSuggest.attach(tfBarcode, this::suggestItems, r -> SuggestPick.pick(tfBarcode, r, true));
        AutoSuggest.attach(tfDescription, this::suggestItems, r -> SuggestPick.pick(tfDescription, r, false));
        SearchFields.mark(tfBarcode, tfBrand, tfCategory, tfInventoryType, tfDepartment, tfDescription, tfDestination, tfModel);
        EnterSearch.on(tfBarcode, tfBrand, tfCategory, tfInventoryType, tfDepartment, tfDescription, tfDestination, tfModel);
        ScreenShortcuts.tabOutOf(taRemarks);
        ScreenShortcuts.on(apMainAnchor)
                .add(btnNew, "Shortcut+N")
                .add(btnBrowse, "Shortcut+O")
                .add(btnUpdate, "Shortcut+E")
                .add(btnSave, "Shortcut+S")
                .add(btnCancel, "ESCAPE");
    }
}
