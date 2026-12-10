import { useEffect, useState } from 'react'
import { api } from '../services/api'

const labels = { online: 'Connected', offline: 'Offline', reconnecting: 'Reconnecting', connecting: 'Connecting' }
const ownLabels = { online: 'You’re connected', offline: 'You’re offline', reconnecting: 'Reconnecting', connecting: 'Connecting' }

export function ConnectionStatus({ status, own = false }) {
  return <span className={'connection ' + status} role="status"><span aria-hidden="true" />{(own ? ownLabels : labels)[status]}</span>
}

export function PeerPresence({ conversationId, peerId }) {
  const [online, setOnline] = useState(null)

  useEffect(() => {
    let live = true
    let timer

    async function refresh() {
      try {
        const users = await api('/conversations/' + conversationId + '/presence')
        if (live) setOnline(users.includes(peerId))
      } catch {
        if (live) setOnline(null)
      } finally {
        if (live) timer = setTimeout(refresh, 1000)
      }
    }

    refresh()
    return () => {
      live = false
      clearTimeout(timer)
    }
  }, [conversationId, peerId])

  if (online === null) return null
  return <span className={'connection ' + (online ? 'online' : 'offline')} role="status">
    <span aria-hidden="true" />{online ? 'Online' : 'Offline'}
  </span>
}
