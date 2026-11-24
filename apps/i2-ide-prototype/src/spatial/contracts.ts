/** Versioned data contract for a local spatial host, not an i2 Core sync API. */

export const PANEL_MESSAGE_MAX_CHARS = 4096;
export const CHAT_TEXT_MAX_CHARS = 500;
export const SNAPSHOT_MAX_CHARS = 65536;
export const CHAT_MESSAGE_MAX_COUNT = 50;

export type Depth = "home" | "project" | "session";

/** Typed for later depths. The live snapshot in this slice is home only. */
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
  | { version: 1; type: "chat.submit"; text: string }
  | { version: 1; type: "layout.recenter" };

export type ChatMessage = { id: number; role: "user"; text: string };

export type HostSnapshot = {
  version: 1;
  type: "state.snapshot";
  context: { depth: "home" };
  messages: ChatMessage[];
};

function isRecord(value: unknown): value is Record<string, unknown> {
  return !!value && typeof value === "object" && !Array.isArray(value);
}

export function parsePanelMessage(raw: unknown): PanelMessage | null {
  if (typeof raw !== "string" || raw.length === 0 || raw.length > PANEL_MESSAGE_MAX_CHARS) return null;
  try {
    const data: unknown = JSON.parse(raw);
    if (!isRecord(data)) return null;
    const keys = Object.keys(data);
    if (data.version !== 1) return null;
    if (data.type === "panel.ready" || data.type === "layout.recenter") {
      if (keys.length !== 2 || !keys.includes("type")) return null;
      return { version: 1, type: data.type };
    }
    if (data.type !== "chat.submit" || keys.length !== 3) return null;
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
    if (!isRecord(data) || !isRecord(data.context)) return null;
    if (data.version !== 1 || data.type !== "state.snapshot" || data.context.depth !== "home") return null;
    if (Object.keys(data).length !== 4 || Object.keys(data.context).length !== 1) return null;
    if (!Array.isArray(data.messages) || data.messages.length > CHAT_MESSAGE_MAX_COUNT) return null;
    const messages: ChatMessage[] = [];
    for (const message of data.messages) {
      if (!isRecord(message) || Object.keys(message).length !== 3) return null;
      const id = message.id;
      if (typeof id !== "number" || !Number.isSafeInteger(id) || message.role !== "user") return null;
      if (typeof message.text !== "string" || message.text.length > CHAT_TEXT_MAX_CHARS) return null;
      messages.push({ id, role: "user", text: message.text });
    }
    return { version: 1, type: "state.snapshot", context: { depth: "home" }, messages };
  } catch {
    return null;
  }
}
