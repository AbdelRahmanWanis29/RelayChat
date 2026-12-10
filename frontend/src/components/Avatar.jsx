export function Avatar({ name, id = 0, group = false }) {
  const initials = name.trim().split(/\s+/u).slice(0, 2).map(part => Array.from(part)[0]).join('').toUpperCase()
  return <span className={'avatar tone-' + (id % 5)} aria-hidden="true">{group ? '#' : initials}</span>
}
