import { ArrowLeft, ArrowRight, Check, Infinity as InfinityIcon, Pause, Sparkles, X } from "lucide-react";
import { useEffect, useRef, useState, type FormEvent, type ReactNode } from "react";
import { createRoot } from "react-dom/client";
import { HomeChatComposer } from "../app/home/HomeChatComposer";
import { INFIE_HOME_GREETING } from "../app/home/homeCopy";
import {
  CHAT_TEXT_MAX_CHARS,
  SIGN_IN_EMAIL_MAX_CHARS,
  SIGN_IN_PASSWORD_MAX_CHARS,
  parseHostSnapshot,
  parsePanelMessage,
  type ChatMessage,
  type ExperienceState,
  type HostSnapshot,
  type PanelMessage,
  type SessionStage,
} from "./contracts";
import { MEET_INFIE_STEPS, displayLevel, gatePassed, stepFor, stepIndex, stepLines } from "./meetInfie";
import {
  BACK_TO_SIGN_IN_LABEL,
  CREATE_ACCOUNT_LABEL,
  CREATE_ACCOUNT_LINES,
  DEMO_EMAIL,
  DEMO_PASSWORD,
  SIGN_IN_DEMO_NOTE,
  SIGN_IN_DIVIDER,
  SIGN_IN_EMAIL_PLACEHOLDER,
  SIGN_IN_ERROR,
  SIGN_IN_TAGLINE,
  SIGN_IN_TITLE,
} from "./signIn";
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

function systemPrefersReducedMotion(): boolean {
  try {
    return window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  } catch {
    return false;
  }
}

/** Ends any edit before the lesson changes, so the headset keyboard never holds a stale field. */
function blurActiveElement() {
  if (document.activeElement instanceof HTMLElement) document.activeElement.blur();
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
      <span>session: {snapshot?.session.stage ?? "pending"}</span>
      <span>depth: {snapshot?.context.depth ?? "pending"}</span>
      <span>experience: {snapshot ? `${snapshot.experience.mode}/${snapshot.experience.stepId}` : "pending"}</span>
      <span>messages: {snapshot?.messages.length ?? 0}</span>
      <span>rejected: {rejectedSnapshots}</span>
      <span>sync: {lastSnapshotAt ? new Date(lastSnapshotAt).toLocaleTimeString() : "none"}</span>
    </aside>
  );
}

function UserMessages({ messages }: { messages: ChatMessage[] }) {
  return (
    <>
      {messages.map((message) => (
        <div className="bubble user" key={message.id}>
          {message.text}
        </div>
      ))}
    </>
  );
}

/**
 * The app entrance: the desktop prototype's AuthScreen, compacted for the panel and
 * prefilled with the demo account. The host checks the account; this view only asks.
 */
function SignInView({
  connected,
  rejected,
  pending,
  notices,
  onSignIn,
  onRecenter,
}: {
  connected: boolean;
  rejected: boolean;
  pending: boolean;
  notices: ReactNode;
  onSignIn: (email: string, password: string) => void;
  onRecenter: () => void;
}) {
  const [view, setView] = useState<"sign-in" | "create-account">("sign-in");
  const [email, setEmail] = useState(DEMO_EMAIL);
  const [password, setPassword] = useState(DEMO_PASSWORD);
  const [edited, setEdited] = useState(false);
  const errorId = "spatial-sign-in-error";
  const showError = rejected && !edited && !pending;

  const submit = (event: FormEvent) => {
    event.preventDefault();
    if (!connected || pending) return;
    setEdited(false);
    blurActiveElement();
    onSignIn(email, password);
  };

  const edit = (apply: () => void) => {
    apply();
    setEdited(true);
  };

  return (
    <section className="auth" aria-label="Sign in">
      <button type="button" className="recenter auth-recenter" onClick={onRecenter} disabled={!connected}>
        Recenter
      </button>
      <div className="auth-brand">
        <div className="auth-logo">
          <span className="auth-logo-mark" aria-hidden="true">
            <InfinityIcon size={19} strokeWidth={2.5} />
          </span>
          <span className="auth-logo-wordmark">i2</span>
        </div>
        <p className="auth-tagline">{SIGN_IN_TAGLINE}</p>
      </div>
      {view === "sign-in" ? (
        <form className="auth-card" onSubmit={submit} noValidate>
          <p className="auth-title">{SIGN_IN_TITLE}</p>
          <div className="auth-fields">
            <input
              type="email"
              value={email}
              maxLength={SIGN_IN_EMAIL_MAX_CHARS}
              onChange={(event) => edit(() => setEmail(event.target.value))}
              placeholder={SIGN_IN_EMAIL_PLACEHOLDER}
              aria-label="Email address"
              aria-invalid={showError ? "true" : undefined}
              aria-describedby={showError ? errorId : undefined}
              autoComplete="off"
              autoCapitalize="none"
              spellCheck={false}
              className="auth-input"
            />
            <input
              type="password"
              value={password}
              maxLength={SIGN_IN_PASSWORD_MAX_CHARS}
              onChange={(event) => edit(() => setPassword(event.target.value))}
              placeholder="Password"
              aria-label="Password"
              aria-invalid={showError ? "true" : undefined}
              aria-describedby={showError ? errorId : undefined}
              autoComplete="off"
              className="auth-input"
            />
          </div>
          {showError && (
            <p id={errorId} role="alert" className="auth-error">
              {SIGN_IN_ERROR}
            </p>
          )}
          <button type="submit" className="auth-submit" disabled={!connected || pending}>
            Sign In <ArrowRight size={15} aria-hidden="true" />
          </button>
          <div className="auth-divider">
            <span>{SIGN_IN_DIVIDER}</span>
          </div>
          <button
            type="button"
            className="auth-secondary"
            onClick={() => {
              blurActiveElement();
              setView("create-account");
            }}
          >
            {CREATE_ACCOUNT_LABEL}
          </button>
        </form>
      ) : (
        <div className="auth-card" role="region" aria-labelledby="spatial-create-account-title">
          <p className="auth-title" id="spatial-create-account-title">
            {CREATE_ACCOUNT_LABEL}
          </p>
          {CREATE_ACCOUNT_LINES.map((line) => (
            <p className="auth-body" key={line}>
              {line}
            </p>
          ))}
          <button type="button" className="auth-secondary" onClick={() => setView("sign-in")}>
            <ArrowLeft size={14} aria-hidden="true" />
            {BACK_TO_SIGN_IN_LABEL}
          </button>
        </div>
      )}
      {view === "sign-in" && <p className="auth-note">{SIGN_IN_DEMO_NOTE}</p>}
      {notices}
    </section>
  );
}

function MeetInfieLesson({
  experience,
  messages,
  composer,
  notices,
  onCommand,
}: {
  experience: ExperienceState;
  messages: ChatMessage[];
  composer: ReactNode;
  notices: ReactNode;
  onCommand: (message: PanelMessage) => void;
}) {
  const step = stepFor(experience.stepId);
  const index = stepIndex(experience.stepId);
  const isLast = index === MEET_INFIE_STEPS.length - 1;
  const canContinue = gatePassed(experience);
  const lines = stepLines(experience);

  return (
    <section className="lesson" aria-label="Meet Infie" data-step={step.id}>
      <div className="lesson-body">
        <ol className="lesson-progress" aria-label={`Step ${index + 1} of ${MEET_INFIE_STEPS.length}`}>
          {MEET_INFIE_STEPS.map((item, i) => (
            <li key={item.id} data-state={i < index ? "done" : i === index ? "current" : "next"} />
          ))}
        </ol>
        <div className="messages lesson-messages" aria-live="polite">
          {lines.map((line) => (
            <div className="bubble assistant speech" key={`${step.id}:${line}`}>
              {line}
            </div>
          ))}
          {step.activity === "target" && (
            <button
              type="button"
              className="lesson-target"
              data-selected={experience.gates.target ? "true" : "false"}
              aria-pressed={experience.gates.target}
              onClick={() => onCommand({ version: 1, type: "onboarding.target" })}
            >
              {experience.gates.target ? <Check size={18} aria-hidden="true" /> : <Sparkles size={18} aria-hidden="true" />}
              <span>{experience.gates.target ? "Selected" : "Select me"}</span>
            </button>
          )}
          {step.activity === "chat" && <UserMessages messages={messages} />}
        </div>
        {notices}
        {step.activity === "chat" && composer}
      </div>
      <footer className="lesson-nav">
        {index > 0 && (
          <button type="button" className="nav-button" onClick={() => onCommand({ version: 1, type: "onboarding.back" })}>
            <ArrowLeft size={14} aria-hidden="true" />
            Back
          </button>
        )}
        <button
          type="button"
          className="nav-button nav-button--quiet"
          onClick={() => onCommand({ version: 1, type: "onboarding.skip" })}
        >
          <X size={14} aria-hidden="true" />
          {experience.replay ? "Exit tutorial" : "Skip tutorial"}
        </button>
        <button
          type="button"
          className="nav-button nav-button--primary"
          disabled={!canContinue}
          onClick={() =>
            onCommand(isLast ? { version: 1, type: "onboarding.complete" } : { version: 1, type: "onboarding.next" })
          }
        >
          {isLast ? "Enter Home" : "Continue"}
          <ArrowRight size={14} aria-hidden="true" />
        </button>
      </footer>
    </section>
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
  const [signInPending, setSignInPending] = useState(false);
  // Set once, when the host moves from the entrance to ready with motion allowed.
  const [reveal, setReveal] = useState(false);
  const end = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLInputElement>(null);
  const received = useRef(false);
  const lastStage = useRef<SessionStage | null>(null);
  received.current = state !== null;

  // Until the host says otherwise the app is at its entrance: sign-in.
  const stage: SessionStage = state?.session.stage ?? "sign-in";
  const signedIn = stage !== "sign-in";
  const experience = signedIn ? (state?.experience ?? null) : null;
  const inLesson = experience?.mode === "meet-infie";
  const reducedMotion = state ? state.experience.reducedMotion : systemPrefersReducedMotion();
  const stepKey = experience ? `${stage}:${experience.mode}:${experience.stepId}` : stage;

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
        const previous = lastStage.current;
        lastStage.current = snapshot.session.stage;
        if (previous === "entrance" && snapshot.session.stage === "ready" && !snapshot.experience.reducedMotion) {
          setReveal(true);
        }
        setSignInPending(false);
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

  // A step or mode change from the host also ends any edit in progress.
  useEffect(() => {
    blurActiveElement();
  }, [stepKey]);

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

  const sendLessonCommand = (message: PanelMessage) => {
    blurActiveElement();
    send(message);
  };

  const level = experience ? displayLevel(experience) : null;
  const completed = experience?.status === "completed";

  const composer = (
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
  );

  const notices = (
    <>
      {!state && (
        <p role={error ? "alert" : "status"} className={error ? "notice notice--error" : "notice"}>
          {error ? "Unable to connect. Please reopen the app." : "Connecting…"}
        </p>
      )}
      {experience && !validationNotice && (!inLesson || experience.stepId === "chat") && (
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
    </>
  );

  return (
    <main
      className="spatial-panel"
      data-focused={focused ? "true" : "false"}
      data-reduced-motion={reducedMotion ? "true" : "false"}
      data-experience={experience?.mode ?? "pending"}
      data-stage={stage}
      data-reveal={reveal ? "true" : "false"}
      aria-busy={!state && !error}
      onFocusCapture={() => setFocused(true)}
    >
      {!signedIn ? (
        <SignInView
          connected={state !== null}
          rejected={state?.session.rejected ?? false}
          pending={signInPending}
          notices={notices}
          onSignIn={(email, password) => {
            if (send({ version: 1, type: "auth.signIn", email, password })) setSignInPending(true);
          }}
          onRecenter={() => send({ version: 1, type: "layout.recenter" })}
        />
      ) : (
        <>
          <header>
            <div className="brand-pill" aria-label="i2">
              <span className="brand-glyph" aria-hidden="true">
                <InfinityIcon size={16} strokeWidth={2.5} />
              </span>
              <span className="brand-wordmark">i2</span>
            </div>
            <span className="depth">{inLesson ? "Meet Infie" : "Home"}</span>
            <div className="header-actions">
              {level !== null && (
                <span
                  className="level-pill"
                  data-earned={inLesson && experience?.stepId === "enter-home" && level > (experience?.level ?? 0) ? "true" : "false"}
                >
                  Lvl. {level}
                </span>
              )}
              {experience && !inLesson && (
                <button
                  type="button"
                  className="header-button"
                  onClick={() => sendLessonCommand({ version: 1, type: "onboarding.replay" })}
                >
                  {completed ? "Replay Meet Infie" : "Meet Infie"}
                </button>
              )}
              {experience && (
                <button
                  type="button"
                  className="header-button header-button--icon"
                  aria-label="Reduce motion"
                  title="Reduce motion"
                  aria-pressed={experience.reducedMotion}
                  onClick={() =>
                    send({ version: 1, type: "prefs.reducedMotion", value: experience.reducedMotion ? "motion" : "reduce" })
                  }
                >
                  {experience.reducedMotion ? <Pause size={15} aria-hidden="true" /> : <Sparkles size={15} aria-hidden="true" />}
                </button>
              )}
              <button
                type="button"
                className="recenter"
                data-highlight={inLesson && experience?.stepId === "facing" && !experience.gates.recenter ? "true" : "false"}
                onClick={() => send({ version: 1, type: "layout.recenter" })}
                disabled={!state}
              >
                Recenter
              </button>
            </div>
          </header>
          {experience && inLesson ? (
            <MeetInfieLesson
              key={stepKey}
              experience={experience}
              messages={state?.messages ?? []}
              composer={composer}
              notices={notices}
              onCommand={sendLessonCommand}
            />
          ) : (
            <section className="conversation" aria-label="Conversation with Infie">
              <div className="messages" aria-live="polite">
                <div className="bubble assistant">{INFIE_HOME_GREETING}</div>
                <UserMessages messages={state?.messages ?? []} />
                <div ref={end} />
              </div>
              {notices}
              {composer}
            </section>
          )}
        </>
      )}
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
