import { useCallback, useEffect, useRef, useState } from 'react'
import { api } from '../services/api'
import { mergeMessage, newClientId, readOutbox } from '../services/messages'
import { useWebSocket } from './useWebSocket'

const emptyLog = { bySequence: new Map(), cursor: 0 }

export function useConversations(user, mode, authLost) {
  const storageKey = 'relaychat-outbox-' + user.id
  const [conversations, setConversations] = useState({})
  const [logs, setLogs] = useState({})
  const [pending, setPending] = useState(() => readOutbox(storageKey))
  const [error, setError] = useState('')
  const [typing, setTyping] = useState({})
  const logRef = useRef({})
  const known = useRef(new Set())
  const fetching = useRef(new Set())
  const outbox = useRef(pending)
  const inFlight = useRef(new Set())
  const waiting = useRef(new Set())
  const replaying = useRef(null)
  const connection = useWebSocket(mode, onOpen, onEvent, authLost)
  const send = connection.send
  const sendTyping = useCallback((conversationId, active) => send({ type: 'TYPING', conversationId, active }), [send])

  useEffect(() => {
    const expires = Object.values(typing).map(person => person.until)
    if (!expires.length) return
    const timer = setTimeout(() => {
      const now = Date.now()
      setTyping(previous => Object.fromEntries(Object.entries(previous).filter(([, person]) => person.until > now)))
    }, Math.max(0, Math.min(...expires) - Date.now()))
    return () => clearTimeout(timer)
  }, [typing])

  function setOutbox(next) {
    outbox.current = next
    setPending(next)
    try {
      localStorage.setItem(storageKey, JSON.stringify(next))
    } catch {
      setError('This browser could not save the offline queue across reloads.')
    }
  }

  function flush() {
    for (const message of outbox.current) {
      if (inFlight.current.size >= 16) break
      if (inFlight.current.has(message.clientId)) continue
      const { conversationId, clientId, content, replyTo } = message
      if (!send({ type: 'SEND', conversationId, clientId, content, replyTo })) break
      inFlight.current.add(clientId)
    }
  }

  function queueMessage(conversationId, content, replyTo) {
    if (outbox.current.length >= 100) {
      setError('The offline queue is full. Reconnect to send the messages already queued.')
      return false
    }
    setError('')
    setOutbox([...outbox.current, { conversationId, clientId: newClientId(),
      content, replyTo, senderId: user.id, sentAt: Date.now() }])
    flush()
    return true
  }

  function sendReplay() {
    if (replaying.current !== null) return
    const id = waiting.current.values().next().value
    if (id === undefined) return
    if (send({ type: 'SYNC', conversationId: id, after: logRef.current[id]?.cursor || 0 })) {
      replaying.current = id
      waiting.current.delete(id)
    }
  }

  function scheduleReplay(id) {
    if (replaying.current !== id) waiting.current.add(id)
    sendReplay()
  }

  function remember(conversation) {
    known.current.add(conversation.id)
    setConversations(previous => ({ ...previous, [conversation.id]: conversation }))
    scheduleReplay(conversation.id)
    return conversation
  }

  function discover(id) {
    if (known.current.has(id) || fetching.current.has(id)) return
    fetching.current.add(id)
    api('/conversations/' + id).then(remember).catch(handleError).finally(() => fetching.current.delete(id))
  }

  function handleError(error) {
    if (error.status === 401) authLost()
    else setError(error.message)
  }

  function onOpen() {
    setTyping({})
    waiting.current.clear()
    replaying.current = null
    inFlight.current.clear()
    api('/conversations').then(threads => {
      threads.forEach(remember)
    }).catch(error => {
      handleError(error)
      if (error.status !== 401) connection.reconnect()
    })
    flush()
  }

  function settle(clientId) {
    if (outbox.current.some(message => message.clientId === clientId)) {
      inFlight.current.delete(clientId)
      setOutbox(outbox.current.filter(message => message.clientId !== clientId))
      flush()
    }
  }

  function onEvent(event) {
    if (event.type === 'TYPING') {
      const { conversationId, userId, active } = event
      const key = `${conversationId}:${userId}`
      const until = Date.now() + 3500
      setTyping(previous => {
        if (active) return { ...previous, [key]: { conversationId, userId, until } }
        const next = { ...previous }
        delete next[key]
        return next
      })
    }
    if (event.type === 'CONVERSATION') discover(event.conversationId)
    if (event.type === 'MESSAGE' || event.type === 'ACK') {
      const message = event.message
      const id = message.conversationId
      const previous = logRef.current[id] || emptyLog
      const log = mergeMessage(previous, message)
      if (log !== previous) {
        logRef.current = { ...logRef.current, [id]: log }
        setLogs(logRef.current)
      }
      discover(id)
      if (message.sequence > log.cursor && known.current.has(id)) scheduleReplay(id)
      if (message.senderId === user.id) settle(message.clientId)
    }
    if (event.type === 'SYNCED' && event.conversationId === replaying.current) {
      replaying.current = null
      if (event.more) waiting.current.add(event.conversationId)
      sendReplay()
    }
    if (event.type === 'ERROR') {
      setError(event.detail)
      if (event.code === 'RETRY') connection.reconnect()
      else if (event.clientId) settle(event.clientId)
      else if (replaying.current !== null) {
        replaying.current = null
        sendReplay()
      }
    }
  }

  async function direct(userId) {
    return remember(await api('/conversations/direct', { method: 'POST', body: { userId } }))
  }

  async function group(name, memberIds) {
    const created = await api('/groups', { method: 'POST', body: { name, memberIds } })
    return remember({ ...created, kind: 'GROUP' })
  }

  return { conversations, logs, pending, status: connection.status, error, setError, queueMessage,
    typing: Object.values(typing), sendTyping, direct, group }
}
