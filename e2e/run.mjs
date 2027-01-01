// Installs the add-on in a new ZAP home and uses it as a person would. Nothing leaves the computer.
//   JAVA_HOME=/path/to/jdk ZAP=/path/to/ZAP_2.17.1 DISPLAY=:99 node e2e/run.mjs
import { spawn } from "node:child_process";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";

import { startProxy, startSite } from "./servers.mjs";

const SITE = 18181;
const PROXY = 18182;
const root = path.resolve(import.meta.dirname, "..");
const { ZAP, JAVA_HOME } = process.env;
const home = fs.mkdtempSync(path.join(os.tmpdir(), "zap-automatio-"));
fs.mkdirSync(path.join(home, "plugin"));
const bin = path.join(root, "build/zapAddOn/bin");
const addOn = fs.readdirSync(bin).find((name) => name.endsWith(".zap"));
fs.copyFileSync(path.join(bin, addOn), path.join(home, "plugin", addOn));

startSite(SITE);
startProxy(PROXY, home);

const config = {
  "start.checkForUpdates": false,
  "database.newsession": 3,
  "database.newsessionprompt": false,
  "network.connection.httpProxy.enabled": true,
  "network.connection.httpProxy.host": "127.0.0.1",
  "network.connection.httpProxy.port": PROXY,
  "network.connection.httpProxy.exclusions.exclusion(0).host": "127\\.0\\.0\\.1",
  "network.connection.httpProxy.exclusions.exclusion(0).enabled": true,
};
const jar = fs.readdirSync(ZAP).find((name) => /^zap-.*\.jar$/.test(name));
const run = (phase) =>
  new Promise((resolve) => {
    const child = spawn(
      path.join(JAVA_HOME, "bin/java"),
      [
        "-Xmx1g",
        "-cp",
        path.join(ZAP, jar),
        path.join(root, "e2e/Drive.java"),
        phase,
        path.join(root, "build/e2e"),
        String(SITE),
        String(PROXY),
        "-dir",
        home,
        "-silent",
        ...Object.entries(config).flatMap(([name, value]) => ["-config", `${name}=${value}`]),
      ],
      { cwd: ZAP, stdio: ["ignore", "inherit", "inherit"] },
    );
    const limit = setTimeout(() => child.kill("SIGKILL"), 240_000);
    child.on("exit", (code) => {
      clearTimeout(limit);
      resolve(code);
    });
  });

fs.mkdirSync(path.join(root, "build/e2e"), { recursive: true });
let code = await run("first");
if (code === 0) code = await run("second");
const logFile = path.join(home, "zap.log");
const log = fs.existsSync(logFile) ? fs.readFileSync(logFile, "utf8") : "";
const problems = log.split("\n").filter((line) => /automatio/i.test(line) && /\b(WARN|ERROR)\b/.test(line));
if (problems.length > 0 || code !== 0) {
  console.log(problems.join("\n"));
  fs.writeFileSync(path.join(root, "build/e2e/zap.log"), log);
  code = 1;
}
fs.rmSync(home, { recursive: true });
process.exit(code);
