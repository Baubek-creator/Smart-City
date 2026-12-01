import { createContext, useContext } from 'react';

export type ThemePreference = 'light' | 'dark' | 'system';
export type ResolvedTheme = 'light' | 'dark';

export interface ThemeContextValue {
  /** What the user picked: an explicit theme, or 'system' to follow the OS. */
  preference: ThemePreference;
  /** The theme actually in effect right now. */
  resolved: ResolvedTheme;
  setPreference: (p: ThemePreference) => void;
  /** Flip to the explicit opposite of whatever is currently showing. */
  toggle: () => void;
}

export const ThemeContext = createContext<ThemeContextValue | undefined>(undefined);

export function useTheme(): ThemeContextValue {
  const ctx = useContext(ThemeContext);
  if (!ctx) throw new Error('useTheme() must be used within <ThemeProvider>');
  return ctx;
}
