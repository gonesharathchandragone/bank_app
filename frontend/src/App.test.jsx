import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import App from './App.jsx';

const respond = (status, body) => ({
  ok: status >= 200 && status < 300,
  status,
  text: async () => body,
});

beforeEach(() => localStorage.clear());
afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});

describe('App', () => {
  it('shows the login form when logged out', () => {
    render(<App />);
    expect(screen.getByPlaceholderText('Username')).toBeTruthy();
    expect(screen.getByText('Log in')).toBeTruthy();
  });

  it('switches to register mode', () => {
    render(<App />);
    fireEvent.click(screen.getByText('Need an account? Register'));
    expect(screen.getByText('Register & log in')).toBeTruthy();
  });

  it('shows the server error when login fails', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue(
      respond(401, '{"message":"Invalid username or password"}'));
    render(<App />);
    fireEvent.change(screen.getByPlaceholderText('Username'), { target: { value: 'alice' } });
    fireEvent.change(screen.getByPlaceholderText('Password (min 6)'), { target: { value: 'wrong1' } });
    fireEvent.click(screen.getByText('Log in'));
    await waitFor(() => expect(screen.getByText('Invalid username or password')).toBeTruthy());
  });

  it('shows the dashboard when a session exists', async () => {
    localStorage.setItem('session', JSON.stringify({ token: 't', username: 'alice' }));
    globalThis.fetch = vi.fn().mockResolvedValue(respond(200, '[]'));
    render(<App />);
    await waitFor(() => expect(screen.getByText('Welcome, alice')).toBeTruthy());
    expect(screen.getByText('Accounts')).toBeTruthy();
  });

  it('logs out and clears the session', async () => {
    localStorage.setItem('session', JSON.stringify({ token: 't', username: 'alice' }));
    globalThis.fetch = vi.fn().mockResolvedValue(respond(200, '[]'));
    render(<App />);
    await waitFor(() => screen.getByText('Welcome, alice'));
    fireEvent.click(screen.getByText('Log out'));
    expect(localStorage.getItem('session')).toBeNull();
    expect(screen.getByText('Log in')).toBeTruthy();
  });
});
