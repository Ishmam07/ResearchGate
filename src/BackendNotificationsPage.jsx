import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { researchGateApi as api } from './api.js';

const PAGE_SIZE = 20;

function typePresentation(type = '', language = 'en') {
  const isBn = language === 'bn';
  if (type.includes('APPLICATION')) return { tone: 'violet', label: isBn ? 'আবেদন' : 'Application', glyph: 'A' };
  if (type.includes('INVITATION')) return { tone: 'blue', label: isBn ? 'আমন্ত্রণ' : 'Invitation', glyph: '↗' };
  if (type.includes('MESSAGE')) return { tone: 'teal', label: isBn ? 'বার্তা' : 'Message', glyph: '✉' };
  if (type.includes('AFFILIATION')) return { tone: 'amber', label: isBn ? 'যাচাই' : 'Verification', glyph: '✓' };
  if (type.startsWith('OPPORTUNITY_MODERATION_')) return { tone: 'amber', label: isBn ? 'সুযোগ পর্যালোচনা' : 'Opportunity moderation', glyph: '⚑' };
  if (type.includes('MILESTONE')) return { tone: 'green', label: isBn ? 'মাইলস্টোন' : 'Milestone', glyph: '◆' };
  if (type.includes('TASK')) return { tone: 'cyan', label: isBn ? 'টাস্ক' : 'Task', glyph: '▤' };
  if (type.includes('RESPONSIBILITY')) return { tone: 'indigo', label: isBn ? 'দায়িত্ব' : 'Responsibility', glyph: '◎' };
  if (type.includes('CONTRIBUTION')) return { tone: 'orange', label: isBn ? 'অবদান' : 'Contribution', glyph: '✦' };
  if (type.includes('AGREEMENT')) return { tone: 'rose', label: isBn ? 'সমঝোতা' : 'Agreement', glyph: '§' };
  if (type.includes('PROJECT_MEMBER')) return { tone: 'rose', label: isBn ? 'প্রজেক্ট টিম' : 'Project team', glyph: '♙' };
  if (type.startsWith('PROJECT_')) return { tone: 'rose', label: isBn ? 'প্রজেক্ট' : 'Project', glyph: '◆' };
  return { tone: 'slate', label: isBn ? 'কার্যক্রম' : 'Activity', glyph: '•' };
}

function formatDate(value, language) {
  if (!value) return '';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '';
  return new Intl.DateTimeFormat(language === 'bn' ? 'bn-BD' : 'en', {
    dateStyle: 'medium', timeStyle: 'short',
  }).format(date);
}

function NotificationRow({ item, language, onOpen, onMarkRead, busy }) {
  const meta = typePresentation(item.notificationType, language);
  const isBn = language === 'bn';
  return (
    <article className={`rg-notification-row ${item.read ? 'is-read' : 'is-unread'}`}>
      <button
        type="button"
        className={`rg-notification-open rg-notification-icon tone-${meta.tone}`}
        onClick={() => onOpen(item)}
        aria-label={`${isBn ? 'নোটিফিকেশন খুলুন' : 'Open notification'}: ${item.title}`}
      >
        <span aria-hidden="true">{meta.glyph}</span>
      </button>
      <button type="button" className="rg-notification-content" onClick={() => onOpen(item)}>
        <span className="rg-notification-row-top">
          <span className="rg-notification-type">{isBn ? meta.label : meta.label}</span>
          {!item.read && <span className="rg-notification-new">{isBn ? 'নতুন' : 'NEW'}</span>}
        </span>
        <strong>{item.title}</strong>
        <span className="rg-notification-body">{item.body}</span>
        <time dateTime={item.createdAt}>{formatDate(item.createdAt, language)}</time>
      </button>
      <div className="rg-notification-row-actions">
        {!item.read ? (
          <button
            type="button"
            className="rg-notification-mark-read"
            onClick={() => onMarkRead(item.id)}
            disabled={busy}
            title={isBn ? 'পড়া হয়েছে হিসেবে চিহ্নিত করুন' : 'Mark as read'}
            aria-label={isBn ? 'পড়া হয়েছে হিসেবে চিহ্নিত করুন' : 'Mark as read'}
          ><span aria-hidden="true">✓</span></button>
        ) : <span className="rg-notification-read-label">{isBn ? 'পড়া হয়েছে' : 'Read'}</span>}
      </div>
    </article>
  );
}

export default function BackendNotificationsPage({ language = 'en', onNavigate, onOpenNotification, onUnreadCountChange }) {
  const isBn = language === 'bn';
  const [activeFilter, setActiveFilter] = useState('all');
  const [page, setPage] = useState(0);
  const [items, setItems] = useState([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState('');
  const [busyIds, setBusyIds] = useState(() => new Set());
  const [markingAll, setMarkingAll] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);

  const load = useCallback(async ({ quiet = false } = {}) => {
    if (quiet) setRefreshing(true); else setLoading(true);
    setError('');
    try {
      const result = await api.getNotifications({
        page,
        size: PAGE_SIZE,
        unreadOnly: activeFilter === 'unread',
      });
      setItems(Array.isArray(result?.content) ? result.content : []);
      setUnreadCount(Number(result?.unreadCount || 0));
      setTotalElements(Number(result?.totalElements || 0));
      setTotalPages(Number(result?.totalPages || 0));
      onUnreadCountChange?.(Number(result?.unreadCount || 0));
    } catch (requestError) {
      setError(requestError?.message || (isBn ? 'নোটিফিকেশন লোড করা যায়নি।' : 'Notifications could not be loaded.'));
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, [page, activeFilter, reloadKey, isBn, onUnreadCountChange]);

  useEffect(() => { load(); }, [load]);

  const pageLabel = useMemo(() => {
    if (totalElements === 0) return isBn ? 'কোনো নোটিফিকেশন নেই' : 'No notifications yet';
    const start = page * PAGE_SIZE + 1;
    const end = Math.min((page + 1) * PAGE_SIZE, totalElements);
    return isBn ? `${start}–${end} / ${totalElements}` : `${start}–${end} of ${totalElements}`;
  }, [page, totalElements, isBn]);

  const navigateFor = (item) => {
    const type = item.notificationType || '';
    if (type === 'NEW_MESSAGE') return 'messages';
    if (type.startsWith('OPPORTUNITY_MODERATION_')) return 'opportunities';
    if (type.startsWith('APPLICATION_') || type.startsWith('OPPORTUNITY_INVITATION_')) return 'requests';
    if (type.startsWith('PROJECT_INVITATION_') || type.startsWith('PROJECT_')) return 'projects';
    if (type === 'AFFILIATION_VERIFICATION_DECIDED') return 'profile';
    return 'dashboard';
  };

  const markRead = async (notificationId) => {
    if (busyIds.has(notificationId)) return;
    setBusyIds((current) => new Set(current).add(notificationId));
    try {
      await api.markNotificationRead(notificationId);
      const markedAt = new Date().toISOString();
      if (activeFilter === 'unread') {
        setItems((current) => current.filter((item) => item.id !== notificationId));
        const nextTotal = Math.max(0, totalElements - 1);
        const nextPages = Math.ceil(nextTotal / PAGE_SIZE);
        setTotalElements(nextTotal);
        setTotalPages(nextPages);
        if (page >= nextPages && page > 0) setPage(nextPages - 1);
      } else {
        setItems((current) => current.map((item) => item.id === notificationId
          ? { ...item, read: true, readAt: item.readAt || markedAt }
          : item));
      }
      setUnreadCount((current) => {
        const next = Math.max(0, current - 1);
        onUnreadCountChange?.(next);
        return next;
      });
      setError('');
      return true;
    } catch (requestError) {
      setError(requestError?.message || (isBn ? 'নোটিফিকেশন update হয়নি।' : 'The notification could not be updated.'));
      return false;
    } finally {
      setBusyIds((current) => { const next = new Set(current); next.delete(notificationId); return next; });
    }
  };

  const openNotification = async (item) => {
    const marked = item.read ? true : await markRead(item.id);
    if (marked) {
      if (onOpenNotification) onOpenNotification(item);
      else onNavigate?.(navigateFor(item));
    }
  };

  const markAllRead = async () => {
    if (unreadCount === 0 || markingAll) return;
    setMarkingAll(true);
    setError('');
    try {
      await api.markAllNotificationsRead();
      if (activeFilter === 'unread') {
        setItems([]);
        setTotalElements(0);
        setTotalPages(0);
      } else {
        setItems((current) => current.map((item) => ({ ...item, read: true, readAt: item.readAt || new Date().toISOString() })));
      }
      setUnreadCount(0);
      onUnreadCountChange?.(0);
    } catch (requestError) {
      setError(requestError?.message || (isBn ? 'সব নোটিফিকেশন update করা যায়নি।' : 'Notifications could not be marked as read.'));
    } finally {
      setMarkingAll(false);
    }
  };

  useEffect(() => {
    const refresh = () => {
      if (document.visibilityState === 'visible') load({ quiet: true });
    };
    const intervalId = window.setInterval(refresh, 45000);
    window.addEventListener('focus', refresh);
    document.addEventListener('visibilitychange', refresh);
    return () => {
      window.clearInterval(intervalId);
      window.removeEventListener('focus', refresh);
      document.removeEventListener('visibilitychange', refresh);
    };
  }, [load]);

  const changeFilter = (next) => { setActiveFilter(next); setPage(0); };

  return (
    <div className="rg-notifications-page">
      <section className="rg-notifications-hero">
        <div className="rg-notifications-hero-copy">
          <span className="rg-notifications-eyebrow"><i /> {isBn ? 'আপনার গবেষণা কর্মক্ষেত্র' : 'YOUR RESEARCH WORKSPACE'}</span>
          <h1>{isBn ? 'নোটিফিকেশন' : 'Notifications'}</h1>
          <p>{isBn ? 'গুরুত্বপূর্ণ সিদ্ধান্ত, টিমের আপডেট এবং নতুন বার্তা—সব এক জায়গায়।' : 'Important decisions, team activity and new messages, gathered in one place.'}</p>
          <div className="rg-notification-summary-line">
            <span><b>{unreadCount}</b> {isBn ? 'টি অপঠিত' : 'unread'}</span>
            <span className="rg-notification-summary-divider" />
            <span>{totalElements} {isBn ? 'টি এই তালিকায়' : 'in this view'}</span>
          </div>
        </div>
        <div className="rg-notifications-hero-art" aria-hidden="true">
          <span className="rg-notifications-orbit orbit-one" />
          <span className="rg-notifications-orbit orbit-two" />
          <span className="rg-notifications-art-bell">♢</span>
          <span className="rg-notifications-art-dot dot-one" />
          <span className="rg-notifications-art-dot dot-two" />
          <span className="rg-notifications-art-dot dot-three" />
        </div>
      </section>

      <section className="rg-notifications-panel">
        <div className="rg-notifications-toolbar">
          <div className="rg-notifications-tabs" role="tablist" aria-label={isBn ? 'নোটিফিকেশন ফিল্টার' : 'Notification filters'}>
            <button type="button" role="tab" aria-selected={activeFilter === 'all'} className={activeFilter === 'all' ? 'active' : ''} onClick={() => changeFilter('all')}>
              {isBn ? 'সব' : 'All'} <span>{activeFilter === 'all' ? totalElements : ''}</span>
            </button>
            <button type="button" role="tab" aria-selected={activeFilter === 'unread'} className={activeFilter === 'unread' ? 'active' : ''} onClick={() => changeFilter('unread')}>
              {isBn ? 'অপঠিত' : 'Unread'} <span>{unreadCount || ''}</span>
            </button>
          </div>
          <div className="rg-notifications-toolbar-actions">
            <button type="button" className="rg-notification-text-action" onClick={() => { setReloadKey((key) => key + 1); }} disabled={refreshing || loading}>
              <span className={refreshing ? 'is-spinning' : ''} aria-hidden="true">↻</span> {isBn ? 'রিফ্রেশ' : 'Refresh'}
            </button>
            <button type="button" className="rg-notification-mark-all" onClick={markAllRead} disabled={unreadCount === 0 || markingAll}>
              <span aria-hidden="true">✓</span> {markingAll ? (isBn ? 'আপডেট হচ্ছে…' : 'Updating…') : (isBn ? 'সব পড়া হয়েছে' : 'Mark all read')}
            </button>
          </div>
        </div>

        {error && <div className="rg-notification-error" role="alert"><span>!</span><div><b>{isBn ? 'কিছু একটা সমস্যা হয়েছে' : 'Something went wrong'}</b><small>{error}</small></div><button type="button" onClick={() => setReloadKey((key) => key + 1)}>{isBn ? 'আবার চেষ্টা করুন' : 'Try again'}</button></div>}

        {loading ? (
          <div className="rg-notification-loading" role="status" aria-live="polite">
            {[0, 1, 2, 3].map((item) => <div className="rg-notification-skeleton" key={item}><i /><span><b /><small /><small /></span></div>)}
          </div>
        ) : items.length ? (
          <>
            <div className="rg-notification-list">
              {items.map((item) => <NotificationRow
                key={item.id}
                item={item}
                language={language}
                onOpen={openNotification}
                onMarkRead={markRead}
                busy={busyIds.has(item.id)}
              />)}
            </div>
            <div className="rg-notification-pagination">
              <span>{pageLabel}</span>
              <div>
                <button type="button" onClick={() => setPage((current) => Math.max(0, current - 1))} disabled={page === 0 || loading}>{isBn ? 'আগের' : 'Previous'}</button>
                <span>{isBn ? `${page + 1} / ${Math.max(1, totalPages)}` : `${page + 1} / ${Math.max(1, totalPages)}`}</span>
                <button type="button" onClick={() => setPage((current) => current + 1)} disabled={loading || page + 1 >= totalPages}>{isBn ? 'পরের' : 'Next'}</button>
              </div>
            </div>
          </>
        ) : (
          <div className="rg-notification-empty">
            <div className="rg-notification-empty-icon"><span>✓</span></div>
            <h2>{activeFilter === 'unread' ? (isBn ? 'সব নোটিফিকেশন দেখা হয়েছে' : 'You are all caught up') : (isBn ? 'এখনো কোনো নোটিফিকেশন নেই' : 'Nothing to see just yet')}</h2>
            <p>{activeFilter === 'unread'
              ? (isBn ? 'নতুন আবেদন, সিদ্ধান্ত বা টিমের update এলে এখানে দেখাবে।' : 'New applications, decisions and team updates will appear here.')
              : (isBn ? 'আপনার গবেষণা কার্যক্রমে নতুন কিছু ঘটলে আমরা এখানে জানাব।' : 'When something happens in your research workspace, you will find it here.')}</p>
            {activeFilter === 'unread' && <button type="button" onClick={() => changeFilter('all')}>{isBn ? 'সব নোটিফিকেশন দেখুন' : 'View all notifications'}</button>}
          </div>
        )}
      </section>
      <p className="rg-notification-privacy-note"><span aria-hidden="true">⌑</span>{isBn ? 'আপনার নোটিফিকেশন ব্যক্তিগত। শুধু আপনার অ্যাকাউন্টই এগুলো দেখতে এবং পড়া হিসেবে চিহ্নিত করতে পারে।' : 'Your notifications are private. Only your account can view or mark them as read.'}</p>
    </div>
  );
}
