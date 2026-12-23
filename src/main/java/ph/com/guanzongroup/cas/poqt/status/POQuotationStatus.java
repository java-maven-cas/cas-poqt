package ph.com.guanzongroup.cas.poqt.status;

/**
 * Transaction status codes (cTranStat) of the PO Quotation (same values as
 * org.guanzon.cas.purchasing.status.POQuotationStatus).
 *
 * <p>
 * 0 open, 1 confirmed, 2 approved (shown as SELECTED, WI-0023), 3 cancelled,
 * 4 void, 5 posted (ordered), 9 returned (no longer set, WI-0023). A pending letter (A = 1, B = 2, ...) is a status waiting for
 * matrix approval.</p>
 */
public final class POQuotationStatus {

    public static final String OPEN = "0";
    public static final String CONFIRMED = "1";
    public static final String APPROVED = "2";
    public static final String CANCELLED = "3";
    public static final String VOID = "4";
    public static final String POSTED = "5";
    public static final String RETURNED = "9";

    /**
     * WI-0023 (D4): an encoder's Confirm waiting for a supervisor (the pending
     * letter of CONFIRMED, 64 + 1). A confirmation the authorization matrix
     * holds has the same letter.
     */
    public static final String FOR_APPROVAL = "A";

    private POQuotationStatus() {
    }

    /** True for a confirmation waiting for approval ('A'). */
    public static boolean isPendingConfirmation(String fsStatus) {
        return FOR_APPROVAL.equalsIgnoreCase(fsStatus);
    }

    /**
     * The name shown for a status (WI-0023 D1): 2 is shown as SELECTED, 5 as
     * POSTED; a pending letter as FOR APPROVAL. The codes are unchanged.
     */
    public static String name(String fsStatus) {
        if (fsStatus == null || fsStatus.isEmpty()) {
            return "";
        }
        switch (fsStatus) {
            case OPEN:
                return "OPEN";
            case CONFIRMED:
                return "CONFIRMED";
            case APPROVED:
                return "SELECTED";
            case CANCELLED:
                return "CANCELLED";
            case VOID:
                return "VOID";
            case POSTED:
                return "POSTED";
            case RETURNED:
                return "RETURNED";
            default:
                return "FOR APPROVAL"; //a pending letter
        }
    }

    /**
     * The status names for the screens' status label
     * (JFXUtil.setStatusValue reads the field names): as {@link #name}.
     */
    public static final class Display {

        public static final String OPEN = POQuotationStatus.OPEN;
        public static final String FOR_APPROVAL = POQuotationStatus.FOR_APPROVAL;
        public static final String CONFIRMED = POQuotationStatus.CONFIRMED;
        public static final String SELECTED = POQuotationStatus.APPROVED;
        public static final String CANCELLED = POQuotationStatus.CANCELLED;
        public static final String VOID = POQuotationStatus.VOID;
        public static final String POSTED = POQuotationStatus.POSTED;
        public static final String RETURNED = POQuotationStatus.RETURNED;

        private Display() {
        }
    }

    /** Inventory ledger direction. */
    public static final class Reverse {

        public static final String INCLUDE = "+";
        public static final String EXCLUDE = "-";

        private Reverse() {
        }
    }
}
