import { useState } from 'react'
import { Brand } from '../components/Brand'

export function AccountPage({ register, themeControl, onSwitch, onSubmit }) {
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function submit(event) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      await onSubmit(Object.fromEntries(new FormData(event.currentTarget)))
    } catch (error) {
      setError(error.status === 401 ? 'Username or password is incorrect.' : error.message)
      setBusy(false)
    }
  }

  return <main className="account-page">
    <aside className="account-brand">
      <Brand />
      <div className="account-intro"><div className="large-mark" aria-hidden="true"><i /><i /><i /></div>
        <p>Message your team.</p></div>
    </aside>
    <section className="account-panel">
      <div className="account-theme">{themeControl}</div>
      <form className="account-form" onSubmit={submit}>
        <h1>{register ? 'Create an account' : 'Sign in'}</h1>
        {register && <label>Display name<input autoComplete="name" name="displayName" maxLength={40} required /></label>}
        <label>Username<input autoComplete="username" name="username" autoCapitalize="none" spellCheck={false}
          maxLength={24} pattern="[a-zA-Z0-9_]{3,24}" title="3 to 24 letters, numbers or underscores" required /></label>
        <label>Password<input autoComplete={register ? 'new-password' : 'current-password'} name="password"
          type="password" minLength={register ? 8 : undefined} maxLength={72} required /></label>
        {error && <p className="form-error" role="alert">{error}</p>}
        <button className="primary" type="submit" disabled={busy}>{busy ? 'Working…' : register ? 'Create account' : 'Sign in'} <span aria-hidden="true">→</span></button>
        <p className="account-switch">{register ? 'Already have an account?' : 'New to RelayChat?'}{' '}
          <button type="button" onClick={onSwitch} disabled={busy}>{register ? 'Sign in' : 'Create an account'}</button></p>
      </form>
    </section>
  </main>
}
