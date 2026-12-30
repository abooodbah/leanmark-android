"""Prints what a debug build's page recorded about its own open, over the
WebView's debugging socket: paints, script loads and long tasks, in ms from
the page's start. Diagnosis for scripts/on-screen.sh; needs websocket-client.

    python3 scripts/page-timeline.py PACKAGE
"""

import json
import subprocess
import sys
import urllib.request

import websocket

PAGE = """(async () => {
  const seen = [];
  for (const type of ['largest-contentful-paint', 'longtask', 'paint', 'layout-shift']) {
    await new Promise((done) => {
      try {
        new PerformanceObserver((list) => { seen.push(...list.getEntries()); }).observe({ type, buffered: true });
      } catch (error) { }
      setTimeout(done, 100);
    });
  }
  const at = (value) => Math.round(value);
  return JSON.stringify({
    scripts: performance.getEntriesByType('resource').filter((e) => /highlight|mermaid|reader.js/.test(e.name))
      .map((e) => e.name.split('/').pop() + ' ' + at(e.startTime) + '..' + at(e.responseEnd)),
    paints: seen.filter((e) => e.entryType === 'paint').map((e) => e.name + ' ' + at(e.startTime)),
    largest: seen.filter((e) => e.entryType === 'largest-contentful-paint')
      .map((e) => (e.element ? e.element.tagName + ':' + e.element.textContent.trim().slice(0, 24) : '?') +
        ' render ' + at(e.renderTime || e.startTime) + ' load ' + at(e.loadTime)),
    long: seen.filter((e) => e.entryType === 'longtask').map((e) => at(e.startTime) + '+' + at(e.duration)),
    marks: performance.getEntriesByType('mark').map((e) => e.name + ' ' + at(e.startTime)),
  });
})()"""

pid = subprocess.run(["adb", "shell", "pidof", sys.argv[1]], capture_output=True, text=True).stdout.split()[0]
subprocess.run(["adb", "forward", "tcp:9333", f"localabstract:webview_devtools_remote_{pid}"], check=True, capture_output=True)
pages = json.load(urllib.request.urlopen("http://127.0.0.1:9333/json", timeout=20))
socket = websocket.create_connection(pages[0]["webSocketDebuggerUrl"], timeout=60, suppress_origin=True)
socket.send(json.dumps({"id": 1, "method": "Runtime.evaluate",
                        "params": {"expression": PAGE, "awaitPromise": True, "returnByValue": True}}))
while True:
    answer = json.loads(socket.recv())
    if answer.get("id") == 1:
        break
for name, value in json.loads(answer["result"]["result"]["value"]).items():
    print(f"  {name}: " + "; ".join(value))
