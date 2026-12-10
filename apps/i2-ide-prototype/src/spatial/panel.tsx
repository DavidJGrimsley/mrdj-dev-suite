import {
  ArrowLeft,
  ArrowRight,
  Bell,
  Check,
  ChevronDown,
  Folder,
  FolderOpen,
  GitBranch,
  Infinity as InfinityIcon,
  Package,
  Pause,
  RotateCcw,
  Settings,
  Sparkles,
  X,
  Zap,
} from "lucide-react";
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
  type DepthTransitionState,
  type ExperienceState,
  type HomeProjectId,
  type HostSnapshot,
  type LiveDepthContext,
  type PanelMessage,
  type SessionStage,
} from "./contracts";
import {
  FRAMEWORK_PICKER_ITEMS,
  FRAMEWORK_SHORT_LABELS,
  HEADER_STATUS_COPY,
  HOME_INFIE_ACTIONS,
  HOME_PROJECTS,
  IMPORT_PROJECT_AVAILABILITY,
  SUPPORT_FRAMEWORK_AVAILABILITY,
  generateAvailabilityMessage,
  headerDepthTiles,
  homeProjectById,
  projectDepthHeading,
  type HeaderActionId,
  type HeaderDepthTile,
  type InfieActionId,
  type ProjectFrameworkId,
} from "./homeData";
import {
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
 * One bundle, five surfaces:
 * - "main": Sign-In panel, front and center.
 * - "messages": Floating conversation & composer surface (right of Infie in Meet Infie, left in Home).
 * - "projects": Floating Active Projects & New Project surface on the right in Home.
 * - "controls": Independent centered, low-FOV tap-friendly Control Panel below.
 * - "project": Single approaching Project depth landing card.
 */
type Surface = "main" | "messages" | "projects" | "controls" | "project";
const SURFACE: Surface = (() => {
  const value = getQueryParam("surface");
  if (value === "messages") return "messages";
  if (value === "projects") return "projects";
  if (value === "controls") return "controls";
  if (value === "project") return "project";
  return "main";
})();
const BLEND_FADES = SURFACE !== "main" && getQueryParam("blend") === "premultiplied";
const CURVE_CAL_MODE =
  SURFACE === "controls" && isDebugModeAllowed() ? getQueryParam("curveCal") : null;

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
 * Home-only row of Infie action previews styled after the desktop Home "What's Next" and
 * "Approve Plan" buttons. Quest has no planning backend, so a press only shows where the real
 * action lives; it never posts chat messages, scans projects, or approves anything.
 */
function InfieActionPreviews({ disabled }: { disabled: boolean }) {
  const [noticeFor, setNoticeFor] = useState<InfieActionId | null>(null);
  const noticeId = useId();
  const notice = noticeFor ? HOME_INFIE_ACTIONS.find((action) => action.id === noticeFor) ?? null : null;

  useEffect(() => {
    if (disabled) setNoticeFor(null);
  }, [disabled]);

  return (
    <div className="infie-actions" data-testid="infie-action-previews">
      <div className="infie-actions-row" role="group" aria-label="Infie actions (preview)">
        {HOME_INFIE_ACTIONS.map((action) => (
          <button
            key={action.id}
            type="button"
            className={action.detail ? "infie-action infie-action--expanded" : "infie-action"}
            data-infie-action={action.id}
            aria-describedby={notice?.id === action.id ? noticeId : undefined}
            disabled={disabled}
            onClick={() => setNoticeFor((current) => (current === action.id ? null : action.id))}
          >
            <Sparkles size={14} aria-hidden="true" className="infie-action-spark" />
            <span className="infie-action-text">
              <span className="infie-action-label">
                {action.label}
                {action.detail && (
                  <span className="infie-action-session">
                    <Package size={11} aria-hidden="true" />
                    {action.detail.session}
                  </span>
                )}
              </span>
              {action.detail && (
                <span className="infie-action-detail">
                  {action.detail.status} · {action.detail.project}
                </span>
              )}
            </span>
          </button>
        ))}
      </div>
      {notice && (
        <div className="infie-actions-notice" role="status" aria-live="polite" id={noticeId}>
          <span className="infie-actions-notice-text">{notice.availability}</span>
          <button
            type="button"
            className="infie-actions-dismiss"
            aria-label="Dismiss preview notice"
            onClick={() => setNoticeFor(null)}
          >
            <X size={14} aria-hidden="true" />
          </button>
        </div>
      )}
    </div>
  );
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
  actionsDisabled,
  continueInput,
  onCommand,
}: {
  experience: ExperienceState;
  messages: ChatMessage[];
  composer: ReactNode;
  notices: ReactNode;
  reducedMotion: boolean;
  actionsDisabled: boolean;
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
        {!inLesson && homePhase === "ready" && <InfieActionPreviews disabled={actionsDisabled} />}
        {notices}
        {composerVisible && <div className="floating-composer-wrap">{composer}</div>}
      </div>
    </section>
  );
}

const IDLE_TRANSITION: DepthTransitionState = {
  active: false,
  from: "home",
  to: "home",
  calm: false,
};

type SurfaceTransitionRole = "idle" | "exiting" | "entering";

function surfaceTransitionRole(
  surface: "home" | "project",
  transition: DepthTransitionState,
): SurfaceTransitionRole {
  if (!transition.active || transition.from === transition.to) return "idle";
  if (transition.from === surface) return "exiting";
  if (transition.to === surface) return "entering";
  return "idle";
}

/**
 * Home right-side surface (`?surface=projects`): desktop-inspired Active Projects cards
 * (Pet Show and Tell, Not Hotdog) plus Generate New Project with framework picker and
 * Import Project availability feedback (never mutating Active Projects).
 */
function HomeProjectsSurface({
  transitioning,
  onOpenProject,
}: {
  transitioning: boolean;
  onOpenProject: (projectId: HomeProjectId) => void;
}) {
  const [framework, setFramework] = useState<ProjectFrameworkId>("generic");
  const [pickerOpen, setPickerOpen] = useState(false);
  const [availabilityNotice, setAvailabilityNotice] = useState<string | null>(null);
  const pickerRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!transitioning) return;
    setPickerOpen(false);
  }, [transitioning]);

  useEffect(() => {
    if (!pickerOpen) return;
    const onPointerDown = (event: PointerEvent) => {
      if (pickerRef.current && !pickerRef.current.contains(event.target as Node)) {
        setPickerOpen(false);
      }
    };
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") setPickerOpen(false);
    };
    document.addEventListener("pointerdown", onPointerDown);
    document.addEventListener("keydown", onKeyDown);
    return () => {
      document.removeEventListener("pointerdown", onPointerDown);
      document.removeEventListener("keydown", onKeyDown);
    };
  }, [pickerOpen]);

  return (
    <section className="home-projects-panel" aria-label="Active Projects">
      <div className="home-projects-header">
        <span className="home-projects-heading">Active Projects</span>
      </div>

      <div className="home-projects-grid" role="list">
        {HOME_PROJECTS.map((project) => (
          <button
            key={project.id}
            type="button"
            role="listitem"
            className="project-card"
            data-project-id={project.id}
            disabled={transitioning}
            onClick={() => {
              if (transitioning) return;
              setPickerOpen(false);
              onOpenProject(project.id);
            }}
          >
            <div className="project-card-top">
              <span className="project-card-icon" aria-hidden="true">
                <Folder size={18} />
              </span>
              {project.active && (
                <span className="project-card-active">
                  <span className="project-card-active-dot" aria-hidden="true" />
                  <span>Active</span>
                </span>
              )}
            </div>
            <span className="project-card-title">{project.name}</span>
            <span className="project-card-desc">{project.desc}</span>
            <div className="project-card-meta">
              <span className="project-card-meta-item">
                <Package size={12} aria-hidden="true" />
                <span>{project.framework}</span>
              </span>
              <span className="project-card-meta-item">
                <GitBranch size={12} aria-hidden="true" />
                <span>
                  {project.sessions} session{project.sessions === 1 ? "" : "s"}
                </span>
              </span>
              <span className="project-card-meta-ago">{project.ago}</span>
            </div>
          </button>
        ))}
      </div>

      {availabilityNotice && (
        <div className="projects-availability" role="status" aria-live="polite">
          <span className="projects-availability-text">{availabilityNotice}</span>
          <button
            type="button"
            className="projects-availability-dismiss"
            aria-label="Dismiss notice"
            onClick={() => setAvailabilityNotice(null)}
          >
            <X size={15} aria-hidden="true" />
          </button>
        </div>
      )}

      <div className="new-project-row" ref={pickerRef}>
        <div className="generate-split">
          <button
            type="button"
            className="generate-primary"
            disabled={transitioning}
            onClick={() => {
              setPickerOpen(false);
              setAvailabilityNotice(generateAvailabilityMessage(framework));
            }}
          >
            <Zap size={16} aria-hidden="true" />
            {framework === "generic" ? (
              <span>Generate New Project</span>
            ) : (
              <span>
                Generate new <strong className="generate-framework-name">{FRAMEWORK_SHORT_LABELS[framework]}</strong>{" "}
                Project
              </span>
            )}
          </button>
          <button
            type="button"
            className="generate-picker-toggle"
            aria-label="Choose project framework"
            aria-expanded={pickerOpen}
            aria-haspopup="menu"
            disabled={transitioning}
            onClick={() => setPickerOpen((open) => !open)}
          >
            <ChevronDown
              size={16}
              aria-hidden="true"
              className={pickerOpen ? "generate-chevron generate-chevron--open" : "generate-chevron"}
            />
          </button>
        </div>

        <button
          type="button"
          className="import-project-button"
          disabled={transitioning}
          onClick={() => {
            setPickerOpen(false);
            setAvailabilityNotice(IMPORT_PROJECT_AVAILABILITY);
          }}
        >
          <FolderOpen size={16} aria-hidden="true" />
          <span>Import Project</span>
        </button>

        {pickerOpen && (
          <div className="framework-picker" role="menu" aria-label="Project framework">
            {FRAMEWORK_PICKER_ITEMS.map((item, idx) => {
              if (item.kind === "separator") {
                return (
                  <div key={`sep-${idx}`} className="framework-picker-sep" role="separator">
                    {item.label ? <span className="framework-picker-group">{item.label}</span> : null}
                  </div>
                );
              }
              if (item.kind === "action") {
                return (
                  <button
                    key={item.id}
                    type="button"
                    role="menuitem"
                    className="framework-picker-item framework-picker-item--action"
                    onClick={() => {
                      setPickerOpen(false);
                      setAvailabilityNotice(SUPPORT_FRAMEWORK_AVAILABILITY);
                    }}
                  >
                    <Sparkles size={13} aria-hidden="true" />
                    <span>{item.label}</span>
                  </button>
                );
              }
              const selected = framework === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  role="menuitemradio"
                  aria-checked={selected}
                  data-framework-id={item.id}
                  className={
                    selected ? "framework-picker-item framework-picker-item--selected" : "framework-picker-item"
                  }
                  onClick={() => {
                    setFramework(item.id);
                    setPickerOpen(false);
                  }}
                >
                  <span className={selected ? "framework-dot framework-dot--selected" : "framework-dot"} />
                  <span className="framework-label">{item.label}</span>
                  {item.note && <span className="framework-note">{item.note}</span>}
                </button>
              );
            })}
          </div>
        )}
      </div>
    </section>
  );
}

/**
 * Single approaching Project depth landing card (`?surface=project`).
 * Carries the stable project ID and renders the exact approved landing copy without
 * implementing full Project depth workspace tools.
 */
function ProjectDepthLandingCard({
  projectId,
  transitioning,
  connected,
  onBackToHome,
}: {
  projectId: HomeProjectId;
  transitioning: boolean;
  connected: boolean;
  onBackToHome: () => void;
}) {
  const project = homeProjectById(projectId);
  const backRef = useRef<HTMLButtonElement>(null);
  const wasTransitioningRef = useRef(transitioning);

  useEffect(() => {
    const justSettled = wasTransitioningRef.current && !transitioning;
    wasTransitioningRef.current = transitioning;
    if (justSettled) {
      backRef.current?.focus({ preventScroll: true });
    }
  }, [transitioning]);

  return (
    <section
      className="project-landing-card"
      aria-label={projectDepthHeading(project.id)}
      data-project-id={project.id}
    >
      <h1 className="project-landing-title">{projectDepthHeading(project.id)}</h1>

      <div className="project-landing-actions">
        <button
          ref={backRef}
          type="button"
          className="project-landing-back"
          disabled={!connected || transitioning}
          onClick={onBackToHome}
        >
          <ArrowLeft size={16} aria-hidden="true" />
          <span>Back to Home</span>
        </button>
      </div>
    </section>
  );
}

/**
 * One of the i² / Project / Session tiles. Every tile shares the i² tile's size, radius and
 * tint; only the tile for the host's real depth is mint. The open Project shows its name and
 * folder glyph like the desktop Header. Tray state is shown with an outline, never mint.
 */
function DepthTileButton({
  tile,
  trayOpen,
  disabled,
  onPress,
}: {
  tile: HeaderDepthTile;
  trayOpen: boolean;
  disabled: boolean;
  onPress: () => void;
}) {
  const isHome = tile.id === "home";
  return (
    <button
      type="button"
      className={isHome ? "controls-depth-tile controls-brand floating-brand" : "controls-depth-tile"}
      data-depth-tile={tile.id}
      data-depth-active={tile.active ? "true" : "false"}
      data-header-action={isHome ? undefined : tile.id}
      data-logo-visible={isHome ? "true" : undefined}
      aria-current={tile.active ? "page" : undefined}
      aria-label={isHome ? (tile.active ? "i² Home" : "Back to i² Home") : undefined}
      aria-expanded={isHome ? undefined : trayOpen}
      aria-haspopup={tile.id === "project" ? "menu" : undefined}
      data-tray-open={trayOpen ? "true" : "false"}
      disabled={disabled}
      onClick={onPress}
    >
      {isHome ? (
        <>
          <span className="brand-glyph" aria-hidden="true">
            <InfinityIcon size={18} strokeWidth={2.5} />
          </span>
          <span className="brand-wordmark" aria-hidden="true">
            i<sup className="brand-sup">2</sup>
          </span>
        </>
      ) : (
        <>
          {tile.showIcon &&
            (tile.id === "project" ? (
              <FolderOpen size={16} aria-hidden="true" className="controls-depth-icon" />
            ) : (
              <Package size={16} aria-hidden="true" className="controls-depth-icon" />
            ))}
          <span className="controls-depth-label">{tile.label}</span>
        </>
      )}
    </button>
  );
}

/**
 * Independent centered, low-FOV tap-friendly Control Panel (`?surface=controls`).
 * - During Meet Infie: preserves the focused lesson bar (Back / Exit / Lvl / Motion / Continue).
 * - In Home Depth: hosts all seven desktop Header actions (Project, Session, Learn, Widgets,
 *   Games, Notifications, Settings) plus the i² Home tile and Lvl. 1, with an inline upper tray
 *   for Project routing, Learn (Replay Meet Infie), Settings (including Motion/Calm), and statuses.
 *   Exactly one of i² / Project / Session is mint: the host's actual depth.
 */
function FloatingControlsBar({
  experience,
  messages,
  depth,
  activeProjectId,
  reducedMotion,
  connected,
  transitioning,
  revealedIds,
  onCommand,
  onOpenProject,
  onReturnHome,
  onToggleMotion,
}: {
  experience: ExperienceState;
  messages: ChatMessage[];
  depth: LiveDepthContext["depth"];
  activeProjectId: HomeProjectId | null;
  reducedMotion: boolean;
  connected: boolean;
  transitioning: boolean;
  revealedIds: Record<number, true>;
  onCommand: (message: PanelMessage, blurBefore?: boolean) => void;
  onOpenProject: (projectId: HomeProjectId) => void;
  onReturnHome: () => void;
  onToggleMotion: () => void;
}) {
  const inLesson = experience.mode === "meet-infie";
  const inProjectDepth = !inLesson && depth === "project";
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
  const [openTray, setOpenTray] = useState<HeaderActionId | null>(null);

  useEffect(() => {
    if (inLesson || transitioning) setOpenTray(null);
  }, [inLesson, transitioning]);

  useEffect(() => {
    if (!openTray) return;
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") setOpenTray(null);
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [openTray]);

  const showLevelPill = (inLesson && isLastStep && level > 0) || (logoVisible && level > 0);
  const hasLeft = logoVisible || showBack || showExit || showLevelPill;
  const latestMessage = messages.length > 0 ? messages[messages.length - 1] : null;
  const latestAssistantId = latestMessage?.role === "assistant" ? latestMessage.id : null;
  const latestRevealed =
    latestAssistantId === null || reducedMotion || Boolean(revealedIds[latestAssistantId]);
  const motionLabel = reducedMotion ? "Enable motion" : "Reduce motion";
  const depthTiles = headerDepthTiles(inProjectDepth ? "project" : "home", activeProjectId);
  const toggleTray = (action: HeaderActionId) => {
    if (transitioning) return;
    setOpenTray((current) => (current === action ? null : action));
  };

  return (
    <div className="controls-shell">
      {CURVE_CAL_MODE && (
        <div className="controls-cal-bar" aria-label="Calibration target strip" data-curve-cal={CURVE_CAL_MODE}>
          <span className="controls-cal-target" data-cal-uv="left">
            L u=0.05
          </span>
          <span className="controls-cal-target" data-cal-uv="center">
            cal: {CURVE_CAL_MODE} (u=0.50)
          </span>
          <span className="controls-cal-target" data-cal-uv="right">
            R u=0.95
          </span>
        </div>
      )}
      {!inLesson && logoVisible && openTray && (
        <div
          className="controls-tray"
          role={openTray === "project" ? "menu" : "region"}
          aria-label={
            openTray === "project"
              ? "Projects"
              : openTray === "learn"
                ? "Learn"
                : openTray === "settings"
                  ? "Settings"
                  : HEADER_STATUS_COPY[openTray].title
          }
          data-tray={openTray}
        >
          {openTray === "project" && (
            <div className="controls-tray-projects">
              <span className="controls-tray-label">Projects</span>
              {inProjectDepth ? (
                <>
                  <button
                    type="button"
                    className="controls-tray-action controls-tray-action--accent"
                    disabled={!connected || transitioning}
                    onClick={() => {
                      setOpenTray(null);
                      onReturnHome();
                    }}
                  >
                    <ArrowLeft size={15} aria-hidden="true" />
                    <span>Back to Home</span>
                  </button>
                  <span className="controls-tray-status">
                    {activeProjectId
                      ? `Viewing ${homeProjectById(activeProjectId).name}. Return Home to open another project.`
                      : "Return Home to open another project."}
                  </span>
                </>
              ) : (
                HOME_PROJECTS.map((project) => (
                  <button
                    key={project.id}
                    type="button"
                    role="menuitem"
                    className="controls-tray-action"
                    data-project-id={project.id}
                    disabled={!connected || transitioning}
                    onClick={() => {
                      setOpenTray(null);
                      onOpenProject(project.id);
                    }}
                  >
                    <Folder size={15} aria-hidden="true" />
                    <span>{project.name}</span>
                    <span className="controls-tray-meta">{project.framework}</span>
                  </button>
                ))
              )}
            </div>
          )}

          {openTray === "learn" && (
            <div className="controls-tray-row">
              <button
                type="button"
                className="controls-tray-action controls-tray-action--accent"
                disabled={!connected || transitioning || inProjectDepth}
                onClick={() => {
                  if (inProjectDepth) return;
                  setOpenTray(null);
                  onCommand({ version: 1, type: "onboarding.replay" });
                }}
              >
                <RotateCcw size={15} aria-hidden="true" />
                <span>{completed ? "Replay Meet Infie" : "Meet Infie"}</span>
              </button>
              <span className="controls-tray-status">
                {inProjectDepth
                  ? "Return to Home to replay Meet Infie."
                  : "More tutorials arrive in a later Quest update."}
              </span>
            </div>
          )}

          {openTray === "settings" && (
            <div className="controls-tray-row">
              <button
                type="button"
                className="controls-tray-action"
                aria-pressed={reducedMotion}
                disabled={!connected || transitioning}
                onClick={onToggleMotion}
              >
                {reducedMotion ? <Pause size={15} aria-hidden="true" /> : <Sparkles size={15} aria-hidden="true" />}
                <span>{reducedMotion ? "Calm mode: On" : "Calm mode: Off"}</span>
              </button>
              <span className="controls-tray-status">
                Motion preference saves on this headset. Other settings live in the desktop app.
              </span>
            </div>
          )}

          {openTray !== "project" && openTray !== "learn" && openTray !== "settings" && (
            <div className="controls-tray-row" role="status">
              <span className="controls-tray-label">{HEADER_STATUS_COPY[openTray].title}</span>
              <span className="controls-tray-status">{HEADER_STATUS_COPY[openTray].body}</span>
            </div>
          )}

          <button
            type="button"
            className="controls-tray-close"
            aria-label="Close panel"
            onClick={() => setOpenTray(null)}
          >
            <X size={16} aria-hidden="true" />
          </button>
        </div>
      )}

      <nav
        className="controls-dock"
        aria-label="Controls"
        data-mode={experience.mode}
        data-step={inLesson ? step.id : "active"}
        data-home-phase={homePhase}
        data-has-left={hasLeft ? "true" : "false"}
      >
        {!inLesson && logoVisible ? (
          <>
            <div className="controls-dock-left">
              {depthTiles.map((tile) => (
                <DepthTileButton
                  key={tile.id}
                  tile={tile}
                  trayOpen={openTray === tile.id}
                  disabled={!connected || transitioning}
                  onPress={() => {
                    if (tile.id === "home") {
                      setOpenTray(null);
                      if (!tile.active) onReturnHome();
                      return;
                    }
                    toggleTray(tile.id);
                  }}
                />
              ))}
            </div>

            <div className="controls-dock-center">
              <button
                type="button"
                className="controls-button controls-header-link"
                aria-expanded={openTray === "learn"}
                data-header-action="learn"
                data-active={openTray === "learn" ? "true" : "false"}
                disabled={!connected || transitioning}
                onClick={() => toggleTray("learn")}
              >
                <span>Learn</span>
              </button>
              <button
                type="button"
                className="controls-button controls-header-link"
                aria-expanded={openTray === "widgets"}
                data-header-action="widgets"
                data-active={openTray === "widgets" ? "true" : "false"}
                disabled={!connected || transitioning}
                onClick={() => toggleTray("widgets")}
              >
                <span>Widgets</span>
              </button>
              <button
                type="button"
                className="controls-button controls-header-link"
                aria-expanded={openTray === "games"}
                data-header-action="games"
                data-active={openTray === "games" ? "true" : "false"}
                disabled={!connected || transitioning}
                onClick={() => toggleTray("games")}
              >
                <span>Games</span>
              </button>
            </div>

            <div className="controls-dock-right">
              <button
                type="button"
                className="controls-button controls-icon-button"
                aria-label="Notifications"
                aria-expanded={openTray === "notifications"}
                data-header-action="notifications"
                data-active={openTray === "notifications" ? "true" : "false"}
                disabled={!connected || transitioning}
                onClick={() => toggleTray("notifications")}
              >
                <Bell size={17} aria-hidden="true" />
              </button>
              <button
                type="button"
                className="controls-button controls-icon-button"
                aria-label="Settings"
                aria-expanded={openTray === "settings"}
                data-header-action="settings"
                data-active={openTray === "settings" ? "true" : "false"}
                disabled={!connected || transitioning}
                onClick={() => toggleTray("settings")}
              >
                <Settings size={17} aria-hidden="true" />
              </button>
              {showLevelPill && (
                <span className="level-pill controls-level" data-earned={levelEarned ? "true" : "false"}>
                  Lvl. {level}
                </span>
              )}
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
          </>
        ) : (
          <>
            {hasLeft && (
              <div className="controls-dock-left">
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
          </>
        )}
        <span id="controls-a-hint" className="sr-only">
          Or press A on the right controller.
        </span>
      </nav>
    </div>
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
  // Floating surfaces fade in once when Infie lands after sign-in or Replay.
  const [lessonReveal, setLessonReveal] = useState(false);
  const [remoteRevealedIds, setRemoteRevealedIds] = useState<Record<number, true>>({});
  const [lastProjectId, setLastProjectId] = useState<HomeProjectId>("pet");
  const inputRef = useRef<HTMLInputElement>(null);
  const continueInput = useRef<((source: "button" | "tap") => void) | null>(null);
  const lastSubmittedRef = useRef<{ text: string; at: number }>({ text: "", at: Number.NEGATIVE_INFINITY });
  const lastProjectSelectRef = useRef<{ projectId: HomeProjectId | null; at: number }>({
    projectId: null,
    at: Number.NEGATIVE_INFINITY,
  });
  const received = useRef(false);
  const lastStage = useRef<SessionStage | null>(null);
  const lastMode = useRef<string | null>(null);
  const lastStepId = useRef<string | null>(null);
  const lastDepth = useRef<LiveDepthContext["depth"] | null>(null);

  const stage: SessionStage = state?.session.stage ?? "sign-in";
  const signedIn = stage !== "sign-in";
  const experience = state?.experience ?? null;
  const activeExperience = signedIn ? experience : null;
  const context: LiveDepthContext = state?.context ?? { depth: "home" };
  const transition: DepthTransitionState = state?.transition ?? IDLE_TRANSITION;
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
        const previousDepth = lastDepth.current;
        lastStage.current = snapshot.session.stage;
        lastMode.current = snapshot.experience.mode;
        lastStepId.current = snapshot.experience.stepId;
        lastDepth.current = snapshot.context.depth;

        if (snapshot.context.depth === "project") {
          setLastProjectId(snapshot.context.projectId);
        }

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

        // Blur active input when leaving an editable phase or entering a depth transition.
        const wasEditable =
          previousStage === "ready" &&
          previousDepth !== "project" &&
          (previousMode === "home" || previousStep === "chat" || previousStep === "enter-home");
        const nowEditable =
          snapshot.session.stage === "ready" &&
          snapshot.context.depth === "home" &&
          !snapshot.transition.active &&
          (snapshot.experience.mode === "home" ||
            snapshot.experience.stepId === "chat" ||
            snapshot.experience.stepId === "enter-home");
        if (wasEditable && !nowEditable) {
          blurActiveElement();
        }

        setSignInPending(false);
        received.current = true;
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

  const openProject = useCallback(
    (projectId: HomeProjectId) => {
      if (transition.active || context.depth !== "home") return;
      const now = performance.now();
      if (lastProjectSelectRef.current.projectId === projectId && now - lastProjectSelectRef.current.at < 450) {
        return;
      }
      lastProjectSelectRef.current = { projectId, at: now };
      blurActiveElement();
      send({ version: 1, type: "depth.openProject", projectId });
    },
    [context.depth, send, transition.active],
  );

  const returnHome = useCallback(() => {
    if (transition.active) return;
    blurActiveElement();
    send({ version: 1, type: "depth.home" });
  }, [send, transition.active]);

  const sendPromoted = activeExperience?.mode === "home";

  const composer = (
    <HomeChatComposer
      value={draft}
      onChange={(next) => {
        setDraft(next);
        if (validationNotice) setValidationNotice(null);
      }}
      disabled={!state || transition.active || context.depth !== "home"}
      maxLength={CHAT_TEXT_MAX_CHARS}
      inputRef={inputRef}
      sendPromoted={sendPromoted}
      onSend={(liveValue) => {
        // Read live DOM value synchronously before blur so active IME dictation never drops words.
        const raw = typeof liveValue === "string" ? liveValue : inputRef.current?.value ?? draft;
        const text = raw.trim();
        if (!text || !state || transition.active || context.depth !== "home") return;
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

  const notices = (
    <>
      {!state && (
        <p role={error ? "alert" : "status"} className={error ? "notice notice--error" : "notice"}>
          {error ? "Unable to connect. Please reopen the app." : "Connecting…"}
        </p>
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

  const homeSurfaceVisible =
    stage === "ready" &&
    activeExperience !== null &&
    (activeExperience.mode === "meet-infie" ||
      context.depth === "home" ||
      (transition.active && transition.from === "home"));
  const controlsSurfaceVisible = stage === "ready" && activeExperience !== null;
  const homeTransitionRole = surfaceTransitionRole("home", transition);

  if (SURFACE === "messages") {
    return (
      <main
        className="floating-surface"
        data-reduced-motion={reducedMotion ? "true" : "false"}
        data-experience={activeExperience?.mode ?? "pending"}
        data-stage={stage}
        data-depth={context.depth}
        data-blend={BLEND_FADES ? "premultiplied" : "masked"}
        data-reveal={lessonReveal ? "true" : "false"}
        data-depth-transition={homeTransitionRole}
        data-transition-calm={transition.calm ? "true" : "false"}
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
        {homeSurfaceVisible && activeExperience && (
          <FloatingExperience
            experience={activeExperience}
            messages={state?.messages ?? []}
            composer={composer}
            notices={notices}
            reducedMotion={reducedMotion}
            actionsDisabled={!state || transition.active || context.depth !== "home"}
            continueInput={continueInput}
            onCommand={sendExperienceCommand}
          />
        )}
      </main>
    );
  }

  if (SURFACE === "projects") {
    const projectsVisible =
      stage === "ready" &&
      activeExperience !== null &&
      activeExperience.mode === "home" &&
      (context.depth === "home" || (transition.active && transition.from === "home"));
    return (
      <main
        className="floating-surface projects-surface"
        data-reduced-motion={reducedMotion ? "true" : "false"}
        data-experience={activeExperience?.mode ?? "pending"}
        data-stage={stage}
        data-depth={context.depth}
        data-blend={BLEND_FADES ? "premultiplied" : "masked"}
        data-depth-transition={homeTransitionRole}
        data-transition-calm={transition.calm ? "true" : "false"}
        onFocusCapture={() => setFocused(true)}
      >
        {!state && error && (
          <p role="alert" className="notice notice--error">
            Unable to connect. Please reopen the app.
          </p>
        )}
        {projectsVisible && (
          <HomeProjectsSurface
            transitioning={transition.active || context.depth !== "home"}
            onOpenProject={openProject}
          />
        )}
      </main>
    );
  }

  if (SURFACE === "project") {
    const projectVisible =
      stage === "ready" &&
      activeExperience !== null &&
      activeExperience.mode === "home" &&
      (context.depth === "project" || (transition.active && transition.from === "project"));
    const displayProjectId: HomeProjectId =
      context.depth === "project" ? context.projectId : lastProjectId;
    const projectTransitionRole = surfaceTransitionRole("project", transition);
    return (
      <main
        className="floating-surface project-surface"
        data-reduced-motion={reducedMotion ? "true" : "false"}
        data-experience={activeExperience?.mode ?? "pending"}
        data-stage={stage}
        data-depth={context.depth}
        data-blend={BLEND_FADES ? "premultiplied" : "masked"}
        data-depth-transition={projectTransitionRole}
        data-transition-calm={transition.calm ? "true" : "false"}
        onFocusCapture={() => setFocused(true)}
      >
        {!state && error && (
          <p role="alert" className="notice notice--error">
            Unable to connect. Please reopen the app.
          </p>
        )}
        {projectVisible && (
          <ProjectDepthLandingCard
            projectId={displayProjectId}
            transitioning={transition.active || context.depth !== "project"}
            connected={state !== null}
            onBackToHome={returnHome}
          />
        )}
      </main>
    );
  }

  if (SURFACE === "controls") {
    return (
      <main
        className="floating-surface controls-surface"
        data-reduced-motion={reducedMotion ? "true" : "false"}
        data-experience={activeExperience?.mode ?? "pending"}
        data-stage={stage}
        data-depth={context.depth}
        data-blend={BLEND_FADES ? "premultiplied" : "masked"}
        data-reveal={lessonReveal ? "true" : "false"}
        data-depth-transition="idle"
        data-transition-calm={transition.calm ? "true" : "false"}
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
        {controlsSurfaceVisible && activeExperience && (
          <FloatingControlsBar
            experience={activeExperience}
            messages={state?.messages ?? []}
            depth={context.depth}
            activeProjectId={context.depth === "project" ? context.projectId : null}
            reducedMotion={reducedMotion}
            connected={state !== null}
            transitioning={transition.active}
            revealedIds={remoteRevealedIds}
            onCommand={sendExperienceCommand}
            onOpenProject={openProject}
            onReturnHome={returnHome}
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
