package ph.com.guanzongroup.cas.poqt.controller;

import java.util.Date;
import ph.com.guanzongroup.cas.poqt.status.POQuotationStatus;

/**
 * WI-0022 (IR-FR-021, IR-SF-016): one included line of a supplier quotation
 * made from a request, for the request's "Quotations" list.
 */
public final class LinkedQuotation {

    private final String transactionNo;
    private final Date transactionDate;
    private final String supplier;
    private final String status;
    private final Date validity;
    private final String item;
    private final double quantity;
    private final double unitPrice;

    public LinkedQuotation(String fsTransactionNo, Date fdTransactionDate, String fsSupplier, String fsStatus,
            Date fdValidity, String fsItem, double fnQuantity, double fnUnitPrice) {
        transactionNo = fsTransactionNo;
        transactionDate = fdTransactionDate;
        supplier = fsSupplier == null ? "" : fsSupplier;
        status = fsStatus == null ? "" : fsStatus;
        validity = fdValidity;
        item = fsItem == null ? "" : fsItem;
        quantity = fnQuantity;
        unitPrice = fnUnitPrice;
    }

    public String getTransactionNo() {
        return transactionNo;
    }

    public Date getTransactionDate() {
        return transactionDate;
    }

    public String getSupplier() {
        return supplier;
    }

    /** The quotation's status code (cTranStat). */
    public String getStatus() {
        return status;
    }

    /** The quotation's status name. */
    public String getStatusName() {
        return statusName(status);
    }

    public Date getValidity() {
        return validity;
    }

    /** The quoted item: the description, with the substitute when one is offered. */
    public String getItem() {
        return item;
    }

    public double getQuantity() {
        return quantity;
    }

    public double getUnitPrice() {
        return unitPrice;
    }

    /** Name of a supplier quotation status code. */
    public static String statusName(String fsStatus) {
        //WI-0023 (D1): 2 is shown as SELECTED
        return fsStatus == null ? "" : POQuotationStatus.name(fsStatus);
    }
}
