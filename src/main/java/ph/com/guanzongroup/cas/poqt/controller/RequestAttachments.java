package ph.com.guanzongroup.cas.poqt.controller;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.simple.JSONObject;
import ph.com.guanzongroup.appdriver.agent.systables.SysTableContollers;
import ph.com.guanzongroup.appdriver.agent.systables.TransactionAttachment;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.base.SQLUtil;
import ph.com.guanzongroup.appdriver.base.WebFile;
import ph.com.guanzongroup.appdriver.constant.DocumentType;
import ph.com.guanzongroup.appdriver.constant.EditMode;
import ph.com.guanzongroup.appdriver.constant.RecordStatus;
import ph.com.guanzongroup.cas.poqt.status.POQuotationRequestStatus;
import ph.com.guanzongroup.cas.poqt.utility.Results;

/**
 * The supporting files of a quotation request (WI-0022: IR-REQ-012,
 * IR-FR-022, IR-BR-029), kept in Transaction_Attachment under the request's
 * source code and transaction no.
 *
 * <p>
 * Same flow as {@link POQuotation}'s attachments: load (and download) on
 * open, add, remove, prepare in willSave, upload and save in saveOthers.
 * Differences: files are added or removed only while the request is Open and
 * being edited (new or update); a saved row is never deleted, removal sets it
 * INACTIVE; only changed rows are saved, each with the user and date in
 * sModified / dModified (that row is the upload / removal log); errors are
 * returned, not swallowed.</p>
 *
 * <p>
 * The database and server calls are the overridable methods at the end (the
 * tests replace them).</p>
 */
class RequestAttachments {

    static final String NOT_OPEN = "Attachments can be added or removed only while an open request is being edited.";

    /** NOTE: the file type every module sends to the file server (as POQuotation). */
    private static final String FILE_TYPE = "0032";

    private final POQuotationRequest poRequest;
    private final GRiderCAS poGRider;
    private final List<TransactionAttachment> paRows = new ArrayList<>();

    RequestAttachments(POQuotationRequest foRequest, GRiderCAS foGRider) {
        poRequest = foRequest;
        poGRider = foGRider;
    }

    int count() {
        return paRows.size();
    }

    TransactionAttachment row(int fnRow) {
        return paRows.get(fnRow);
    }

    void reset() {
        paRows.clear();
    }

    /** Whether files may be added or removed now: an Open request being edited. */
    JSONObject checkChange() {
        int lnMode = poRequest.getEditMode();
        if ((lnMode != EditMode.ADDNEW && lnMode != EditMode.UPDATE)
                || !POQuotationRequestStatus.OPEN.equals(poRequest.Master().getTransactionStatus())) {
            return Results.error(NOT_OPEN);
        }
        return Results.success();
    }

    /**
     * Loads the request's attachments (all statuses: the list hides the
     * inactive ones) and downloads the files not yet in the attachment folder.
     * A failed download leaves the row listed and is reported in the result.
     */
    JSONObject load() throws SQLException, GuanzonException {
        paRows.clear();
        String lsTransNo = poRequest.Master().getTransactionNo();
        if (lsTransNo == null || lsTransNo.isEmpty() || poRequest.getEditMode() == EditMode.ADDNEW) {
            return Results.success();
        }
        StringBuilder lsFailed = new StringBuilder();
        for (String lsId : savedIds(poRequest.getSourceCode(), lsTransNo)) {
            TransactionAttachment loRow = newRow();
            JSONObject loJSON = loRow.openRecord(lsId);
            if (!Results.isSuccess(loJSON)) {
                log("Attachment " + lsId + ": " + loJSON.get("message"), null);
                return loJSON;
            }
            paRows.add(loRow);
            if (!localFile(loRow.getModel().getFileName()).exists()) {
                loJSON = download(loRow);
                if (!Results.isSuccess(loJSON)) {
                    log("Download of " + loRow.getModel().getFileName() + ": " + loJSON.get("message"), null);
                    lsFailed.append("\n").append(loRow.getModel().getFileName()).append(": ").append(loJSON.get("message"));
                }
            }
        }
        if (lsFailed.length() > 0) {
            return Results.error("Unable to download the attachment file(s):" + lsFailed);
        }
        return Results.success();
    }

    /**
     * Adds a file (already copied to the attachment folder) as a new row, or
     * makes a removed row of the same name active again.
     *
     * @return the row, or -1 when the request may not take files now
     */
    int add(String fsFileName) throws SQLException, GuanzonException {
        if (!Results.isSuccess(checkChange()) || fsFileName == null || fsFileName.isEmpty()) {
            return -1;
        }
        for (int lnCtr = 0; lnCtr < paRows.size(); lnCtr++) {
            TransactionAttachment loRow = paRows.get(lnCtr);
            if (fsFileName.equals(loRow.getModel().getFileName())
                    && RecordStatus.INACTIVE.equals(loRow.getModel().getRecordStatus())) {
                if (!Results.isSuccess(edit(loRow))) {
                    return -1;
                }
                loRow.getModel().setRecordStatus(RecordStatus.ACTIVE);
                return lnCtr;
            }
        }
        TransactionAttachment loRow = newRow();
        JSONObject loJSON = loRow.newRecord();
        if (!Results.isSuccess(loJSON)) {
            log("New attachment: " + loJSON.get("message"), null);
            return -1;
        }
        loRow.getModel().setFileName(fsFileName);
        loRow.getModel().setSourceCode(poRequest.getSourceCode());
        loRow.getModel().setSourceNo(poRequest.Master().getTransactionNo());
        loRow.getModel().setDocumentType(DocumentType.OTHER);
        loRow.getModel().setRecordStatus(RecordStatus.ACTIVE);
        paRows.add(loRow);
        return paRows.size() - 1;
    }

    /** Drops an unsaved row; a saved row becomes INACTIVE (no hard delete). */
    JSONObject remove(int fnRow) {
        JSONObject loJSON = checkChange();
        if (!Results.isSuccess(loJSON)) {
            return loJSON;
        }
        if (fnRow < 0 || fnRow >= paRows.size()) {
            return Results.error("No transaction attachment to be removed.");
        }
        TransactionAttachment loRow = paRows.get(fnRow);
        if (loRow.getEditMode() == EditMode.ADDNEW) {
            paRows.remove(fnRow);
            return Results.success();
        }
        loJSON = edit(loRow);
        if (!Results.isSuccess(loJSON)) {
            return loJSON;
        }
        loRow.getModel().setRecordStatus(RecordStatus.INACTIVE);
        return Results.success();
    }

    /** Sets a row's document type (an attachment change: Open requests only). */
    JSONObject setDocumentType(int fnRow, String fsType) {
        JSONObject loJSON = checkChange();
        if (!Results.isSuccess(loJSON)) {
            return loJSON;
        }
        if (fnRow < 0 || fnRow >= paRows.size()) {
            return Results.error("No transaction attachment selected.");
        }
        TransactionAttachment loRow = paRows.get(fnRow);
        if (fsType == null || fsType.equals(loRow.getModel().getDocumentType())) {
            return Results.success();
        }
        loJSON = edit(loRow);
        if (!Results.isSuccess(loJSON)) {
            return loJSON;
        }
        loRow.getModel().setDocumentType(fsType);
        return Results.success();
    }

    /**
     * willSave: fills the changed rows from the request and gives a new file a
     * name not yet used in Transaction_Attachment (copying it under the new
     * name, as POQuotation does).
     */
    JSONObject prepare() throws SQLException, GuanzonException {
        for (TransactionAttachment loRow : paRows) {
            if (!isChanged(loRow)) {
                continue;
            }
            loRow.getModel().setSourceNo(poRequest.Master().getTransactionNo());
            loRow.getModel().setSourceCode(poRequest.getSourceCode());
            loRow.getModel().setBranchCode(poRequest.Master().getBranchCode());
            loRow.getModel().setImagePath(folder());
            if (loRow.getModel().getDocumentType() == null || loRow.getModel().getDocumentType().isEmpty()) {
                loRow.getModel().setDocumentType(DocumentType.OTHER);
            }
            if (loRow.getEditMode() != EditMode.ADDNEW) {
                continue;
            }
            //NOTE: as POQuotation, a file name is unique in the whole table
            String lsName = loRow.getModel().getFileName();
            String lsNewName = lsName;
            int lnCopies = 0;
            while (fileNameExists(lsNewName)) {
                lnCopies++;
                int lnDot = lsName.lastIndexOf('.');
                lsNewName = lnDot == -1 ? lsName + "_" + lnCopies
                        : lsName.substring(0, lnDot) + "_" + lnCopies + lsName.substring(lnDot);
            }
            if (lnCopies > 0) {
                JSONObject loJSON = copyFile(localFile(lsName).toPath(), localFile(lsNewName).toPath());
                if (!Results.isSuccess(loJSON)) {
                    return loJSON;
                }
                loRow.getModel().setFileName(lsNewName);
            }
        }
        return Results.success();
    }

    /**
     * saveOthers: uploads each new file not yet sent, then saves every
     * changed row with the user and date (the upload / removal log).
     */
    JSONObject save() {
        for (TransactionAttachment loRow : paRows) {
            if (!isChanged(loRow)) {
                continue;
            }
            try {
                if (loRow.getEditMode() == EditMode.ADDNEW && !"1".equals(loRow.getModel().getSendStatus())) {
                    JSONObject loJSON = upload(loRow);
                    if (!Results.isSuccess(loJSON)) {
                        log("Upload of " + loRow.getModel().getFileName() + ": " + loJSON.get("message"), null);
                        return loJSON;
                    }
                }
                loRow.getModel().setModifyingId(poGRider.Encrypt(poGRider.getUserID()));
                loRow.getModel().setModifiedDate(poGRider.getServerDate());
                loRow.setWithParentClass(true);
                JSONObject loJSON = loRow.saveRecord();
                if (!Results.isSuccess(loJSON)) {
                    log("Save of attachment " + loRow.getModel().getFileName() + ": " + loJSON.get("message"), null);
                    return Results.error("Unable to save the attachment " + loRow.getModel().getFileName()
                            + ": " + loJSON.get("message"));
                }
            } catch (Exception ex) {
                log(MiscUtil.getException(ex), ex);
                return Results.error("Unable to save the attachment " + loRow.getModel().getFileName()
                        + ": " + MiscUtil.getException(ex));
            }
        }
        return Results.success();
    }

    /** New rows and rows put in update (removed, re-added or retyped). */
    private static boolean isChanged(TransactionAttachment foRow) {
        return foRow.getEditMode() == EditMode.ADDNEW || foRow.getEditMode() == EditMode.UPDATE;
    }

    /** Puts a loaded row in update before it is changed. */
    private JSONObject edit(TransactionAttachment foRow) {
        if (isChanged(foRow)) {
            return Results.success();
        }
        JSONObject loJSON = foRow.updateRecord();
        if (!Results.isSuccess(loJSON)) {
            log("Update of attachment " + foRow.getModel().getFileName() + ": " + loJSON.get("message"), null);
        }
        return loJSON;
    }

    static String folder() {
        return System.getProperty("sys.default.path.temp.attachments");
    }

    static File localFile(String fsFileName) {
        return new File(folder() + "/" + fsFileName);
    }

    private void log(String fsMessage, Throwable foError) {
        Logger.getLogger(getClass().getName()).log(Level.SEVERE, fsMessage, foError);
    }

    // =====================================================================
    // Database and file server (overridden in the tests)
    // =====================================================================
    protected TransactionAttachment newRow() throws SQLException, GuanzonException {
        return new SysTableContollers(poGRider, null).TransactionAttachment();
    }

    @SuppressWarnings("unchecked")
    protected List<String> savedIds(String fsSourceCode, String fsSourceNo) throws SQLException, GuanzonException {
        return newRow().getAttachments(fsSourceCode, fsSourceNo);
    }

    protected boolean fileNameExists(String fsFileName) throws SQLException, GuanzonException {
        String lsSQL = MiscUtil.addCondition(MiscUtil.makeSelect(newRow().getModel()),
                "sFileName = " + SQLUtil.toSQL(fsFileName));
        ResultSet loRS = poGRider.executeQuery(lsSQL);
        try {
            return loRS.next();
        } finally {
            MiscUtil.close(loRS);
        }
    }

    protected JSONObject copyFile(Path foSource, Path foTarget) {
        try {
            Files.copy(foSource, foTarget, StandardCopyOption.REPLACE_EXISTING);
            return Results.success();
        } catch (IOException ex) {
            log(MiscUtil.getException(ex), ex);
            return Results.error("Unable to copy " + foSource + " to " + foTarget + ": " + MiscUtil.getException(ex));
        }
    }

    /** Sends the file to the file server; marks the row sent. */
    protected JSONObject upload(TransactionAttachment foRow) throws IOException {
        File loFile = localFile(foRow.getModel().getFileName());
        if (!loFile.exists()) {
            return Results.error("Cannot locate file " + loFile + ".\nContact system administrator for assistance.");
        }
        String lsHash = foRow.getModel().getMD5Hash();
        if (lsHash == null || lsHash.isEmpty()) {
            lsHash = WebFile.md5Hash(loFile.getPath());
        }
        JSONObject loResult = WebFile.UploadFile(WebFile.getAccessToken(System.getProperty("sys.default.access.token")),
                FILE_TYPE, "", foRow.getModel().getFileName(), poGRider.getBranchCode(), lsHash,
                Base64.getEncoder().encodeToString(Files.readAllBytes(loFile.toPath())),
                foRow.getModel().getSourceCode(), foRow.getModel().getSourceNo(), "");
        if (!Results.isSuccess(loResult)) {
            return Results.error("System error while uploading file " + foRow.getModel().getFileName()
                    + " (" + serverMessage(loResult) + ").\nContact system administrator for assistance.");
        }
        foRow.getModel().setMD5Hash(lsHash);
        foRow.getModel().setSendStatus("1");
        return Results.success();
    }

    /** Gets the row's file from the file server into the attachment folder. */
    protected JSONObject download(TransactionAttachment foRow) {
        JSONObject loResult = WebFile.DownloadFile(WebFile.getAccessToken(System.getProperty("sys.default.access.token")),
                FILE_TYPE, "", foRow.getModel().getFileName(), poRequest.getSourceCode(),
                foRow.getModel().getSourceNo(), "");
        if (!Results.isSuccess(loResult)) {
            return Results.error(serverMessage(loResult));
        }
        JSONObject loPayload = (JSONObject) loResult.get("payload");
        if (loPayload == null || !WebFile.Base64ToFile((String) loPayload.get("data"), (String) loPayload.get("hash"),
                folder() + "/", (String) loPayload.get("filename"))) {
            return Results.error("The downloaded file did not match its hash.");
        }
        return Results.success();
    }

    private static String serverMessage(JSONObject foResult) {
        Object loError = foResult.get("error");
        if (loError instanceof JSONObject && ((JSONObject) loError).get("message") != null) {
            return String.valueOf(((JSONObject) loError).get("message"));
        }
        Object loMessage = foResult.get("message");
        return loMessage == null ? "no reply from the file server" : String.valueOf(loMessage);
    }
}
