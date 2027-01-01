import java.awt.Component;
import java.awt.Container;
import java.awt.EventQueue;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.InputEvent;
import java.io.File;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.function.Predicate;
import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JTree;
import javax.swing.text.JTextComponent;
import org.parosproxy.paros.control.Control;
import org.parosproxy.paros.core.scanner.Alert;
import org.parosproxy.paros.extension.history.ExtensionHistory;
import org.parosproxy.paros.model.HistoryReference;
import org.parosproxy.paros.network.HttpMessage;
import org.parosproxy.paros.network.HttpSender;
import org.parosproxy.paros.view.View;
import org.zaproxy.zap.extension.alert.AlertNode;
import org.zaproxy.zap.extension.alert.ExtensionAlert;

/** Starts ZAP with its window and uses the add-on with the mouse and the real components. */
public class Drive {

    private static Robot robot;
    private static File shots;
    private static String site;
    private static String proxy;

    public static void main(String[] args) throws Exception {
        String phase = args[0];
        shots = new File(args[1]);
        site = "http://127.0.0.1:" + args[2] + "/shop?id=7";
        proxy = "http://127.0.0.1:" + args[3];
        robot = new Robot();
        robot.setAutoDelay(40);
        Thread driver =
                new Thread(
                        () -> {
                            try {
                                waitFor("the main window", () -> View.isInitialised() && View.getSingleton().getMainFrame().isVisible() && tools() != null);
                                Thread.sleep(3000);
                                ui(() -> { View.getSingleton().getMainFrame().setBounds(new Rectangle(Toolkit.getDefaultToolkit().getScreenSize())); return null; });
                                Thread.sleep(1000);
                                if (phase.equals("first")) first();
                                else second();
                                System.out.println("PASS " + phase);
                                Control.getSingleton().exit(true, null);
                                Thread.sleep(8000);
                                Runtime.getRuntime().halt(0);
                            } catch (Throwable e) {
                                e.printStackTrace();
                                shot("failed");
                                Runtime.getRuntime().halt(1);
                            }
                        });
        driver.setDaemon(true);
        driver.start();
        org.zaproxy.zap.ZAP.main(Arrays.copyOfRange(args, 4, args.length));
    }

    private static void first() throws Exception {
        HttpMessage message = new HttpMessage(new org.apache.commons.httpclient.URI(site, true));
        message.getRequestHeader().setHeader("Cookie", "PHPSESSID=requestsecret");
        new HttpSender(HttpSender.MANUAL_REQUEST_INITIATOR).sendAndReceive(message);
        Control.getSingleton()
                .getExtensionLoader()
                .getExtension(ExtensionHistory.class)
                .addHistory(message, HistoryReference.TYPE_ZAP_USER);
        ExtensionAlert alerts =
                Control.getSingleton().getExtensionLoader().getExtension(ExtensionAlert.class);
        waitFor("an alert of ZAP about the server version", () -> leaf("Server Leaks Version") != null);

        // Without a key: a message, then the options.
        EventQueue.invokeLater(() -> tools().doClick());
        waitFor("the message about the key", () -> label("Enter an API key") != null);
        press("OK");
        Component field = waitForComponent("the key field", c -> "automatio.apiKey".equals(c.getName()) && c.isShowing());
        ui(() -> { ((JTextComponent) field).setText("aut_ test"); return null; });
        press("OK");
        waitFor("the refusal of a wrong key", () -> label("This is not an API key") != null);
        shot("options");
        press("OK", "This is not an API key");
        ui(() -> { ((JTextComponent) field).setText(" aut_test "); return null; });
        press("OK");
        waitFor("the options to close", () -> !field.isShowing());

        // An alert.
        alerts.setAlertTabFocus();
        openMenu(tree -> leaf("Server Leaks Version"));
        shot("menu");
        clickMenu("AI Assisted", "Ask Automatio About This Alert...");
        JTextComponent question = text("automatio.ask.question");
        JTextComponent material = text("automatio.ask.material");
        check("the evidence is in the text", material.getText().contains("nginx/1.18.0"));
        check("the host is hidden", material.getText().contains("URL: http://target.example:"));
        check("the parameter is hidden", material.getText().contains("?id=…"));
        press("Ask");
        waitFor("the demand for a question", () -> label("Write a question") != null);
        press("OK", "Write a question");
        JComboBox<?> examples = (JComboBox<?>) find(c -> c instanceof JComboBox<?> box && c.isShowing() && box.getItemCount() == 4 && String.valueOf(box.getItemAt(1)).startsWith("What does this alert mean"));
        ui(() -> { examples.setSelectedIndex(2); return null; });
        check("an example fills the question", question.getText().startsWith("Which public advisories"));
        AbstractButton host = (AbstractButton) find(c -> c instanceof javax.swing.JCheckBox && c.isShowing() && c.getParent() == find(d -> d == examples).getParent());
        click(host);
        check("the host can be shown", ui(material::getText).contains("http://127.0.0.1:"));
        click(host);
        check("and hidden again", !ui(material::getText).contains("127.0.0.1"));
        shot("question");
        mode("hold");
        press("Ask");
        waitFor("the question to arrive", () -> state().contains("\"url\":\"/api/v1/agent/job-1\""));
        String sent = state();
        check("the key is sent", sent.contains("\"key\":\"Bearer aut_test\""));
        check("no cookie is sent", !sent.contains("\"cookie\""));
        check("the question is sent", sent.contains("{\"goal\":\"Which public advisories") || sent.contains("\"goal\":\"Which public advisories"));
        check("the address of the site is not sent", !sent.contains("127.0.0.1"));
        check("the tab says so", answer().contains("The agent is working"));
        mode("answer");
        waitFor("the answer", () -> answer().contains("Two advisories"));
        check("markup in the answer is text", answer().contains("&lt;img"));
        check("no picture is in the answer", !answer().contains("<img"));
        check("no script link is in the answer", !answer().contains("javascript:"));
        shot("answer");
        click(button("automatio.copy"));
        check("Copy gives the Markdown", String.valueOf(Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor)).startsWith("## Two advisories"));
        click(button("automatio.addtoalert"));
        waitFor("the answer in the alert", () -> leaf("Server Leaks Version").getUserObject().getOtherInfo().contains("## Two advisories"));
        int id = leaf("Server Leaks Version").getUserObject().getAlertId();
        check("the alert in the database has it too", org.parosproxy.paros.model.Model.getSingleton().getDb().getTableAlert().read(id).getOtherInfo().contains("Two advisories"));
        shot("alert");

        // A message, by way of the History tab; the server is away for a while.
        mode("503");
        Component history = find(c -> "History Table".equals(c.getName()) || c.getClass().getName().contains("HistoryReferencesTable"));
        click(find(c -> c instanceof javax.swing.JTabbedPane pane && c.isShowing() && pane.indexOfTab("History") >= 0), "History");
        javax.swing.JTable table = (javax.swing.JTable) history;
        waitFor("the history", () -> table.isShowing() && table.getRowCount() > 0);
        Rectangle cell = ui(() -> table.getCellRect(0, 2, true));
        mouse(table, new Point(cell.x + 20, cell.y + 5), InputEvent.BUTTON1_DOWN_MASK);
        mouse(table, new Point(cell.x + 20, cell.y + 5), InputEvent.BUTTON3_DOWN_MASK);
        clickMenu("AI Assisted", "Ask Automatio About This Message...");
        JTextComponent headers = text("automatio.ask.material");
        check("the headers are in the text", headers.getText().contains("X-Powered-By: PHP/8.1.2"));
        check("no cookie is in the text", !headers.getText().contains("secret"));
        check("no body is in the text", !headers.getText().contains("private body"));
        ui(() -> { text("automatio.ask.question").setText("<html><b>What is this?"); return null; });
        shot("message");
        press("Ask");
        waitFor("the trouble to show", () -> answer().contains("automatio.ai has a problem (503)"));
        check("a question with markup is text in the list", answer().contains("&lt;html&gt;"));
        shot("trouble");
        mode("answer");
        ui(() -> { Control.getSingleton().getMenuToolsControl(); return null; });
        waitFor("the second answer", () -> answer().contains("Two advisories"));
        check("an answer about a message is not for an alert", !button("automatio.addtoalert").isEnabled());

        // One question goes on after a restart.
        mode("hold");
        click(button("automatio.new"));
        check("nothing else is asked for without a message", text("automatio.ask.material") == null);
        ui(() -> { text("automatio.ask.question").setText("What is new in the OWASP Top Ten?"); return null; });
        press("Ask");
        waitFor("the third question to arrive", () -> state().contains("/job-3"));
        check("nobody else was asked", state().contains("\"others\":[]"));
    }

    private static void second() throws Exception {
        showTab();
        JList<?> list = (JList<?>) find(c -> "automatio.questions".equals(c.getName()));
        check("the three questions are still there", list.getModel().getSize() == 3);
        ui(() -> { list.setSelectedIndex(0); return null; });
        check("the last one is running", answer().contains("The agent is working"));
        mode("answer");
        waitFor("its answer", () -> answer().contains("Two advisories"));
        mode("401");
        click(button("automatio.new"));
        ui(() -> { text("automatio.ask.question").setText("And now?"); return null; });
        press("Ask");
        waitFor("the word about the key", () -> answer().contains("The API key is wrong"));
        click(button("automatio.remove"));
        waitFor("the question to go", () -> list.getModel().getSize() == 3);
        check("nothing is chosen", answer().contains("No questions yet") || answer().contains("New question"));

        // The add-on goes and comes back while ZAP runs.
        var loader = org.zaproxy.zap.control.ExtensionFactory.getAddOnLoader();
        var addOn = loader.getAddOnCollection().getAddOn("automatio");
        java.nio.file.Path file = addOn.getFile().toPath();
        byte[] content = java.nio.file.Files.readAllBytes(file);
        boolean removed = ui(() -> loader.removeAddOn(addOn, false, null));
        check("the add-on can be unloaded", removed && tools() == null && find(c -> "automatio.questions".equals(c.getName())) == null);
        check("its thread ended", Thread.getAllStackTraces().keySet().stream().noneMatch(t -> t.getName().equals("ZAP-Automatio")));
        java.nio.file.Files.write(file, content);
        var again = org.zaproxy.zap.control.AddOn.createAddOn(file).get();
        ui(() -> { loader.addAddon(again); return null; });
        waitFor("the add-on to come back", () -> tools() != null);
        showTab();
        check("with its questions", ((JList<?>) find(c -> "automatio.questions".equals(c.getName()))).getModel().getSize() == 3);
    }

    // --- the components

    private static JMenuItem tools() {
        for (Component item : View.getSingleton().getMainFrame().getMainMenuBar().getMenuTools().getMenuComponents()) {
            if (item instanceof JMenuItem entry && "Ask Automatio...".equals(entry.getText())) return entry;
        }
        return null;
    }

    /** As the green plus after the tabs does. */
    private static void showTab() throws Exception {
        var extension = Control.getSingleton().getExtensionLoader().getExtension("ExtensionAutomatio");
        var field = extension.getClass().getDeclaredField("panel");
        field.setAccessible(true);
        var panel = (org.parosproxy.paros.extension.AbstractPanel) field.get(extension);
        ui(() -> { panel.setTabFocus(); return null; });
        Thread.sleep(500);
    }

    private static AlertNode leaf(String name) {
        JTree tree = (JTree) find(c -> "treeAlert".equals(c.getName()));
        if (tree == null) return null;
        List<AlertNode> found = new ArrayList<>();
        collect((AlertNode) tree.getModel().getRoot(), name, found);
        return found.isEmpty() ? null : found.get(0);
    }

    private static void collect(AlertNode node, String name, List<AlertNode> found) {
        Alert alert = node.getUserObject();
        if (node.isLeaf() && alert != null && alert.getName().startsWith(name)) found.add(node);
        for (int i = 0; i < node.getChildCount(); i++) collect(node.getChildAt(i), name, found);
    }

    private interface Chooser { AlertNode choose(JTree tree); }

    private static void openMenu(Chooser chooser) throws Exception {
        JTree tree = (JTree) find(c -> "treeAlert".equals(c.getName()));
        var path = new javax.swing.tree.TreePath(chooser.choose(tree).getPath());
        ui(() -> { tree.expandPath(path.getParentPath()); tree.scrollPathToVisible(path); tree.setSelectionPath(path); return null; });
        Thread.sleep(800);
        Rectangle row = ui(() -> tree.getPathBounds(path));
        mouse(tree, new Point(row.x + 20, row.y + row.height / 2), InputEvent.BUTTON3_DOWN_MASK);
    }

    private static void clickMenu(String parent, String item) throws Exception {
        JMenuItem menu = (JMenuItem) waitForComponent("the menu " + parent, c -> c instanceof JMenuItem m && m.isShowing() && parent.equals(m.getText()));
        mouse(menu, new Point(20, 8), 0);
        JMenuItem entry = (JMenuItem) waitForComponent("the menu item " + item, c -> c instanceof JMenuItem m && m.isShowing() && item.equals(m.getText()));
        shot("menu-open");
        mouse(entry, new Point(20, 8), InputEvent.BUTTON1_DOWN_MASK);
        waitFor("the dialog", () -> text("automatio.ask.question") != null);
    }

    /** The fields of ZAP's dialogs have no names: they are told apart by the text before them. */
    private static JTextComponent text(String key) {
        String label = org.parosproxy.paros.Constant.messages.getString(key);
        JLabel found = (JLabel) find(c -> c instanceof JLabel l && l.isShowing() && label.equals(l.getText()));
        if (found == null) return null;
        Component field = found.getLabelFor();
        return (JTextComponent) (field instanceof JTextComponent ? field : find((Container) field, c -> c instanceof JTextComponent));
    }

    private static AbstractButton button(String name) {
        return (AbstractButton) find(c -> name.equals(c.getName()));
    }

    private static Component label(String text) {
        return find(c -> c.isShowing() && (c instanceof JLabel l && l.getText() != null && l.getText().contains(text) || c instanceof JTextComponent t && t.getText().contains(text)));
    }

    private static String answer() {
        try {
            return ui(() -> ((JEditorPane) find(c -> "automatio.answer".equals(c.getName()))).getText());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static void press(String text) throws Exception {
        press(text, null);
    }

    private static void press(String text, String near) throws Exception {
        Container window = near == null ? null : javax.swing.SwingUtilities.getWindowAncestor(label(near));
        Predicate<Component> isIt = c -> c instanceof AbstractButton b && b.isShowing() && text.equals(b.getText());
        click(window == null ? waitForComponent("the button " + text, isIt) : find(window, isIt));
    }

    private static void click(Component component) throws Exception {
        mouse(component, new Point(component.getWidth() / 2, component.getHeight() / 2), InputEvent.BUTTON1_DOWN_MASK);
    }

    private static void click(Component tabs, String title) throws Exception {
        javax.swing.JTabbedPane pane = (javax.swing.JTabbedPane) tabs;
        ui(() -> { pane.setSelectedIndex(pane.indexOfTab(title)); return null; });
        Thread.sleep(500);
    }

    private static void mouse(Component component, Point point, int buttonMask) throws Exception {
        Point origin = ui(component::getLocationOnScreen);
        robot.mouseMove(origin.x + point.x, origin.y + point.y);
        if (buttonMask != 0) {
            robot.mousePress(buttonMask);
            robot.mouseRelease(buttonMask);
        }
        robot.waitForIdle();
        Thread.sleep(500);
    }

    private static Component find(Predicate<Component> isIt) {
        for (Window window : Window.getWindows()) {
            Component found = window.isShowing() ? find(window, isIt) : null;
            if (found != null) return found;
        }
        return null;
    }

    private static Component find(Container container, Predicate<Component> isIt) {
        for (Component child : container.getComponents()) {
            if (isIt.test(child)) return child;
            Component found = child instanceof Container inner ? find(inner, isIt) : null;
            if (found != null) return found;
        }
        return null;
    }

    // --- waiting and checking

    private static Component waitForComponent(String what, Predicate<Component> isIt) throws Exception {
        waitFor(what, () -> find(isIt) != null);
        return find(isIt);
    }

    private static void waitFor(String what, Callable<Boolean> isTrue) throws Exception {
        long end = System.currentTimeMillis() + 60_000;
        while (!ui(isTrue)) {
            if (System.currentTimeMillis() > end) throw new AssertionError("Waited in vain for " + what);
            Thread.sleep(200);
        }
        System.out.println("  ok: " + what);
    }

    private static void check(String what, boolean isTrue) {
        if (!isTrue) throw new AssertionError("Not true: " + what);
        System.out.println("  ok: " + what);
    }

    private static <T> T ui(Callable<T> action) throws Exception {
        if (EventQueue.isDispatchThread()) return action.call();
        FutureTask<T> task = new FutureTask<>(action);
        EventQueue.invokeLater(task);
        return task.get();
    }

    private static void mode(String mode) throws Exception {
        get("/mode/" + mode);
    }

    private static String state() throws Exception {
        return get("/state");
    }

    private static String get(String path) throws Exception {
        return HttpClient.newHttpClient()
                .send(HttpRequest.newBuilder(URI.create(proxy + path)).build(), BodyHandlers.ofString())
                .body();
    }

    private static void shot(String name) {
        try {
            Thread.sleep(600);
            Rectangle screen = new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());
            ImageIO.write(robot.createScreenCapture(screen), "png", new File(shots, name + ".png"));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
