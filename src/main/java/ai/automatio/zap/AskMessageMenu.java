/*
 * Copyright (c) 2027 Automatio OÜ
 *
 * SPDX-License-Identifier: MIT
 */
package ai.automatio.zap;

import java.util.function.Consumer;
import org.parosproxy.paros.Constant;
import org.parosproxy.paros.network.HttpMessage;
import org.zaproxy.zap.view.popup.PopupMenuItemHttpMessageContainer;

@SuppressWarnings("serial")
class AskMessageMenu extends PopupMenuItemHttpMessageContainer {

    private static final long serialVersionUID = 1L;

    private final transient Consumer<Material> onAsk;

    AskMessageMenu(Consumer<Material> onAsk) {
        super(Constant.messages.getString("automatio.popup.message"));
        this.onAsk = onAsk;
    }

    @Override
    protected void performAction(HttpMessage message) {
        onAsk.accept(Material.of(message));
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
