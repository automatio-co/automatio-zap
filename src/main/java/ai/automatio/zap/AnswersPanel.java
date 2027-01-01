/*
 * Copyright (c) 2027 Automatio OÜ
 *
 * SPDX-License-Identifier: MIT
 */
package ai.automatio.zap;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JToolBar;
import javax.swing.ListSelectionModel;
import javax.swing.UIManager;
import javax.swing.event.HyperlinkEvent;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.text.StringEscapeUtils;
import org.parosproxy.paros.Constant;
import org.parosproxy.paros.extension.AbstractPanel;
import org.zaproxy.zap.utils.DesktopUtils;
import org.zaproxy.zap.utils.FontUtils;

/** The tab with the questions on the left and the chosen answer on the right. */
@SuppressWarnings("serial")
class AnswersPanel extends AbstractPanel {

    private static final long serialVersionUID = 1L;

    private final DefaultListModel<ResearchTask> model = new DefaultListModel<>();
    private final JList<ResearchTask> list = new JList<>(model);
    private final JEditorPane answer = new JEditorPane();
    private final JButton copy;
    private final JButton addToAlert;
    private final JButton remove;
    private final transient Predicate<ResearchTask> hasAlert;
    private transient ResearchTask shown;
    private boolean isUpdating;

    AnswersPanel(
            Runnable onNew,
            Consumer<ResearchTask> onRemove,
            BiConsumer<ResearchTask, String> onAddToAlert,
            Predicate<ResearchTask> hasAlert) {
        this.hasAlert = hasAlert;
        setName(Constant.messages.getString("automatio.name"));
        setIcon(new ImageIcon(getClass().getResource("resources/automatio.png")));
        setLayout(new BorderLayout());

        JButton ask = button("new", onNew);
        copy =
                button(
                        "copy",
                        () ->
                                Toolkit.getDefaultToolkit()
                                        .getSystemClipboard()
                                        .setContents(new StringSelection(shown.answer()), null));
        addToAlert = button("addtoalert", () -> onAddToAlert.accept(shown, shown.answer()));
        remove = button("remove", () -> onRemove.accept(shown));
        JToolBar toolbar = new JToolBar();
        toolbar.setFloatable(false);
        List.of(ask, copy, addToAlert, remove).forEach(toolbar::add);

        list.setName("automatio.questions");
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new QuestionRenderer());
        list.addListSelectionListener(
                e -> {
                    if (!e.getValueIsAdjusting() && !isUpdating) {
                        show(list.getSelectedValue());
                    }
                });

        answer.setName("automatio.answer");
        answer.setEditable(false);
        answer.setContentType("text/html");
        answer.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        answer.setFont(FontUtils.getFont(FontUtils.Size.standard));
        answer.addHyperlinkListener(this::followLink);

        JSplitPane split =
                new JSplitPane(
                        JSplitPane.HORIZONTAL_SPLIT,
                        new JScrollPane(list),
                        new JScrollPane(answer));
        split.setDividerLocation(320);
        add(toolbar, BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);
        show(null);
    }

    /** Shows the tasks as they are now, and keeps the chosen one. */
    void setTasks(List<ResearchTask> tasks) {
        ResearchTask chosen = list.getSelectedValue();
        isUpdating = true;
        model.clear();
        tasks.forEach(model::addElement);
        isUpdating = false;
        if (chosen != null) {
            select(chosen);
        }
        show(list.getSelectedValue());
    }

    void select(ResearchTask task) {
        for (int i = 0; i < model.size(); i++) {
            if (model.get(i).id().equals(task.id())) {
                list.setSelectedIndex(i);
                list.ensureIndexIsVisible(i);
            }
        }
    }

    private void show(ResearchTask task) {
        boolean isAnswered = task != null && task.state() == ResearchTask.State.DONE;
        copy.setEnabled(isAnswered);
        addToAlert.setEnabled(isAnswered && hasAlert.test(task));
        remove.setEnabled(task != null);
        if (task == null || !task.equals(shown)) {
            answer.setText(toHtml(task));
            answer.setCaretPosition(0);
            shown = task;
        }
    }

    private static String toHtml(ResearchTask task) {
        Color link = UIManager.getColor("Component.linkColor");
        String style =
                link == null
                        ? ""
                        : "<style>a { color: #%06x; }</style>".formatted(link.getRGB() & 0xffffff);
        return "<html><head>" + style + "</head><body>" + body(task) + "</body></html>";
    }

    private static String body(ResearchTask task) {
        if (task == null) {
            return paragraph(Constant.messages.getString("automatio.panel.empty"));
        }
        String question = "<p><b>" + escape(task.question()).replace("\n", "<br>") + "</b></p>";
        if (task.state() == ResearchTask.State.DONE) {
            String text =
                    StringUtils.isBlank(task.answer())
                            ? paragraph(Constant.messages.getString("automatio.panel.notext"))
                            : AnswerHtml.render(task.answer());
            return question
                    + text
                    + paragraph(
                            Constant.messages.getString("automatio.panel.footer", task.credits()));
        }
        String note =
                task.messageKey() == null
                        ? ""
                        : Constant.messages.getString(task.messageKey(), task.messageDetail());
        if (task.isRunning()) {
            note = Constant.messages.getString("automatio.panel.running") + " " + note;
        }
        return question + paragraph(note);
    }

    private static String paragraph(String text) {
        return "<p>" + escape(text) + "</p>";
    }

    private static String escape(String text) {
        return StringEscapeUtils.escapeHtml4(text);
    }

    private void followLink(HyperlinkEvent event) {
        String url = event.getDescription();
        if (event.getEventType() == HyperlinkEvent.EventType.ACTIVATED) {
            if (url.matches("(?i)https?://.*")) {
                DesktopUtils.openUrlInBrowser(url);
            }
        } else {
            answer.setToolTipText(
                    event.getEventType() == HyperlinkEvent.EventType.ENTERED ? url : null);
        }
    }

    private static JButton button(String name, Runnable action) {
        JButton button = new JButton(Constant.messages.getString("automatio.panel." + name));
        button.setName("automatio." + name);
        button.addActionListener(e -> action.run());
        return button;
    }

    private static class QuestionRenderer extends DefaultListCellRenderer {

        private static final long serialVersionUID = 1L;

        @Override
        public Component getListCellRendererComponent(
                JList<?> questions,
                Object value,
                int index,
                boolean isSelected,
                boolean cellHasFocus) {
            ResearchTask task = (ResearchTask) value;
            String state =
                    Constant.messages.getString(
                            "automatio.state." + task.state().name().toLowerCase(Locale.ROOT));
            JLabel label =
                    (JLabel)
                            super.getListCellRendererComponent(
                                    questions, "", index, isSelected, cellHasFocus);
            // A question that starts with <html> is a text like any other.
            label.putClientProperty("html.disable", Boolean.TRUE);
            label.setText(state + "  " + task.question().lines().findFirst().orElse(""));
            return label;
        }
    }
}
