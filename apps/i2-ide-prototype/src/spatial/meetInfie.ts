import { MEET_INFIE_STEP_IDS, type ExperienceState, type MeetInfieStepId } from "./contracts";

/**
 * Meet Infie for the spatial host: an onboarding experience, not a depth.
 * The host owns progress and gates; this registry owns what each step says and shows.
 *
 * Desktop lines are reused verbatim from OnboardingStage.tsx. Lines marked
 * "VR-only" teach headset actions that have no desktop beat.
 */

/** What must happen before Continue is accepted. Mirrors MeetInfieSteps.GATES on the host. */
export type StepGate = "none" | "target";

/** Content a step shows below Infie's message. */
export type StepActivity = "none" | "target" | "chat";

export type MeetInfieStep = {
  id: MeetInfieStepId;
  gate: StepGate;
  activity: StepActivity;
  /**
   * False when the lesson explains an action the headset cannot do yet. The window
   * step turns interactive (with its own gate) once window management lands.
   */
  interactive: boolean;
};

/** VR-only: the lesson's opening line. Desktop B07 is unchanged. */
export const INTRO_LINE = "Hey it's nice to see you again, Null.";

/** B12, first sentence: the Home conversation introduction. */
export const CHAT_INTRO_LINE =
  "Here you can talk with me about whatever you want, or use our conversation in a project.";

/** B21 without its "Speaking of…" lead-in, which refers to a desktop-only beat. */
export const FIRST_LEVEL_LINE =
  "There's your first level. I hope you enjoyed this tutorial, and if you didn't, I don't really care. I got paid either way. Toodles for now.";

/** B21's closing, for a replay that awards nothing. */
export const REPLAY_CLOSING_LINE =
  "I hope you enjoyed this tutorial, and if you didn't, I don't really care. I got paid either way. Toodles for now.";

/** VR-only. */
export const TARGET_LINE = "Point at the glowing button and select it. A controller ray, a pinch, or a tap all work.";
/** VR-only; states plainly that grabbing is not available. */
export const WINDOWS_LINE =
  "Grabbing and moving windows isn't available yet. Until then, Recenter brings me and these messages back in front of you.";

export const MEET_INFIE_STEPS: readonly MeetInfieStep[] = [
  { id: "intro", gate: "none", activity: "none", interactive: true },
  { id: "targeting", gate: "target", activity: "target", interactive: true },
  { id: "chat", gate: "none", activity: "chat", interactive: true },
  { id: "windows", gate: "none", activity: "none", interactive: false },
  { id: "enter-home", gate: "none", activity: "none", interactive: true },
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

/** Finishing awards the first level unless it was already awarded. */
export function finishAwardsLevel(experience: ExperienceState): boolean {
  return experience.status !== "completed";
}

/** Infie's lines for the current step. */
export function stepLines(experience: ExperienceState): string[] {
  switch (experience.stepId) {
    case "intro":
      return [INTRO_LINE];
    case "targeting":
      return [TARGET_LINE];
    case "chat":
      return [CHAT_INTRO_LINE];
    case "windows":
      return [WINDOWS_LINE];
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
 * Level shown in the header. Like desktop B21, the first level appears with the closing
 * line; it is stored only when the user finishes with Enter Home.
 */
export function displayLevel(experience: ExperienceState): number {
  if (experience.mode === "meet-infie" && experience.stepId === "enter-home" && finishAwardsLevel(experience)) {
    return 1;
  }
  return experience.level;
}

/**
 * The floating message stack, like desktop OnboardingStage: the current step's
 * lines last, after up to [historyCount] lines from the steps before it.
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
