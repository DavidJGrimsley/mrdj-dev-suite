import { Infinity as InfinityIcon } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { createRoot } from "react-dom/client";
import { HomeChatComposer } from "../app/home/HomeChatComposer";
import { INFIE_HOME_GREETING } from "../app/home/homeCopy";
import {
  CHAT_TEXT_MAX_CHARS,
  parseHostSnapshot,
  parsePanelMessage,
  type HostSnapshot,
  type PanelMessage,
} from "./contracts";
import "./panel.css";

type LocalBridge = {
  postMessage: (message: string) => void;
  onmessage: ((event: MessageEvent) => void) | null;
};

declare global {
  interface Window {
    i2Host?: LocalBridge;
  }
}

function isDebugParamEnabled(): boolean {
  try {
    return new URLSearchParams(window.location.search).get("debug") === "1";
  } catch {
    return false;
  }
}

function DebugInstrumentPanel({
  focused,
  connected,
  error,
  snapshot,
  lastSnapshotAt,
}: {
  focused: boolean;
  connected: boolean;
  error: boolean;
  snapshot: HostSnapshot | null;
  lastSnapshotAt: number | null;
}) {
  return (
    <aside className="debug-instrument" aria-label="Debug diagnostics">
      <span>bridge: {error ? "error" : connected ? "ready" : "connecting"}</span>
      <span>focus: {focused ? "active" : "idle"}</span>
      <span>depth: {snapshot?.context.depth ?? "pending"}</span>
      <span>messages: {snapshot?.messages.length ?? 0}</span>
      <span>sync: {lastSnapshotAt ? new Date(lastSnapshotAt).toLocaleTimeString() : "none"}</span>
    </aside>
  );
}

function SpatialPanel() {
  const [state, setState] = useState<HostSnapshot | null>(null);
  const [draft, setDraft] = useState("");
  const [error, setError] = useState(false);
  const [focused, setFocused] = useState(() => (typeof document !== "undefined" ? document.hasFocus() : false));
  const [debugOpen, setDebugOpen] = useState(isDebugParamEnabled);
  const [lastSnapshotAt, setLastSnapshotAt] = useState<number | null>(null);
  const end = useRef<HTMLDivElement>(null);
  const received = useRef(false);
  received.current = state !== null;

  useEffect(() => {
    const onFocus = () => setFocused(true);
    const onBlur = () => setFocused(false);
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.altKey && event.shiftKey && event.key.toLowerCase() === "d") {
        event.preventDefault();
        setDebugOpen((prev) => !prev);
      }
    };
    window.addEventListener("focus", onFocus);
    window.addEventListener("blur", onBlur);
    window.addEventListener("keydown", onKeyDown);
    return () => {
      window.removeEventListener("focus", onFocus);
      window.removeEventListener("blur", onBlur);
      window.removeEventListener("keydown", onKeyDown);
    };
  }, []);

  useEffect(() => {
    const bridge = window.i2Host;
    if (!bridge) {
      setError(true);
      return;
    }
    bridge.onmessage = (event) => {
      const snapshot = parseHostSnapshot(event.data);
      if (snapshot) {
        setState(snapshot);
        setLastSnapshotAt(Date.now());
        setError(false);
      }
    };
    post(bridge, { version: 1, type: "panel.ready" });
    const timer = window.setTimeout(() => setError((current) => current || !received.current), 8000);
    return () => {
      window.clearTimeout(timer);
      bridge.onmessage = null;
    };
  }, []);

  useEffect(() => {
    end.current?.scrollIntoView({ block: "nearest" });
  }, [state]);

  const send = (message: PanelMessage) => {
    const bridge = window.i2Host;
    if (bridge) post(bridge, message);
  };

  return (
    <main
      className="spatial-panel"
      data-focused={focused ? "true" : "false"}
      aria-busy={!state && !error}
      onFocusCapture={() => setFocused(true)}
    >
      <header>
        <div className="brand-mark" aria-label="i2">
          <span className="brand-glyph" aria-hidden="true">
            <InfinityIcon size={14} strokeWidth={2.5} />
          </span>
          <span className="brand-wordmark">i2</span>
        </div>
        <span className="depth">Home</span>
        <button
          type="button"
          className="recenter"
          onClick={() => send({ version: 1, type: "layout.recenter" })}
          disabled={!state}
        >
          Recenter
        </button>
      </header>
      <section className="conversation" aria-label="Conversation with Infie">
        <div className="messages" aria-live="polite">
          <div className="bubble assistant">{INFIE_HOME_GREETING}</div>
          {state?.messages.map((message) => (
            <div className="bubble user" key={message.id}>
              {message.text}
            </div>
          ))}
          <div ref={end} />
        </div>
        {!state && (
          <p role={error ? "alert" : "status"} className={error ? "notice notice--error" : "notice"}>
            {error ? "Unable to connect. Please reopen the app." : "Connecting…"}
          </p>
        )}
        {state && <p className="notice">Messages are kept for this session. Infie is not connected yet.</p>}
        {debugOpen && (
          <DebugInstrumentPanel
            focused={focused}
            connected={state !== null}
            error={error}
            snapshot={state}
            lastSnapshotAt={lastSnapshotAt}
          />
        )}
        <HomeChatComposer
          value={draft}
          onChange={setDraft}
          disabled={!state}
          onSend={() => {
            const text = draft.trim();
            if (!text || text.length > CHAT_TEXT_MAX_CHARS || !state) return;
            send({ version: 1, type: "chat.submit", text });
            setDraft("");
          }}
        />
      </section>
    </main>
  );
}

function post(bridge: LocalBridge, message: PanelMessage) {
  const payload = JSON.stringify(message);
  if (parsePanelMessage(payload)) bridge.postMessage(payload);
}

createRoot(document.getElementById("root")!).render(<SpatialPanel />);
