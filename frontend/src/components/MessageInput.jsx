import { useEffect, useRef, useState } from 'react'

export function MessageInput({ onSend, onTyping, status, reply, replyAuthor, onCancelReply }) {
  const [content, setContent] = useState('')
  const input = useRef(null)
  const lastTyping = useRef(0)

  useEffect(() => {
    if (reply) input.current?.focus()
  }, [reply])

  function stopTyping() {
    if (!lastTyping.current) return
    lastTyping.current = 0
    onTyping(false)
  }

  function change(value) {
    setContent(value)
    if (!value.trim()) stopTyping()
    else if (Date.now() - lastTyping.current >= 1000 && onTyping(true)) lastTyping.current = Date.now()
  }

  function submit(event) {
    event.preventDefault()
    if (content.trim() && onSend(content)) {
      setContent('')
      stopTyping()
    }
  }

  function handleKeyDown(event) {
    if (event.key !== 'Enter' || event.shiftKey || event.nativeEvent.isComposing || event.keyCode === 229) return
    event.preventDefault()
    if (!event.repeat) event.currentTarget.form.requestSubmit()
  }

  return <form className="composer" onSubmit={submit}>
    {reply && <div className="reply-preview">
      <div className="reply-quote"><strong>Replying to {replyAuthor}</strong><span dir="auto">{reply.content}</span></div>
      <button type="button" aria-label="Cancel reply" onClick={onCancelReply}>×</button>
    </div>}
    <label className="sr-only" htmlFor="message">Message</label>
    <textarea ref={input} id="message" value={content} maxLength={4000} rows={1} enterKeyHint="send"
      onKeyDown={handleKeyDown} onBlur={stopTyping} onChange={event => change(event.target.value)}
      placeholder={status === 'online' ? 'Write a message…' : 'Write a message to send when connected…'} />
    <button type="submit" className="send-button" disabled={!content.trim()}>Send <span aria-hidden="true">↑</span></button>
  </form>
}
