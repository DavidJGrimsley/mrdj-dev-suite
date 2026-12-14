import React, { useState } from "react";
import { motion } from "motion/react";
import { Star } from "lucide-react";
import { FloatingField, FloatingButton } from "./FloatingPrimitives";
import { postSessionFeedback, shouldSkipSessionFeedbackPost } from "./sessionFeedback";

// B17 Session Completion Form, rendered inside the Session chat column (above the
// action row) so it never overlaps the chat. Unboxed: bordered fields with
// transparent interiors, filled/bordered buttons, and no outer form card.
// `blankNotice` renders the special blank report: no learnings fields, just the notice that
// nothing was found to add to Infinite Intelligence (summary/correctedAction submit empty).
export function SessionCompletionForm({
  submitEnabled,
  onSubmit,
  summaryDefault = "Implemented comment sheet & verified preview in session worktree.",
  correctedActionDefault = "Check the platform before choosing a command.",
  blankNotice,
  submitLabel = "Submit",
  testId,
  sessionName = "Session",
}: {
  submitEnabled: boolean;
  onSubmit: (values: { summary: string; correctedAction: string; rating: number; feedback: string }) => void;
  summaryDefault?: string;
  correctedActionDefault?: string;
  blankNotice?: string;
  submitLabel?: string;
  testId?: string;
  sessionName?: string;
}) {
  const [summary, setSummary] = useState(blankNotice ? "" : summaryDefault);
  const [correctedAction, setCorrectedAction] = useState(blankNotice ? "" : correctedActionDefault);
  const [rating, setRating] = useState(5);
  const [feedback, setFeedback] = useState("");
  const [honey, setHoney] = useState("");
  const [sendState, setSendState] = useState<"idle" | "sending" | "sent" | "failed">("idle");
  const [sendError, setSendError] = useState<string | null>(null);

  return (
    <motion.form
      data-name="SessionCompletionForm"
      data-testid={testId}
      data-report-kind={blankNotice ? "blank" : "learnings"}
      initial={{ opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.3, ease: "easeOut" }}
      onSubmit={(e) => {
        e.preventDefault();
        // Enter in a field never acts as Continue; Submit only works on the final turn.
        if (!submitEnabled || sendState === "sending") return;
        const values = { summary, correctedAction, rating, feedback };
        if (honey.trim() !== "" || shouldSkipSessionFeedbackPost()) {
          onSubmit(values);
          return;
        }
        setSendState("sending");
        setSendError(null);
        void postSessionFeedback({ rating, feedback, sessionName, honey })
          .then(() => {
            setSendState("sent");
            window.setTimeout(() => onSubmit(values), 600);
          })
          .catch((err: unknown) => {
            setSendState("failed");
            setSendError(err instanceof Error ? err.message : "Couldn't send feedback.");
          });
      }}
      className="flex flex-col gap-3 w-full px-4 pt-2 pb-2 shrink-0"

      style={{ background: "transparent", border: "none", boxShadow: "none" }}
    >
      {blankNotice ? (
        <div
          data-name="SessionCompletionBlankNotice"
          className="flex flex-col gap-1 rounded-[8px] px-3 py-2.5"
          style={{ border: "1px dashed rgba(255, 255, 255, 0.22)" }}
        >
          <span
            style={{
              fontFamily: "'Space Grotesk', sans-serif",
              fontSize: 12,
              fontWeight: 500,
              color: "rgba(255, 255, 255, 0.72)",
            }}
          >
            Session learnings
          </span>
          <p className="text-[13px] text-[#e4e4e7]">{blankNotice}</p>
          <p className="text-[11px] text-[rgba(255,255,255,0.5)]">
            This report is intentionally blank — submitting it adds nothing to Infinite Intelligence memory.
          </p>
        </div>
      ) : (
      <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
        <FloatingField
          id="b17-summary"
          label="Infie-prefilled summary"
          value={summary}
          onChange={setSummary}
        />
        <FloatingField
          id="b17-corrected-action"
          label="Corrected action"
          value={correctedAction}
          onChange={setCorrectedAction}
        />
      </div>
      )}
      <div className="flex flex-wrap items-end gap-3">
        <div className="flex flex-col gap-1.5">
          <span
            style={{
              fontFamily: "'Space Grotesk', sans-serif",
              fontSize: 12,
              fontWeight: 500,
              color: "rgba(255, 255, 255, 0.72)",
            }}
          >
            Session rating
          </span>
          <div className="flex items-center gap-1" role="group" aria-label="Session rating">
            {[1, 2, 3, 4, 5].map((star) => {
              const active = star <= rating;
              return (
                <button
                  key={star}
                  type="button"
                  onClick={() => setRating(star)}
                  aria-label={`Rate ${star} out of 5`}
                  aria-pressed={star === rating}
                  className="p-1.5 rounded-[7px] transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#2dd4bf]/60"
                  style={{
                    background: active ? "rgba(45, 212, 191, 0.18)" : "rgba(255, 255, 255, 0.04)",
                    border: active
                      ? "1px solid rgba(45, 212, 191, 0.45)"
                      : "1px solid rgba(255, 255, 255, 0.15)",
                    color: active ? "#2dd4bf" : "rgba(255, 255, 255, 0.35)",
                  }}
                >
                  <Star size={13} fill={active ? "#2dd4bf" : "none"} />
                </button>
              );
            })}
          </div>
        </div>
        <FloatingField
          id="b17-feedback"
          label="Optional feedback"
          placeholder="Smooth session…"
          value={feedback}
          onChange={setFeedback}
          className="flex-1 min-w-[180px]"
        />
        <input
          type="text"
          name="_honey"
          value={honey}
          onChange={(e) => setHoney(e.target.value)}
          tabIndex={-1}
          autoComplete="off"
          aria-hidden="true"
          className="hidden"
          data-testid="session-feedback-honey"
        />
        {sendState === "sending" && (
          <p data-testid="session-feedback-status" className="text-[12px] text-[#2dd4bf]">Sending feedback…</p>
        )}
        {sendState === "sent" && (
          <p data-testid="session-feedback-status" className="text-[12px] text-[#abefa3]">Feedback sent. Thank you.</p>
        )}
        {sendState === "failed" && (
          <div className="flex flex-col gap-2">
            <p data-testid="session-feedback-status" role="alert" className="text-[12px] text-[#fca5a5]">
              {sendError ?? "Couldn't send feedback."}
            </p>
            <button
              type="button"
              data-testid="session-feedback-continue"
              onClick={() => onSubmit({ summary, correctedAction, rating, feedback })}
              className="self-start text-[12px] text-[#2dd4bf] underline"
            >
              Continue session
            </button>
          </div>
        )}
        {submitEnabled && (
          <motion.div
            initial={{ opacity: 0, y: 4 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.3 }}
          >
            <FloatingButton
              type="submit"
              variant="primary"
              data-name="SessionCompletionSubmit"
              disabled={sendState === "sending"}
              style={{
                background: "rgba(45, 212, 191, 0.22)",
                border: "1px solid #2dd4bf",
                color: "#2dd4bf",
                boxShadow: "0 0 18px rgba(45, 212, 191, 0.45)",
                fontFamily: "'Space Grotesk', sans-serif",
                fontSize: 13,
                fontWeight: 600,
              }}
            >
              {submitLabel}
            </FloatingButton>
          </motion.div>
        )}
      </div>
    </motion.form>
  );
}
