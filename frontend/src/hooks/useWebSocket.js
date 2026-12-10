import { useCallback, useEffect, useEffectEvent, useRef, useState } from 'react'
import { api } from '../services/api'
import { openRelay } from '../services/websocket'

export function useWebSocket(mode, onOpen, onEvent, onAuthLost) {
  const [status, setStatus] = useState('connecting')
  const current = useRef(null)
  const retry = useRef(null)
  const opened = useEffectEvent(onOpen)
  const eventReceived = useEffectEvent(onEvent)
  const authLost = useEffectEvent(onAuthLost)

  useEffect(() => {
    let live = true
    let timer
    let attempts = 0
    let lastFrame = 0

    function schedule(immediate = false) {
      clearTimeout(timer)
      if (!live || !navigator.onLine) return
      const delay = immediate ? 0 : Math.min(3000, 350 * 2 ** Math.min(attempts++, 4))
      timer = window.setTimeout(connect, delay)
    }

    function reset(immediate = false) {
      const previous = current.current
      current.current = null
      previous?.socket.close()
      setStatus(navigator.onLine ? 'reconnecting' : 'offline')
      schedule(immediate)
    }

    function connect() {
      if (!live || current.current || !navigator.onLine) return
      const link = openRelay(mode)
      current.current = link
      lastFrame = Date.now()
      const { socket, codec } = link
      socket.onopen = () => {
        if (current.current !== link) return
        attempts = 0
        lastFrame = Date.now()
        setStatus('online')
        opened()
      }
      socket.onmessage = ({ data }) => {
        if (current.current !== link) return
        lastFrame = Date.now()
        try {
          eventReceived(codec.decode(data))
        } catch {
          reset()
        }
      }
      socket.onclose = () => {
        if (current.current !== link) return
        reset()
        api('/auth/me').catch(error => {
          if (live && error.status === 401) authLost()
        })
      }
    }

    function tick() {
      const link = current.current
      if (!link) return
      if (Date.now() - lastFrame > 7500) reset(true)
      else if (link.socket.readyState === WebSocket.OPEN) link.socket.send(link.codec.encode({ type: 'PING' }))
    }

    const offline = () => reset()
    const online = () => reset(true)
    const heartbeat = window.setInterval(tick, 2000)
    retry.current = reset
    setStatus(navigator.onLine ? 'connecting' : 'offline')
    connect()
    window.addEventListener('offline', offline)
    window.addEventListener('online', online)
    document.addEventListener('visibilitychange', tick)
    return () => {
      live = false
      retry.current = null
      clearTimeout(timer)
      clearInterval(heartbeat)
      const link = current.current
      current.current = null
      link?.socket.close()
      window.removeEventListener('offline', offline)
      window.removeEventListener('online', online)
      document.removeEventListener('visibilitychange', tick)
    }
  }, [mode])

  const send = useCallback(command => {
    const link = current.current
    if (link?.socket.readyState !== WebSocket.OPEN) return false
    link.socket.send(link.codec.encode(command))
    return true
  }, [])

  return { status, send, reconnect: () => retry.current?.() }
}
