import { useRef, type RefObject } from "react";
import { Send } from "lucide-react";
import "./homeChatComposer.css";

/** The Home composer is shared with the spatial panel; state stays with its host. */
export function HomeChatComposer({
  value,
  onChange,
  onSend,
  disabled = false,
  maxLength,
  inputRef,
  className,
  sendButtonClassName,
  sendPromoted = false,
}: {
  value: string;
  onChange: (value: string) => void;
  onSend: (liveValue?: string) => void;
  disabled?: boolean;
  maxLength?: number;
  inputRef?: RefObject<HTMLInputElement | null>;
  className?: string;
  sendButtonClassName?: string;
  sendPromoted?: boolean;
}) {
  const composingRef = useRef(false);
  const submitCurrent = () => {
    const live = inputRef?.current ? inputRef.current.value : value;
    onSend(live);
  };
  return (
    <form
      className={className ? `home-chat-composer ${className}` : "home-chat-composer"}
      onSubmit={event => {
        event.preventDefault();
        submitCurrent();
      }}
    >
      <input
        ref={inputRef}
        aria-label="Talk to Infie"
        value={value}
        onChange={event => onChange(event.target.value)}
        onCompositionStart={() => {
          composingRef.current = true;
        }}
        onCompositionEnd={() => {
          composingRef.current = false;
        }}
        onKeyDown={event => {
          if (
            event.key === "Enter" &&
            (composingRef.current || event.nativeEvent.isComposing || event.keyCode === 229)
          ) {
            event.preventDefault();
          }
        }}
        placeholder="Talk to Infie…"
        disabled={disabled}
        maxLength={maxLength}
      />
      <button
        type="submit"
        aria-label="Send message"
        className={sendButtonClassName}
        data-promoted={sendPromoted ? "true" : undefined}
        disabled={disabled}
      >
        <Send size={15} color="#06201D" strokeWidth={1.5} />
      </button>
    </form>
  );
}
