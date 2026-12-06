import { Outlet } from 'react-router';
import { Sidebar } from './Sidebar';
import { Topbar } from './Topbar';
import { useDocumentTitle } from './useDocumentTitle';

/** Copie de WEB-INF/templates/base.xhtml : sidebar, topbar et contenu. */
export function AppLayout() {
  useDocumentTitle();
  return (
    <div className="app-wrapper">
      <Sidebar />
      <div className="main-content">
        <Topbar />
        <main className="page-content">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
