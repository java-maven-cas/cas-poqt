package ph.com.guanzongroup.cas.poqt.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.ServiceLoader;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenEntry;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenProvider;
import org.junit.Test;

public class QuotationScreensTest {

    @Test
    public void providerIsRegistered() {
        boolean found = false;
        for (ScreenProvider provider : ServiceLoader.load(ScreenProvider.class)) {
            found |= provider instanceof QuotationScreens;
        }
        assertTrue(found);
    }

    @Test
    public void everyScreenHasItsFxml() {
        QuotationScreens screens = new QuotationScreens();
        assertEquals("cas-poqt", screens.getModule());
        assertEquals(11, screens.getScreens().size()); //WI-0023 slice 5: the quotation reports
        for (ScreenEntry entry : screens.getScreens()) {
            assertNotNull(entry.getFxml(), QuotationScreens.class.getResource(entry.getFxml()));
        }
    }

    @Test
    public void actionsMatchWhatTheScreensHide() throws Exception {
        //the keys declared for user access are the ones each screen passes to ScreenAccess
        java.io.File loDir = new java.io.File(System.getProperty("poqt.src", "src/main/java"), "ph/com/guanzongroup/cas/poqt/ui");
        org.junit.Assume.assumeTrue("sources not found", loDir.isDirectory());
        for (ScreenEntry entry : new QuotationScreens().getScreens()) {
            String lsSource = new String(java.nio.file.Files.readAllBytes(
                    new java.io.File(loDir, entry.getControllerClass().getSimpleName() + ".java").toPath()), "UTF-8");
            java.util.Set<String> laDeclared = new java.util.TreeSet<>();
            for (ph.com.guanzongroup.appdriver.agent.screen.ScreenAction action : entry.getActions()) {
                laDeclared.add(action.getKey());
            }
            java.util.Set<String> laUsed = new java.util.TreeSet<>();
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\.action\\(\"([A-Z]+)\"").matcher(lsSource);
            while (m.find()) {
                laUsed.add(m.group(1));
            }
            assertEquals(entry.getControllerClass().getSimpleName(), laDeclared, laUsed);
        }
    }
}
