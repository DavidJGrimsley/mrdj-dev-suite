import { ArrowLeft, ArrowRight, Check, Infinity as InfinityIcon, Pause, RotateCcw, Sparkles, X } from "lucide-react";
import {
  useCallback,
  useEffect,
  useId,
  useLayoutEffect,
  useMemo,
  useRef,
  useState,
  type FormEvent,
  type MutableRefObject,
  type ReactNode,
} from "react";
import { createRoot } from "react-dom/client";
import { HomeChatComposer } from "../app/home/HomeChatComposer";
import {
  CHAT_TEXT_MAX_CHARS,
  SIGN_IN_EMAIL_MAX_CHARS,
  SIGN_IN_PASSWORD_MAX_CHARS,
  parseHostInput,
  parseHostReveal,
  parseHostSnapshot,
  parsePanelMessage,
  type ChatMessage,
  type ExperienceState,
  type HostSnapshot,
  type PanelMessage,
  type SessionStage,
} from "./contracts";
import {
  CHAT_SESSION_NOTICE,
  HOME_ARRIVED_LINE,
  HOME_PROMPT_LINE,
  MEET_INFIE_STEPS,
  canGoBack,
  displayLevel,
  gatePassed,
  messageStack,
  showsComposer,
  stepFor,
  stepIndex,
} from "./meetInfie";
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
 * One bundle, three surfaces:
 * - "main": Sign-In panel, front and center.
 * - "messages": Floating conversation & composer surface beside Infie for Meet Infie and Home.
 * - "controls": Independent centered, low-FOV, subtly curved tap-friendly control bar.
 */
type Surface = "main" | "messages" | "controls";
const SURFACE: Surface = (() => {
  const value = getQueryParam("surface");
  if (value === "messages") return "messages";
  if (value === "controls") return "controls";
  return "main";
})();
const BLEND_FADES =
  (SURFACE === "messages" || SURFACE === "controls") && getQueryParam("blend") === "premultiplied";

/** Desktop RevealingInfieText's Normal speed. */
const REVEAL_MS_PER_CHAR = 18;
/** Maximum active messages shown in the rolling floating conversation stack. */
const MAX_VISIBLE_MESSAGES = 3;
/** Smooth height-collapse dissolve duration for a 4th-message eviction. */
const DISSOLVE_MS = 240;
/** Choreography timings for the seamless tutorial -> Home transition. */
const HOME_LOGO_DELAY_MS = 320;
const HOME_PROMPT_DELAY_MS = 700;
const CONTINUE_MORPH_MS = 260;

/**
 * A pointer click on Continue and a controller A that arrive together count once, so
 * one press can never skip a step before the host's next snapshot arrives.
 */
const CONTINUE_GUARD_MS = 400;
let lastContinueAt = Number.NEGATIVE_INFINITY;

/** Prevents duplicate submit when IME compositionend and Enter/Send arrive together. */
const SUBMIT_DEDUP_MS = 450;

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

/**
 * Accessible reduced-motion toggle (Sparkles / Pause) with custom hover and
 * keyboard focus-visible tooltip. Never sticks open after a pointer click.
 */
function MotionControl({
  reducedMotion,
  disabled,
  placement,
  className,
  onToggle,
}: {
  reducedMotion: boolean;
  disabled: boolean;
  placement: "above" | "below";
  className?: string;
  onToggle: () => void;
}) {
  const tooltipId = useId();
  const [hovered, setHovered] = useState(false);
  const [focusVisible, setFocusVisible] = useState(false);
  const open = hovered || focusVisible;
  const tooltipText = reducedMotion ? "Reduce motion: On" : "Reduce motion";

  return (
    <span
      className={className ? `motion-control ${className}` : "motion-control"}
      data-tooltip-placement={placement}
      data-tooltip-open={open ? "true" : "false"}
      onPointerEnter={() => setHovered(true)}
      onPointerLeave={() => setHovered(false)}
    >
      <button
        type="button"
        className="floating-quiet motion-button"
        aria-label="Reduce motion"
        aria-pressed={reducedMotion}
        aria-describedby={tooltipId}
        disabled={disabled}
        onFocus={(event) => {
          const isFocusVisible =
            typeof event.currentTarget.matches === "function" && event.currentTarget.matches(":focus-visible");
          setFocusVisible(isFocusVisible);
        }}
        onBlur={() => setFocusVisible(false)}
        onKeyDown={(event) => {
          if (event.key === "Escape") {
            setHovered(false);
            setFocusVisible(false);
          }
        }}
        onClick={() => {
          setFocusVisible(false);
          onToggle();
        }}
      >
        {reducedMotion ? <Pause size={15} aria-hidden="true" /> : <Sparkles size={15} aria-hidden="true" />}
      </button>
      <span id={tooltipId} role="tooltip" className="motion-tooltip" aria-hidden={!open}>
        {tooltipText}
      </span>
    </span>
  );
}

/**
 * Sign-in card on the main panel. Includes the real reduced-motion toggle before the
 * intro starts; Quest system recenter handles repositioning natively.
 */
function SignInView({
  connected,
  rejected,
  pending,
  reducedMotion,
  notices,
  onSignIn,
  onToggleMotion,
}: {
  connected: boolean;
  rejected: boolean;
  pending: boolean;
  reducedMotion: boolean;
  notices: ReactNode;
  onSignIn: (email: string, password: string) => void;
  onToggleMotion: () => void;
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
      <MotionControl
        reducedMotion={reducedMotion}
        disabled={!connected}
        placement="below"
        className="auth-motion"
        onToggle={onToggleMotion}
      />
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
 * Reveals Infie's latest message character by character while keeping full accessible
 * text inside the parent aria-live="polite" log (single announcement, zero chatter).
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
  const [count, setCount] = useState(instant || done ? text.length : 0);

  useEffect(() => {
    setCount(instant || done ? text.length : 0);
  }, [text, instant, done]);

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
      <span className="sr-only">{text}</span>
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

type HomeTransitionPhase = "lesson" | "arrived" | "logo" | "ready";
type ContinueMorphState = "visible" | "morphing" | "gone";

/** Shared seamless tutorial -> Home transition choreography across Messages and Controls. */
function useHomeChoreography(
  experience: ExperienceState,
  messages: ChatMessage[],
  reducedMotion: boolean,
) {
  const inLesson = experience.mode === "meet-infie";
  const [releasedPromptIds, setReleasedPromptIds] = useState<Record<number, true>>({});
  const [logoUnlockedForArrivedId, setLogoUnlockedForArrivedId] = useState<Record<number, true>>({});
  const [continueMorph, setContinueMorph] = useState<ContinueMorphState>(() => (inLesson ? "visible" : "gone"));
  const prevModeRef = useRef(experience.mode);

  const stagedHomePair = useMemo(() => {
    if (inLesson || reducedMotion) return null;
    for (let i = messages.length - 1; i >= 0; i--) {
      if (messages[i].role === "assistant" && messages[i].text === HOME_ARRIVED_LINE) {
        const arrivedId = messages[i].id;
        const next = messages[i + 1];
        const promptId =
          next && next.role === "assistant" && next.text === HOME_PROMPT_LINE ? next.id : null;
        const hasUserAfter = promptId !== null && messages.some((m) => m.id > promptId && m.role === "user");
        return { arrivedId, promptId, hasUserAfter };
      }
    }
    return null;
  }, [inLesson, messages, reducedMotion]);

  const stagedArrivedId = stagedHomePair?.arrivedId ?? null;
  const stagedPromptId =
    stagedHomePair &&
    stagedHomePair.promptId !== null &&
    !stagedHomePair.hasUserAfter &&
    !releasedPromptIds[stagedHomePair.promptId]
      ? stagedHomePair.promptId
      : null;

  const logoVisible =
    !inLesson &&
    (reducedMotion ||
      stagedArrivedId === null ||
      Boolean(stagedHomePair?.hasUserAfter) ||
      Boolean(logoUnlockedForArrivedId[stagedArrivedId]));

  const homePhase: HomeTransitionPhase = inLesson
    ? "lesson"
    : !logoVisible
      ? "arrived"
      : stagedPromptId !== null
        ? "logo"
        : "ready";

  useEffect(() => {
    const prevMode = prevModeRef.current;
    prevModeRef.current = experience.mode;

    if (experience.mode === "meet-infie") {
      setContinueMorph("visible");
      return;
    }

    if (reducedMotion || stagedArrivedId === null || stagedHomePair?.hasUserAfter) {
      setContinueMorph("gone");
      return;
    }

    if (prevMode === "meet-infie" || !logoUnlockedForArrivedId[stagedArrivedId]) {
      const arrivedId = stagedArrivedId;
      const promptId = stagedHomePair?.promptId ?? null;
      const logoTimer = window.setTimeout(() => {
        setLogoUnlockedForArrivedId((prev) => (prev[arrivedId] ? prev : { ...prev, [arrivedId]: true }));
        setContinueMorph("morphing");
      }, HOME_LOGO_DELAY_MS);
      const morphEndTimer = window.setTimeout(() => {
        setContinueMorph("gone");
      }, HOME_LOGO_DELAY_MS + CONTINUE_MORPH_MS);
      const promptTimer =
        promptId !== null
          ? window.setTimeout(() => {
              setReleasedPromptIds((prev) => (prev[promptId] ? prev : { ...prev, [promptId]: true }));
            }, HOME_PROMPT_DELAY_MS)
          : null;
      return () => {
        window.clearTimeout(logoTimer);
        window.clearTimeout(morphEndTimer);
        if (promptTimer !== null) window.clearTimeout(promptTimer);
      };
    }
  }, [experience.mode, reducedMotion, stagedArrivedId, stagedHomePair?.hasUserAfter, stagedHomePair?.promptId]); // eslint-disable-line react-hooks/exhaustive-deps

  const showContinueSlot =
    inLesson ||
    (!reducedMotion &&
      stagedArrivedId !== null &&
      !stagedHomePair?.hasUserAfter &&
      continueMorph !== "gone");

  return {
    stagedArrivedId,
    stagedPromptId,
    logoVisible,
    continueMorph,
    homePhase,
    showContinueSlot,
  };
}

/**
 * Floating conversation & composer surface for BOTH Meet Infie and Home on Surface.MESSAGES:
 * - Same physical panel size, same persistent DOM container, same rolling 3-message stack.
 * - Dissolves the oldest message smoothly when a 4th arrives (instant under reduced motion).
 * - Persistent chat composer from the chat step onward into Home.
 * - Controls live separately on the centered curved `controls` surface.
 */
function FloatingExperience({
  experience,
  messages,
  composer,
  notices,
  reducedMotion,
  continueInput,
  onCommand,
}: {
  experience: ExperienceState;
  messages: ChatMessage[];
  composer: ReactNode;
  notices: ReactNode;
  reducedMotion: boolean;
  continueInput: MutableRefObject<((source: "button" | "tap") => void) | null>;
  onCommand: (message: PanelMessage, blurBefore?: boolean) => void;
}) {
  const inLesson = experience.mode === "meet-infie";
  const step = stepFor(experience.stepId);
  const isLastStep = stepIndex(experience.stepId) === MEET_INFIE_STEPS.length - 1;
  const canContinue = inLesson && gatePassed(experience);
  const composerVisible = showsComposer(experience);
  const { stagedPromptId, homePhase } = useHomeChoreography(experience, messages, reducedMotion);

  // Track which assistant message IDs have finished revealing so only newly appended Infie
  // messages type out, never re-typing earlier bubbles.
  const [revealedIds, setRevealedIds] = useState<Record<number, true>>({});
  const lastReportedRevealRef = useRef<number>(0);
  const markRevealed = useCallback((id: number) => {
    setRevealedIds((prev) => (prev[id] ? prev : { ...prev, [id]: true }));
  }, []);

  // Dissolving 4th message state (at most one exiting item at a time).
  const [dissolving, setDissolving] = useState<ChatMessage | null>(null);
  const dissolveTimerRef = useRef<number | null>(null);
  const prevActiveIdsRef = useRef<number[]>([]);
  const prevActiveMapRef = useRef<Map<number, ChatMessage>>(new Map());
  const stackRef = useRef<HTMLDivElement>(null);

  // Authoritative unified chronological messages (fallback to stepLines only if a mock
  // omits assistant messages entirely).
  const chronological = useMemo<ChatMessage[]>(() => {
    const hasAssistant = messages.some((m) => m.role === "assistant");
    if (hasAssistant || !inLesson) {
      return stagedPromptId === null ? messages : messages.filter((m) => m.id !== stagedPromptId);
    }
    const fallbackAssistant: ChatMessage[] = messageStack(experience, 2).map((line, i) => ({
      id: -(i + 1),
      role: "assistant",
      text: line.text,
    }));
    return [...fallbackAssistant, ...messages];
  }, [experience, inLesson, messages, stagedPromptId]);

  const visibleMessages = useMemo(
    () => chronological.slice(-MAX_VISIBLE_MESSAGES),
    [chronological],
  );

  // Detect 4th-message eviction (when a new message pushes the oldest out of the 3-slot window).
  useEffect(() => {
    const prevIds = prevActiveIdsRef.current;
    const prevMap = prevActiveMapRef.current;
    const nextIds = visibleMessages.map((m) => m.id);
    const nextSet = new Set(nextIds);
    const prevMax = prevIds.length > 0 ? prevIds[prevIds.length - 1] : Number.NEGATIVE_INFINITY;
    const nextMax = nextIds.length > 0 ? nextIds[nextIds.length - 1] : Number.NEGATIVE_INFINITY;
    const grewForward = nextMax > prevMax && prevIds.length >= MAX_VISIBLE_MESSAGES;

    if (grewForward) {
      const evictedId = prevIds.find((id) => !nextSet.has(id));
      const evicted = evictedId !== undefined ? prevMap.get(evictedId) ?? null : null;
      if (dissolveTimerRef.current !== null) {
        window.clearTimeout(dissolveTimerRef.current);
        dissolveTimerRef.current = null;
      }
      if (evicted && !reducedMotion) {
        setDissolving(evicted);
        dissolveTimerRef.current = window.setTimeout(() => {
          setDissolving(null);
          dissolveTimerRef.current = null;
        }, DISSOLVE_MS);
      } else {
        setDissolving(null);
      }
    } else if (nextIds.length < prevIds.length) {
      // Back navigation or Replay reset: drop any dissolving ghost immediately.
      if (dissolveTimerRef.current !== null) {
        window.clearTimeout(dissolveTimerRef.current);
        dissolveTimerRef.current = null;
      }
      setDissolving(null);
    }

    prevActiveIdsRef.current = nextIds;
    const nextMap = new Map<number, ChatMessage>();
    visibleMessages.forEach((m) => nextMap.set(m.id, m));
    prevActiveMapRef.current = nextMap;
  }, [visibleMessages, reducedMotion]);

  useEffect(() => {
    return () => {
      if (dissolveTimerRef.current !== null) window.clearTimeout(dissolveTimerRef.current);
    };
  }, []);

  const latestMessage = visibleMessages.length > 0 ? visibleMessages[visibleMessages.length - 1] : null;
  const latestAssistantId = latestMessage?.role === "assistant" ? latestMessage.id : null;
  const latestRevealed =
    latestAssistantId === null || reducedMotion || Boolean(revealedIds[latestAssistantId]);

  // Report completed typewriter reveal to the host so the separate curved controls bar
  // keeps its Continue button in lockstep without duplicating reveal timers.
  useEffect(() => {
    if (!inLesson) {
      lastReportedRevealRef.current = 0;
      return;
    }
    if (latestAssistantId !== null && latestAssistantId > 0 && latestRevealed) {
      if (lastReportedRevealRef.current !== latestAssistantId) {
        lastReportedRevealRef.current = latestAssistantId;
        onCommand({ version: 1, type: "onboarding.revealed", messageId: latestAssistantId }, false);
      }
    }
  }, [inLesson, latestAssistantId, latestRevealed, onCommand]);

  const continueLesson = useCallback(() => {
    if (!inLesson) return;
    const now = performance.now();
    if (now - lastContinueAt < CONTINUE_GUARD_MS) return;
    lastContinueAt = now;
    // Keep input focus intact when stepping across chat -> enter-home -> Home.
    const preserveInput = showsComposer(experience);
    onCommand(
      isLastStep ? { version: 1, type: "onboarding.complete" } : { version: 1, type: "onboarding.next" },
      !preserveInput,
    );
  }, [experience, inLesson, isLastStep, onCommand]);

  // Keep the latest message pinned to the bottom of the stack with zero clipping.
  useLayoutEffect(() => {
    const el = stackRef.current;
    if (!el) return;
    el.scrollTop = el.scrollHeight;
  }, [visibleMessages, dissolving, latestRevealed, step.activity]);

  // Controller A ("button") and direct curved controls-bar Continue tap ("tap").
  // Physical A never interrupts active typing; a deliberate controls-bar tap commits/blurs
  // focus (preserving the draft) and runs the same reveal-first -> advance logic.
  useEffect(() => {
    if (!inLesson) {
      continueInput.current = null;
      return;
    }
    continueInput.current = (source) => {
      if (source === "button" && isEditingText()) return;
      if (source === "tap" && isEditingText()) blurActiveElement();
      if (latestAssistantId !== null && !latestRevealed) {
        markRevealed(latestAssistantId);
        return;
      }
      if (canContinue) continueLesson();
    };
    return () => {
      continueInput.current = null;
    };
  }, [canContinue, continueInput, continueLesson, inLesson, latestAssistantId, latestRevealed, markRevealed]);

  const showTargetButton = inLesson && step.activity === "target" && latestRevealed;

  // Unified keyed list: dissolving oldest message keeps its exact React key & DOM node
  // (never re-inserting surviving siblings into the aria-live="polite" log!).
  const renderList = useMemo(
    () => [
      ...(dissolving && !visibleMessages.some((m) => m.id === dissolving.id)
        ? [{ msg: dissolving, exiting: true }]
        : []),
      ...visibleMessages.map((msg) => ({ msg, exiting: false })),
    ],
    [dissolving, visibleMessages],
  );

  return (
    <section
      className="floating-lesson"
      aria-label={inLesson ? "Meet Infie" : "Conversation with Infie"}
      data-mode={experience.mode}
      data-step={inLesson ? step.id : "active"}
      data-home-phase={homePhase}
    >
      <div
        className="floating-stack"
        ref={stackRef}
        role="log"
        aria-live="polite"
        aria-relevant="additions"
      >
        {renderList.map(({ msg, exiting }) => {
          const isLatest = !exiting && latestMessage?.id === msg.id;
          const isAssistant = msg.role === "assistant";
          const isDone = exiting || !isAssistant || !isLatest || reducedMotion || Boolean(revealedIds[msg.id]);
          const slot = isAssistant
            ? isLatest
              ? "infie-message"
              : "infie-message-history"
            : "user-message";
          return (
            <div
              key={msg.id}
              className="floating-message-slot"
              data-dissolving={exiting ? "true" : undefined}
              data-message-id={msg.id}
              aria-hidden={exiting ? true : undefined}
            >
              <div className="floating-message-slot-inner">
                <div
                  className={
                    isAssistant
                      ? "floating-message"
                      : "floating-message floating-message--user"
                  }
                  data-slot={slot}
                  data-message-id={msg.id}
                  onClick={isAssistant && isLatest && !isDone ? () => markRevealed(msg.id) : undefined}
                >
                  {isAssistant && isLatest ? (
                    <RevealingLine
                      text={msg.text}
                      instant={reducedMotion}
                      done={isDone}
                      onDone={() => markRevealed(msg.id)}
                    />
                  ) : (
                    msg.text
                  )}
                </div>
              </div>
            </div>
          );
        })}
        {showTargetButton && (
          <button
            type="button"
            className="lesson-target"
            data-selected={experience.gates.target ? "true" : "false"}
            aria-pressed={experience.gates.target}
            onClick={() => onCommand({ version: 1, type: "onboarding.target" }, true)}
          >
            {experience.gates.target ? (
              <Check size={18} aria-hidden="true" />
            ) : (
              <Sparkles size={18} aria-hidden="true" />
            )}
            <span>{experience.gates.target ? "Selected" : "Select me"}</span>
          </button>
        )}
      </div>

      <div className="floating-dock">
        {notices}
        {composerVisible && <div className="floating-composer-wrap">{composer}</div>}
      </div>
    </section>
  );
}

/**
 * Independent centered, low-FOV, subtly curved tap-friendly control bar (`?surface=controls`).
 * Sized at 1 CSS px = 1.0 mm (560 x 94 px on a 0.56 x 0.094 m cylinder) so every button
 * provides a generous direct hand-poke target (>= 58 mm tall) with clear tactile feedback.
 */
function FloatingControlsBar({
  experience,
  messages,
  reducedMotion,
  connected,
  revealedIds,
  onCommand,
  onToggleMotion,
}: {
  experience: ExperienceState;
  messages: ChatMessage[];
  reducedMotion: boolean;
  connected: boolean;
  revealedIds: Record<number, true>;
  onCommand: (message: PanelMessage, blurBefore?: boolean) => void;
  onToggleMotion: () => void;
}) {
  const inLesson = experience.mode === "meet-infie";
  const step = stepFor(experience.stepId);
  const isLastStep = stepIndex(experience.stepId) === MEET_INFIE_STEPS.length - 1;
  const canContinue = inLesson && gatePassed(experience);
  const showBack = canGoBack(experience);
  const showExit = inLesson && experience.replay;
  const level = displayLevel(experience);
  const levelEarned = inLesson && isLastStep && level > experience.level;
  const completed = experience.status === "completed";
  const { logoVisible, continueMorph, homePhase, showContinueSlot } = useHomeChoreography(
    experience,
    messages,
    reducedMotion,
  );
  const showLevelPill = (inLesson && isLastStep && level > 0) || (logoVisible && level > 0);
  const hasLeft = logoVisible || showBack || showExit || showLevelPill;
  const latestMessage = messages.length > 0 ? messages[messages.length - 1] : null;
  const latestAssistantId = latestMessage?.role === "assistant" ? latestMessage.id : null;
  const latestRevealed =
    latestAssistantId === null || reducedMotion || Boolean(revealedIds[latestAssistantId]);
  const motionLabel = reducedMotion ? "Enable motion" : "Reduce motion";

  return (
    <nav
      className="controls-dock"
      aria-label="Controls"
      data-mode={experience.mode}
      data-step={inLesson ? step.id : "active"}
      data-home-phase={homePhase}
      data-has-left={hasLeft ? "true" : "false"}
    >
      {hasLeft && (
        <div className="controls-dock-left">
          {logoVisible && (
            <div className="brand-pill floating-brand controls-brand" aria-label="i2" data-logo-visible="true">
              <span className="brand-glyph" aria-hidden="true">
                <InfinityIcon size={18} strokeWidth={2.5} />
              </span>
              <span className="brand-wordmark">i2</span>
            </div>
          )}
          {showBack && (
            <button
              type="button"
              className="controls-button"
              onClick={() => onCommand({ version: 1, type: "onboarding.back" })}
            >
              <ArrowLeft size={17} aria-hidden="true" />
              <span>Back</span>
            </button>
          )}
          {showExit && (
            <button
              type="button"
              className="controls-button controls-button--quiet"
              onClick={() => onCommand({ version: 1, type: "onboarding.skip" })}
            >
              <X size={17} aria-hidden="true" />
              <span>Exit tutorial</span>
            </button>
          )}
          {showLevelPill && (
            <span className="level-pill controls-level" data-earned={levelEarned ? "true" : "false"}>
              Lvl. {level}
            </span>
          )}
          {logoVisible && (
            <button
              type="button"
              className="controls-button controls-button--quiet"
              onClick={() => onCommand({ version: 1, type: "onboarding.replay" })}
            >
              <RotateCcw size={17} aria-hidden="true" />
              <span>{completed ? "Replay Meet Infie" : "Meet Infie"}</span>
            </button>
          )}
        </div>
      )}

      <div className="controls-dock-right">
        <button
          type="button"
          className="controls-button controls-motion"
          aria-label={motionLabel}
          aria-pressed={reducedMotion}
          disabled={!connected}
          onClick={onToggleMotion}
        >
          {reducedMotion ? <Pause size={17} aria-hidden="true" /> : <Sparkles size={17} aria-hidden="true" />}
          <span>{reducedMotion ? "Calm" : "Motion"}</span>
        </button>
        {showContinueSlot && (
          <button
            type="button"
            className="controls-button floating-button--continue"
            data-morph-out={continueMorph === "morphing" ? "true" : "false"}
            disabled={!canContinue || !latestRevealed || continueMorph === "morphing"}
            tabIndex={continueMorph === "morphing" ? -1 : 0}
            aria-hidden={continueMorph === "morphing" ? true : undefined}
            aria-describedby="controls-a-hint"
            onClick={() => onCommand({ version: 1, type: "onboarding.continue" })}
          >
            <AButtonBadge />
            <span>Continue</span>
            <ArrowRight size={17} aria-hidden="true" />
          </button>
        )}
      </div>
      <span id="controls-a-hint" className="sr-only">
        Or press A on the right controller.
      </span>
    </nav>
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
  // Both floating surfaces fade in once when Infie lands after sign-in or Replay.
  const [lessonReveal, setLessonReveal] = useState(false);
  const [remoteRevealedIds, setRemoteRevealedIds] = useState<Record<number, true>>({});
  const inputRef = useRef<HTMLInputElement>(null);
  const continueInput = useRef<((source: "button" | "tap") => void) | null>(null);
  const lastSubmittedRef = useRef<{ text: string; at: number }>({ text: "", at: Number.NEGATIVE_INFINITY });
  const received = useRef(false);
  const lastStage = useRef<SessionStage | null>(null);
  const lastMode = useRef<string | null>(null);
  const lastStepId = useRef<string | null>(null);
  received.current = state !== null;

  const stage: SessionStage = state?.session.stage ?? "sign-in";
  const signedIn = stage !== "sign-in";
  const experience = state?.experience ?? null;
  const activeExperience = signedIn ? experience : null;
  const reducedMotion = state ? state.experience.reducedMotion : systemPrefersReducedMotion();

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
      const hostInput = parseHostInput(event.data);
      if (hostInput) {
        continueInput.current?.(hostInput.source === "tap" ? "tap" : "button");
        return;
      }
      const hostReveal = parseHostReveal(event.data);
      if (hostReveal) {
        setRemoteRevealedIds((prev) =>
          prev[hostReveal.messageId] ? prev : { ...prev, [hostReveal.messageId]: true },
        );
        return;
      }
      const snapshot = parseHostSnapshot(event.data);
      if (snapshot) {
        const previousStage = lastStage.current;
        const previousMode = lastMode.current;
        const previousStep = lastStepId.current;
        lastStage.current = snapshot.session.stage;
        lastMode.current = snapshot.experience.mode;
        lastStepId.current = snapshot.experience.stepId;

        if (SURFACE === "messages" || SURFACE === "controls") {
          const showing = snapshot.session.stage === "ready";
          const wasShowing = previousStage === "ready";
          if (showing && !wasShowing && BLEND_FADES && !snapshot.experience.reducedMotion) {
            setLessonReveal(true);
          } else if (!showing || snapshot.experience.reducedMotion) {
            setLessonReveal(false);
          }
          if (SURFACE === "controls" && snapshot.session.stage !== "ready") {
            setRemoteRevealedIds({});
          }
        }

        // Only blur active input when leaving an editable phase (never across chat -> enter-home -> home).
        const wasEditable =
          previousStage === "ready" &&
          (previousMode === "home" || previousStep === "chat" || previousStep === "enter-home");
        const nowEditable =
          snapshot.session.stage === "ready" &&
          (snapshot.experience.mode === "home" ||
            snapshot.experience.stepId === "chat" ||
            snapshot.experience.stepId === "enter-home");
        if (wasEditable && !nowEditable) {
          blurActiveElement();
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

  const send = useCallback((message: PanelMessage): boolean => {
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
  }, []);

  const sendExperienceCommand = useCallback(
    (message: PanelMessage, blurBefore = false) => {
      if (blurBefore) blurActiveElement();
      send(message);
    },
    [send],
  );

  const toggleReducedMotion = useCallback(() => {
    send({
      version: 1,
      type: "prefs.reducedMotion",
      value: reducedMotion ? "motion" : "reduce",
    });
  }, [reducedMotion, send]);

  const sendPromoted = activeExperience?.mode === "home";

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
      sendPromoted={sendPromoted}
      onSend={(liveValue) => {
        // Read live DOM value synchronously before blur so active IME dictation never drops words.
        const raw = typeof liveValue === "string" ? liveValue : inputRef.current?.value ?? draft;
        const text = raw.trim();
        if (!text || !state) return;
        if (text.length > CHAT_TEXT_MAX_CHARS) {
          setValidationNotice(`Message must be ${CHAT_TEXT_MAX_CHARS} characters or fewer.`);
          return;
        }
        const now = performance.now();
        if (lastSubmittedRef.current.text === text && now - lastSubmittedRef.current.at < SUBMIT_DEDUP_MS) {
          return;
        }
        lastSubmittedRef.current = { text, at: now };
        if (send({ version: 1, type: "chat.submit", text })) {
          setDraft("");
          if (inputRef.current) inputRef.current.value = "";
          setValidationNotice(null);
          inputRef.current?.blur();
          blurActiveElement();
        }
      }}
    />
  );

  const showSessionNotice = activeExperience !== null && showsComposer(activeExperience) && !validationNotice;

  const notices = (
    <>
      {!state && (
        <p role={error ? "alert" : "status"} className={error ? "notice notice--error" : "notice"}>
          {error ? "Unable to connect. Please reopen the app." : "Connecting…"}
        </p>
      )}
      {showSessionNotice && <p className="notice">{CHAT_SESSION_NOTICE}</p>}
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
    const experienceShowing = stage === "ready" && activeExperience !== null;
    return (
      <main
        className="floating-surface"
        data-reduced-motion={reducedMotion ? "true" : "false"}
        data-experience={activeExperience?.mode ?? "pending"}
        data-stage={stage}
        data-blend={BLEND_FADES ? "premultiplied" : "masked"}
        data-reveal={lessonReveal ? "true" : "false"}
        onFocusCapture={() => setFocused(true)}
        onAnimationEnd={(event) => {
          if (event.target === event.currentTarget && event.animationName === "lesson-reveal") {
            setLessonReveal(false);
          }
        }}
      >
        {!state && error && (
          <p role="alert" className="notice notice--error">
            Unable to connect. Please reopen the app.
          </p>
        )}
        {experienceShowing && activeExperience && (
          <FloatingExperience
            experience={activeExperience}
            messages={state?.messages ?? []}
            composer={composer}
            notices={notices}
            reducedMotion={reducedMotion}
            continueInput={continueInput}
            onCommand={sendExperienceCommand}
          />
        )}
      </main>
    );
  }

  if (SURFACE === "controls") {
    const experienceShowing = stage === "ready" && activeExperience !== null;
    return (
      <main
        className="floating-surface controls-surface"
        data-reduced-motion={reducedMotion ? "true" : "false"}
        data-experience={activeExperience?.mode ?? "pending"}
        data-stage={stage}
        data-blend={BLEND_FADES ? "premultiplied" : "masked"}
        data-reveal={lessonReveal ? "true" : "false"}
        onFocusCapture={() => setFocused(true)}
        onAnimationEnd={(event) => {
          if (event.target === event.currentTarget && event.animationName === "lesson-reveal") {
            setLessonReveal(false);
          }
        }}
      >
        {!state && error && (
          <p role="alert" className="notice notice--error">
            Unable to connect. Please reopen the app.
          </p>
        )}
        {experienceShowing && activeExperience && (
          <FloatingControlsBar
            experience={activeExperience}
            messages={state?.messages ?? []}
            reducedMotion={reducedMotion}
            connected={state !== null}
            revealedIds={remoteRevealedIds}
            onCommand={sendExperienceCommand}
            onToggleMotion={toggleReducedMotion}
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
      data-experience={activeExperience?.mode ?? "pending"}
      data-stage={stage}
      aria-busy={!state && !error}
      onFocusCapture={() => setFocused(true)}
    >
      {!signedIn ? (
        <SignInView
          connected={state !== null}
          rejected={state?.session.rejected ?? false}
          pending={signInPending}
          reducedMotion={reducedMotion}
          notices={notices}
          onSignIn={(email, password) => {
            if (send({ version: 1, type: "auth.signIn", email, password })) setSignInPending(true);
          }}
          onToggleMotion={toggleReducedMotion}
        />
      ) : (
        <section className="surface-inactive" aria-hidden="true" />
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
