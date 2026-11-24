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

function getQueryParam(name: string): string | null {
  try {
    return new URLSearchParams(window.location.search).get(name);
  } catch {
    return null;
  }
}

function isDebugModeAllowed(): boolean {
  return import.meta.env.DEV || getQueryParam("debugMode") === "1";
}

function isDebugParamEnabled(): boolean {
  return isDebugModeAllowed() && getQueryParam("debug") === "1";
}

function DebugInstrumentPanel({
  focused,
  connected,
  error,
  snapshot,
  lastSnapshotAt,
  rejectedSnapshots,
}: {
  focused: boolean;
  connected: boolean;
  error: boolean;
  snapshot: HostSnapshot | null;
  lastSnapshotAt: number | null;
  rejectedSnapshots: number;
}) {
  return (
    <aside className="debug-instrument" aria-label="Debug diagnostics">
      <span>bridge: {error ? "error" : connected ? "ready" : "connecting"}</span>
      <span>focus: {focused ? "active" : "idle"}</span>
      <span>depth: {snapshot?.context.depth ?? "pending"}</span>
      <span>messages: {snapshot?.messages.length ?? 0}</span>
      <span>rejected: {rejectedSnapshots}</span>
      <span>sync: {lastSnapshotAt ? new Date(lastSnapshotAt).toLocaleTimeString() : "none"}</span>
    </aside>
  );
}

function SpatialPanel() {
  const [state, setState] = useState<HostSnapshot | null>(null);
  const [draft, setDraft] = useState("");
  const [error, setError] = useState(false);
  const [validationNotice, setValidationNotice] = useState<string | null>(null);
  const [focused, setFocused] = useState(() => (typeof document !== "undefined" ? document.hasFocus() : false));
  const debugAllowed = isDebugModeAllowed();
  const [debugOpen, setDebugOpen] = useState(isDebugParamEnabled);
  const [lastSnapshotAt, setLastSnapshotAt] = useState<number | null>(null);
  const [rejectedSnapshots, setRejectedSnapshots] = useState(0);
  const end = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLInputElement>(null);
  const received = useRef(false);
  received.current = state !== null;

  useEffect(() => {
    const onFocus = () => setFocused(true);
    const onBlur = () => setFocused(false);
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape" && document.activeElement instanceof HTMLElement) {
        document.activeElement.blur();
      }
      if (debugAllowed && event.altKey && event.shiftKey && event.key.toLowerCase() === "d") {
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
  }, [debugAllowed]);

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
        setValidationNotice(null);
      } else {
        setRejectedSnapshots((count) => count + 1);
        console.warn("Ignored malformed host snapshot");
      }
    };
    if (!post(bridge, { version: 1, type: "panel.ready" })) {
      setError(true);
    }
    const timer = window.setTimeout(() => setError((current) => current || !received.current), 8000);
    return () => {
      window.clearTimeout(timer);
      bridge.onmessage = null;
    };
  }, []);

  useEffect(() => {
    end.current?.scrollIntoView({ block: "nearest" });
  }, [state]);

  const send = (message: PanelMessage): boolean => {
    const bridge = window.i2Host;
    if (!bridge) {
      setError(true);
      return false;
    }
    const sent = post(bridge, message);
    if (!sent) {
      setValidationNotice("Unable to send message right now.");
    }
    return sent;
  };

  return (
    <main
      className="spatial-panel"
      data-focused={focused ? "true" : "false"}
      aria-busy={!state && !error}
      onFocusCapture={() => setFocused(true)}
    >
      <header>
        <div className="brand-pill" aria-label="i2">
          <span className="brand-glyph" aria-hidden="true">
            <InfinityIcon size={16} strokeWidth={2.5} />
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
        {state && !validationNotice && (
          <p className="notice">Messages are kept for this session. Infie is not connected yet.</p>
        )}
        {validationNotice && (
          <p role="alert" className="notice notice--error">
            {validationNotice}
          </p>
        )}
        {debugAllowed && debugOpen && (
          <DebugInstrumentPanel
            focused={focused}
            connected={state !== null}
            error={error}
            snapshot={state}
            lastSnapshotAt={lastSnapshotAt}
            rejectedSnapshots={rejectedSnapshots}
          />
        )}
        <HomeChatComposer
          value={draft}
          onChange={(next) => {
            setDraft(next);
            if (validationNotice) setValidationNotice(null);
          }}
          disabled={!state}
          maxLength={CHAT_TEXT_MAX_CHARS}
          inputRef={inputRef}
          onSend={() => {
            const text = draft.trim();
            if (!text || !state) return;
            if (text.length > CHAT_TEXT_MAX_CHARS) {
              setValidationNotice(`Message must be ${CHAT_TEXT_MAX_CHARS} characters or fewer.`);
              return;
            }
            if (send({ version: 1, type: "chat.submit", text })) {
              setDraft("");
              setValidationNotice(null);
              inputRef.current?.blur();
            }
          }}
        />
      </section>
    </main>
  );
}

function post(bridge: LocalBridge, message: PanelMessage): boolean {
  const payload = JSON.stringify(message);
  if (!parsePanelMessage(payload)) return false;
  try {
    bridge.postMessage(payload);
    return true;
  } catch {
    return false;
  }
}

createRoot(document.getElementById("root")!).render(<SpatialPanel />);
