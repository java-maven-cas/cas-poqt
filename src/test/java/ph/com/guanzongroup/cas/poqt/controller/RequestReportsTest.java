package ph.com.guanzongroup.cas.poqt.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.Mockito.when;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.row;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.rows;

import java.sql.Date;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import net.sf.jasperreports.engine.JasperPrint;
import org.junit.Test;

/** WI-0022 section 10: the outstanding, overdue and branch summary reports. */
public class RequestReportsTest extends RequestTestBase {

    private static RequestReports.Filter filter() {
        return new RequestReports.Filter("2026-11-01", "2026-11-30", "General", "", "Main", null, " ");
    }

    @Test
    public void filtersAndScope() {
        String lsSQL = RequestReports.outstandingSQL(filter());
        assertTrue(lsSQL, lsSQL.contains("a.cTranStat = '1'"));
        assertTrue(lsSQL, lsSQL.contains("a.dTransact BETWEEN '2026-11-01' AND '2026-11-30'"));
        assertTrue(lsSQL, lsSQL.contains("d.sDescript LIKE '%General%'"));
        assertTrue(lsSQL, lsSQL.contains("g.sBranchNm LIKE '%Main%'"));
        assertFalse(lsSQL, lsSQL.contains("j.sDescript LIKE")); //empty filter
        assertFalse(lsSQL, lsSQL.contains("f.sDeptName LIKE")); //blank filter
        assertTrue(lsSQL, lsSQL.contains("HAVING nQuantity > nServedxx"));
        assertTrue(lsSQL, lsSQL.contains("qm.sSourceCd = 'POQR'"));

        String lsSummary = RequestReports.summarySQL(filter());
        assertTrue(lsSummary, lsSummary.contains("GROUP BY xBranchNm, xIndustry, xCategory"));
        assertTrue(lsSummary, lsSummary.contains("= 'A', 1, 0)) nForAppvl"));
        assertFalse(lsSummary, lsSummary.contains("a.cTranStat = '1'")); //every status
    }

    @Test
    public void outstandingAndOverdue() throws Exception {
        //server date 2026-11-26 (RequestTestBase)
        when(gr.executeQuery(RequestReports.outstandingSQL(filter()))).thenReturn(rows(
                row("sTransNox", "R1", "dTransact", Date.valueOf("2026-11-02"), "dExpPurch", Date.valueOf("2026-11-20"),
                        "xBranchNm", "Main", "xDestintn", "Main", "xDeptName", "IT", "xCategLv2", "Supplies",
                        "xItemDesc", "Pen", "nQuantity", 10.0, "nServedxx", 4.0),
                row("sTransNox", "R2", "dTransact", Date.valueOf("2026-11-03"), "dExpPurch", Date.valueOf("1900-01-01"),
                        "xBranchNm", "Main", "xDestintn", "Main", "xDeptName", "IT", "xCategLv2", "Supplies",
                        "xItemDesc", "Ink", "nQuantity", 2.0, "nServedxx", 0.0)));
        List<RequestReports.OutstandingLine> laRows = RequestReports.outstanding(gr, filter());
        assertEquals(2, laRows.size());
        assertEquals(6.0, laRows.get(0).getUnserved(), 0.001);
        assertTrue(laRows.get(0).isOverdue());
        assertEquals("OVERDUE", laRows.get(0).getOverdueText());
        assertEquals("11/20/2026", laRows.get(0).getExpectedDate());
        assertFalse(laRows.get(1).isOverdue()); //no expected date
        assertEquals("", laRows.get(1).getExpectedDate());
        assertEquals(1, RequestReports.overdueOnly(laRows).size());

        JasperPrint loPrint = RequestReports.fillOutstanding("Company", "Requests dated", laRows);
        assertNotNull(loPrint);
        assertEquals(1, loPrint.getPages().size());
    }

    @Test
    public void summary() throws Exception {
        when(gr.executeQuery(RequestReports.summarySQL(filter()))).thenReturn(rows(
                row("xBranchNm", "Main", "xIndustry", "General", "xCategory", "Supplies",
                        "nOpenxxxx", 1, "nForAppvl", 2, "nConfirmd", 3, "nPostedxx", 4, "nCancelld", 0, "nVoidxxxx", 1,
                        "nEstAmtxx", 1500.5)));
        List<RequestReports.SummaryLine> laRows = RequestReports.summary(gr, filter());
        assertEquals(1, laRows.size());
        assertEquals(Integer.valueOf(11), laRows.get(0).getTotal());
        assertEquals(Integer.valueOf(2), laRows.get(0).getForApproval());
        assertEquals(1500.5, laRows.get(0).getEstimated(), 0.001);
        assertNotNull(RequestReports.fillSummary("Company", "", laRows));
        assertNotNull(RequestReports.fillSummary("Company", "", Arrays.asList())); //no data page
    }

    @Test
    public void queryFailureIsReported() throws Exception {
        when(gr.executeQuery(RequestReports.summarySQL(filter()))).thenReturn(null);
        try {
            RequestReports.summary(gr, filter());
            fail("expected an error");
        } catch (SQLException ex) {
            assertEquals("Unable to load the report.", ex.getMessage());
        }
    }
}
