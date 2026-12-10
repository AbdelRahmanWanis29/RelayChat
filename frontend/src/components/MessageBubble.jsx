const time = new Intl.DateTimeFormat(undefined, { hour: 'numeric', minute: '2-digit' })

export function MessageBubble({ message, author, own, group, pending, original, originalAuthor, onJump, onReply }) {
  return <div className={'message-row ' + (own ? 'own' : '')}>
    <div className="bubble">
      {group && !own && <strong className="message-author">{author}</strong>}
      {message.replyTo != null && (original
        ? <button type="button" className="reply-quote" onClick={() => onJump(message.replyTo)}>
          <strong>{originalAuthor}</strong><span dir="auto">{original.content}</span>
        </button>
        : <span className="reply-quote">Original message</span>)}
      <p dir="auto">{message.content}</p>
      <div className="message-meta">
        {!pending && <button type="button" className="reply-action" onClick={onReply}>Reply</button>}
        <time dateTime={new Date(message.sentAt).toISOString()}>{time.format(message.sentAt)}</time>
        {own && <span>{pending ? 'Queued' : 'Sent'}</span>}
      </div>
    </div>
  </div>
}
