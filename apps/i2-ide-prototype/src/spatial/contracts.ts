/** Versioned data contract for a local spatial host, not an i2 Core sync API. */

export const PANEL_MESSAGE_MAX_CHARS = 4096;
export const CHAT_TEXT_MAX_CHARS = 500;
export const SNAPSHOT_MAX_CHARS = 65536;
export const CHAT_MESSAGE_MAX_COUNT = 50;
export const SIGN_IN_EMAIL_MAX_CHARS = 254;
export const SIGN_IN_PASSWORD_MAX_CHARS = 128;

/**
 * Sign-in and the entrance after it, owned by the host. "entrance": Infie fades in,
 * swirls, circles the viewer and lands while every panel is hidden; "ready": she has
 * landed and the lesson's floating messages (or, after it, the full panel) show.
 */
export type SessionStage = "sign-in" | "entrance" | "ready";
/** `rejected` is true after the host refused the last sign-in attempt. */
export type SessionState = { stage: SessionStage; rejected: boolean };

/**
 * Meet Infie is an onboarding experience on the host, never a Depth. Its ordered
 * steps; mirrored by MeetInfieSteps on the native host.
 */
export const MEET_INFIE_STEP_IDS = ["intro", "teach", "targeting", "chat", "enter-home"] as const;
export type MeetInfieStepId = (typeof MEET_INFIE_STEP_IDS)[number];
export type ExperienceMode = "meet-infie" | "home";
export type MeetInfieStatus = "none" | "completed" | "skipped";
export type MotionChoice = "reduce" | "motion";

/** Lesson actions the host has seen. Next is accepted only once a step's gate is met. */
export type ExperienceGates = { target: boolean; chat: boolean };

/** Host-authoritative onboarding state; carried beside, not inside, the depth context. */
export type ExperienceState = {
  mode: ExperienceMode;
  stepId: MeetInfieStepId;
  status: MeetInfieStatus;
  level: 0 | 1;
  replay: boolean;
  reducedMotion: boolean;
  gates: ExperienceGates;
};

export type Depth = "home" | "project" | "session";

/** Stable project IDs available in Quest Home Depth; mirrored by HomeProjects on the native host. */
export const HOME_PROJECT_IDS = ["pet", "nothotdog"] as const;
export type HomeProjectId = (typeof HOME_PROJECT_IDS)[number];

export type DepthTransitionEndpoint = "home" | "project";

/** Host-authoritative Home <-> Project transition state, synchronized across all surfaces. */
export type DepthTransitionState = {
  active: boolean;
  from: DepthTransitionEndpoint;
  to: DepthTransitionEndpoint;
  calm: boolean;
};

/** Live snapshot depth context supported in Quest Home Depth. */
export type LiveDepthContext =
  | { depth: "home" }
  | { depth: "project"; projectId: HomeProjectId };

/** Typed for later depths. The live snapshot carries home or project. */
export type DepthContext =
  | { depth: "home" }
  | { depth: "project"; projectId: string }
  | { depth: "session"; projectId: string; sessionId: string };

/** Declared for the host contract. Not carried in the live snapshot. */
export type WidgetDescriptor = { id: string; kind: string };

/** Declared for the host contract. Not carried in the live snapshot. */
export type SpatialWindowDescriptor = { id: string; context: DepthContext; widgets: WidgetDescriptor[] };

export type PanelMessage =
  | { version: 1; type: "panel.ready" }
  | { version: 1; type: "auth.signIn"; email: string; password: string }
  | { version: 1; type: "chat.submit"; text: string }
  | { version: 1; type: "layout.recenter" }
  | { version: 1; type: "onboarding.next" }
  | { version: 1; type: "onboarding.continue" }
  | { version: 1; type: "onboarding.revealed"; messageId: number }
  | { version: 1; type: "onboarding.back" }
  | { version: 1; type: "onboarding.target" }
  | { version: 1; type: "onboarding.complete" }
  | { version: 1; type: "onboarding.skip" }
  | { version: 1; type: "onboarding.replay" }
  | { version: 1; type: "prefs.reducedMotion"; value: MotionChoice }
  | { version: 1; type: "depth.openProject"; projectId: HomeProjectId }
  | { version: 1; type: "depth.home" };

const BARE_MESSAGE_TYPES = [
  "panel.ready",
  "layout.recenter",
  "onboarding.next",
  "onboarding.continue",
  "onboarding.back",
  "onboarding.target",
  "onboarding.complete",
  "onboarding.skip",
  "onboarding.replay",
  "depth.home",
] as const;
type BareMessageType = (typeof BARE_MESSAGE_TYPES)[number];

export type ChatRole = "user" | "assistant";
export type ChatMessage = { id: number; role: ChatRole; text: string };

/**
 * Host to panel input that is not state: the controller's A button (default source)
 * or a direct tap/poke on the separate curved controls bar (`source: "tap"`).
 */
export type HostInput = { version: 1; type: "input.continue"; source?: "tap" };

/** Host to controls surface: latest assistant message ID whose typewriter reveal finished. */
export type HostReveal = { version: 1; type: "state.reveal"; messageId: number };

export const HOST_INPUT_MAX_CHARS = 96;

export type HostSnapshot = {
  version: 1;
  type: "state.snapshot";
  context: LiveDepthContext;
  transition: DepthTransitionState;
  session: SessionState;
  experience: ExperienceState;
  messages: ChatMessage[];
};

function isRecord(value: unknown): value is Record<string, unknown> {
  return !!value && typeof value === "object" && !Array.isArray(value);
}

function hasExactKeys(data: Record<string, unknown>, keys: readonly string[]): boolean {
  const actual = Object.keys(data);
  return actual.length === keys.length && keys.every((key) => actual.includes(key));
}

export function isMeetInfieStepId(value: unknown): value is MeetInfieStepId {
  return typeof value === "string" && (MEET_INFIE_STEP_IDS as readonly string[]).includes(value);
}

export function isHomeProjectId(value: unknown): value is HomeProjectId {
  return typeof value === "string" && (HOME_PROJECT_IDS as readonly string[]).includes(value);
}

function parseDepthContext(value: unknown): LiveDepthContext | null {
  if (!isRecord(value)) return null;
  if (value.depth === "home") {
    return hasExactKeys(value, ["depth"]) ? { depth: "home" } : null;
  }
  if (value.depth === "project") {
    if (!hasExactKeys(value, ["depth", "projectId"])) return null;
    if (!isHomeProjectId(value.projectId)) return null;
    return { depth: "project", projectId: value.projectId };
  }
  return null;
}

const TRANSITION_KEYS = ["active", "from", "to", "calm"] as const;

function parseDepthTransition(value: unknown): DepthTransitionState | null {
  if (!isRecord(value) || !hasExactKeys(value, TRANSITION_KEYS)) return null;
  const { active, from, to, calm } = value;
  if (typeof active !== "boolean" || typeof calm !== "boolean") return null;
  if ((from !== "home" && from !== "project") || (to !== "home" && to !== "project")) return null;
  return { active, from, to, calm };
}

const EXPERIENCE_KEYS = ["mode", "stepId", "status", "level", "replay", "reducedMotion", "gates"] as const;
const GATE_KEYS = ["target", "chat"] as const;

function parseGates(value: unknown): ExperienceGates | null {
  if (!isRecord(value) || !hasExactKeys(value, GATE_KEYS)) return null;
  const { target, chat } = value;
  if (typeof target !== "boolean" || typeof chat !== "boolean") return null;
  return { target, chat };
}

function parseExperience(value: unknown): ExperienceState | null {
  if (!isRecord(value) || !hasExactKeys(value, EXPERIENCE_KEYS)) return null;
  const { mode, stepId, status, level, replay, reducedMotion } = value;
  if (mode !== "meet-infie" && mode !== "home") return null;
  if (!isMeetInfieStepId(stepId)) return null;
  if (status !== "none" && status !== "completed" && status !== "skipped") return null;
  if (level !== 0 && level !== 1) return null;
  if (typeof replay !== "boolean" || typeof reducedMotion !== "boolean") return null;
  const gates = parseGates(value.gates);
  if (!gates) return null;
  return { mode, stepId, status, level, replay, reducedMotion, gates };
}

function parseSession(value: unknown): SessionState | null {
  if (!isRecord(value) || !hasExactKeys(value, ["stage", "rejected"])) return null;
  const { stage, rejected } = value;
  if (stage !== "sign-in" && stage !== "entrance" && stage !== "ready") return null;
  if (typeof rejected !== "boolean") return null;
  return { stage, rejected };
}

export function parsePanelMessage(raw: unknown): PanelMessage | null {
  if (typeof raw !== "string" || raw.length === 0 || raw.length > PANEL_MESSAGE_MAX_CHARS) return null;
  try {
    const data: unknown = JSON.parse(raw);
    if (!isRecord(data)) return null;
    if (data.version !== 1) return null;
    if ((BARE_MESSAGE_TYPES as readonly unknown[]).includes(data.type)) {
      if (!hasExactKeys(data, ["version", "type"])) return null;
      return { version: 1, type: data.type as BareMessageType };
    }
    if (data.type === "auth.signIn") {
      if (!hasExactKeys(data, ["version", "type", "email", "password"])) return null;
      const { email, password } = data;
      if (typeof email !== "string" || email.length > SIGN_IN_EMAIL_MAX_CHARS) return null;
      if (typeof password !== "string" || password.length > SIGN_IN_PASSWORD_MAX_CHARS) return null;
      return { version: 1, type: "auth.signIn", email, password };
    }
    if (data.type === "prefs.reducedMotion") {
      if (!hasExactKeys(data, ["version", "type", "value"])) return null;
      if (data.value !== "reduce" && data.value !== "motion") return null;
      return { version: 1, type: "prefs.reducedMotion", value: data.value };
    }
    if (data.type === "onboarding.revealed") {
      if (!hasExactKeys(data, ["version", "type", "messageId"])) return null;
      if (typeof data.messageId !== "number" || !Number.isSafeInteger(data.messageId) || data.messageId <= 0) {
        return null;
      }
      return { version: 1, type: "onboarding.revealed", messageId: data.messageId };
    }
    if (data.type === "depth.openProject") {
      if (!hasExactKeys(data, ["version", "type", "projectId"])) return null;
      if (!isHomeProjectId(data.projectId)) return null;
      return { version: 1, type: "depth.openProject", projectId: data.projectId };
    }
    if (data.type !== "chat.submit" || !hasExactKeys(data, ["version", "type", "text"])) return null;
    if (typeof data.text !== "string" || data.text.length > CHAT_TEXT_MAX_CHARS || data.text.trim().length === 0) {
      return null;
    }
    return { version: 1, type: "chat.submit", text: data.text };
  } catch {
    return null;
  }
}

export function parseHostSnapshot(raw: unknown): HostSnapshot | null {
  if (typeof raw !== "string" || raw.length === 0 || raw.length > SNAPSHOT_MAX_CHARS) return null;
  try {
    const data: unknown = JSON.parse(raw);
    if (!isRecord(data)) return null;
    if (data.version !== 1 || data.type !== "state.snapshot") return null;
    if (!hasExactKeys(data, ["version", "type", "context", "transition", "session", "experience", "messages"])) {
      return null;
    }
    const context = parseDepthContext(data.context);
    if (!context) return null;
    const transition = parseDepthTransition(data.transition);
    if (!transition) return null;
    const session = parseSession(data.session);
    if (!session) return null;
    const experience = parseExperience(data.experience);
    if (!experience) return null;
    if (!Array.isArray(data.messages) || data.messages.length > CHAT_MESSAGE_MAX_COUNT) return null;
    const messages: ChatMessage[] = [];
    for (const message of data.messages) {
      if (!isRecord(message) || Object.keys(message).length !== 3) return null;
      const id = message.id;
      const role = message.role;
      if (typeof id !== "number" || !Number.isSafeInteger(id) || (role !== "user" && role !== "assistant")) {
        return null;
      }
      if (typeof message.text !== "string" || message.text.length > CHAT_TEXT_MAX_CHARS) return null;
      messages.push({ id, role, text: message.text });
    }
    return { version: 1, type: "state.snapshot", context, transition, session, experience, messages };
  } catch {
    return null;
  }
}

export function parseHostInput(raw: unknown): HostInput | null {
  if (typeof raw !== "string" || raw.length === 0 || raw.length > HOST_INPUT_MAX_CHARS) return null;
  try {
    const data: unknown = JSON.parse(raw);
    if (!isRecord(data) || data.version !== 1 || data.type !== "input.continue") return null;
    if (hasExactKeys(data, ["version", "type"])) {
      return { version: 1, type: "input.continue" };
    }
    if (hasExactKeys(data, ["version", "type", "source"]) && data.source === "tap") {
      return { version: 1, type: "input.continue", source: "tap" };
    }
    return null;
  } catch {
    return null;
  }
}

export function parseHostReveal(raw: unknown): HostReveal | null {
  if (typeof raw !== "string" || raw.length === 0 || raw.length > HOST_INPUT_MAX_CHARS) return null;
  try {
    const data: unknown = JSON.parse(raw);
    if (!isRecord(data) || !hasExactKeys(data, ["version", "type", "messageId"])) return null;
    if (data.version !== 1 || data.type !== "state.reveal") return null;
    if (typeof data.messageId !== "number" || !Number.isSafeInteger(data.messageId) || data.messageId <= 0) {
      return null;
    }
    return { version: 1, type: "state.reveal", messageId: data.messageId };
  } catch {
    return null;
  }
}
