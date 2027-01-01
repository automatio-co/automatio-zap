/*
 * Copyright (c) 2027 Automatio OÜ
 *
 * SPDX-License-Identifier: MIT
 */
package ai.automatio.zap;

import java.util.function.Consumer;
import org.parosproxy.paros.Constant;
import org.parosproxy.paros.core.scanner.Alert;
import org.zaproxy.zap.extension.alert.PopupMenuItemAlert;

@SuppressWarnings("serial")
class AskAlertMenu extends PopupMenuItemAlert {

    private static final long serialVersionUID = 1L;

    private final transient Consumer<Material> onAsk;

    AskAlertMenu(Consumer<Material> onAsk) {
        super(Constant.messages.getString("automatio.popup.alert"));
        this.onAsk = onAsk;
    }

    @Override
    protected void performAction(Alert alert) {
        onAsk.accept(Material.of(alert));
    }

    @Override
    public String getParentMenuName() {
        return Constant.messages.getString("automatio.popup.parent");
    }

    @Override
    public boolean isSubMenu() {
        return true;
    }

    @Override
    public boolean isSafe() {
        return true;
    }
}
