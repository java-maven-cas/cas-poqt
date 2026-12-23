package ph.com.guanzongroup.cas.poqt.validator;

import org.json.simple.JSONObject;
import ph.com.guanzongroup.cas.poqt.status.POQuotationRequestStatus;
import ph.com.guanzongroup.cas.poqt.utility.Results;

/**
 * Which status changes a quotation request allows (Internal Request workbook,
 * WI-0022).
 *
 * <ul>
 * <li>saving (OPEN): an Open request only (IR-BR-012);</li>
 * <li>FOR_APPROVAL ('A'): an encoder submits an Open request for approval;</li>
 * <li>CONFIRMED: from Open (a supervisor or higher confirms), or approving a
 * submitted request ('A') (IR-BR-013, IR-FR-010);</li>
 * <li>VOID: from Open (IR-BR-018), or disapproving a confirmation waiting for
 * approval (IR-BR-016);</li>
 * <li>CANCELLED and POSTED: from Confirmed (IR-BR-019, IR-BR-021).</li>
 * </ul>
 *
 * <p>
 * The quotation keeps its own codes in {@link QuotationStatusRules}.</p>
 */
public final class QuotationRequestStatusRules {

    private QuotationRequestStatusRules() {
    }

    public static JSONObject validateStatusChange(String fsCurrent, String fsNew) {
        String lsCurrent = fsCurrent == null ? "" : fsCurrent.toUpperCase();
        String lsNew = fsNew == null ? "" : fsNew;
        boolean lbOpen = POQuotationRequestStatus.OPEN.equals(lsCurrent);
        boolean lbPending = POQuotationRequestStatus.isPendingConfirmation(lsCurrent);
        boolean lbConfirmed = POQuotationRequestStatus.CONFIRMED.equals(lsCurrent);

        switch (lsNew) {
            case POQuotationRequestStatus.FOR_APPROVAL:
                if (lbPending) {
                    return Results.error("Transaction was already submitted for approval.");
                }
                return lbOpen
                        ? Results.success()
                        : Results.error("Only an open request can be submitted for approval.");
            case POQuotationRequestStatus.OPEN:
                return lbOpen
                        ? Results.success()
                        : Results.error("Only an open request can be changed.");
            case POQuotationRequestStatus.CONFIRMED:
                if (lbConfirmed) {
                    return Results.error("Transaction was already confirmed.");
                }
                return lbOpen || lbPending
                        ? Results.success()
                        : Results.error("Transaction confirmation failed! Please check transaction status.");
            case POQuotationRequestStatus.POSTED:
                if (lsNew.equals(lsCurrent)) {
                    return Results.error("Transaction was already posted.");
                }
                return lbConfirmed
                        ? Results.success()
                        : Results.error("Transaction posting failed! Please check transaction status.");
            case POQuotationRequestStatus.CANCELLED:
                if (lsNew.equals(lsCurrent)) {
                    return Results.error("Transaction was already CANCELLED.");
                }
                return lbConfirmed
                        ? Results.success()
                        : Results.error("Only a confirmed request can be cancelled.");
            case POQuotationRequestStatus.VOID:
                if (lsNew.equals(lsCurrent)) {
                    return Results.error("Transaction was already tagged VOID.");
                }
                return lbOpen || lbPending
                        ? Results.success()
                        : Results.error("Only an open request can be voided.");
            default:
                return Results.error("Unknown transaction status.");
        }
    }
}
