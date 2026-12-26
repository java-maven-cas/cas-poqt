package ph.com.guanzongroup.cas.poqt.controller;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import org.json.simple.JSONObject;
import org.junit.Before;
import org.junit.Test;
import ph.com.guanzongroup.appdriver.agent.MatrixAuthChecker;
import ph.com.guanzongroup.appdriver.base.GConnectionCAS;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;

/**
 * QuotationTransaction.authorize closes the transaction MatrixAuthChecker.authTrans
 * leaves open (Quotation - Confirm: "Guanzon Object Execution Sequence Error",
 * 2026-12-26).
 */
public class MatrixAuthorizeTest {

    private GRiderCAS gr;
    private Connection con;
    private MatrixAuthChecker check;

    @Before
    public void setUp() {
        gr = mock(GRiderCAS.class);
        GConnectionCAS gc = mock(GConnectionCAS.class);
        con = mock(Connection.class);
        check = mock(MatrixAuthChecker.class);
        when(gr.getGConnection()).thenReturn(gc);
        when(gc.getConnection()).thenReturn(con);
    }

    @SuppressWarnings("unchecked")
    private static JSONObject result(String fsResult) {
        JSONObject lo = new JSONObject();
        lo.put("result", fsResult);
        return lo;
    }

    @Test
    public void anApprovalLeftOpenIsCommitted() throws Exception {
        when(con.getAutoCommit()).thenReturn(true, false); //authTrans began and did not close
        when(check.authTrans("PO*S", "U1")).thenReturn(result("success"));

        assertEquals("success", QuotationTransaction.authorize(gr, check, "PO*S", "U1").get("result"));
        verify(gr).commitTrans();
        verify(gr, never()).rollbackTrans();
    }

    @Test
    public void anErrorLeftOpenIsRolledBack() throws Exception {
        when(con.getAutoCommit()).thenReturn(true, false); //"already approved" also returns open
        when(check.authTrans("PO*S", "U1")).thenReturn(result("error"));

        assertEquals("error", QuotationTransaction.authorize(gr, check, "PO*S", "U1").get("result"));
        verify(gr).rollbackTrans();
        verify(gr, never()).commitTrans();
    }

    @Test
    public void nothingIsDoneWhenAuthTransClosedItsOwn() throws Exception {
        when(con.getAutoCommit()).thenReturn(true, true); //not authorized: authTrans rolled back itself
        when(check.authTrans("PO*S", "U1")).thenReturn(result("error"));

        QuotationTransaction.authorize(gr, check, "PO*S", "U1");
        verify(gr, never()).commitTrans();
        verify(gr, never()).rollbackTrans();
    }

    @Test
    public void theCallersTransactionIsLeftToTheCaller() throws Exception {
        when(con.getAutoCommit()).thenReturn(false, false);
        when(check.authTrans("PO*S", "U1")).thenReturn(result("success"));

        QuotationTransaction.authorize(gr, check, "PO*S", "U1");
        verify(gr, never()).commitTrans();
        verify(gr, never()).rollbackTrans();
    }
}
