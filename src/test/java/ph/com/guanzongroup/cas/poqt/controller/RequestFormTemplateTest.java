package ph.com.guanzongroup.cas.poqt.controller;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import net.sf.jasperreports.engine.JRParameter;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperReport;
import org.junit.Test;

/**
 * WI-0022 (IR-FR-018): the request form template kept in docs/reports (the
 * copy to deploy to the Reports folder) compiles and prints the signatories
 * that exportFile passes.
 */
public class RequestFormTemplateTest {

    @Test
    public void templateCompilesWithSignatories() throws Exception {
        File loFile = new File("docs/reports/POQuotationRequest.jrxml");
        assertTrue("missing " + loFile.getAbsolutePath(), loFile.isFile());
        JasperReport loReport = JasperCompileManager.compileReport(loFile.getPath());
        assertTrue(hasParameter(loReport, "sPreparedBy"));
        assertTrue(hasParameter(loReport, "sApprovedBy"));
    }

    private static boolean hasParameter(JasperReport foReport, String fsName) {
        return Arrays.stream(foReport.getParameters()).map(JRParameter::getName).anyMatch(fsName::equals);
    }
}
