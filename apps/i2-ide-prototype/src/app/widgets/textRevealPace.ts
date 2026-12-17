/** Milliseconds per character. Slow, normal, and fast match the preference stops. */
export function textRevealSpeedMs(speedIndex: number): number {
  if (speedIndex === 0) return 38;
  if (speedIndex === 2) return 6;
  return 18;
}

/**
 * How many characters should be visible after `elapsedMs`.
 * A late timer reveals every character that came due, so a busy video frame
 * cannot permanently stretch the pace to one character per tick.
 */
export function revealedLengthAfter(
  startLength: number,
  fullLength: number,
  elapsedMs: number,
  speedMs: number,
): number {
  if (fullLength <= startLength) return Math.max(0, fullLength);
  if (speedMs <= 0) return fullLength;
  const steps = Math.floor(Math.max(0, elapsedMs) / speedMs);
  return Math.min(fullLength, startLength + steps);
}
