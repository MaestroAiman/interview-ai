import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { mockDb } from '../../mocks/handlers';
import { sessionData } from '../../mocks/sessionData';
import { renderApp } from '../../test/renderApp';
import { DELETE_SESSION_CONFIRM, deleteUserConfirm } from './messages';

beforeEach(() => mockDb.signIn('admin@example.com'));
afterEach(() => vi.restoreAllMocks());

describe('admin dashboard (admin/dashboard.xhtml)', () => {
  it('affiche les compteurs et toutes les sessions', async () => {
    mockDb.sessions.push(
      sessionData('a-1', { position: 'SRE', type: 'DOMAIN', difficulty: 'SENIOR', questionCount: 5 }),
    );
    renderApp('/admin/dashboard');
    expect(await screen.findByRole('heading', { name: 'Admin Dashboard' })).toBeInTheDocument();
    expect(await screen.findByText('Total Users')).toBeInTheDocument();
    expect(document.querySelector('.admin-stat-completed')).toHaveTextContent('2');
    expect(document.querySelector('.admin-stat-in-progress')).toHaveTextContent('1');

    const rows = within(screen.getByRole('table')).getAllByRole('row').slice(1);
    expect(rows).toHaveLength(3);
    // Tri par défaut : startedAt décroissant, la session en cours (la plus récente) en tête.
    expect(rows[0]).toHaveTextContent('SRE');
    expect(rows[0]).toHaveTextContent('—/10');
    expect(within(rows[1]!).getByRole('link', { name: /Review/ })).toBeInTheDocument();
  });

  it('trie par User ID et alterne le sens', async () => {
    mockDb.sessions.push(
      sessionData('a-1', { position: 'SRE', type: 'HR', difficulty: 'MID', questionCount: 5 }),
    );
    const user = userEvent.setup();
    renderApp('/admin/dashboard');
    const sort = await screen.findByRole('button', { name: 'User ID' });
    await user.click(sort);
    const firstRow = () => within(screen.getByRole('table')).getAllByRole('row')[1];
    expect(firstRow()).toHaveTextContent('a-1');
    expect(sort.closest('th')).toHaveAttribute('aria-sort', 'ascending');
    await user.click(sort);
    expect(firstRow()).toHaveTextContent('u-1');
    expect(sort.closest('th')).toHaveAttribute('aria-sort', 'descending');
  });

  it('supprime une session après confirmation', async () => {
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(true);
    const user = userEvent.setup();
    renderApp('/admin/dashboard');
    const buttons = await screen.findAllByRole('button', { name: 'Delete' });
    await user.click(buttons[0]!);
    expect(confirm).toHaveBeenCalledWith(DELETE_SESSION_CONFIRM);
    await waitFor(() => expect(screen.getAllByRole('button', { name: 'Delete' })).toHaveLength(1));
    expect(mockDb.sessions).toHaveLength(1);
  });

  it('ne supprime rien si la confirmation est refusée', async () => {
    vi.spyOn(window, 'confirm').mockReturnValue(false);
    const user = userEvent.setup();
    renderApp('/admin/dashboard');
    await user.click((await screen.findAllByRole('button', { name: 'Delete' }))[0]!);
    expect(mockDb.sessions).toHaveLength(2);
  });
});

describe('admin users (admin/users.xhtml)', () => {
  it('liste les utilisateurs avec leur nombre de sessions, sans actions sur soi-même', async () => {
    renderApp('/admin/users');
    expect(await screen.findByText('2 registered users')).toBeInTheDocument();
    const ana = (await screen.findByText('ana@example.com')).closest('tr')!;
    expect(within(ana).getByText('USER')).toHaveClass('badge', 'badge-hr');
    expect(within(ana).getByText('2', { selector: 'td' })).toBeInTheDocument();
    expect(within(ana).getByRole('button', { name: 'Edit' })).toBeInTheDocument();

    const admin = screen.getByText('admin@example.com').closest('tr')!;
    expect(within(admin).getByText('ADMIN')).toHaveClass('badge-technical');
    expect(within(admin).queryByRole('button')).not.toBeInTheDocument();
  });

  it('crée un utilisateur', async () => {
    const user = userEvent.setup();
    renderApp('/admin/users');
    await user.click(await screen.findByRole('button', { name: '+ Add New User' }));
    expect(screen.queryByRole('button', { name: '+ Add New User' })).not.toBeInTheDocument();
    await user.type(screen.getByLabelText('Name *'), 'Bob');
    await user.type(screen.getByLabelText('Email *'), 'bob@example.com');
    await user.type(screen.getByLabelText('Password *'), 'secret123');
    await user.selectOptions(screen.getByLabelText('Role'), 'ADMIN');
    await user.click(screen.getByRole('button', { name: 'Save' }));

    expect(await screen.findByText('User "Bob" created successfully.')).toHaveClass('alert-banner-success');
    expect(await screen.findByText('bob@example.com')).toBeInTheDocument();
    expect(mockDb.users.at(-1)).toMatchObject({ name: 'Bob', role: 'ADMIN' });
  });

  it('affiche l’erreur du serveur à la création', async () => {
    const user = userEvent.setup();
    renderApp('/admin/users');
    await user.click(await screen.findByRole('button', { name: '+ Add New User' }));
    await user.type(screen.getByLabelText('Name *'), 'Ana bis');
    await user.type(screen.getByLabelText('Email *'), 'ana@example.com');
    await user.type(screen.getByLabelText('Password *'), 'secret123');
    await user.click(screen.getByRole('button', { name: 'Save' }));
    expect(await screen.findByText('Failed to create user: Email already in use')).toHaveClass(
      'alert-banner-error',
    );
    expect(screen.getByRole('heading', { name: 'New User' })).toBeInTheDocument();
  });

  it('modifie un utilisateur', async () => {
    const user = userEvent.setup();
    renderApp('/admin/users');
    const row = (await screen.findByText('ana@example.com')).closest('tr')!;
    await user.click(within(row).getByRole('button', { name: 'Edit' }));
    expect(screen.getByRole('heading', { name: 'Edit User' })).toBeInTheDocument();
    expect(screen.queryByLabelText('Password *')).not.toBeInTheDocument();
    const position = screen.getByLabelText('Target Position');
    expect(position).toHaveValue('Java Developer');
    await user.clear(position);
    await user.type(position, 'Architect');
    await user.click(screen.getByRole('button', { name: 'Save Changes' }));

    expect(await screen.findByText('User updated successfully.')).toBeInTheDocument();
    expect(await screen.findByText('Architect')).toBeInTheDocument();
  });

  it('supprime un utilisateur après confirmation', async () => {
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(true);
    const user = userEvent.setup();
    renderApp('/admin/users');
    const row = (await screen.findByText('ana@example.com')).closest('tr')!;
    await user.click(within(row).getByRole('button', { name: 'Delete' }));
    expect(confirm).toHaveBeenCalledWith(deleteUserConfirm('Ana Martin'));
    expect(await screen.findByText('User deleted successfully.')).toBeInTheDocument();
    await waitFor(() => expect(screen.queryByText('ana@example.com')).not.toBeInTheDocument());
  });
});
