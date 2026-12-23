package ph.com.guanzongroup.cas.poqt.status;

/**
 * Transaction status codes (cTranStat) of the PO Quotation Request (Internal
 * Request).
 *
 * <p>
 * 0 open, 1 confirmed (confirmed and approved, open for supplier quotation),
 * 2 posted (fully served), 3 cancelled, 4 void; 'A' a confirmation waiting
 * for the authorization matrix. Owner decision 2026-12-22
 * (WI-0022): the codes of the Internal Request workbook replace the
 * cas-purchasing codes (2 approved, 5 posted, 9 returned); there is no
 * approved or returned status any more. Saved rows with the old codes are
 * converted by a data script (old 2 to 1, 5 to 2, 9 to 0).</p>
 */
public final class POQuotationRequestStatus {

    public static final String OPEN = "0";
    public static final String CONFIRMED = "1";
    public static final String POSTED = "2";
    public static final String CANCELLED = "3";
    public static final String VOID = "4";

    /**
     * An encoder's confirmation waiting for the authorization matrix (the
     * pending letter of CONFIRMED, 64 + 1). It shows in the approval queue.
     */
    public static final String FOR_APPROVAL = "A";

    private POQuotationRequestStatus() {
    }

    /** True for a confirmation waiting for approval. */
    public static boolean isPendingConfirmation(String fsStatus) {
        return FOR_APPROVAL.equalsIgnoreCase(fsStatus);
    }

    /** Inventory ledger direction. */
    public static final class Reverse {

        public static final String INCLUDE = "+";
        public static final String EXCLUDE = "-";

        private Reverse() {
        }
    }
}
