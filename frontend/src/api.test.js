import { afterEach, describe, expect, it, vi } from 'vitest';
import { api } from './api';

const respond = (status, body) => ({
  ok: status >= 200 && status < 300,
  status,
  text: async () => body,
});

afterEach(() => vi.restoreAllMocks());

describe('api', () => {
  it('prefixes the path with /api and parses JSON', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue(respond(200, '{"a":1}'));
    expect(await api('/accounts')).toEqual({ a: 1 });
    expect(fetch.mock.calls[0][0]).toBe('/api/accounts');
  });

  it('sends the bearer token when given', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue(respond(200, '[]'));
    await api('/accounts', { token: 'abc' });
    expect(fetch.mock.calls[0][1].headers.Authorization).toBe('Bearer abc');
  });

  it('omits the Authorization header without a token', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue(respond(200, '[]'));
    await api('/auth/login');
    expect(fetch.mock.calls[0][1].headers.Authorization).toBeUndefined();
  });

  it('serializes the body and uses the method', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue(respond(201, '{}'));
    await api('/accounts', { method: 'POST', body: { initialDeposit: 5 } });
    const init = fetch.mock.calls[0][1];
    expect(init.method).toBe('POST');
    expect(init.body).toBe('{"initialDeposit":5}');
  });

  it('returns null for an empty response body', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue(respond(204, ''));
    expect(await api('/x')).toBeNull();
  });

  it('throws the server message on error', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue(respond(409, '{"message":"Username already taken"}'));
    await expect(api('/auth/register')).rejects.toThrow('Username already taken');
  });

  it('falls back to the status code when the error body is not JSON', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue(respond(502, '<html>bad gateway</html>'));
    await expect(api('/x')).rejects.toThrow('Request failed (502)');
  });
});
