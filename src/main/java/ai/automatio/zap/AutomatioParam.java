/*
 * Copyright (c) 2027 Automatio OÜ
 *
 * SPDX-License-Identifier: MIT
 */
package ai.automatio.zap;

import org.parosproxy.paros.common.AbstractParam;

public class AutomatioParam extends AbstractParam {

    private static final String API_KEY = "automatio.apiKey";

    private String apiKey = "";

    @Override
    protected void parse() {
        apiKey = getString(API_KEY, "");
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
        getConfig().setProperty(API_KEY, apiKey);
    }
}
