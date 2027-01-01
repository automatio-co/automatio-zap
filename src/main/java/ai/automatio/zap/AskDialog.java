/*
 * Copyright (c) 2027 Automatio OÜ
 *
 * SPDX-License-Identifier: MIT
 */
package ai.automatio.zap;

import java.awt.Dimension;
import java.awt.Window;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import javax.swing.JCheckBox;
import javax.swing.JTextArea;
import org.parosproxy.paros.Constant;
import org.zaproxy.zap.utils.ZapHtmlLabel;
import org.zaproxy.zap.view.StandardFieldsDialog;

@SuppressWarnings("serial")
class AskDialog extends StandardFieldsDialog {

    private static final long serialVersionUID = 1L;

    private static final String EXAMPLE = "automatio.ask.example";
    private static final String QUESTION = "automatio.ask.question";
    private static final String MATERIAL = "automatio.ask.material";
    private static final String HIDE_HOST = "automatio.ask.hidehost";

    private final transient BiConsumer<String, String> onAsk;
    private final transient Material material;

    AskDialog(Window owner, Material material, BiConsumer<String, String> onAsk) {
        super(owner, "automatio.ask.title", new Dimension(700, 560));
        this.material = material;
        this.onAsk = onAsk;

        List<String> examples = examples();
        addComboField(EXAMPLE, examples, "");
        addMultilineField(QUESTION, "");
        addFieldListener(
                EXAMPLE,
                e -> {
                    String example = getStringValue(EXAMPLE);
                    if (!example.isEmpty()) {
                        setFieldValue(QUESTION, example);
                    }
                });
        if (!material.text().isEmpty()) {
            addMultilineField(MATERIAL, material.describe(true));
            if (!material.host().isEmpty()) {
                addCheckBoxField(HIDE_HOST, true);
                addFieldListener(HIDE_HOST, e -> switchHost());
            }
        }
        for (String field : List.of(QUESTION, MATERIAL)) {
            if (getField(field) instanceof JTextArea area) {
                area.setWrapStyleWord(true);
                area.setCaretPosition(0);
            }
        }
        addCustomComponent(
                new ZapHtmlLabel(
                        Constant.messages.getString(
                                material.text().isEmpty()
                                        ? "automatio.ask.note.free"
                                        : "automatio.ask.note")));
    }

    private List<String> examples() {
        String kind;
        if (material.alert() != null) {
            kind = "alert";
        } else {
            kind = material.text().isEmpty() ? "free" : "message";
        }
        String[] questions =
                Constant.messages.getString("automatio.ask.examples." + kind).split("\\|");
        List<String> examples = new ArrayList<>(Arrays.asList(questions));
        examples.add(0, "");
        return examples;
    }

    /** Changes the text as it is now, which may have been edited. */
    private void switchHost() {
        boolean hide = ((JCheckBox) getField(HIDE_HOST)).isSelected();
        setFieldValue(
                MATERIAL,
                hide
                        ? HttpText.hideHost(getStringValue(MATERIAL), material.host())
                        : HttpText.showHost(getStringValue(MATERIAL), material.host()));
    }

    private String goal() {
        return Goal.build(
                getStringValue(QUESTION),
                material.text().isEmpty() ? "" : getStringValue(MATERIAL));
    }

    @Override
    public String getHelpIndex() {
        return "automatio";
    }

    @Override
    public String getSaveButtonText() {
        return Constant.messages.getString("automatio.ask.send");
    }

    @Override
    public String validateFields() {
        if (isEmptyField(QUESTION)) {
            return Constant.messages.getString("automatio.ask.noquestion");
        }
        int length = goal().length();
        if (length > Goal.MAX_LENGTH) {
            return Constant.messages.getString("automatio.ask.toolong", length, Goal.MAX_LENGTH);
        }
        return null;
    }

    @Override
    public void save() {
        onAsk.accept(getStringValue(QUESTION).strip(), goal());
    }
}
