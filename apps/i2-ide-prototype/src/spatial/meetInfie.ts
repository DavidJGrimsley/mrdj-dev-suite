import { MEET_INFIE_STEP_IDS, type ExperienceState, type MeetInfieStepId } from "./contracts";

/**
 * Meet Infie for the spatial host: an onboarding experience, not a depth.
 * The host owns progress, gates, and chronological conversation lines; this registry
 * mirrors the exact copy and step capabilities for the spatial panel.
 */

/** What must happen before Continue is accepted. Mirrors MeetInfieSteps.GATES on the host. */
export type StepGate = "none" | "target";

/** Content a step shows alongside Infie's message. */
export type StepActivity = "none" | "target" | "chat";

export type MeetInfieStep = {
  id: MeetInfieStepId;
  gate: StepGate;
  activity: StepActivity;
  backAllowed: boolean;
  showComposer: boolean;
};

/** VR-only: the lesson's opening line. Desktop B07 is unchanged. */
export const INTRO_LINE = "Hey it's nice to see you again, Null.";

/** Exact user-requested tutorial intro follow-up line. */
export const TEACH_LINE =
  "I'm going to teach you how to use this VR experience and build projects in a whole new way.";

/** VR-only. */
export const TARGET_LINE = "Point at the glowing button and select it. When using hand tracking, a tap will also work.";

/** B12, first sentence: the conversation introduction. */
export const CHAT_INTRO_LINE =
  "Here you can talk with me about whatever you want, or use our conversation in a project.";

/** B21 without its "Speaking of…" lead-in, which refers to a desktop-only beat. */
export const FIRST_LEVEL_LINE =
  "There's your first level. I hope you enjoyed this tutorial, and if you didn't, I don't really care. I got paid either way. Toodles for now.";

/** B21's closing when level 1 was already earned previously. */
export const REPLAY_CLOSING_LINE =
  "I hope you enjoyed this tutorial, and if you didn't, I don't really care. I got paid either way. Toodles for now.";

/** Exact seamless Home transition messages appended by the host. */
export const HOME_ARRIVED_LINE = "And now we're Home";
export const HOME_PROMPT_LINE = "Ask me anything, or open a project to get started.";

/** Exact session-only notice copy shown once chat opens. */
export const CHAT_SESSION_NOTICE = "Messages are kept for this session only.";

export const MEET_INFIE_STEPS: readonly MeetInfieStep[] = [
  { id: "intro", gate: "none", activity: "none", backAllowed: false, showComposer: false },
  { id: "teach", gate: "none", activity: "none", backAllowed: true, showComposer: false },
  { id: "targeting", gate: "target", activity: "target", backAllowed: true, showComposer: false },
  { id: "chat", gate: "none", activity: "chat", backAllowed: false, showComposer: true },
  { id: "enter-home", gate: "none", activity: "chat", backAllowed: false, showComposer: true },
];

if (MEET_INFIE_STEPS.map((step) => step.id).join() !== MEET_INFIE_STEP_IDS.join()) {
  throw new Error("Meet Infie steps are out of order");
}

export function stepIndex(id: MeetInfieStepId): number {
  return MEET_INFIE_STEPS.findIndex((step) => step.id === id);
}

export function stepFor(id: MeetInfieStepId): MeetInfieStep {
  return MEET_INFIE_STEPS[stepIndex(id)];
}

export function canGoBack(experience: ExperienceState): boolean {
  return experience.mode === "meet-infie" && stepFor(experience.stepId).backAllowed;
}

export function showsComposer(experience: ExperienceState): boolean {
  return experience.mode === "home" || stepFor(experience.stepId).showComposer;
}

/** Finishing awards the first level unless it was already awarded. */
export function finishAwardsLevel(experience: ExperienceState): boolean {
  return experience.status !== "completed";
}

/** Infie's lines for the current step. */
export function stepLines(experience: ExperienceState): string[] {
  switch (experience.stepId) {
    case "intro":
      return [INTRO_LINE];
    case "teach":
      return [TEACH_LINE];
    case "targeting":
      return [TARGET_LINE];
    case "chat":
      return [CHAT_INTRO_LINE];
    case "enter-home":
      return [finishAwardsLevel(experience) ? FIRST_LEVEL_LINE : REPLAY_CLOSING_LINE];
  }
}

export function gatePassed(experience: ExperienceState): boolean {
  switch (stepFor(experience.stepId).gate) {
    case "target":
      return experience.gates.target;
    default:
      return true;
  }
}

/**
 * Level shown in the control bar. Like desktop B21, the first level appears with the
 * closing line; it is persisted only when the user finishes the tutorial.
 */
export function displayLevel(experience: ExperienceState): number {
  if (experience.mode === "meet-infie" && experience.stepId === "enter-home" && finishAwardsLevel(experience)) {
    return 1;
  }
  return experience.level;
}

/**
 * Fallback floating message stack used only if a mock host sends no assistant messages.
 * Retains up to 3 messages, with the current step last.
 */
export function messageStack(
  experience: ExperienceState,
  historyCount = 2,
): { id: string; text: string; latest: boolean }[] {
  const index = stepIndex(experience.stepId);
  const earlier: { id: string; text: string }[] = [];
  for (let i = 0; i < index; i++) {
    const id = MEET_INFIE_STEPS[i].id;
    stepLines({ ...experience, stepId: id }).forEach((text, n) => earlier.push({ id: `${id}-${n}`, text }));
  }
  const current = stepLines(experience).map((text, n) => ({ id: `${experience.stepId}-${n}`, text }));
  return [
    ...earlier.slice(-historyCount).map((line) => ({ ...line, latest: false })),
    ...current.map((line, n) => ({ ...line, latest: n === current.length - 1 })),
  ];
}
