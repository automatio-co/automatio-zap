/*
 * Copyright (c) 2027 Automatio OÜ
 *
 * SPDX-License-Identifier: MIT
 */
package ai.automatio.zap;

import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import org.jdesktop.swingx.JXHyperlink;
import org.parosproxy.paros.Constant;
import org.parosproxy.paros.model.OptionsParam;
import org.parosproxy.paros.view.AbstractParamPanel;
import org.zaproxy.zap.utils.DesktopUtils;
import org.zaproxy.zap.utils.ZapHtmlLabel;
import org.zaproxy.zap.view.LayoutHelper;

@SuppressWarnings("serial")
final class AutomatioOptionsPanel extends AbstractParamPanel {

    private static final long serialVersionUID = 1L;

    private static final String KEYS_URL = "https://automatio.ai/integrations?tab=api-keys";

    private final JPasswordField apiKey = new JPasswordField();

    AutomatioOptionsPanel() {
        setName(Constant.messages.getString("automatio.name"));
        setLayout(new GridBagLayout());

        JLabel label = new JLabel(Constant.messages.getString("automatio.options.key"));
        label.setLabelFor(apiKey);
        apiKey.setName("automatio.apiKey");
        JXHyperlink link = new JXHyperlink();
        link.setText(Constant.messages.getString("automatio.options.getkey"));
        link.setToolTipText(KEYS_URL);
        link.addActionListener(e -> DesktopUtils.openUrlInBrowser(KEYS_URL));
        ZapHtmlLabel note =
                new ZapHtmlLabel(
                        "<html>"
                                + Constant.messages.getString("automatio.options.note")
                                + "</html>");

        add(label, LayoutHelper.getGBC(0, 0, 1, 0.0, new Insets(4, 4, 4, 4)));
        add(apiKey, LayoutHelper.getGBC(1, 0, 1, 1.0, new Insets(4, 4, 4, 4)));
        add(link, LayoutHelper.getGBC(1, 1, 1, 1.0, new Insets(4, 4, 4, 4)));
        add(note, LayoutHelper.getGBC(0, 2, 2, 1.0, new Insets(12, 4, 4, 4)));
        add(new JPanel(), LayoutHelper.getGBC(0, 3, 2, 1.0, 1.0));
    }

    @Override
    public void initParam(Object obj) {
        apiKey.setText(((OptionsParam) obj).getParamSet(AutomatioParam.class).getApiKey());
    }

    @Override
    public void validateParam(Object obj) throws Exception {
        if (!read().matches("[\\x21-\\x7e]*")) {
            apiKey.requestFocusInWindow();
            throw new Exception(Constant.messages.getString("automatio.options.badkey"));
        }
    }

    @Override
    public void saveParam(Object obj) {
        ((OptionsParam) obj).getParamSet(AutomatioParam.class).setApiKey(read());
    }

    @Override
    public String getHelpIndex() {
        return "automatio.options";
    }

    private String read() {
        return new String(apiKey.getPassword()).strip();
    }
}
