/**
 * Desktop-grounded Quest Home Depth catalog and availability copy.
 * Mirrors the seeded Active Projects, framework picker, and Header controls from
 * apps/i2-ide-prototype/src/app/App.tsx while keeping Quest backend boundaries honest.
 */

import { HOME_PROJECT_IDS, type HomeProjectId } from "./contracts";

export type HomeProject = {
  id: HomeProjectId;
  name: string;
  desc: string;
  framework: string;
  sessions: number;
  ago: string;
  active: boolean;
};

export const HOME_PROJECTS: readonly HomeProject[] = [
  {
    id: "pet",
    name: "Pet Show and Tell",
    desc: "Pet photo sharing social app",
    framework: "Expo",
    sessions: 1,
    ago: "Now",
    active: true,
  },
  {
    id: "nothotdog",
    name: "Not Hotdog",
    desc: "Image classification app",
    framework: "Expo",
    sessions: 0,
    ago: "1w ago",
    active: false,
  },
];

if (HOME_PROJECTS.map((project) => project.id).join() !== HOME_PROJECT_IDS.join()) {
  throw new Error("Home projects do not match contract IDs");
}

export function homeProjectById(id: HomeProjectId): HomeProject {
  return HOME_PROJECTS.find((project) => project.id === id) ?? HOME_PROJECTS[0];
}

export function projectDepthHeading(id: HomeProjectId): string {
  return `Project depth for ${homeProjectById(id).name}`;
}

export type ProjectFrameworkId =
  | "exact"
  | "expo"
  | "bare-rn"
  | "python"
  | "unreal"
  | "unity"
  | "uefn"
  | "godot"
  | "generic";

export type FrameworkPickerItem =
  | { kind: "option"; id: ProjectFrameworkId; label: string; note?: string }
  | { kind: "separator"; label?: string }
  | { kind: "action"; id: "support-framework"; label: string };

/** Mirrors PROJECT_TYPES in desktop App.tsx. */
export const FRAMEWORK_PICKER_ITEMS: readonly FrameworkPickerItem[] = [
  { kind: "option", id: "exact", label: "Exact" },
  { kind: "option", id: "expo", label: "Expo" },
  { kind: "option", id: "bare-rn", label: "Bare React Native" },
  { kind: "option", id: "python", label: "Python Backend" },
  { kind: "separator", label: "Game Engines" },
  { kind: "option", id: "unreal", label: "Unreal Engine", note: "Requires connected editor" },
  { kind: "option", id: "unity", label: "Unity", note: "Requires connected editor" },
  { kind: "option", id: "uefn", label: "UEFN (Fortnite Creative)", note: "Requires connected editor" },
  { kind: "option", id: "godot", label: "Godot", note: "Requires connected editor" },
  { kind: "separator" },
  { kind: "option", id: "generic", label: "Generic / Other" },
  { kind: "action", id: "support-framework", label: "Support new framework" },
];

export const FRAMEWORK_SHORT_LABELS: Record<ProjectFrameworkId, string> = {
  exact: "Exact",
  expo: "Expo",
  "bare-rn": "Bare RN",
  python: "Python",
  unreal: "Unreal",
  unity: "Unity",
  uefn: "UEFN",
  godot: "Godot",
  generic: "Generic",
};

export function generateAvailabilityMessage(framework: ProjectFrameworkId): string {
  const scope = framework === "generic" ? "New project generation" : `${FRAMEWORK_SHORT_LABELS[framework]} project generation`;
  return `${scope} is not available on Quest yet. Create new projects in the i2 desktop app; Active Projects remain unchanged.`;
}

export const SUPPORT_FRAMEWORK_AVAILABILITY =
  "Framework requests are submitted in the i2 desktop app. Active Projects remain unchanged on Quest.";

export const IMPORT_PROJECT_AVAILABILITY =
  "Importing existing projects is not available on Quest yet. Import projects in the i2 desktop app; Active Projects remain unchanged.";

export type HeaderActionId =
  | "project"
  | "session"
  | "learn"
  | "widgets"
  | "games"
  | "notifications"
  | "settings";

export const HEADER_STATUS_COPY: Record<
  Exclude<HeaderActionId, "project" | "learn" | "settings">,
  { title: string; body: string }
> = {
  session: {
    title: "Session",
    body: "Full Session depth is not available on Quest yet. Manage project sessions in the i2 desktop app.",
  },
  widgets: {
    title: "Widgets",
    body: "Widgets gallery is not available on Quest yet.",
  },
  games: {
    title: "Games",
    body: "Games unlock at Level 5!",
  },
  notifications: {
    title: "Notifications",
    body: "Notifications are not available on Quest yet. Open Global To-Do in the i2 desktop app.",
  },
};

/** The depth the Quest host can actually be in. Session depth exists only on desktop. */
export type HeaderDepthId = "home" | "project" | "session";

export type HeaderDepthTile = {
  id: HeaderDepthId;
  /** Visible tile text. The Home tile renders "i" with a superscript two. */
  label: string;
  /** Exactly one tile is active: the host's real current depth. */
  active: boolean;
  /** Desktop Header shows the folder/package glyph only on the active Project/Session tile. */
  showIcon: boolean;
};

/**
 * The i² / Project / Session tiles for the Quest control bar, mirroring the desktop Header:
 * only the tile for the host's actual depth is mint, and an open Project shows its name.
 * Quest has no Session depth, so Session stays an inactive tile that explains availability.
 */
export function headerDepthTiles(
  depth: "home" | "project",
  activeProjectId: HomeProjectId | null,
): HeaderDepthTile[] {
  const projectName = depth === "project" && activeProjectId ? homeProjectById(activeProjectId).name : null;
  return [
    { id: "home", label: "i²", active: depth === "home", showIcon: false },
    {
      id: "project",
      label: projectName ?? "Project",
      active: depth === "project",
      showIcon: depth === "project",
    },
    { id: "session", label: "Session", active: false, showIcon: false },
  ];
}

export type InfieActionId = "whats-next" | "approve-plan";

export type InfieAction = {
  id: InfieActionId;
  label: string;
  /** Desktop's Approve Plan carries the session, project and status it applies to. */
  detail?: { session: string; project: string; status: string };
  /** Shown instead of performing the action: Quest has no planning or session backend. */
  availability: string;
};

/**
 * Visual previews of the desktop Home "What's Next" and "Approve Plan" Infie actions.
 * They never scan projects, approve plans, or post chat messages on Quest; pressing one
 * only explains where the real action lives.
 */
export const HOME_INFIE_ACTIONS: readonly InfieAction[] = [
  {
    id: "whats-next",
    label: "What's Next",
    availability:
      "What's Next is a preview on Quest. Infie scans your open projects for next steps in the i2 desktop app.",
  },
  {
    id: "approve-plan",
    label: "Approve Plan",
    detail: { session: "Add Comments", project: "Pet Show and Tell", status: "PLAN REVIEW" },
    availability:
      "Approve Plan is a preview on Quest. Review and approve session plans in the i2 desktop app; nothing was approved.",
  },
];
