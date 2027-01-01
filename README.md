# Automatio for ZAP

Ask an AI agent about an alert or a message in [ZAP](https://www.zaproxy.org). The agent runs on a large language model (LLM) at [automatio.ai](https://automatio.ai): what you send is processed by that LLM, and its answer can be wrong. The add-on itself connects to no LLM provider and needs no model key, only an API key of automatio.ai.

The agent searches the web and reads pages. Its answer, with links to the sources, appears in ZAP and can be added to the alert, and so to the report.

For example:

- "Which public advisories fit the software and versions in the evidence? Link each one."
- "When is this alert a false positive, and how do I check that by hand? Link the sources."
- "Explain what the response headers do. Link the documentation of each one."

![An answer about an alert](docs/answer.png)

It is not a scanner: every question about an alert or a message tells the agent to send no requests to the host in the text. If you want to use an LLM of your own choice in ZAP, there is ZAP's [LLM add-on](https://www.zaproxy.org/docs/desktop/addons/llm-support/). The two work side by side.

## Set up

1. Download `automatio-alpha-1.0.2.zap` from the [releases](https://github.com/automatio-co/automatio-zap/releases). In ZAP, 2.17.0 or later, choose File, Load Add-on File...
2. Make an API key at [automatio.ai, Integrations, API Keys](https://automatio.ai/integrations?tab=api-keys) and tick "Agent runs". "Max credits per job" limits what one question can spend.
3. In ZAP open Tools, Options, Automatio and enter the key.

You need an account at automatio.ai. It is free to start: 1,000 credits, no card. Paid plans start at $18 a month. The question in the picture cost 47 credits.

## Use it

1. Right-click an alert, or a message in the Sites tree or the History, and choose AI Assisted, Ask Automatio About This Alert... or Ask Automatio About This Message...
2. Choose an example or write a question. Change the text from ZAP if you want.
3. Press Ask. An answer usually takes a few minutes; you can go on working. A question also goes on when ZAP is closed and started again.
4. "Add to the alert" puts the question and the answer in the alert's Other Info.

Tools, Ask Automatio... asks without an alert or a message.

![The question and everything that is sent with it](docs/question.png)

## What is sent, and where

- Your question, the text from ZAP, a short instruction ([Goal.java](src/main/java/ai/automatio/zap/Goal.java)) and your API key go to `https://automatio.ai`, and to no other server. Nothing is sent before you press Ask.
- Of a message the add-on takes the headers of the request and the response, not the bodies. Of an alert it takes the name, risk, confidence, CWE, URL, parameter, attack, evidence, description, other info and references.
- It replaces with `…`: the values of cookies, URL parameters and `Authorization`; headers and JSON fields with names such as token, secret, session, password or API key; e-mail addresses; and long strings that look like an ID. The host name becomes `target.example` unless you untick "Hide the host name".
- This finds common places, not every secret. Read the text before you send it, and check that your agreement with the owner of the system allows it.
- The requests use ZAP's own networking, with your proxy settings. Scripts, Replacer rules and authentication headers do not see or change them. ZAP does not check the certificates of servers, automatio.ai included, so somebody who can change your network traffic could read the API key: make a separate key with a limit for ZAP.
- The key is kept in ZAP's configuration file and the last 50 questions in `automatio/questions.json` in the ZAP home directory, both as plain text. Empty the field in the options to remove the key.
- Pictures in an answer become links, so showing it loads nothing.
- The add-on itself collects no usage data. Privacy policy of the service: https://automatio.ai/privacy

The answers are written by an LLM. Check what matters.

## When something goes wrong

| Message | What to do |
|---|---|
| The API key is wrong or was deleted | Enter a new one in the options. |
| This API key may not start the agent | Make a key with "Agent runs" ticked. |
| ZAP could not reach automatio.ai | Check the proxy in Options, Network, Connection. The add-on tries again every 30 seconds; remove the question to stop. |

Other problems: [open an issue](https://github.com/automatio-co/automatio-zap/issues) or write to support@automatio.ai.

## Development

Needs a JDK, 17 or later.

```bash
./gradlew assemble    # build/zapAddOn/bin/automatio-alpha-1.0.2.zap
./gradlew check       # unit tests and formatting
JAVA_HOME=/path/to/jdk ZAP=/path/to/ZAP_2.17.1 node e2e/run.mjs
```

The last command starts ZAP with a new home, its window included, and uses the add-on with the mouse; the calls to automatio.ai are answered on your computer. It was run with ZAP 2.17.1 on Linux. macOS and Windows are not tested.

The add-on is made by Automatio, not by the ZAP team. MIT licence; the libraries it contains are in [THIRD-PARTY.txt](THIRD-PARTY.txt).
