import { useEffect, useState } from 'react'
import { AccountPage } from './pages/AccountPage'
import { ChatPage } from './pages/ChatPage'
import { MetricsPage } from './pages/MetricsPage'
import { api } from './services/api'

export default function App() {
  const [dark, setDark] = useState(() => localStorage.getItem('relaychat-theme') === 'dark')
  useEffect(() => {
    document.documentElement.dataset.theme = dark ? 'dark' : 'light'
    localStorage.setItem('relaychat-theme', dark ? 'dark' : 'light')
  }, [dark])
  const themeControl = <button className="theme-switch" type="button" role="switch" aria-checked={dark}
    aria-label="Dark theme" onClick={() => setDark(value => !value)}>
    <span className="theme-track" aria-hidden="true" />{dark ? 'Dark mode' : 'Light mode'}
  </button>
  return new URLSearchParams(window.location.search).get('view') === 'metrics'
    ? <MetricsPage /> : <Accounts themeControl={themeControl} />
}

function Accounts({ themeControl }) {
  const [user, setUser] = useState(undefined)
  const [register, setRegister] = useState(false)
  useEffect(() => {
    let live = true
    api('/auth/me').then(account => {
      if (live) setUser(account)
    }).catch(() => {
      if (live) setUser(null)
    })
    return () => { live = false }
  }, [])

  if (user === undefined) return <main className="loading" role="status">Opening RelayChat…</main>
  if (user) return <ChatPage key={user.id} user={user} themeControl={themeControl} onAuthLost={() => setUser(null)} onLogout={async () => {
    await api('/auth/logout', { method: 'POST' })
    setRegister(false)
    setUser(null)
  }} />

  return <AccountPage key={String(register)} register={register} themeControl={themeControl} onSwitch={() => setRegister(!register)}
    onSubmit={async body => {
      setUser(await api(register ? '/auth/register' : '/auth/login', { method: 'POST', body }))
      setRegister(false)
    }} />
}
