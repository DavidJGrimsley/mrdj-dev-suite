import { Send } from "lucide-react";
import "./homeChatComposer.css";

/** The Home composer is shared with the spatial panel; state stays with its host. */
export function HomeChatComposer({
  value, onChange, onSend, disabled = false,
}: {
  value: string;
  onChange: (value: string) => void;
  onSend: () => void;
  disabled?: boolean;
}) {
  return (
    <form className="home-chat-composer" onSubmit={event => { event.preventDefault(); onSend(); }}>
      <input
        aria-label="Talk to Infie"
        value={value}
        onChange={event => onChange(event.target.value)}
        placeholder="Talk to Infie…"
        disabled={disabled}
      />
      <button type="submit" aria-label="Send message" disabled={disabled}>
        <Send size={15} color="#06201D" strokeWidth={1.5} />
      </button>
    </form>
  );
}
