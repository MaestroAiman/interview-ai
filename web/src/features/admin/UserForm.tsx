import { useState, type FormEvent } from 'react';
import type { UserAdmin } from '../../api/types';

export interface UserFormValues {
  name: string;
  email: string;
  password: string;
  role: string;
  targetPosition: string;
}

interface Props {
  /** Absent : création (avec mot de passe) ; présent : édition. */
  user?: UserAdmin;
  pending: boolean;
  onSave: (values: UserFormValues) => void;
  onCancel: () => void;
}

/** Formulaires « New User » et « Edit User » de admin/users.xhtml (grille de 2 colonnes). */
export function UserForm({ user, pending, onSave, onCancel }: Props) {
  const editing = !!user;
  const [values, setValues] = useState<UserFormValues>({
    name: user?.name ?? '',
    email: user?.email ?? '',
    password: '',
    role: user?.role ?? 'USER',
    targetPosition: user?.targetPosition ?? '',
  });
  const set = (field: keyof UserFormValues) => (e: { target: { value: string } }) =>
    setValues((v) => ({ ...v, [field]: e.target.value }));
  const submit = (event: FormEvent) => {
    event.preventDefault();
    onSave(values);
  };
  const id = (field: string) => `user-${editing ? 'edit' : 'new'}-${field}`;

  return (
    <form className="card-dark p-4 admin-form-card" onSubmit={submit}>
      <h5 className="admin-form-title">{editing ? 'Edit User' : 'New User'}</h5>
      <div className="admin-form-grid">
        <div>
          <label className="form-label-custom" htmlFor={id('name')}>
            Name *
          </label>
          <input
            id={id('name')}
            className="form-control-custom"
            placeholder={editing ? undefined : 'Full name'}
            value={values.name}
            onChange={set('name')}
          />
        </div>
        <div>
          <label className="form-label-custom" htmlFor={id('email')}>
            Email *
          </label>
          <input
            id={id('email')}
            className="form-control-custom"
            placeholder={editing ? undefined : 'email@example.com'}
            value={values.email}
            onChange={set('email')}
          />
        </div>
        {!editing && (
          <div>
            <label className="form-label-custom" htmlFor={id('password')}>
              Password *
            </label>
            <input
              id={id('password')}
              type="password"
              autoComplete="new-password"
              className="form-control-custom"
              placeholder="Password"
              value={values.password}
              onChange={set('password')}
            />
          </div>
        )}
        <div>
          <label className="form-label-custom" htmlFor={id('role')}>
            Role
          </label>
          <select id={id('role')} className="form-control-custom" value={values.role} onChange={set('role')}>
            <option value="USER">USER</option>
            <option value="ADMIN">ADMIN</option>
          </select>
        </div>
        <div>
          <label className="form-label-custom" htmlFor={id('position')}>
            Target Position
          </label>
          <input
            id={id('position')}
            className="form-control-custom"
            placeholder={editing ? undefined : 'e.g. Full-Stack Developer'}
            value={values.targetPosition}
            onChange={set('targetPosition')}
          />
        </div>
      </div>
      <div className="admin-form-actions">
        <button type="submit" className="btn-primary-custom" disabled={pending}>
          {editing ? 'Save Changes' : 'Save'}
        </button>
        <button type="button" className="btn-sm btn-cancel-ghost" onClick={onCancel}>
          Cancel
        </button>
      </div>
    </form>
  );
}
