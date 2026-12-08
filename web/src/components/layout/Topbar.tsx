import { useCurrentUser } from '../../auth/currentUser';
import { initial } from './initial';

/** Copie de WEB-INF/templates/topbar.xhtml (aucune page du legacy ne remplit topbarTitle). */
export function Topbar() {
  const { user } = useCurrentUser();
  return (
    <header className="topbar">
      <div className="topbar-title" />
      <div className="topbar-user">
        {user && (
          <>
            <span className="topbar-name">{user.name}</span>
            <div className="topbar-avatar">{initial(user.name)}</div>
          </>
        )}
      </div>
    </header>
  );
}
