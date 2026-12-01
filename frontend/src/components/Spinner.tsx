/** Small dependency-free loading indicator (CSS animation in global.css's
 *  `.spinner` class) used in place of plain "Loading…" text across the mini-project
 *  pages. `label` defaults to the i18n `common.loading` string via the caller. */
export default function Spinner({ label }: { label: string }) {
  return (
    <div className="loading-row">
      <span className="spinner" aria-hidden="true" />
      <span>{label}</span>
    </div>
  );
}
