// The site under test and a proxy that answers for automatio.ai, both on this computer.
import { execFileSync } from "node:child_process";
import fs from "node:fs";
import http from "node:http";
import https from "node:https";
import net from "node:net";
import path from "node:path";

export const startSite = (port) =>
  http
    .createServer((_request, response) => {
      response.writeHead(200, {
        "Content-Type": "text/html",
        Server: "nginx/1.18.0 (Ubuntu)",
        "X-Powered-By": "PHP/8.1.2",
        "Set-Cookie": "PHPSESSID=responsesecret; path=/",
      });
      response.end("<html><head><title>Admin</title></head><body>private body</body></html>");
    })
    .listen(port, "127.0.0.1");

const ANSWER = `## Two advisories

| Software | Advisory |
|---|---|
| nginx 1.18.0 | [Example entry](https://example.com/nginx) |
| PHP 8.1.2 | Example entry |

[This](javascript:alert(1)) is text. ![chart](http://127.0.0.1:9/chart.png)
<img src="http://127.0.0.1:9/x.png">`;

export const startProxy = (port, dir) => {
  const key = path.join(dir, "key.pem");
  const cert = path.join(dir, "cert.pem");
  execFileSync("openssl", [
    ..."req -x509 -newkey rsa:2048 -nodes -days 2 -subj /CN=automatio.ai -keyout".split(" "),
    key,
    "-out",
    cert,
  ], { stdio: "ignore" });

  const state = { mode: "answer", calls: [], others: [], jobs: new Map() };
  const api = https.createServer(
    { key: fs.readFileSync(key), cert: fs.readFileSync(cert) },
    (request, response) => {
      let body = "";
      request.on("data", (part) => (body += part));
      request.on("end", () => {
        state.calls.push({
          method: request.method,
          url: request.url,
          key: request.headers.authorization,
          cookie: request.headers.cookie,
          body: body === "" ? undefined : JSON.parse(body),
        });
        const reply = (status, answer) => {
          response.writeHead(status, { "Content-Type": "application/json", "Set-Cookie": "a=b" });
          response.end(JSON.stringify(answer));
        };
        if (/^\d+$/.test(state.mode)) return reply(Number(state.mode), { error: "Refused" });
        if (request.method === "POST") {
          const { idempotencyKey } = JSON.parse(body);
          if (!state.jobs.has(idempotencyKey)) state.jobs.set(idempotencyKey, `job-${state.jobs.size + 1}`);
          return reply(202, { jobId: state.jobs.get(idempotencyKey), status: "running" });
        }
        const jobId = request.url.split("/").pop();
        if (state.mode === "hold") return reply(200, { jobId, status: "running" });
        return reply(200, { jobId, status: "completed", result: ANSWER, creditsSpent: 14 });
      });
    },
  );

  http
    .createServer((request, response) => {
      // For the test itself: sets the mode, or tells what arrived.
      if (request.url.startsWith("/mode/")) {
        state.mode = request.url.slice(6);
        return response.end();
      }
      if (request.url === "/state") {
        return response.end(JSON.stringify({ calls: state.calls, others: state.others }));
      }
      state.others.push(request.url);
      response.writeHead(502).end();
    })
    .on("connect", (request, socket, head) => {
      if (request.url !== "automatio.ai:443") {
        state.others.push(request.url);
        return socket.end("HTTP/1.1 502 No\r\n\r\n");
      }
      const upstream = net.connect(api.address().port, "127.0.0.1", () => {
        socket.write("HTTP/1.1 200 OK\r\n\r\n");
        upstream.write(head);
        socket.pipe(upstream).pipe(socket);
      });
      upstream.on("error", () => socket.destroy());
      socket.on("error", () => upstream.destroy());
    })
    .listen(port, "127.0.0.1");
  api.listen(0, "127.0.0.1");
  return state;
};
