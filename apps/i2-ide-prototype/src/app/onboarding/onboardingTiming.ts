// Shared choreography timings for the Infie onboarding tutorial.
// Used by both OnboardingStage (cue timers) and App (Home slide, gallery open,
// ambient background) so the sequenced motions stay in lockstep.
import { BEAT_ORDER, OnboardingBeat } from "./revealLedger";

/**
 * Inclusive character limit for informational Meet Infie turns.
 * A line of exactly 96 characters qualifies. The Action Buttons line is that length.
 */
export const MEET_INFIE_SHORT_LINE_CHARS = 96;

export const B06_JOYSTICK_LINE =
  "Prefer a joystick and programmable keypad? You can do that too.";
export const B07_ORCHESTRATOR_LINE =
  "I'm your agent orchestrator, worktree coordinator, and take the boring stuff out of building by showing you what you need when you need it.";

/**
 * Interactive Meet Infie turns require a real user choice or action on the introduced
 * control, so they never auto-advance and reset the consecutive auto-advance counter.
 */
export function isMeetInfieInteractiveGate(input: {
  activeTutorial?: string | null;
  beat: string;
  turnIndex?: number;
}): boolean {
  if (input.activeTutorial && input.activeTutorial !== "meet-infie") return false;
  const turn = input.turnIndex ?? 0;
  return (
    (input.beat === "B02" && turn === 0) ||
    (input.beat === "B04" && turn === 0) ||
    (input.beat === "B05" && turn === 0) ||
    (input.beat === "B06" && turn === 0) ||
    (input.beat === "B07" && (turn === 1 || turn === 3)) ||
    (input.beat === "B08" && turn === 0) ||
    (input.beat === "B10" && turn === 0) ||
    (input.beat === "B11" && turn === 1) ||
    (input.beat === "B12" && turn === 2)
  );
}

/**
 * Meet Infie reading turns auto-advance at most twice in a row.
 * Interactive gates always wait for the user and reset consecutive auto-advances.
 * B03, B06 joystick, and B07 orchestrator qualify explicitly so their pacing flows
 * cleanly without unnecessary Continue stops while preserving legibility and other gates.
 */
export function meetInfieAutoAdvance(input: {
  activeTutorial: string | null;
  beat: string;
  turnIndex?: number;
  readingTurn: boolean;
  consecutiveAutos: number;
  line: string;
}): boolean {
  if (input.activeTutorial !== "meet-infie" || !input.readingTurn) return false;
  if (isMeetInfieInteractiveGate(input)) return false;
  // B20 keeps an explicit Continue before the level-up beat.
  if (input.beat === "B20") return false;
  const isB06Joystick =
    input.beat === "B06" &&
    (input.turnIndex === 3 || input.line === B06_JOYSTICK_LINE);
  if (isB06Joystick) return true;
  const isB07Orchestrator =
    input.beat === "B07" &&
    (input.turnIndex === 0 || input.line === B07_ORCHESTRATOR_LINE);
  if (isB07Orchestrator) return input.consecutiveAutos < 2;
  return (
    input.consecutiveAutos < 2 &&
    (input.beat === "B03" || input.line.length <= MEET_INFIE_SHORT_LINE_CHARS)
  );
}

/** Short explanation shown when the user tries Alt+click (or Try it) in Meet Infie B07. */
export function hotkeyExplanationForTechnicalLevel(stopIndex: number): string {
  switch (stopIndex) {
    case 0:
      return "That sentence just means you can hold Alt and click anything you see, and I'll explain it in plain everyday words.";
    case 1:
      return "Holding Alt and clicking any control or term asks me what it does and how it fits your workflow, right where you are.";
    case 2:
      return "Alt+click is the context-help modifier: click any symbol, UI element, or import to get an inline explanation without leaving your flow.";
    case 3:
      return "Alt+click binds a modifier-click inspection hook to any rendered symbol, import reference, or surface node and resolves its runtime semantics inline.";
    case 4:
      return "Alt+click dispatches a scoped context-help query via modifier gesture, resolving the clicked symbol, module import boundary, or architectural contract in place.";
    default:
      return "Alt+click is the context-help modifier: click any symbol, UI element, or import to get an inline explanation without leaving your flow.";
  }
}

/**
 * Extra dwell after the B07 hotkey try explanation appears (it is shown all at once,
 * not typed). Reading dwell alone was too short to finish the sentence.
 */
export function hotkeyExplanationDwellMs(text: string): number {
  return Math.max(3500, readingDwellMs(text) * 3);
}

/** B06: no playback progress by then → fall back to the still PNG presentation. */
export const B06_VIDEO_START_WATCHDOG_MS = 3000;
/** B06: once playing, no media-time progress for this long (tab visible) → still PNG fallback. */
export const B06_VIDEO_STALL_WATCHDOG_MS = 4000;
/** B06: minimum time a still device PNG (reduced motion / failed video) stays up before the next device. */
export const B06_STILL_MIN_DWELL_MS = 1600;
/** B06 Turn 4: Infie glides back to center after the device array retires. */
export const B06_RECENTER_MS = 550;
/** B06: gap between Infie and whatever floats beside her. */
export const B06_BESIDE_GAP_PX = 24;

/** B12: brief hold at pre-dock dimensions before animating resize into Home chat size. */
export const B12_RESIZE_HOLD_MS = 90;
/** B12: smooth chat resize duration (centered) before sliding left into Home. */
export const B12_RESIZE_MS = 520;
/** B12: bridge line is readable (and chat resize finishes) before the conversation slides left. */
export const B12_BRIDGE_READ_MS = 760;
/** B12: conversation slide duration (slow, smooth glide). */
export const B12_SLIDE_MS = 1350;
/** B12: gentle ease-in-out so the glide starts and settles softly. */
export const B12_SLIDE_EASE = [0.45, 0, 0.25, 1] as const;
/** B12: pause after the chat lands before anything else happens (Active Projects). */
export const B12_LANDED_DWELL_MS = 375;
/** B12: Active Projects entrance duration. */
export const B12_PROJECTS_FADE_MS = 700;

/** B18: header Widgets gallery opens shortly after the Library line. */
export const B18_GALLERY_OPEN_DELAY_MS = 200;

/** Before the chat docks, the action row + chat input float this far above the bottom edge. */
export const PREDOCK_BOTTOM_OFFSET = "var(--i2-predock-bottom, 14vh)";

/** Visible reading time after the last character has appeared, independent of text speed. */
export function readingDwellMs(text: string, minimum = 300): number {
  const words = text.trim().split(/\s+/).filter(Boolean).length;
  return Math.max(minimum, words * 55);
}

/**
 * Reading dwell for B06 device captions during the transformation video (and still fallback).
 * Kept separate from `readingDwellMs` so pacing tweaks elsewhere never shift video cue timing.
 */
export function b06DeviceDwellMs(text: string, minimum = 400): number {
  const words = text.trim().split(/\s+/).filter(Boolean).length;
  return Math.max(minimum, words * 70);
}

/**
 * Ambient background progress: pure black at B00, a little more of the normal
 * i² background with every beat, fully normal from B12 (Home comes into view).
 */
export function ambientProgressForBeat(beat: OnboardingBeat): number {
  const idx = BEAT_ORDER.indexOf(beat);
  const homeIdx = BEAT_ORDER.indexOf("B12");
  if (idx < 0 || homeIdx <= 0) return 1;
  return Math.max(0, Math.min(1, idx / homeIdx));
}
