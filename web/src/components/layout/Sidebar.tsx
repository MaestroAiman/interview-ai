import { NavLink } from 'react-router';
import logoWordmark from '../../assets/logo-wordmark.png';
import { isAdmin, useCurrentUser } from '../../auth/currentUser';
import { useLogout } from '../../auth/useLogout';
import { Icon } from '../ui/Icon';
import { initial } from './initial';

const WORKSPACE = [
  { to: '/dashboard', icon: 'house-door', label: 'Dashboard' },
  { to: '/setup', icon: 'play-circle', label: 'Practice' },
  { to: '/progress', icon: 'graph-up', label: 'Progress' },
  { to: '/history', icon: 'clock-history', label: 'History' },
  { to: '/profile', icon: 'person', label: 'Profile' },
] as const;

const ADMIN = [
  { to: '/admin/dashboard', icon: 'shield-check', label: 'Admin' },
  { to: '/admin/users', icon: 'people', label: 'Users' },
] as const;

const linkClass =
  (extra = '') =>
  ({ isActive }: { isActive: boolean }) =>
    `nav-link${extra}${isActive ? ' active' : ''}`;

/** Copie de WEB-INF/templates/sidebar.xhtml. */
export function Sidebar() {
  const { user } = useCurrentUser();
  const logout = useLogout();

  return (
    <aside className="sidebar">
      <div className="sidebar-logo">
        <img src={logoWordmark} alt="InterviewAI" className="sidebar-logo-img" />
      </div>

      <div className="sidebar-section-label">Workspace</div>
      <nav className="sidebar-nav" aria-label="Main">
        {WORKSPACE.map((item) => (
          <NavLink key={item.to} to={item.to} end className={linkClass()}>
            <Icon name={item.icon} />
            <span>{item.label}</span>
          </NavLink>
        ))}

        {isAdmin(user) && (
          <>
            <div className="nav-divider" />
            {ADMIN.map((item) => (
              <NavLink key={item.to} to={item.to} className={linkClass(' admin-link')}>
                <Icon name={item.icon} />
                <span>{item.label}</span>
              </NavLink>
            ))}
          </>
        )}
      </nav>

      <div className="sidebar-footer">
        {user && (
          <div className="user-info">
            <div className="user-avatar">{initial(user.name)}</div>
            <div>
              <div className="user-name">{user.name}</div>
              <div className="user-role">{user.role}</div>
            </div>
          </div>
        )}
        <button
          type="button"
          className="btn-logout"
          title="Logout"
          aria-label="Logout"
          onClick={() => void logout()}
        >
          <Icon name="box-arrow-right" />
        </button>
      </div>
    </aside>
  );
}
