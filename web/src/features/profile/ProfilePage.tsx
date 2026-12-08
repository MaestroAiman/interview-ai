import { useState, type FormEvent } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { updateProfile } from '../../api/endpoints/profile';
import { ME_KEY, useCurrentUser } from '../../auth/currentUser';
import { initial } from '../../components/layout/initial';
import { errorMessage } from '../auth/errorMessage';

type Message = { kind: 'success' | 'error'; text: string } | null;

/** Copie de profile.xhtml : seul le poste visé est modifiable ; le nom actuel est renvoyé tel quel. */
export function ProfilePage() {
  const { user } = useCurrentUser();
  const queryClient = useQueryClient();
  const [targetPosition, setTargetPosition] = useState(user?.targetPosition ?? '');
  const [message, setMessage] = useState<Message>(null);
  const [pending, setPending] = useState(false);

  if (!user) return null;

  const save = async (event: FormEvent) => {
    event.preventDefault();
    setPending(true);
    try {
      await updateProfile({ name: user.name, targetPosition });
      await queryClient.invalidateQueries({ queryKey: ME_KEY });
      setMessage({ kind: 'success', text: 'Profile updated.' });
    } catch (e) {
      setMessage({ kind: 'error', text: errorMessage(e, 'Could not update profile.') });
    } finally {
      setPending(false);
    }
  };

  return (
    <>
      <div className="page-header">
        <h2 className="page-title">Your Profile</h2>
      </div>

      <div className="profile-page">
        <div className="card-dark profile-card">
          <div className="profile-card-header">
            <div className="user-avatar-large">{initial(user.name)}</div>
            <div>
              <div className="profile-name">{user.name}</div>
              <span className="profile-role-badge">{user.role}</span>
            </div>
          </div>
          <div className="profile-card-divider" />

          {message && (
            <div className={message.kind === 'success' ? 'alert-success' : 'alert-error'} role="status">
              {message.text}
            </div>
          )}

          <form onSubmit={(e) => void save(e)}>
            <div className="profile-field-grid">
              <div className="form-group mb-3">
                <label className="form-label-custom" htmlFor="profile-name">
                  Name
                </label>
                <input
                  id="profile-name"
                  type="text"
                  className="form-control-custom"
                  value={user.name}
                  disabled
                />
              </div>
              <div className="form-group mb-3">
                <label className="form-label-custom" htmlFor="profile-email">
                  Email
                </label>
                <input
                  id="profile-email"
                  type="text"
                  className="form-control-custom"
                  value={user.email}
                  disabled
                />
              </div>
            </div>
            <div className="form-group mb-3">
              <label className="form-label-custom" htmlFor="profile-position">
                Target Position
              </label>
              <input
                id="profile-position"
                type="text"
                className="form-control-custom"
                placeholder="e.g. Senior Software Engineer"
                value={targetPosition}
                onChange={(e) => setTargetPosition(e.target.value)}
              />
            </div>
            <div className="profile-actions">
              <button type="submit" className="btn-primary-custom" disabled={pending}>
                Save Changes
              </button>
            </div>
          </form>
        </div>
      </div>
    </>
  );
}
