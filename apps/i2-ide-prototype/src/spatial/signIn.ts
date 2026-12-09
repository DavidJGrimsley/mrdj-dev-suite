/**
 * Sign-in copy for the spatial panel, reused from the desktop prototype's
 * AuthScreen (src/app/App.tsx). The fields are prefilled with the prototype's
 * local demo account, the same pair the companion app uses
 * (apps/i2-companion/src/data/seeded-workspace.ts). It is not a real credential:
 * the headset host checks it locally and nothing is sent to an account server.
 */

export const DEMO_EMAIL = "dev@i2.app";
export const DEMO_PASSWORD = "password";

/** Prototype AuthScreen copy. */
export const SIGN_IN_TAGLINE = "Infinite Intelligence";
export const SIGN_IN_TITLE = "Welcome back";
export const SIGN_IN_EMAIL_PLACEHOLDER = "you@studio.dev";
export const SIGN_IN_ERROR = "Invalid email or password.";
export const SIGN_IN_DIVIDER = "new to i2?";
export const CREATE_ACCOUNT_LABEL = "Create an account";

/** Honest note under the prefilled form. */
export const SIGN_IN_DEMO_NOTE = "Demo account prefilled. Sign-in is checked on this headset only.";

/** Shown instead of a sign-up form: accounts start in the desktop app. */
export const CREATE_ACCOUNT_LINES = [
  "Accounts are created in the i2 desktop app.",
  "Create yours there first, then come back here to sign in.",
] as const;
export const BACK_TO_SIGN_IN_LABEL = "Back to sign in";
