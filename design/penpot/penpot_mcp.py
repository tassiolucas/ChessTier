"""Minimal streamable-HTTP MCP client for the self-hosted Penpot MCP.

Usage:
  python penpot_mcp.py list
  python penpot_mcp.py execute_code @script.js
Other tools take JSON args: python penpot_mcp.py penpot_api_info '{"type":"Penpot"}'
Reads the endpoint from env PENPOT_MCP_URL (never printed).
"""
import json
import os
import sys
import urllib.request

def _url():
    v = os.environ.get("PENPOT_MCP_URL")
    if not v and sys.platform == "win32":
        import winreg
        with winreg.OpenKey(winreg.HKEY_CURRENT_USER, "Environment") as k:
            v = winreg.QueryValueEx(k, "PENPOT_MCP_URL")[0]
    return v


URL = _url()
HEADERS = {"Content-Type": "application/json", "Accept": "application/json, text/event-stream"}


def post(payload, session=None):
    headers = dict(HEADERS)
    if session:
        headers["Mcp-Session-Id"] = session
    req = urllib.request.Request(URL, data=json.dumps(payload).encode(), headers=headers, method="POST")
    with urllib.request.urlopen(req, timeout=180) as resp:
        sid = resp.headers.get("Mcp-Session-Id") or session
        body = resp.read().decode("utf-8", "replace")
    return sid, parse(body)


def parse(body):
    body = body.strip()
    if not body:
        return None
    if body.startswith("{"):
        return json.loads(body)
    last = None
    for line in body.splitlines():
        if line.startswith("data:"):
            last = json.loads(line[5:].strip())
    return last


def open_session():
    sid, _ = post({"jsonrpc": "2.0", "id": 1, "method": "initialize", "params": {
        "protocolVersion": "2025-03-26", "capabilities": {},
        "clientInfo": {"name": "chesstier-penpot", "version": "1.0"}}})
    post({"jsonrpc": "2.0", "method": "notifications/initialized"}, sid)
    return sid


def main():
    sid = open_session()
    if sys.argv[1] == "list":
        _, res = post({"jsonrpc": "2.0", "id": 2, "method": "tools/list"}, sid)
        for t in res["result"]["tools"]:
            print(t["name"], "-", t.get("description", "")[:300])
            print("  schema:", json.dumps(t.get("inputSchema", {}))[:400])
        return
    tool, arg = sys.argv[1], sys.argv[2]
    if arg.startswith("@"):
        text = open(arg[1:], encoding="utf-8").read()
    else:
        text = arg
    args = {"code": text} if tool == "execute_code" else json.loads(text)
    out = call_tool(sid, tool, args)
    print(out[:20000])


def call_tool(sid, tool, args):
    """Call an MCP tool with arbitrary JSON arguments; returns the text content."""
    _, res = post({"jsonrpc": "2.0", "id": 3, "method": "tools/call",
                   "params": {"name": tool, "arguments": args}}, sid)
    if "error" in res:
        raise RuntimeError("MCP error: " + json.dumps(res["error"])[:1500])
    parts = [c.get("text") if isinstance(c.get("text"), str) else json.dumps(c)[:200]
             for c in res["result"].get("content", [])]
    return chr(10).join(parts)


if __name__ == "__main__":
    main()
