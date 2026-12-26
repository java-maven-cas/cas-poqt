package ph.com.guanzongroup.cas.poqt.controller;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * WI-0023 (rules section 5; SQ-BR-018 to 020, SQ-FR-013): the Confirmed,
 * unexpired quotations of one request (or of related direct quotations) side
 * by side per item, the lowest net price per item, and the award.
 *
 * <p>
 * An item is the requested stock item ({@code sStockIDx}); a line with a
 * substitute keeps the requested item, so it competes for it. A line without a
 * stock item is matched by its description.</p>
 *
 * <p>
 * Net price (<b>Proposed</b>, O4): the unit price less the line discount (rate
 * on the unit price plus the amount), as the quotation computes per line.
 * Header discounts, VAT and freight are shown, not used to pick the
 * lowest.</p>
 */
public final class QuotationComparison {

    /** One quotation's line for an item. */
    public static final class Offer {

        String transNo = "";
        String supplierId = "";
        String supplier = "";
        String term = "";
        double freight;
        Date validity;
        double total;
        String prepared = "";
        int entryNo;
        String stockId = "";
        String description = "";
        String replaceId = "";
        String replaceDescription = "";
        double quantity;
        double unitPrice;
        double discountRate;
        double discountAmount;
        Item item;

        public String getTransactionNo() {
            return transNo;
        }

        public String getSupplier() {
            return supplier;
        }

        public String getTerm() {
            return term;
        }

        public double getFreight() {
            return freight;
        }

        public Date getValidity() {
            return validity;
        }

        public double getTotal() {
            return total;
        }

        public int getEntryNo() {
            return entryNo;
        }

        public String getStockId() {
            return stockId;
        }

        public String getDescription() {
            return description;
        }

        /** The substitute offered, or "". */
        public String getSubstitute() {
            return replaceDescription.isEmpty() ? replaceId : replaceDescription;
        }

        public double getQuantity() {
            return quantity;
        }

        public double getUnitPrice() {
            return unitPrice;
        }

        public double getDiscountRate() {
            return discountRate;
        }

        public double getDiscountAmount() {
            return discountAmount;
        }

        /** The unit price less the line discount (rate and amount, per unit). */
        public double getNetPrice() {
            return unitPrice - (unitPrice * discountRate / 100 + discountAmount);
        }

        public Item getItem() {
            return item;
        }

        /** This line has the item's lowest net price (ties are all lowest). */
        public boolean isLowest() {
            return Math.abs(getNetPrice() - item.getLowestNetPrice()) < 0.00001;
        }

        public boolean isAwarded() {
            return transNo.equals(item.awarded);
        }
    }

    /** One item and its offers. */
    public static final class Item {

        final String key;
        final String description;
        final List<Offer> offers = new ArrayList<>();
        String awarded = "";
        String remarks = "";

        Item(String fsKey, String fsDescription) {
            key = fsKey;
            description = fsDescription;
        }

        public String getKey() {
            return key;
        }

        public String getDescription() {
            return description;
        }

        public List<Offer> getOffers() {
            return Collections.unmodifiableList(offers);
        }

        public double getLowestNetPrice() {
            double lnLowest = Double.MAX_VALUE;
            for (Offer loOffer : offers) {
                lnLowest = Math.min(lnLowest, loOffer.getNetPrice());
            }
            return lnLowest;
        }

        /** The quotation awarded this item, or "". */
        public String getAwarded() {
            return awarded;
        }

        /** Why the item is not awarded to the lowest net price. */
        public String getRemarks() {
            return remarks;
        }

        public Offer getAwardedOffer() {
            for (Offer loOffer : offers) {
                if (loOffer.transNo.equals(awarded)) {
                    return loOffer;
                }
            }
            return null;
        }
    }

    private final Map<String, Item> paItems = new LinkedHashMap<>();
    private final Map<String, List<Offer>> paQuotations = new LinkedHashMap<>();

    /** The item key of a line: the stock item, or the description. */
    static String key(String fsStockId, String fsDescription) {
        String lsStock = fsStockId == null ? "" : fsStockId.trim();
        if (!lsStock.isEmpty()) {
            return lsStock;
        }
        return "D:" + (fsDescription == null ? "" : fsDescription.trim().toLowerCase());
    }

    Offer add(Offer foOffer) {
        String lsKey = key(foOffer.stockId, foOffer.description);
        Item loItem = paItems.computeIfAbsent(lsKey, k -> new Item(k, foOffer.description));
        foOffer.item = loItem;
        loItem.offers.add(foOffer);
        paQuotations.computeIfAbsent(foOffer.transNo, k -> new ArrayList<>()).add(foOffer);
        return foOffer;
    }

    public List<Item> getItems() {
        return new ArrayList<>(paItems.values());
    }

    public Item getItem(String fsKey) {
        return paItems.get(fsKey);
    }

    /** The compared quotation numbers, in load order. */
    public List<String> getQuotations() {
        return new ArrayList<>(paQuotations.keySet());
    }

    /** A quotation's compared lines. */
    public List<Offer> getLines(String fsTransNo) {
        List<Offer> laLines = paQuotations.get(fsTransNo);
        return laLines == null ? new ArrayList<>() : Collections.unmodifiableList(laLines);
    }

    public boolean isEmpty() {
        return paItems.isEmpty();
    }

    /** Awards each item to its lowest net price (the first quotation on a tie). */
    public void awardLowest() {
        for (Item loItem : paItems.values()) {
            for (Offer loOffer : loItem.offers) {
                if (loOffer.isLowest()) {
                    loItem.awarded = loOffer.transNo;
                    loItem.remarks = "";
                    break;
                }
            }
        }
    }

    /**
     * Awards an item to a quotation (SQ-BR-019: one quotation per item). An
     * empty quotation number clears the award. Remarks are kept only when the
     * award is not the lowest net price.
     */
    public boolean award(String fsKey, String fsTransNo, String fsRemarks) {
        Item loItem = paItems.get(fsKey);
        if (loItem == null) {
            return false;
        }
        if (fsTransNo == null || fsTransNo.isEmpty()) {
            loItem.awarded = "";
            loItem.remarks = "";
            return true;
        }
        for (Offer loOffer : loItem.offers) {
            if (loOffer.transNo.equals(fsTransNo)) {
                loItem.awarded = fsTransNo;
                loItem.remarks = loOffer.isLowest() || fsRemarks == null ? "" : fsRemarks.trim();
                return true;
            }
        }
        return false;
    }

    /** The quotations awarded at least one item, in load order. */
    public Set<String> getAwardedQuotations() {
        Set<String> laAwarded = new LinkedHashSet<>();
        for (String lsTransNo : paQuotations.keySet()) {
            for (Offer loOffer : paQuotations.get(lsTransNo)) {
                if (loOffer.isAwarded()) {
                    laAwarded.add(lsTransNo);
                    break;
                }
            }
        }
        return laAwarded;
    }

    /** The entry numbers of a quotation's awarded lines. */
    public Set<Integer> getAwardedEntries(String fsTransNo) {
        Set<Integer> laEntries = new LinkedHashSet<>();
        for (Offer loOffer : getLines(fsTransNo)) {
            if (loOffer.isAwarded()) {
                laEntries.add(loOffer.entryNo);
            }
        }
        return laEntries;
    }

    /** The first offer of a quotation (its header values). */
    public Offer getHeader(String fsTransNo) {
        List<Offer> laLines = paQuotations.get(fsTransNo);
        return laLines == null || laLines.isEmpty() ? null : laLines.get(0);
    }
}
