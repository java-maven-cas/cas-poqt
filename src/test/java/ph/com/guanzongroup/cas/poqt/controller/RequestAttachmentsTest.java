package ph.com.guanzongroup.cas.poqt.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.err;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.model;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.ok;

import java.nio.file.Path;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.simple.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import ph.com.guanzongroup.appdriver.agent.systables.Model_Transaction_Attachment;
import ph.com.guanzongroup.appdriver.agent.systables.TransactionAttachment;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import ph.com.guanzongroup.appdriver.constant.DocumentType;
import ph.com.guanzongroup.appdriver.constant.EditMode;
import ph.com.guanzongroup.appdriver.constant.RecordStatus;
import ph.com.guanzongroup.cas.poqt.model.Model_PO_Quotation_Request_Master;
import ph.com.guanzongroup.cas.poqt.status.POQuotationRequestStatus;

/**
 * WI-0022 (IR-REQ-012, IR-FR-022, IR-BR-029): the quotation request's
 * attachments. No database and no file server: the rows are map models and
 * the server calls are recorded.
 */
public class RequestAttachmentsTest extends RequestTestBase {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private String psOldFolder;
    private AttachmentRequest ar;

    /** The request with recorded attachment rows and server calls. */
    static class AttachmentRequest extends TestRequest {

        FakeAttachments fake;

        AttachmentRequest(GRiderCAS foGRider, Model_PO_Quotation_Request_Master foMaster) {
            super(foGRider, foMaster);
        }

        @Override
        protected RequestAttachments newAttachments() {
            fake = new FakeAttachments(this, poGRider);
            return fake;
        }
    }

    static class FakeAttachments extends RequestAttachments {

        final List<String> calls = new ArrayList<>();
        final List<String> saved = new ArrayList<>();
        final Set<String> usedNames = new HashSet<>();
        JSONObject saveResult = ok();
        JSONObject uploadResult = ok();
        JSONObject downloadResult = ok();

        FakeAttachments(POQuotationRequest foRequest, GRiderCAS foGRider) {
            super(foRequest, foGRider);
        }

        @Override
        protected TransactionAttachment newRow() throws SQLException, GuanzonException {
            Model_Transaction_Attachment loModel = model(Model_Transaction_Attachment.class);
            QtKit.edit(loModel, EditMode.UNKNOWN);
            TransactionAttachment loRow = mock(TransactionAttachment.class);
            when(loRow.getModel()).thenReturn(loModel);
            when(loRow.getEditMode()).thenAnswer(i -> loModel.getEditMode());
            when(loRow.newRecord()).thenAnswer(i -> loModel.newRecord());
            when(loRow.updateRecord()).thenAnswer(i -> {
                calls.add("update " + loModel.getFileName());
                return loModel.updateRecord();
            });
            when(loRow.openRecord(anyString())).thenAnswer(i -> {
                String lsId = i.getArgument(0);
                loModel.setTransactionNo(lsId);
                loModel.setFileName(lsId + ".png");
                loModel.setSourceNo(TRANS_NO);
                loModel.setRecordStatus(RecordStatus.ACTIVE);
                loModel.setSendStatus("1");
                loModel.setDocumentType(DocumentType.OTHER);
                return loModel.openRecord(lsId);
            });
            try {
                when(loRow.saveRecord()).thenAnswer(i -> {
                    saved.add(loModel.getFileName());
                    return saveResult;
                });
            } catch (CloneNotSupportedException ex) {
                throw new IllegalStateException(ex);
            }
            return loRow;
        }

        @Override
        protected List<String> savedIds(String fsSourceCode, String fsSourceNo) {
            calls.add("ids " + fsSourceCode + " " + fsSourceNo);
            return Arrays.asList("A1", "A2");
        }

        @Override
        protected boolean fileNameExists(String fsFileName) {
            return usedNames.contains(fsFileName);
        }

        @Override
        protected JSONObject copyFile(Path foSource, Path foTarget) {
            calls.add("copy " + foSource.getFileName() + " " + foTarget.getFileName());
            return ok();
        }

        @Override
        protected JSONObject upload(TransactionAttachment foRow) {
            calls.add("upload " + foRow.getModel().getFileName());
            if ("success".equals(uploadResult.get("result"))) {
                foRow.getModel().setSendStatus("1");
            }
            return uploadResult;
        }

        @Override
        protected JSONObject download(TransactionAttachment foRow) {
            calls.add("download " + foRow.getModel().getFileName());
            return downloadResult;
        }
    }

    @Before
    public void setUpAttachments() throws Exception {
        psOldFolder = System.getProperty("sys.default.path.temp.attachments");
        System.setProperty("sys.default.path.temp.attachments", folder.getRoot().getPath());
        ar = new AttachmentRequest(gr, master);
        when(gr.getServerDate()).thenReturn(Timestamp.valueOf("2026-12-22 09:30:00"));
    }

    @After
    public void restoreFolder() {
        if (psOldFolder == null) {
            System.clearProperty("sys.default.path.temp.attachments");
        } else {
            System.setProperty("sys.default.path.temp.attachments", psOldFolder);
        }
    }

    private void status(String fsStatus) {
        master.setValue("cTranStat", fsStatus);
    }

    // ---------------------------------------------------------------------
    // Open-only rule (IR-BR-029)
    // ---------------------------------------------------------------------
    @Test
    public void addIsRefusedUnlessAnOpenRequestIsEdited() throws Exception {
        ar.mode(EditMode.READY);
        assertEquals(-1, ar.addAttachment("quote.png"));
        assertEquals(RequestAttachments.NOT_OPEN, ar.checkAttachmentChange().get("message"));

        ar.mode(EditMode.UPDATE);
        for (String lsStatus : new String[]{POQuotationRequestStatus.FOR_APPROVAL, POQuotationRequestStatus.CONFIRMED,
            POQuotationRequestStatus.CANCELLED, POQuotationRequestStatus.VOID}) {
            status(lsStatus);
            assertEquals(lsStatus, -1, ar.addAttachment("quote.png"));
            assertEquals(lsStatus, "error", ar.checkAttachmentChange().get("result"));
        }
        assertEquals(0, ar.getTransactionAttachmentCount());
    }

    @Test
    public void addWorksOnANewOrUpdatedOpenRequest() throws Exception {
        ar.mode(EditMode.ADDNEW);
        assertEquals("success", ar.checkAttachmentChange().get("result"));
        assertEquals(0, ar.addAttachment("quote.png"));
        Model_Transaction_Attachment loModel = ar.TransactionAttachmentList(0).getModel();
        assertEquals(EditMode.ADDNEW, loModel.getEditMode());
        assertEquals("quote.png", loModel.getFileName());
        assertEquals("PQRq", loModel.getSourceCode());
        assertEquals(TRANS_NO, loModel.getSourceNo());
        assertEquals(DocumentType.OTHER, loModel.getDocumentType());
        assertEquals(RecordStatus.ACTIVE, loModel.getRecordStatus());

        ar.mode(EditMode.UPDATE);
        assertEquals(1, ar.addAttachment("spec.pdf"));
        assertEquals(2, ar.getTransactionAttachmentCount());
    }

    @Test
    public void removeIsRefusedUnlessAnOpenRequestIsEdited() throws Exception {
        ar.mode(EditMode.READY);
        assertEquals("success", ar.loadAttachments().get("result"));
        JSONObject loJSON = ar.removeAttachment(0);
        assertEquals("error", loJSON.get("result"));
        assertEquals(RequestAttachments.NOT_OPEN, loJSON.get("message"));

        ar.mode(EditMode.UPDATE);
        status(POQuotationRequestStatus.CONFIRMED);
        assertEquals(RequestAttachments.NOT_OPEN, ar.removeAttachment(0).get("message"));
        assertEquals(RequestAttachments.NOT_OPEN, ar.setAttachmentType(0, DocumentType.SALES_INVOICE).get("message"));

        assertEquals(RecordStatus.ACTIVE, ar.TransactionAttachmentList(0).getModel().getRecordStatus());
        assertEquals(EditMode.READY, ar.TransactionAttachmentList(0).getEditMode());
    }

    @Test
    public void removingASavedRowMakesItInactiveAndKeepsIt() throws Exception {
        ar.mode(EditMode.UPDATE);
        ar.loadAttachments();
        assertEquals("success", ar.removeAttachment(1).get("result"));

        assertEquals(2, ar.getTransactionAttachmentCount());
        TransactionAttachment loRow = ar.TransactionAttachmentList(1);
        assertEquals(RecordStatus.INACTIVE, loRow.getModel().getRecordStatus());
        assertEquals(EditMode.UPDATE, loRow.getEditMode());
        assertTrue(ar.fake.calls.contains("update A2.png"));

        //adding the same file again makes it active again
        assertEquals(1, ar.addAttachment("A2.png"));
        assertEquals(RecordStatus.ACTIVE, loRow.getModel().getRecordStatus());
        assertEquals(2, ar.getTransactionAttachmentCount());
    }

    @Test
    public void removingAnUnsavedRowDropsIt() throws Exception {
        ar.mode(EditMode.ADDNEW);
        ar.addAttachment("quote.png");
        assertEquals("success", ar.removeAttachment(0).get("result"));
        assertEquals(0, ar.getTransactionAttachmentCount());
        assertEquals("No transaction attachment to be removed.", ar.removeAttachment(0).get("message"));
    }

    // ---------------------------------------------------------------------
    // View at every status, load and download
    // ---------------------------------------------------------------------
    @Test
    public void attachmentsLoadAtEveryStatus() throws Exception {
        for (String lsStatus : new String[]{POQuotationRequestStatus.OPEN, POQuotationRequestStatus.CONFIRMED,
            POQuotationRequestStatus.CANCELLED, POQuotationRequestStatus.VOID}) {
            status(lsStatus);
            ar.mode(EditMode.READY);
            assertEquals(lsStatus, "success", ar.loadAttachments().get("result"));
            assertEquals(lsStatus, 2, ar.getTransactionAttachmentCount());
        }
        assertTrue(ar.fake.calls.contains("ids PQRq " + TRANS_NO));
        assertTrue(ar.fake.calls.contains("download A1.png"));
    }

    @Test
    public void aFileAlreadyHereIsNotDownloadedAgain() throws Exception {
        folder.newFile("A1.png");
        ar.loadAttachments();
        assertFalse(ar.fake.calls.contains("download A1.png"));
        assertTrue(ar.fake.calls.contains("download A2.png"));
    }

    @Test
    public void aFailedDownloadIsReportedAndTheRowsStayListed() throws Exception {
        ar.getTransactionAttachmentCount(); //creates the fake
        ar.fake.downloadResult = err("token expired");
        JSONObject loJSON = ar.loadAttachments();
        assertEquals("error", loJSON.get("result"));
        assertTrue((String) loJSON.get("message"), ((String) loJSON.get("message")).contains("A1.png: token expired"));
        assertEquals(2, ar.getTransactionAttachmentCount());
    }

    @Test
    public void aNewRequestHasNothingToLoad() throws Exception {
        ar.mode(EditMode.ADDNEW);
        ar.addAttachment("quote.png");
        assertEquals("success", ar.loadAttachments().get("result"));
        assertEquals(0, ar.getTransactionAttachmentCount());
        assertTrue(ar.fake.calls.isEmpty());
    }

    @Test
    public void resetOthersClearsTheAttachments() throws Exception {
        ar.loadAttachments();
        ar.resetOthers();
        assertEquals(0, ar.getTransactionAttachmentCount());
    }

    // ---------------------------------------------------------------------
    // Save: prepare, upload, log, errors returned
    // ---------------------------------------------------------------------
    @Test
    public void onlyChangedRowsAreSavedWithTheUserAndDate() throws Exception {
        ar.mode(EditMode.UPDATE);
        ar.loadAttachments();
        ar.removeAttachment(0);
        ar.addAttachment("quote.png");

        assertEquals("success", ar.fake.prepare().get("result"));
        assertEquals("success", ar.saveOthers().get("result"));

        assertEquals(Arrays.asList("A1.png", "quote.png"), ar.fake.saved);
        assertTrue(ar.fake.calls.contains("upload quote.png"));
        assertFalse(ar.fake.calls.contains("upload A1.png"));
        Model_Transaction_Attachment loRemoved = ar.TransactionAttachmentList(0).getModel();
        assertEquals("enc:U001", loRemoved.getModifyingId());
        assertEquals(Timestamp.valueOf("2026-12-22 09:30:00"), loRemoved.getModifiedDate());
        assertEquals(RecordStatus.INACTIVE, loRemoved.getRecordStatus());
        assertEquals("1", ar.TransactionAttachmentList(2).getModel().getSendStatus());
    }

    @Test
    public void prepareFillsTheRowAndRenamesAUsedFileName() throws Exception {
        ar.mode(EditMode.ADDNEW);
        ar.addAttachment("quote.png");
        ar.getTransactionAttachmentCount();
        ar.fake.usedNames.addAll(Arrays.asList("quote.png", "quote_1.png"));
        master.setValue("sBranchCd", "M001");
        master.setValue("sTransNox", "M00126000009");

        assertEquals("success", ar.fake.prepare().get("result"));

        Model_Transaction_Attachment loModel = ar.TransactionAttachmentList(0).getModel();
        assertEquals("quote_2.png", loModel.getFileName());
        assertEquals("M00126000009", loModel.getSourceNo());
        assertEquals("PQRq", loModel.getSourceCode());
        assertEquals(folder.getRoot().getPath(), loModel.getImagePath());
        assertTrue(ar.fake.calls.contains("copy quote.png quote_2.png"));
    }

    @Test
    public void aSaveErrorIsReturnedNotSwallowed() throws Exception {
        ar.mode(EditMode.UPDATE);
        ar.addAttachment("quote.png");
        ar.fake.saveResult = err("Duplicate entry");

        JSONObject loJSON = ar.saveOthers();
        assertEquals("error", loJSON.get("result"));
        assertTrue((String) loJSON.get("message"), ((String) loJSON.get("message")).contains("Duplicate entry"));
    }

    @Test
    public void anUploadErrorIsReturnedAndTheRowIsNotSaved() throws Exception {
        ar.mode(EditMode.UPDATE);
        ar.addAttachment("quote.png");
        ar.fake.uploadResult = err("System error while uploading file quote.png.");

        JSONObject loJSON = ar.saveOthers();
        assertEquals("error", loJSON.get("result"));
        assertEquals("System error while uploading file quote.png.", loJSON.get("message"));
        assertTrue(ar.fake.saved.isEmpty());
    }

    @Test
    public void anExceptionWhileSavingIsReturned() throws Exception {
        ar.mode(EditMode.UPDATE);
        ar.addAttachment("quote.png");
        when(ar.TransactionAttachmentList(0).saveRecord()).thenThrow(new java.sql.SQLException("connection lost"));

        JSONObject loJSON = ar.saveOthers();
        assertEquals("error", loJSON.get("result"));
        assertTrue((String) loJSON.get("message"), ((String) loJSON.get("message")).contains("connection lost"));
    }

    @Test
    public void typeChangesOnlyWhileOpenAndPutASavedRowInUpdate() throws Exception {
        ar.mode(EditMode.UPDATE);
        ar.loadAttachments();
        assertEquals("success", ar.setAttachmentType(0, DocumentType.SALES_INVOICE).get("result"));
        assertEquals(DocumentType.SALES_INVOICE, ar.TransactionAttachmentList(0).getModel().getDocumentType());
        assertEquals(EditMode.UPDATE, ar.TransactionAttachmentList(0).getEditMode());
        assertEquals(EditMode.READY, ar.TransactionAttachmentList(1).getEditMode());
    }
}
