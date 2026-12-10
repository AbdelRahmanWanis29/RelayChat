import { useEffect, useState } from 'react'
import { Brand } from '../components/Brand'
import { api } from '../services/api'

const metrics = [
  ['activeConnections', 'Active WebSockets', 'Open chat connections'],
  ['deliveriesPerSecond', 'Deliveries / second', 'Live messages, 10-second average'],
  ['bytesPerSecond', 'Bytes / second', 'Live message payloads, 10-second average'],
  ['acceptedMessages', 'Accepted messages', 'Unique messages saved since startup'],
  ['totalDeliveries', 'Live deliveries', 'Copies sent to sockets since startup']
]

export function MetricsPage() {
  const [data, setData] = useState(null)
  const [status, setStatus] = useState('Connecting…')
  useEffect(() => {
    let live = true
    let timer
    async function refresh() {
      try {
        const snapshot = await api('/metrics')
        if (live) {
          setData(snapshot)
          setStatus('Live · refreshes every second')
        }
      } catch {
        if (live) setStatus('Server unavailable · retrying')
      } finally {
        if (live) timer = setTimeout(refresh, 1000)
      }
    }
    refresh()
    return () => { live = false; clearTimeout(timer) }
  }, [])

  return <main className="metrics-page">
    <header><Brand /><a href="/">Open chat ↗</a></header>
    <section><h1>Server metrics</h1><p role="status">{status}</p>
      <dl className="metrics-grid">
        {metrics.map(([key, label, description]) => <div key={key}>
          <dt>{label}</dt><dd>{data ? data[key].toLocaleString(undefined, { maximumFractionDigits: 1 }) : '—'}</dd>
          <p>{description}</p>
        </div>)}
      </dl>
    </section>
  </main>
}
