package ph.com.guanzongroup.cas.poqt.ui;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.sql.SQLException;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.json.simple.JSONObject;
import ph.com.guanzongroup.appdriver.agent.ShowMessageFX;
import ph.com.guanzongroup.appdriver.agent.systables.Model_Transaction_Attachment;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.constant.RecordStatus;
import ph.com.guanzongroup.cas.poqt.controller.POQuotationRequest;
import ph.com.guanzongroup.cas.poqt.ui.model.ModelDeliveryAcceptance_Attachment;
import ph.com.guanzongroup.cas.poqt.ui.utility.JFXUtil;

/**
 * The Attachments tab of the quotation request screens (WI-0022: IR-SF-017,
 * IR-FR-022, IR-BR-029): the list (30%) and the preview (70%), as on the PO
 * Quotation screens.
 *
 * <p>
 * Every screen shows and downloads the files; Add and Remove (and the type)
 * are usable only on an editing screen while the request is Open and in New
 * or Update (the controller refuses them otherwise too). The screens without
 * Add / Remove pass null for those buttons.</p>
 *
 * <p>
 * Each screen calls {@link #refresh(boolean)} from initButton: the list is
 * read again (and missing files downloaded) only when another request or
 * edit mode is loaded, so unsaved additions survive the other buttons.</p>
 */
final class RequestAttachmentsPane {

    /** PDFs above this many pages are refused (as POQuotation). */
    private static final int MAX_PDF_PAGES = 20;

    private final String psModule;
    private final Supplier<POQuotationRequest> poRequest;
    private final TableView<ModelDeliveryAcceptance_Attachment> poTable;
    private final TextField poNo;
    private final ComboBox<String> poType;
    private final StackPane poPreview;
    private final ImageView poImage;
    private final Button poAdd, poRemove, poDownload, poLeft, poRight;

    private final ObservableList<ModelDeliveryAcceptance_Attachment> paData = FXCollections.observableArrayList();
    private final JFXUtil.ImageViewer poViewer = new JFXUtil.ImageViewer();
    private String psLoadedKey = null;
    private boolean pbEditing = false;
    private boolean pbFilling = false;

    @SuppressWarnings("unchecked")
    RequestAttachmentsPane(String fsModule, Supplier<POQuotationRequest> foRequest,
            TableView<?> foTable, TableColumn<?, ?> foNoColumn, TableColumn<?, ?> foFileColumn,
            TextField foNo, ComboBox<?> foType, StackPane foPreview, ImageView foImage,
            Button foAdd, Button foRemove, Button foDownload, Button foLeft, Button foRight) {
        psModule = fsModule;
        poRequest = foRequest;
        poTable = (TableView<ModelDeliveryAcceptance_Attachment>) foTable;
        poNo = foNo;
        poType = (ComboBox<String>) foType;
        poPreview = foPreview;
        poImage = foImage;
        poAdd = foAdd;
        poRemove = foRemove;
        poDownload = foDownload;
        poLeft = foLeft;
        poRight = foRight;

        JFXUtil.setColumnCenter(foNoColumn);
        JFXUtil.setColumnLeft(foFileColumn);
        JFXUtil.setColumnsIndexAndDisableReordering(poTable);
        poTable.setItems(paData);
        poTable.getSelectionModel().selectedIndexProperty().addListener((obs, oldRow, newRow) -> {
            if (!pbFilling) {
                showSelected();
            }
        });

        poType.setItems(ModelDeliveryAcceptance_Attachment.documentType);
        poType.setOnAction(event -> changeType());
        JFXUtil.initComboBoxCellDesignColor("#FF8201", poType);

        poViewer.initAttachmentPreviewPane(poPreview, poImage);
        poPreview.heightProperty().addListener((obs, oldHeight, newHeight) -> {
            poViewer.ldstackPaneHeight = newHeight.doubleValue();
        });

        if (poAdd != null) {
            poAdd.setTooltip(new Tooltip("Add a file (open request only)"));
            poAdd.setOnAction(event -> add());
        }
        if (poRemove != null) {
            poRemove.setTooltip(new Tooltip("Remove the selected file (open request only)"));
            poRemove.setOnAction(event -> remove());
        }
        if (poDownload != null) {
            poDownload.setTooltip(new Tooltip("Save a copy of the selected file"));
            poDownload.setOnAction(event -> download());
        }
        poLeft.setOnAction(event -> move(-1));
        poRight.setOnAction(event -> move(1));
        render();
    }

    /**
     * Shows the loaded request's attachments; reads them again when another
     * request or edit mode is loaded.
     *
     * @param fbEditing whether the screen is editing (New / Update)
     */
    void refresh(boolean fbEditing) {
        pbEditing = fbEditing;
        POQuotationRequest loRequest = poRequest.get();
        String lsKey = loRequest.Master().getTransactionNo() + "|" + loRequest.getEditMode();
        if (!lsKey.equals(psLoadedKey) || loRequest.getTransactionAttachmentCount() == 0) {
            psLoadedKey = lsKey;
            try {
                JSONObject loJSON = loRequest.loadAttachments();
                if (!"success".equals(loJSON.get("result"))) {
                    ShowMessageFX.Warning(null, psModule, (String) loJSON.get("message"));
                }
            } catch (SQLException | GuanzonException ex) {
                Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
                ShowMessageFX.Error(null, psModule, MiscUtil.getException(ex));
            }
        }
        render();
    }

    /** Whether Add / Remove / type apply now. */
    private boolean canChange() {
        return pbEditing && "success".equals(poRequest.get().checkAttachmentChange().get("result"));
    }

    /** Fills the list with the active rows and keeps the selection. */
    private void render() {
        int lnSelected = poTable.getSelectionModel().getSelectedIndex();
        pbFilling = true;
        paData.clear();
        POQuotationRequest loRequest = poRequest.get();
        int lnCount = 0;
        for (int lnCtr = 0; lnCtr < loRequest.getTransactionAttachmentCount(); lnCtr++) {
            Model_Transaction_Attachment loModel = loRequest.TransactionAttachmentList(lnCtr).getModel();
            if (RecordStatus.INACTIVE.equals(loModel.getRecordStatus())) {
                continue;
            }
            lnCount++;
            paData.add(new ModelDeliveryAcceptance_Attachment(String.valueOf(lnCount),
                    String.valueOf(loModel.getFileName()), String.valueOf(lnCtr)));
        }
        if (!paData.isEmpty()) {
            JFXUtil.selectAndFocusRow(poTable, Math.max(0, Math.min(lnSelected, paData.size() - 1)));
        }
        pbFilling = false;

        boolean lbChange = canChange();
        JFXUtil.setDisabled(!lbChange || paData.isEmpty(), poType);
        if (poAdd != null) {
            poAdd.setDisable(!lbChange);
        }
        if (poRemove != null) {
            poRemove.setDisable(!lbChange || paData.isEmpty());
        }
        if (poDownload != null) {
            poDownload.setDisable(paData.isEmpty());
        }
        showSelected();
    }

    /** The controller row of the selected line, or -1. */
    private int selectedRow() {
        int lnIndex = poTable.getSelectionModel().getSelectedIndex();
        if (lnIndex < 0 || lnIndex >= paData.size()) {
            return -1;
        }
        return Integer.parseInt(paData.get(lnIndex).getIndex03());
    }

    private void showSelected() {
        int lnRow = selectedRow();
        if (lnRow < 0) {
            poNo.clear();
            pbFilling = true;
            poType.getSelectionModel().clearSelection();
            pbFilling = false;
            showFile(null);
            return;
        }
        Model_Transaction_Attachment loModel = poRequest.get().TransactionAttachmentList(lnRow).getModel();
        poNo.setText(paData.get(poTable.getSelectionModel().getSelectedIndex()).getIndex01());
        String lsType = loModel.getDocumentType();
        int lnType = 0;
        try {
            lnType = lsType == null || lsType.isEmpty() ? 0 : Integer.parseInt(lsType);
        } catch (NumberFormatException ex) {
            Logger.getLogger(getClass().getName()).log(Level.WARNING, "Unknown document type " + lsType, ex);
        }
        pbFilling = true;
        poType.getSelectionModel().select(lnType < poType.getItems().size() ? lnType : 0);
        pbFilling = false;
        showFile(attachmentFolder() == null ? null : new File(attachmentFolder(), String.valueOf(loModel.getFileName())));
    }

    /** Shows an image or a PDF in the preview; an empty preview for no file. */
    private void showFile(File foFile) {
        JFXUtil.resetImageBounds(poImage, poPreview);
        poViewer.scaleFactor = 1.0;
        if (foFile == null || !foFile.exists()) {
            poImage.setImage(null);
            arrows();
            return;
        }
        if (foFile.getName().toLowerCase().endsWith(".pdf")) {
            JFXUtil.PDFViewConfig(foFile.getPath(), poPreview, poLeft, poRight,
                    poViewer.ldstackPaneWidth, poViewer.ldstackPaneHeight);
            return;
        }
        Image loImage = new Image(foFile.toURI().toString());
        poImage.setImage(loImage);
        if (poViewer.ldstackPaneWidth > 0 && poViewer.ldstackPaneHeight > 0) {
            JFXUtil.adjustImageSize(loImage, poImage, poViewer.ldstackPaneWidth, poViewer.ldstackPaneHeight);
        }
        arrows();
    }

    /** The image and the arrows back in the preview (a PDF replaces them). */
    private void arrows() {
        poPreview.getChildren().setAll(poImage, poLeft, poRight);
        StackPane.setAlignment(poLeft, Pos.CENTER_LEFT);
        StackPane.setAlignment(poRight, Pos.CENTER_RIGHT);
        StackPane.setMargin(poLeft, new Insets(0, 0, 0, 10));
        StackPane.setMargin(poRight, new Insets(0, 10, 0, 0));
    }

    private void move(int fnStep) {
        int lnIndex = poTable.getSelectionModel().getSelectedIndex() + fnStep;
        if (lnIndex >= 0 && lnIndex < paData.size()) {
            JFXUtil.selectAndFocusRow(poTable, lnIndex);
        }
    }

    private void changeType() {
        if (pbFilling) {
            return;
        }
        int lnRow = selectedRow();
        int lnType = poType.getSelectionModel().getSelectedIndex();
        if (lnRow < 0 || lnType < 0) {
            return;
        }
        //NOTE: the type code is "000" + the list index, as on the PO Quotation screens
        JSONObject loJSON = poRequest.get().setAttachmentType(lnRow, "000" + lnType);
        if (!"success".equals(loJSON.get("result"))) {
            ShowMessageFX.Warning(null, psModule, (String) loJSON.get("message"));
            showSelected();
        }
    }

    private void add() {
        JSONObject loJSON = poRequest.get().checkAttachmentChange();
        if (!pbEditing || !"success".equals(loJSON.get("result"))) {
            ShowMessageFX.Warning(null, psModule, (String) loJSON.get("message"));
            return;
        }
        if (attachmentFolder() == null) {
            ShowMessageFX.Error(null, psModule, NO_FOLDER);
            return;
        }
        FileChooser loChooser = new FileChooser();
        loChooser.setTitle("Choose Attachment");
        loChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Image or PDF Files", "*.png", "*.jpg", "*.jpeg", "*.gif", "*.pdf"));
        File loFile = loChooser.showOpenDialog(window());
        if (loFile == null) {
            return;
        }
        String lsName = loFile.getName();
        for (ModelDeliveryAcceptance_Attachment loLine : paData) {
            if (lsName.equals(loLine.getIndex02())) {
                ShowMessageFX.Warning(null, psModule, "File name already exists.");
                return;
            }
        }
        try {
            if (lsName.toLowerCase().endsWith(".pdf")) {
                try (PDDocument loPdf = PDDocument.load(loFile)) {
                    if (loPdf.getNumberOfPages() > MAX_PDF_PAGES) {
                        ShowMessageFX.Warning(null, psModule, "PDF exceeds maximum allowed pages.");
                        return;
                    }
                }
            }
            Path loFolder = Paths.get(attachmentFolder());
            Files.createDirectories(loFolder);
            Files.copy(loFile.toPath(), loFolder.resolve(lsName), StandardCopyOption.REPLACE_EXISTING);
            int lnRow = poRequest.get().addAttachment(lsName);
            if (lnRow < 0) {
                ShowMessageFX.Warning(null, psModule, "Unable to add the attachment " + lsName + ".");
                return;
            }
            render();
            for (int lnCtr = 0; lnCtr < paData.size(); lnCtr++) {
                if (String.valueOf(lnRow).equals(paData.get(lnCtr).getIndex03())) {
                    JFXUtil.selectAndFocusRow(poTable, lnCtr);
                }
            }
        } catch (IOException | SQLException | GuanzonException | RuntimeException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
            ShowMessageFX.Error(null, psModule, MiscUtil.getException(ex));
        }
    }

    private void remove() {
        int lnRow = selectedRow();
        if (lnRow < 0) {
            return;
        }
        if (!ShowMessageFX.YesNo(null, psModule, "Remove the selected attachment?")) {
            return;
        }
        try {
            JSONObject loJSON = poRequest.get().removeAttachment(lnRow);
            if (!"success".equals(loJSON.get("result"))) {
                ShowMessageFX.Warning(null, psModule, (String) loJSON.get("message"));
                return;
            }
        } catch (SQLException | GuanzonException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
            ShowMessageFX.Error(null, psModule, MiscUtil.getException(ex));
            return;
        }
        render();
    }

    /** Saves a copy of the selected file where the user picks (IR-FR-022 download). */
    private void download() {
        int lnRow = selectedRow();
        if (lnRow < 0) {
            return;
        }
        String lsName = String.valueOf(poRequest.get().TransactionAttachmentList(lnRow).getModel().getFileName());
        if (attachmentFolder() == null) {
            ShowMessageFX.Error(null, psModule, NO_FOLDER);
            return;
        }
        File loSource = new File(attachmentFolder(), lsName);
        if (!loSource.exists()) {
            ShowMessageFX.Warning(null, psModule, "The file " + lsName + " is not available on this computer.");
            return;
        }
        FileChooser loChooser = new FileChooser();
        loChooser.setTitle("Save Attachment");
        loChooser.setInitialFileName(lsName);
        File loTarget = loChooser.showSaveDialog(window());
        if (loTarget == null) {
            return;
        }
        try {
            Files.copy(loSource.toPath(), loTarget.toPath(), StandardCopyOption.REPLACE_EXISTING);
            ShowMessageFX.Information(null, psModule, "The attachment was saved to " + loTarget + ".");
        } catch (IOException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
            ShowMessageFX.Error(null, psModule, MiscUtil.getException(ex));
        }
    }

    private Window window() {
        return poTable.getScene() == null ? null : poTable.getScene().getWindow();
    }

    /** The local attachment folder (sys.default.path.temp.attachments), or null when not set. */
    private static String attachmentFolder() {
        String lsFolder = System.getProperty("sys.default.path.temp.attachments");
        return lsFolder == null || lsFolder.isEmpty() ? null : lsFolder;
    }

    private static final String NO_FOLDER = "The attachment folder (sys.default.path.temp.attachments) is not set.";
}
