import { useState, useEffect, useCallback } from 'react';
import { api } from './api';

export default function App() {
  const [session, setSession] = useState(() => {
    try { return JSON.parse(localStorage.getItem('session')); } catch { return null; }
  });
  const save = (s) => {
    if (s) localStorage.setItem('session', JSON.stringify(s));
    else localStorage.removeItem('session');
    setSession(s);
  };
  return session
    ? <Dashboard session={session} onLogout={() => save(null)} />
    : <Login onLogin={save} />;
}

function Login({ onLogin }) {
  const [mode, setMode] = useState('login');
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    try {
      if (mode === 'register') await api('/auth/register', { method: 'POST', body: { username, password } });
      onLogin(await api('/auth/login', { method: 'POST', body: { username, password } }));
    } catch (err) { setError(err.message); }
  };

  return (
    <main className="card narrow">
      <h1>Bank</h1>
      <form onSubmit={submit}>
        <input placeholder="Username" value={username} onChange={(e) => setUsername(e.target.value)} />
        <input type="password" placeholder="Password (min 6)" value={password} onChange={(e) => setPassword(e.target.value)} />
        <button>{mode === 'login' ? 'Log in' : 'Register & log in'}</button>
      </form>
      {error && <p className="error">{error}</p>}
      <p className="link" onClick={() => setMode(mode === 'login' ? 'register' : 'login')}>
        {mode === 'login' ? 'Need an account? Register' : 'Have an account? Log in'}
      </p>
    </main>
  );
}

function Dashboard({ session, onLogout }) {
  const { token, username } = session;
  const [accounts, setAccounts] = useState([]);
  const [txs, setTxs] = useState([]);
  const [notes, setNotes] = useState([]);
  const [msg, setMsg] = useState({ text: '', error: false });
  const [initial, setInitial] = useState('');
  const [dep, setDep] = useState({ id: '', amount: '' });
  const [tr, setTr] = useState({ from: '', to: '', amount: '' });

  const load = useCallback(async () => {
    try {
      const [a, t, n] = await Promise.all([
        api('/accounts', { token }),
        api('/transactions', { token }),
        api('/notifications', { token }),
      ]);
      setAccounts(a); setTxs(t); setNotes(n);
    } catch (err) {
      if (/token/i.test(err.message)) onLogout();
      else setMsg({ text: err.message, error: true });
    }
  }, [token, onLogout]);

  useEffect(() => { load(); }, [load]);

  const run = async (fn, okText) => {
    try { await fn(); setMsg({ text: okText, error: false }); await load(); }
    catch (err) { setMsg({ text: err.message, error: true }); }
  };

  return (
    <main className="wrap">
      <header>
        <h1>Welcome, {username}</h1>
        <button className="ghost" onClick={onLogout}>Log out</button>
      </header>
      {msg.text && <p className={msg.error ? 'error' : 'ok'}>{msg.text}</p>}

      <section className="card">
        <h2>Accounts</h2>
        {accounts.length === 0 && <p>No accounts yet.</p>}
        {accounts.map((a) => (
          <div className="row" key={a.id}>
            <span>#{a.id} · {a.accountNumber}</span>
            <strong>{Number(a.balance).toFixed(2)} {a.currency}</strong>
          </div>
        ))}
        <div className="inline">
          <input type="number" placeholder="Initial deposit" value={initial} onChange={(e) => setInitial(e.target.value)} />
          <button onClick={() => run(() => api('/accounts', { method: 'POST', token, body: { initialDeposit: Number(initial) || 0 } }), 'Account opened')}>
            Open account
          </button>
        </div>
      </section>

      <section className="card">
        <h2>Deposit</h2>
        <div className="inline">
          <select value={dep.id} onChange={(e) => setDep({ ...dep, id: e.target.value })}>
            <option value="">Account…</option>
            {accounts.map((a) => <option key={a.id} value={a.id}>#{a.id}</option>)}
          </select>
          <input type="number" placeholder="Amount" value={dep.amount} onChange={(e) => setDep({ ...dep, amount: e.target.value })} />
          <button onClick={() => run(() => api(`/accounts/${dep.id}/deposit`, { method: 'POST', token, body: { amount: Number(dep.amount) } }), 'Deposit successful')}>
            Deposit
          </button>
        </div>
      </section>

      <section className="card">
        <h2>Transfer</h2>
        <div className="inline">
          <select value={tr.from} onChange={(e) => setTr({ ...tr, from: e.target.value })}>
            <option value="">From…</option>
            {accounts.map((a) => <option key={a.id} value={a.id}>#{a.id}</option>)}
          </select>
          <input type="number" placeholder="To account ID" value={tr.to} onChange={(e) => setTr({ ...tr, to: e.target.value })} />
          <input type="number" placeholder="Amount" value={tr.amount} onChange={(e) => setTr({ ...tr, amount: e.target.value })} />
          <button onClick={() => run(() => api('/transactions/transfer', { method: 'POST', token, body: { fromAccountId: Number(tr.from), toAccountId: Number(tr.to), amount: Number(tr.amount) } }), 'Transfer completed')}>
            Send
          </button>
        </div>
      </section>

      <section className="card">
        <h2>Transactions</h2>
        {txs.length === 0 && <p>None yet.</p>}
        {txs.map((t) => (
          <div className="row" key={t.id}>
            <span>#{t.fromAccountId} → #{t.toAccountId} · {t.status}</span>
            <strong>{Number(t.amount).toFixed(2)}</strong>
          </div>
        ))}
      </section>

      <section className="card">
        <h2>Notifications</h2>
        {notes.length === 0 && <p>None yet.</p>}
        {notes.map((n) => <div className="row" key={n.id}><span>{n.message}</span></div>)}
      </section>
    </main>
  );
}
