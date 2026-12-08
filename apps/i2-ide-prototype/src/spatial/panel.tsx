import { ArrowLeft, ArrowRight, Check, Infinity as InfinityIcon, Pause, Sparkles, X } from "lucide-react";
import {
  useCallback,
  useEffect,
  useLayoutEffect,
  useRef,
  useState,
  type FormEvent,
  type MutableRefObject,
  type ReactNode,
} from "react";
import { createRoot } from "react-dom/client";
import { HomeChatComposer } from "../app/home/HomeChatComposer";
import { INFIE_HOME_GREETING } from "../app/home/homeCopy";
import {
  CHAT_TEXT_MAX_CHARS,
  SIGN_IN_EMAIL_MAX_CHARS,
  SIGN_IN_PASSWORD_MAX_CHARS,
  parseHostInput,
  parseHostSnapshot,
  parsePanelMessage,
  type ChatMessage,
  type ExperienceState,
  type HostSnapshot,
  type PanelMessage,
  type SessionStage,
} from "./contracts";
import { MEET_INFIE_STEPS, displayLevel, gatePassed, messageStack, stepFor, stepIndex } from "./meetInfie";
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

/**
 * One bundle, two pages. "main" is the full panel: sign-in, then Home after the lesson.
 * "messages" is the lesson's floating messages on a transparent page beside Infie.
 */
type Surface = "main" | "messages";
const SURFACE: Surface = getQueryParam("surface") === "messages" ? "messages" : "main";
/**
 * The host says how the messages panel blends. Only "premultiplied" carries partial
 * alpha, so only then do the messages fade in; under a cut-out (masked) panel an
 * opacity fade would just pop, so they appear at once instead.
 */
const BLEND_FADES = SURFACE === "messages" && getQueryParam("blend") === "premultiplied";

/** Desktop RevealingInfieText's Normal speed. */
const REVEAL_MS_PER_CHAR = 18;

/**
 * A pointer click on Continue and a controller A that arrive together count once, so
 * one press can never skip a step before the host's next snapshot arrives.
 */
const CONTINUE_GUARD_MS = 400;
let lastContinueAt = Number.NEGATIVE_INFINITY;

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

/** True while a text field has focus, so the controller's A never interrupts typing. */
function isEditingText(): boolean {
  const active = document.activeElement;
  return active instanceof HTMLInputElement || active instanceof HTMLTextAreaElement;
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

/**
 * Reveals Infie's latest line character by character, like desktop RevealingInfieText.
 * Screen readers get the whole line at once; reduced motion shows it all immediately.
 */
function RevealingLine({
  text,
  instant,
  done,
  onDone,
}: {
  text: string;
  instant: boolean;
  done: boolean;
  onDone: () => void;
}) {
  const [count, setCount] = useState(instant ? text.length : 0);
  useEffect(() => {
    if (instant || done) {
      setCount(text.length);
      if (!done) onDone();
      return;
    }
    if (count >= text.length) {
      onDone();
      return;
    }
    const timer = window.setTimeout(() => setCount((current) => current + 1), REVEAL_MS_PER_CHAR);
    return () => window.clearTimeout(timer);
  }, [count, done, instant, onDone, text.length]);
  const shown = done ? text : text.slice(0, count);
  return (
    <>
      <span className="sr-only" role="status" aria-live="polite">
        {text}
      </span>
      <span aria-hidden="true" data-revealed-text>
        {shown}
      </span>
    </>
  );
}

/** The Quest controller's A button, drawn as a small round badge. */
function AButtonBadge() {
  return (
    <span className="a-badge" aria-hidden="true">
      A
    </span>
  );
}

/**
 * Meet Infie as independent floating messages beside the 3D Infie, like the desktop
 * prototype's onboarding stage: no enclosing card or panel, just the messages, the
 * step's control, and the lesson buttons. The host owns progress and gates.
 */
function FloatingLesson({
  experience,
  messages,
  composer,
  notices,
  reducedMotion,
  connected,
  continueInput,
  onCommand,
  onRecenter,
  onToggleMotion,
}: {
  experience: ExperienceState;
  messages: ChatMessage[];
  composer: ReactNode;
  notices: ReactNode;
  reducedMotion: boolean;
  connected: boolean;
  continueInput: MutableRefObject<(() => void) | null>;
  onCommand: (message: PanelMessage) => void;
  onRecenter: () => void;
  onToggleMotion: () => void;
}) {
  const step = stepFor(experience.stepId);
  const index = stepIndex(experience.stepId);
  const isLast = index === MEET_INFIE_STEPS.length - 1;
  const canContinue = gatePassed(experience);
  const [revealed, setRevealed] = useState(reducedMotion);
  // Earlier lines that do not fit are dropped, oldest first, so no message is ever cut off.
  const [dropped, setDropped] = useState(0);
  const stackRef = useRef<HTMLDivElement>(null);
  const fullStack = messageStack(experience, 2);
  const historyCount = fullStack.filter((line) => !line.latest).length;
  const stack = fullStack.slice(Math.min(dropped, historyCount));
  const onRevealed = useCallback(() => setRevealed(true), []);
  const level = displayLevel(experience);
  const levelEarned = isLast && level > experience.level;

  const continueLesson = useCallback(() => {
    const now = performance.now();
    if (now - lastContinueAt < CONTINUE_GUARD_MS) return;
    lastContinueAt = now;
    onCommand(isLast ? { version: 1, type: "onboarding.complete" } : { version: 1, type: "onboarding.next" });
  }, [isLast, onCommand]);

  useLayoutEffect(() => {
    const el = stackRef.current;
    if (!el) return;
    if (el.scrollHeight > el.clientHeight + 1 && dropped < historyCount) {
      setDropped((count) => count + 1);
      return;
    }
    // Newest content sits at the bottom, next to the buttons.
    el.scrollTop = el.scrollHeight;
  });

  // The controller's A: finish the text first, then act exactly like the visible button.
  useEffect(() => {
    continueInput.current = () => {
      if (isEditingText()) return;
      if (!revealed) {
        setRevealed(true);
        return;
      }
      if (canContinue) continueLesson();
    };
    return () => {
      continueInput.current = null;
    };
  }, [canContinue, continueInput, continueLesson, revealed]);

  return (
    <section className="floating-lesson" aria-label="Meet Infie" data-step={step.id}>
      <div className="floating-meta">
        <span className="floating-step">
          Meet Infie · {index + 1} of {MEET_INFIE_STEPS.length}
        </span>
        <ol className="lesson-progress" aria-hidden="true">
          {MEET_INFIE_STEPS.map((item, i) => (
            <li key={item.id} data-state={i < index ? "done" : i === index ? "current" : "next"} />
          ))}
        </ol>
        {isLast && (
          <span className="level-pill" data-earned={levelEarned ? "true" : "false"}>
            Lvl. {level}
          </span>
        )}
        <button
          type="button"
          className="floating-quiet floating-icon"
          aria-label="Reduce motion"
          title="Reduce motion"
          aria-pressed={experience.reducedMotion}
          onClick={onToggleMotion}
        >
          {experience.reducedMotion ? <Pause size={14} aria-hidden="true" /> : <Sparkles size={14} aria-hidden="true" />}
        </button>
        <button type="button" className="floating-quiet" onClick={onRecenter} disabled={!connected}>
          Recenter
        </button>
      </div>
      <div className="floating-stack" ref={stackRef}>
        {stack.map((line) => (
          <div
            key={line.id}
            className="floating-message"
            data-slot={line.latest ? "infie-message" : "infie-message-history"}
            onClick={line.latest && !revealed ? onRevealed : undefined}
          >
            {line.latest ? (
              <RevealingLine text={line.text} instant={reducedMotion} done={revealed} onDone={onRevealed} />
            ) : (
              line.text
            )}
          </div>
        ))}
        {revealed && step.activity === "target" && (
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
        {revealed && step.activity === "chat" && (
          <>
            {messages.slice(-2).map((message) => (
              <div className="floating-message floating-message--user" key={message.id}>
                {message.text}
              </div>
            ))}
            {composer}
          </>
        )}
        {notices}
      </div>
      <footer className="floating-nav">
        {index > 0 && (
          <button type="button" className="floating-button" onClick={() => onCommand({ version: 1, type: "onboarding.back" })}>
            <ArrowLeft size={13} aria-hidden="true" />
            Back
          </button>
        )}
        <button
          type="button"
          className="floating-button floating-button--quiet"
          onClick={() => onCommand({ version: 1, type: "onboarding.skip" })}
        >
          <X size={13} aria-hidden="true" />
          {experience.replay ? "Exit tutorial" : "Skip tutorial"}
        </button>
        {revealed && (
          <button
            type="button"
            className="floating-button floating-button--continue"
            disabled={!canContinue}
            aria-describedby="floating-a-hint"
            onClick={continueLesson}
          >
            <AButtonBadge />
            {isLast ? "Enter Home" : "Continue"}
            <ArrowRight size={13} aria-hidden="true" />
          </button>
        )}
        <span id="floating-a-hint" className="sr-only">
          Or press A on the right controller.
        </span>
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
  // Set once, when the lesson ends and Home appears with motion allowed.
  const [reveal, setReveal] = useState(false);
  // The messages surface: set once each time the lesson starts showing (after Infie lands).
  const [lessonReveal, setLessonReveal] = useState(false);
  const end = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLInputElement>(null);
  // Set by the floating lesson; called for each controller A press the host forwards.
  const continueInput = useRef<(() => void) | null>(null);
  const lastMode = useRef<string | null>(null);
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
      if (parseHostInput(event.data)) {
        continueInput.current?.();
        return;
      }
      const snapshot = parseHostSnapshot(event.data);
      if (snapshot) {
        const previous = lastStage.current;
        const previousMode = lastMode.current;
        lastStage.current = snapshot.session.stage;
        lastMode.current = snapshot.experience.mode;
        // The full panel fades in once when Home appears, which only happens when the
        // lesson ends (Enter Home, or Skip/Exit). Sign-in always leads to the lesson.
        if (
          SURFACE === "main" &&
          snapshot.session.stage === "ready" &&
          snapshot.experience.mode === "home" &&
          previous === "ready" &&
          previousMode === "meet-infie" &&
          !snapshot.experience.reducedMotion
        ) {
          setReveal(true);
        } else if (snapshot.experience.reducedMotion) {
          // Reduced motion removes the fade, so it never ends on its own; drop it here
          // or turning motion back on would replay it and briefly hide Home.
          setReveal(false);
        }
        // The floating messages fade in each time the lesson starts showing: when Infie
        // lands after sign-in or Replay, or when a late page first sees the lesson. Step
        // changes keep showing, so they never fade again.
        if (SURFACE === "messages") {
          const showing = snapshot.session.stage === "ready" && snapshot.experience.mode === "meet-infie";
          const wasShowing = previous === "ready" && previousMode === "meet-infie";
          if (showing && !wasShowing && BLEND_FADES && !snapshot.experience.reducedMotion) {
            setLessonReveal(true);
          } else if (!showing || snapshot.experience.reducedMotion) {
            setLessonReveal(false);
          }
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
      {experience && !validationNotice && (SURFACE === "messages" ? experience.stepId === "chat" : !inLesson) && (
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

  if (SURFACE === "messages") {
    // Nothing is drawn until the lesson is showing; the host keeps this page hidden till then.
    const lessonShowing = stage === "ready" && experience !== null && inLesson;
    return (
      <main
        className="floating-surface"
        data-reduced-motion={reducedMotion ? "true" : "false"}
        data-experience={experience?.mode ?? "pending"}
        data-stage={stage}
        data-blend={BLEND_FADES ? "premultiplied" : "masked"}
        data-reveal={lessonReveal ? "true" : "false"}
        onFocusCapture={() => setFocused(true)}
        onAnimationEnd={(event) => {
          // The fade runs once per arrival; clear it so a later style change cannot restart it.
          if (event.target === event.currentTarget && event.animationName === "lesson-reveal") setLessonReveal(false);
        }}
      >
        {/* A page that never reaches the host says so, instead of leaving an empty scene. */}
        {!state && error && (
          <p role="alert" className="notice notice--error">
            Unable to connect. Please reopen the app.
          </p>
        )}
        {lessonShowing && experience && (
          <FloatingLesson
            key={stepKey}
            experience={experience}
            messages={state?.messages ?? []}
            composer={composer}
            notices={notices}
            reducedMotion={reducedMotion}
            connected={state !== null}
            continueInput={continueInput}
            onCommand={sendLessonCommand}
            onRecenter={() => send({ version: 1, type: "layout.recenter" })}
            onToggleMotion={() =>
              send({ version: 1, type: "prefs.reducedMotion", value: experience.reducedMotion ? "motion" : "reduce" })
            }
          />
        )}
      </main>
    );
  }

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
      onAnimationEnd={(event) => {
        // The fade runs once; clear it so a later style change cannot restart it.
        if (event.target === event.currentTarget && event.animationName === "panel-reveal") setReveal(false);
      }}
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
              {level !== null && <span className="level-pill">Lvl. {level}</span>}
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
                onClick={() => send({ version: 1, type: "layout.recenter" })}
                disabled={!state}
              >
                Recenter
              </button>
            </div>
          </header>
          {experience && inLesson ? (
            // The lesson shows as floating messages beside Infie; this panel is hidden meanwhile.
            <section className="conversation" aria-label="Meet Infie">
              <p className="notice lesson-elsewhere">Meet Infie is showing beside Infie.</p>
            </section>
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

document.documentElement.dataset.surface = SURFACE;
createRoot(document.getElementById("root")!).render(<SpatialPanel />);
