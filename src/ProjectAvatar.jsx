import React, { useEffect, useState } from 'react';

const initials = (name, username) => {
  const source = String(name || username || '?').trim();
  const parts = source.replace(/^@/, '').split(/[\s._-]+/).filter(Boolean);
  return (parts.length > 1 ? `${parts[0][0]}${parts[1][0]}` : source.slice(0, 2)).toLocaleUpperCase();
};

export default function ProjectAvatar({ src, name, username, size = 'md', className = '' }) {
  const [failed, setFailed] = useState(false);
  useEffect(() => setFailed(false), [src]);
  const label = name || (username ? `@${username}` : 'Project member');
  return (
    <span className={`rg-project-avatar rg-project-avatar-${size} ${className}`.trim()} aria-label={label} title={label}>
      {src && !failed ? <img src={src} alt="" loading="lazy" referrerPolicy="no-referrer" onError={() => setFailed(true)} /> : <span aria-hidden="true">{initials(name, username)}</span>}
    </span>
  );
}
