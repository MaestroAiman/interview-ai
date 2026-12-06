import { http, HttpResponse } from 'msw';
import { server } from '../test/server';
import { api, ApiError, setAiProvider, UNAUTHORIZED_EVENT } from './client';

const API = '/interview-ai/api';

describe('client HTTP (§7.8)', () => {
  it("envoie X-Requested-With, le cookie et l'en-tête de fournisseur d'IA choisi", async () => {
    let seen: Request | undefined;
    server.use(
      http.post(`${API}/echo`, ({ request }) => {
        seen = request;
        return HttpResponse.json({ ok: true });
      }),
    );
    setAiProvider('claude');
    const fetchSpy = vi.spyOn(globalThis, 'fetch');

    await expect(api('/echo', { method: 'POST', json: { a: 1 } })).resolves.toEqual({ ok: true });

    expect(seen?.headers.get('X-Requested-With')).toBe('XMLHttpRequest');
    expect(seen?.headers.get('Content-Type')).toBe('application/json');
    expect(seen?.headers.get('X-AI-Provider')).toBe('claude');
    // Le fetch de Node ne conserve pas `credentials` sur la requête interceptée : on lit l'appel.
    expect(fetchSpy.mock.calls[0]?.[1]?.credentials).toBe('include');
    fetchSpy.mockRestore();
    expect(await seen?.json()).toEqual({ a: 1 });
  });

  it("n'envoie pas X-AI-Provider sans préférence (fournisseur par défaut du serveur)", async () => {
    let header: string | null = 'unset';
    server.use(
      http.get(`${API}/echo`, ({ request }) => {
        header = request.headers.get('X-AI-Provider');
        return HttpResponse.json({});
      }),
    );
    await api('/echo');
    expect(header).toBeNull();
  });

  it('renvoie undefined pour un corps vide (204 ou Content-Length 0)', async () => {
    server.use(
      http.delete(`${API}/thing`, () => new HttpResponse(null, { status: 204 })),
      http.put(
        `${API}/thing`,
        () => new HttpResponse(null, { status: 200, headers: { 'Content-Length': '0' } }),
      ),
    );
    await expect(api('/thing', { method: 'DELETE' })).resolves.toBeUndefined();
    await expect(api('/thing', { method: 'PUT' })).resolves.toBeUndefined();
  });

  it('lève ApiError avec le message `error` du serveur', async () => {
    server.use(
      http.get(`${API}/boom`, () => HttpResponse.json({ error: 'AI service unavailable' }, { status: 503 })),
    );
    const error = await api('/boom').catch((e: unknown) => e);
    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({ status: 503, message: 'AI service unavailable' });
  });

  it('lève ApiError sur un 403 sans corps (administration)', async () => {
    server.use(http.get(`${API}/admin/users`, () => new HttpResponse(null, { status: 403 })));
    await expect(api('/admin/users')).rejects.toMatchObject({ status: 403, message: 'HTTP 403' });
  });

  it('signale un 401 par un événement global, sauf en mode silencieux', async () => {
    server.use(http.get(`${API}/history`, () => new HttpResponse(null, { status: 401 })));
    const listener = vi.fn();
    window.addEventListener(UNAUTHORIZED_EVENT, listener);
    try {
      await expect(api('/history')).rejects.toMatchObject({ status: 401 });
      expect(listener).toHaveBeenCalledTimes(1);
      await expect(api('/history', { silent401: true })).rejects.toMatchObject({ status: 401 });
      expect(listener).toHaveBeenCalledTimes(1);
    } finally {
      window.removeEventListener(UNAUTHORIZED_EVENT, listener);
    }
  });
});
