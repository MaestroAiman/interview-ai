import { useMemo, useState } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { createUser, deleteUser, getAdminDashboard, listUsers, updateUser } from '../../api/endpoints/admin';
import { queryKeys } from '../../api/queryKeys';
import type { UserAdmin } from '../../api/types';
import { useCurrentUser } from '../../auth/currentUser';
import { EmptyState } from '../../components/ui/EmptyState';
import { Icon } from '../../components/ui/Icon';
import { QueryError } from '../../components/ui/QueryError';
import { Spinner } from '../../components/ui/Spinner';
import { formatDate } from '../../lib/format';
import { errorMessage } from '../auth/errorMessage';
import { deleteUserConfirm } from './messages';
import { UserForm, type UserFormValues } from './UserForm';

type Banner = { kind: 'success' | 'error'; text: string } | null;
type FormState = { mode: 'closed' } | { mode: 'create' } | { mode: 'edit'; user: UserAdmin };

/** Copie de admin/users.xhtml ; le nombre de sessions par utilisateur vient de /api/admin/dashboard. */
export function AdminUsersPage() {
  const queryClient = useQueryClient();
  const { user: me } = useCurrentUser();
  const users = useQuery({ queryKey: queryKeys.adminUsers, queryFn: listUsers });
  const dashboard = useQuery({ queryKey: queryKeys.adminDashboard, queryFn: getAdminDashboard });
  const [form, setForm] = useState<FormState>({ mode: 'closed' });
  const [banner, setBanner] = useState<Banner>(null);
  const [pending, setPending] = useState(false);

  const sessionCount = useMemo(() => {
    const counts = new Map<string, number>();
    for (const s of dashboard.data?.sessions ?? []) counts.set(s.userId, (counts.get(s.userId) ?? 0) + 1);
    return counts;
  }, [dashboard.data]);

  const refresh = () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: queryKeys.adminUsers }),
      queryClient.invalidateQueries({ queryKey: queryKeys.adminDashboard }),
    ]);

  const run = async (
    action: () => Promise<unknown>,
    success: string,
    failure: string,
    closeForm: boolean,
  ) => {
    setPending(true);
    try {
      await action();
      setBanner({ kind: 'success', text: success });
      if (closeForm) setForm({ mode: 'closed' });
      await refresh();
    } catch (e) {
      setBanner({ kind: 'error', text: `${failure}${errorMessage(e, 'Network error')}` });
    } finally {
      setPending(false);
    }
  };

  const create = (v: UserFormValues) =>
    void run(() => createUser(v), `User "${v.name}" created successfully.`, 'Failed to create user: ', true);

  const update = (user: UserAdmin) => (v: UserFormValues) =>
    void run(
      () =>
        updateUser(user.id, { name: v.name, email: v.email, role: v.role, targetPosition: v.targetPosition }),
      'User updated successfully.',
      'Failed to update user: ',
      true,
    );

  const remove = (user: UserAdmin) => {
    if (user.id === me?.id) {
      setBanner({ kind: 'error', text: 'You cannot delete your own account.' });
      return;
    }
    if (!window.confirm(deleteUserConfirm(user.name))) return;
    void run(() => deleteUser(user.id), 'User deleted successfully.', 'Failed to delete user: ', false);
  };

  const list = users.data ?? [];

  return (
    <>
      <div className="page-header">
        <h2 className="page-title">
          <Icon name="people" /> User Management
        </h2>
        {users.data && <span className="text-secondary">{list.length} registered users</span>}
      </div>

      {users.error && <QueryError error={users.error} />}
      {banner && (
        <div
          className={banner.kind === 'success' ? 'alert-banner-success' : 'alert-banner-error'}
          role="status"
        >
          {banner.text}
        </div>
      )}

      {form.mode === 'closed' && (
        <div className="admin-add-user">
          <button
            type="button"
            className="btn-primary-custom"
            onClick={() => {
              setBanner(null);
              setForm({ mode: 'create' });
            }}
          >
            + Add New User
          </button>
        </div>
      )}
      {form.mode === 'create' && (
        <UserForm pending={pending} onSave={create} onCancel={() => setForm({ mode: 'closed' })} />
      )}
      {form.mode === 'edit' && (
        <UserForm
          key={form.user.id}
          user={form.user}
          pending={pending}
          onSave={update(form.user)}
          onCancel={() => setForm({ mode: 'closed' })}
        />
      )}

      <div className="card-dark p-4">
        {users.isPending && <Spinner />}
        {users.data && list.length === 0 && (
          <EmptyState>
            <p>No users found.</p>
          </EmptyState>
        )}
        {list.length > 0 && (
          <div className="table-responsive">
            <table className="table-dark-custom">
              <thead>
                <tr>
                  <th>Name</th>
                  <th>Email</th>
                  <th>Role</th>
                  <th>Target Position</th>
                  <th>Sessions</th>
                  <th>Joined</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {list.map((u) => (
                  <tr key={u.id}>
                    <td className="font-display">{u.name}</td>
                    <td className="font-mono text-secondary">{u.email}</td>
                    <td>
                      <span className={`badge ${u.role === 'ADMIN' ? 'badge-technical' : 'badge-hr'}`}>
                        {u.role}
                      </span>
                    </td>
                    <td>{u.targetPosition ? u.targetPosition : '—'}</td>
                    <td className="font-mono">{sessionCount.get(u.id) ?? 0}</td>
                    <td className="font-mono text-secondary">{formatDate(u.createdAt)}</td>
                    <td className="admin-actions-cell">
                      {u.id !== me?.id && (
                        <>
                          <button
                            type="button"
                            className="btn-sm btn-edit-small"
                            title="Edit user"
                            onClick={() => {
                              setBanner(null);
                              setForm({ mode: 'edit', user: u });
                            }}
                          >
                            Edit
                          </button>
                          <button
                            type="button"
                            className="btn-danger-small"
                            title="Delete user"
                            onClick={() => remove(u)}
                          >
                            Delete
                          </button>
                        </>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </>
  );
}
