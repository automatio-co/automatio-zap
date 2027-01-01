/*
 * Copyright (c) 2027 Automatio OÜ
 *
 * SPDX-License-Identifier: MIT
 */
package ai.automatio.zap;

import java.awt.EventQueue;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.parosproxy.paros.Constant;
import org.parosproxy.paros.control.Control;
import org.parosproxy.paros.control.Control.Mode;
import org.parosproxy.paros.core.scanner.Alert;
import org.parosproxy.paros.db.DatabaseException;
import org.parosproxy.paros.extension.Extension;
import org.parosproxy.paros.extension.ExtensionAdaptor;
import org.parosproxy.paros.extension.ExtensionHook;
import org.parosproxy.paros.extension.SessionChangedListener;
import org.parosproxy.paros.model.Session;
import org.parosproxy.paros.network.HttpMalformedHeaderException;
import org.zaproxy.zap.extension.alert.ExtensionAlert;
import org.zaproxy.zap.extension.help.ExtensionHelp;
import org.zaproxy.zap.view.ZapMenuItem;

/** Asks the research agent of automatio.ai about an alert or a message and shows its answer. */
public final class ExtensionAutomatio extends ExtensionAdaptor {

    public static final String NAME = "ExtensionAutomatio";

    private static final Logger LOGGER = LogManager.getLogger(ExtensionAutomatio.class);
    private static final List<Class<? extends Extension>> DEPENDENCIES =
            List.of(ExtensionAlert.class);

    private final AutomatioParam param = new AutomatioParam();

    // Only as long as the session they belong to is open.
    private final Map<String, Alert> alerts = new ConcurrentHashMap<>();

    private TaskStore store;
    private TaskRunner runner;
    private AnswersPanel panel;

    public ExtensionAutomatio() {
        super(NAME);
        setI18nPrefix("automatio");
    }

    @Override
    public List<Class<? extends Extension>> getDependencies() {
        return DEPENDENCIES;
    }

    @Override
    public void hook(ExtensionHook hook) {
        super.hook(hook);
        hook.addOptionsParamSet(param);
        if (!hasView()) {
            return;
        }
        store = new TaskStore(Path.of(Constant.getZapHome(), "automatio", "questions.json"));
        panel =
                new AnswersPanel(
                        () -> openDialog(Material.NONE),
                        task -> runner.remove(task.id()),
                        this::addToAlert,
                        task -> alerts.containsKey(task.id()));
        panel.setTasks(store.getAll());
        hook.getHookView().addStatusPanel(panel);
        hook.getHookView().addOptionPanel(new AutomatioOptionsPanel());
        ZapMenuItem menu = new ZapMenuItem("automatio.menu.tools");
        menu.addActionListener(e -> openDialog(Material.NONE));
        hook.getHookMenu().addToolsMenuItem(menu);
        hook.getHookMenu().addPopupMenuItem(new AskMessageMenu(this::openDialog));
        hook.getHookMenu().addPopupMenuItem(new AskAlertMenu(this::openDialog));
        hook.addSessionListener(new ForgetAlerts());
        hook.addOptionsChangedListener(options -> runner.retryNow());
        ExtensionHelp.enableHelpKey(panel, "automatio");
    }

    @Override
    public void postInit() {
        if (hasView()) {
            runner =
                    new TaskRunner(store, new AutomatioClient(), param::getApiKey, this::showTasks);
        }
    }

    @Override
    public boolean canUnload() {
        return true;
    }

    @Override
    public void unload() {
        super.unload();
        if (runner != null) {
            runner.stop();
        }
    }

    @Override
    public String getUIName() {
        return Constant.messages.getString("automatio.name");
    }

    @Override
    public String getDescription() {
        return Constant.messages.getString("automatio.desc");
    }

    private void openDialog(Material material) {
        if (StringUtils.isEmpty(param.getApiKey())) {
            getView().showMessageDialog(Constant.messages.getString("automatio.error.nokey"));
            Control.getSingleton()
                    .getMenuToolsControl()
                    .options(Constant.messages.getString("automatio.name"));
            return;
        }
        new AskDialog(
                        getView().getMainFrame(),
                        material,
                        (question, goal) -> ask(material, question, goal))
                .setVisible(true);
    }

    private void ask(Material material, String question, String goal) {
        ResearchTask task = runner.ask(question, goal);
        if (material.alert() != null) {
            alerts.put(task.id(), material.alert());
        }
        panel.setTasks(store.getAll());
        panel.select(task);
        panel.setTabFocus();
    }

    private void showTasks() {
        EventQueue.invokeLater(() -> panel.setTasks(store.getAll()));
    }

    private void addToAlert(ResearchTask task, String answer) {
        Alert alert = alerts.get(task.id());
        String title = Constant.messages.getString("automatio.alert.title", LocalDate.now());
        String info = title + "\n" + task.question() + "\n\n" + answer;
        alert.setOtherInfo(
                StringUtils.isBlank(alert.getOtherInfo())
                        ? info
                        : alert.getOtherInfo() + "\n\n" + info);
        try {
            ExtensionAlert extension =
                    Control.getSingleton().getExtensionLoader().getExtension(ExtensionAlert.class);
            extension.updateAlert(alert);
            extension.setAlertTabFocus();
            extension.displayAlert(alert);
        } catch (HttpMalformedHeaderException | DatabaseException e) {
            LOGGER.error("Failed to update the alert", e);
            getView().showWarningDialog(Constant.messages.getString("automatio.alert.failed"));
        }
    }

    private class ForgetAlerts implements SessionChangedListener {

        @Override
        public void sessionAboutToChange(Session session) {
            alerts.clear();
        }

        @Override
        public void sessionChanged(Session session) {
            showTasks();
        }

        @Override
        public void sessionScopeChanged(Session session) {
            // Nothing depends on the scope.
        }

        @Override
        public void sessionModeChanged(Mode mode) {
            // Nothing depends on the mode.
        }
    }
}
