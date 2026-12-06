/** Emplacement des pages portées en phase 6 : la coquille (layout, routes, gardes) est navigable. */
export function PendingPage({ title }: { title: string }) {
  return (
    <div className="page-header">
      <div>
        <h2 className="page-title">{title}</h2>
        <p className="page-subtitle">This page is being ported to the new web app.</p>
      </div>
    </div>
  );
}
