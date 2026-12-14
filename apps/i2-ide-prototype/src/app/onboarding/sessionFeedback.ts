// Session completion rating and feedback for the static prototype.
// Automated browsers skip the network call. A verification run can set
// window.__I2_FEEDBACK_POST__ = "send" and mock the endpoint.

export const SESSION_FEEDBACK_URL = "https://formsubmit.co/ajax/office@isquared.dev";

export const SESSION_FEEDBACK_SUBJECT = "[i² Feedback] Session completion";

export interface SessionFeedbackInput {
  rating: number;
  feedback: string;
  sessionName: string;
  honey?: string;
}

export function sessionFeedbackPayload(input: SessionFeedbackInput): Record<string, string | number> {
  return {
    _subject: SESSION_FEEDBACK_SUBJECT,
    _template: "table",
    _honey: "",
    rating: input.rating,
    feedback: input.feedback,
    sessionName: input.sessionName,
  };
}

export function shouldSkipSessionFeedbackPost(): boolean {
  if (typeof navigator === "undefined") return true;
  const flag = (globalThis as { __I2_FEEDBACK_POST__?: string }).__I2_FEEDBACK_POST__;
  if (flag === "send") return false;
  return navigator.webdriver === true;
}

export async function postSessionFeedback(input: SessionFeedbackInput): Promise<"sent" | "skipped" | "honeypot"> {
  if ((input.honey ?? "").trim() !== "") return "honeypot";
  if (shouldSkipSessionFeedbackPost()) return "skipped";
  const response = await fetch(SESSION_FEEDBACK_URL, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Accept: "application/json",
    },
    body: JSON.stringify(sessionFeedbackPayload(input)),
  });
  if (!response.ok) {
    throw new Error(`Feedback was not accepted (HTTP ${response.status}).`);
  }
  return "sent";
}
