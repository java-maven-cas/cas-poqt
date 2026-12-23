package ph.com.guanzongroup.cas.poqt.ui;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.view.JasperViewer;
import ph.com.guanzongroup.appdriver.agent.ShowMessageFX;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.cas.poqt.controller.POQuotationRequest;
import ph.com.guanzongroup.cas.poqt.controller.RequestReports;

/**
 * WI-0022 (IR-FR-018, IR-FR-013, IR-SF-015): the report screen's report
 * choice. "Register" is the existing register (summary / detailed); the others
 * are built by {@link RequestReports} and shown in the report viewer.
 */
final class RequestOtherReports {

    static final String REGISTER = "Register";
    static final String OUTSTANDING = "Outstanding (unserved)";
    static final String OVERDUE = "Overdue only";
    static final String SUMMARY = "Summary by branch";
    static final String[] CHOICES = {REGISTER, OUTSTANDING, OVERDUE, SUMMARY};

    private RequestOtherReports() {
    }

    static boolean isRegister(Object foChoice) {
        return foChoice == null || REGISTER.equals(foChoice.toString());
    }

    /** Loads and shows the chosen report; messages go to the user. */
    static void show(GRiderCAS foApp, POQuotationRequest foRequest, String fsChoice, String fsCompany,
            String fsDateFrom, String fsDateTo, String fsModule) {
        if (fsDateFrom == null || fsDateTo == null || fsDateFrom.isEmpty() || fsDateTo.isEmpty()) {
            ShowMessageFX.Warning(null, fsModule, "Please set the date range.");
            return;
        }
        RequestReports.Filter loFilter = new RequestReports.Filter(fsDateFrom, fsDateTo,
                foRequest.getSearchIndustry(), foRequest.getSearchCategory(), foRequest.getSearchBranch(),
                foRequest.getSearchDestination(), foRequest.getSearchDepartment());
        String lsSubtitle = subtitle(fsDateFrom, fsDateTo, foRequest);
        try {
            JasperPrint loPrint;
            int lnRows;
            if (SUMMARY.equals(fsChoice)) {
                List<RequestReports.SummaryLine> laRows = RequestReports.summary(foApp, loFilter);
                lnRows = laRows.size();
                loPrint = RequestReports.fillSummary(fsCompany, lsSubtitle, laRows);
            } else {
                List<RequestReports.OutstandingLine> laRows = RequestReports.outstanding(foApp, loFilter);
                if (OVERDUE.equals(fsChoice)) {
                    laRows = RequestReports.overdueOnly(laRows);
                    lsSubtitle = "Overdue only. " + lsSubtitle;
                }
                lnRows = laRows.size();
                loPrint = RequestReports.fillOutstanding(fsCompany, lsSubtitle, laRows);
            }
            if (lnRows == 0) {
                ShowMessageFX.Information(null, fsModule, "No record found.");
                return;
            }
            SwingUtilities.invokeLater(() -> JasperViewer.viewReport(loPrint, false));
        } catch (SQLException | JRException ex) {
            Logger.getLogger(RequestOtherReports.class.getName()).log(Level.SEVERE, null, ex);
            ShowMessageFX.Error(null, fsModule, MiscUtil.getException(ex));
        }
    }

    static String subtitle(String fsDateFrom, String fsDateTo, POQuotationRequest foRequest) {
        DateTimeFormatter loOut = DateTimeFormatter.ofPattern("MMMM d, yyyy");
        StringBuilder loText = new StringBuilder("Requests dated ")
                .append(LocalDate.parse(fsDateFrom).format(loOut)).append(" - ")
                .append(LocalDate.parse(fsDateTo).format(loOut));
        filter(loText, "Industry", foRequest.getSearchIndustry());
        filter(loText, "Category", foRequest.getSearchCategory());
        filter(loText, "Branch", foRequest.getSearchBranch());
        filter(loText, "Destination", foRequest.getSearchDestination());
        filter(loText, "Department", foRequest.getSearchDepartment());
        return loText.toString();
    }

    private static void filter(StringBuilder foText, String fsName, String fsValue) {
        if (fsValue != null && !fsValue.trim().isEmpty()) {
            foText.append("; ").append(fsName).append(": ").append(fsValue.trim());
        }
    }
}
