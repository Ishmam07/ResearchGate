import React, { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import { researchGateApi as api } from './api.js';
import { getRealtimeMessagingStatus, sendRealtimeCommand, syncRealtimeMessagingPresence } from './realtime-messaging.js';
import './messages.css';

const CONVERSATION_PAGE_SIZE = 20;
const MESSAGE_PAGE_SIZE = 50;

const formatTime = (value, language) => {
  if (!value) return '';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '';
  return new Intl.DateTimeFormat(language === 'bn' ? 'bn-BD' : 'en-GB', {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(date);
};

const initials = (value) => String(value || 'RG')
  .split(/[^\p{L}\p{N}]+/u)
  .filter(Boolean)
  .slice(0, 2)
  .map((part) => part[0]?.toUpperCase())
  .join('') || 'RG';

const dayKey = (value) => {
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? '' : date.toDateString();
};

const formatDay = (value, language) => {
  const bn = language === 'bn';
  const yesterday = new Date();
  yesterday.setDate(yesterday.getDate() - 1);
  if (dayKey(value) === new Date().toDateString()) return bn ? 'আজ' : 'Today';
  if (dayKey(value) === yesterday.toDateString()) return bn ? 'গতকাল' : 'Yesterday';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '';
  return new Intl.DateTimeFormat(bn ? 'bn-BD' : 'en-GB', { day: 'numeric', month: 'short', year: 'numeric' }).format(date);
};

const formatClock = (value, language) => {
  const date = new Date(value);
  if (!value || Number.isNaN(date.getTime())) return '';
  return new Intl.DateTimeFormat(language === 'bn' ? 'bn-BD' : 'en-GB', { hour: '2-digit', minute: '2-digit' }).format(date);
};

const formatListTime = (value, language) => {
  if (!value) return '';
  return dayKey(value) === new Date().toDateString() ? formatClock(value, language) : formatDay(value, language);
};

const avatarTone = (value) => [...String(value || '')].reduce((sum, char) => sum + char.charCodeAt(0), 0) % 4;

const isNarrowScreen = () => window.matchMedia?.('(max-width: 650px)').matches;

async function fetchLatestConversationHistory(conversationId) {
  const firstPage = await api.getConversationMessages(conversationId, { page: 0, size: MESSAGE_PAGE_SIZE });
  const lastPage = Math.max(0, Number(firstPage?.totalPages || 1) - 1);
  const latestPage = lastPage === 0
    ? firstPage
    : await api.getConversationMessages(conversationId, { page: lastPage, size: MESSAGE_PAGE_SIZE });
  return { page: Number.isInteger(latestPage?.page) ? latestPage.page : lastPage,
    totalPages: Number(latestPage?.totalPages || 1),
    content: Array.isArray(latestPage?.content) ? latestPage.content : [] };
}

export default function MessagesPage({
  language = 'en',
  currentUserId = null,
  initialConversation = null,
  onNavigate,
}) {
  const bn = language === 'bn';
  const [conversations, setConversations] = useState([]);
  const [conversationPage, setConversationPage] = useState(0);
  const [conversationTotalPages, setConversationTotalPages] = useState(0);
  const [selectedId, setSelectedId] = useState('');
  const [messages, setMessages] = useState([]);
  const [messagePage, setMessagePage] = useState(0);
  const [hasOlderMessages, setHasOlderMessages] = useState(false);
  const [draftsByConversation, setDraftsByConversation] = useState({});
  const [loadingConversations, setLoadingConversations] = useState(true);
  const [loadingMessages, setLoadingMessages] = useState(false);
  const [loadingOlder, setLoadingOlder] = useState(false);
  const [sending, setSending] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [realtimeStatus, setRealtimeStatus] = useState(() => getRealtimeMessagingStatus());
  const [typingUsername, setTypingUsername] = useState('');
  const [presenceByUsername, setPresenceByUsername] = useState({});
  const typingDisplayTimeoutRef = useRef(null);
  const typingSendTimeoutRef = useRef(null);
  const lastTypingSentAtRef = useRef(0);
  const pendingMessageRef = useRef(null);
  const conversationsRef = useRef(conversations);
  const [search, setSearch] = useState('');
  const [unreadOnly, setUnreadOnly] = useState(false);
  const [showList, setShowList] = useState(false);
  const [showJump, setShowJump] = useState(false);
  const showListRef = useRef(false);
  const listRef = useRef(null);
  const textareaRef = useRef(null);
  const nearBottomRef = useRef(true);
  const scrollSnapshotRef = useRef({ firstId: null, lastId: null, height: 0 });

  useEffect(() => {
    conversationsRef.current = conversations;
  }, [conversations]);

  const selectedConversation = useMemo(
    () => conversations.find((conversation) => conversation.id === selectedId) || null,
    [conversations, selectedId],
  );
  const draft = draftsByConversation[selectedId] || '';
  const setDraft = useCallback((nextValue) => {
    if (!selectedId) return;
    setDraftsByConversation((current) => {
      const currentValue = current[selectedId] || '';
      const resolvedValue = typeof nextValue === 'function' ? nextValue(currentValue) : nextValue;
      if (resolvedValue === currentValue) return current;
      return { ...current, [selectedId]: resolvedValue };
    });
  }, [selectedId]);

  const unreadTotal = conversations.reduce((sum, item) => sum + Number(item.unreadCount || 0), 0);
  const visibleConversations = useMemo(() => {
    const needle = search.trim().toLowerCase();
    return conversations.filter((item) => (!unreadOnly || Number(item.unreadCount) > 0)
      && (!needle || [item.otherParticipantUsername, item.projectTitle, item.opportunityTitle]
        .some((field) => String(field || '').toLowerCase().includes(needle))));
  }, [conversations, search, unreadOnly]);

  const scrollToLatest = useCallback((behavior = 'auto') => {
    const node = listRef.current;
    if (!node) return;
    node.scrollTo({ top: node.scrollHeight, behavior });
    nearBottomRef.current = true;
    setShowJump(false);
  }, []);

  useEffect(() => {
    nearBottomRef.current = true;
    setShowJump(false);
  }, [selectedId]);

  useLayoutEffect(() => {
    const node = listRef.current;
    if (!node) return;
    const previous = scrollSnapshotRef.current;
    const firstId = messages[0]?.id || null;
    const last = messages[messages.length - 1];
    const lastId = last?.id || null;
    if (lastId !== previous.lastId) {
      if (nearBottomRef.current || last?.ownMessage) scrollToLatest();
      else setShowJump(true);
    } else if (firstId !== previous.firstId) {
      node.scrollTop += node.scrollHeight - previous.height;
    }
    scrollSnapshotRef.current = { firstId, lastId, height: node.scrollHeight };
  }, [messages, scrollToLatest]);

  const handleScroll = () => {
    const node = listRef.current;
    if (!node) return;
    nearBottomRef.current = node.scrollHeight - node.scrollTop - node.clientHeight < 90;
    setShowJump(!nearBottomRef.current);
  };

  useLayoutEffect(() => {
    const node = textareaRef.current;
    if (!node) return;
    node.style.height = 'auto';
    node.style.height = `${Math.min(node.scrollHeight + 2, 130)}px`;
    if (nearBottomRef.current && listRef.current) listRef.current.scrollTop = listRef.current.scrollHeight;
  }, [draft, selectedId]);

  const openConversation = (id) => {
    setSelectedId(id);
    showListRef.current = false;
    setShowList(false);
    if (id === selectedId) sendRealtimeCommand(id, 'read', {});
    window.requestAnimationFrame(() => scrollToLatest());
  };

  const backToList = () => {
    showListRef.current = true;
    setShowList(true);
  };

  const loadConversations = useCallback(async (preferredConversation = null) => {
    const result = await api.getMessageConversations({ page: 0, size: CONVERSATION_PAGE_SIZE });
    const items = Array.isArray(result?.content) ? result.content : [];
    if (preferredConversation?.id && !items.some((item) => item.id === preferredConversation.id)) {
      items.unshift(preferredConversation);
    }
    setConversations(items);
    setConversationPage(Number.isInteger(result?.page) ? result.page : 0);
    setConversationTotalPages(Number(result?.totalPages || 0));
    setSelectedId((current) => preferredConversation?.id || current || items[0]?.id || '');
    return items;
  }, []);

  const loadLatestMessages = useCallback(async (conversationId) => {
    if (!conversationId) return;
    const latest = await fetchLatestConversationHistory(conversationId);
    setMessages(latest.content);
    setMessagePage(latest.page);
    setHasOlderMessages(latest.page > 0);
    return latest.content;
  }, []);

  useEffect(() => {
    let active = true;
    setLoadingConversations(true);
    setError('');
    api.getMessageConversations({ page: 0, size: CONVERSATION_PAGE_SIZE })
      .then((result) => {
        if (!active) return;
        const items = Array.isArray(result?.content) ? result.content : [];
        if (initialConversation?.id && !items.some((item) => item.id === initialConversation.id)) {
          items.unshift(initialConversation);
        }
        setConversations(items);
        setConversationPage(Number.isInteger(result?.page) ? result.page : 0);
        setConversationTotalPages(Number(result?.totalPages || 0));
        setSelectedId((current) => initialConversation?.id || current || items[0]?.id || '');
      })
      .catch((requestError) => {
        if (active) setError(requestError?.message || (bn ? 'কথোপকথন লোড করা যায়নি।' : 'Could not load conversations.'));
      })
      .finally(() => {
        if (active) setLoadingConversations(false);
      });
    return () => { active = false; };
  }, [initialConversation?.id, bn]);

  useEffect(() => {
    setTypingUsername('');
    if (typingDisplayTimeoutRef.current) window.clearTimeout(typingDisplayTimeoutRef.current);
    if (!selectedId) {
      setMessages([]);
      setHasOlderMessages(false);
      return undefined;
    }
    let active = true;
    setLoadingMessages(true);
    setError('');
    setNotice('');

    const loadSelectedConversation = async () => {
      await loadLatestMessages(selectedId);
      if (!active) return;
      try {
        // The app-wide socket's connected handler marks this thread read.
        // Avoid issuing a duplicate read command during initial history loading.
        if (active) await loadConversations();
      } catch (readError) {
        if (active) setNotice(readError?.message || (bn ? 'পড়া হয়েছে হিসেবে চিহ্নিত করা যায়নি।' : 'Could not update the read state.'));
      }
    };

    loadSelectedConversation()
      .catch((requestError) => {
        if (active) setError(requestError?.message || (bn ? 'বার্তা লোড করা যায়নি।' : 'Could not load messages.'));
      })
      .finally(() => {
        if (active) setLoadingMessages(false);
      });

    return () => { active = false; };
  }, [selectedId, loadConversations, loadLatestMessages, bn]);

  useEffect(() => {
    const updateConversationFromMessage = (event) => {
      const item = event.detail;
      const message = item?.message;
      if (!item?.conversationId || !message?.id) return;
      const isActiveConversation = item.conversationId === selectedId;
      const isThreadVisible = isActiveConversation && !(showListRef.current && isNarrowScreen());
      const pending = pendingMessageRef.current;
      if (message.ownMessage && item.clientMessageId && pending?.clientMessageId === item.clientMessageId) {
        pendingMessageRef.current = null;
        setSending(false);
        setDraftsByConversation((current) => {
          if ((current[pending.conversationId] || '') !== pending.content) return current;
          return { ...current, [pending.conversationId]: '' };
        });
      }
      if (!conversationsRef.current.some((conversation) => conversation.id === item.conversationId)) {
        loadConversations().catch(() => {});
      }
      setConversations((current) => {
        const existing = current.find((conversation) => conversation.id === item.conversationId);
        if (!existing) return current;
        const updated = {
          ...existing,
          lastMessagePreview: item.lastMessagePreview || message.content,
          lastMessageAt: item.lastMessageAt || message.createdAt,
          unreadCount: isThreadVisible && !message.ownMessage ? 0 : Number(item.unreadCount || 0),
        };
        return [updated, ...current.filter((conversation) => conversation.id !== item.conversationId)];
      });
      if (isActiveConversation) {
        setMessages((current) => current.some((entry) => entry.id === message.id)
          ? current : [...current, message]);
        if (!message.ownMessage && isThreadVisible) {
          sendRealtimeCommand(item.conversationId, 'read', {});
          window.setTimeout(() => loadConversations().catch(() => {}), 250);
        }
      } else {
        loadConversations().catch(() => {});
      }
    };
    const updateTyping = (event) => {
      const item = event.detail;
      if (item?.conversationId !== selectedId) return;
      setTypingUsername(item.typing ? item.username : '');
      if (typingDisplayTimeoutRef.current) window.clearTimeout(typingDisplayTimeoutRef.current);
      if (item.typing) {
        typingDisplayTimeoutRef.current = window.setTimeout(() => setTypingUsername(''), 2600);
      }
    };
    const updateReadReceipt = (event) => {
      const item = event.detail;
      if (!item?.conversationId) return;
      if (item.readerUserId === currentUserId) {
        setConversations((current) => current.map((conversation) =>
          conversation.id === item.conversationId ? { ...conversation, unreadCount: 0 } : conversation));
        return;
      }
      if (item.conversationId === selectedId) {
        setMessages((current) => current.map((message) =>
          message.ownMessage && !message.readAt ? { ...message, readAt: item.readAt } : message));
      }
    };
    const updatePresence = (event) => {
      const item = event.detail;
      if (item?.username) setPresenceByUsername((current) => ({ ...current, [item.username]: Boolean(item.online) }));
    };
    const updateStatus = (event) => {
      const nextStatus = event.detail?.status || 'disconnected';
      setRealtimeStatus(nextStatus);
      if (nextStatus !== 'connected' && pendingMessageRef.current) {
        setSending(false);
        setNotice(bn
          ? 'সংযোগ ফিরলে বার্তাটি সংরক্ষিত হয়েছে কি না যাচাই করা হবে। খসড়াটি এখনো সুরক্ষিত আছে।'
          : 'Connection interrupted. The message will be checked against saved history after reconnect; your draft is preserved.');
      }
    };
    const handleError = (event) => {
      const message = event.detail?.message;
      if (message) setError(message);
      pendingMessageRef.current = null;
      setSending(false);
    };
    const syncAfterReconnect = () => {
      loadConversations().catch(() => {});
      // The app-wide STOMP client already synchronizes presence after every CONNECT.
      const pendingAtReconnect = pendingMessageRef.current;
      if (pendingAtReconnect && pendingAtReconnect.conversationId !== selectedId) {
        fetchLatestConversationHistory(pendingAtReconnect.conversationId)
          .then(({ content }) => {
            if (pendingMessageRef.current?.clientMessageId !== pendingAtReconnect.clientMessageId) return;
            const wasPersisted = content.some((message) => message.ownMessage
              && message.content === pendingAtReconnect.content
              && new Date(message.createdAt).getTime() >= pendingAtReconnect.sentAt - 5000);
            pendingMessageRef.current = null;
            setSending(false);
            if (wasPersisted) {
              setDraftsByConversation((current) => {
                if ((current[pendingAtReconnect.conversationId] || '') !== pendingAtReconnect.content) return current;
                return { ...current, [pendingAtReconnect.conversationId]: '' };
              });
            } else {
              setNotice(bn
                ? 'সংযোগ বিচ্ছিন্ন হওয়ার আগে বার্তাটি নিশ্চিত হয়নি। খসড়াটি রাখা হয়েছে—সেই conversation-এ ফিরে আবার পাঠান।'
                : 'The message was not confirmed before the connection dropped. Its draft is preserved in that conversation.');
            }
          })
          .catch(() => {
            if (pendingMessageRef.current?.clientMessageId === pendingAtReconnect.clientMessageId) {
              pendingMessageRef.current = null;
              setSending(false);
              setNotice(bn
                ? 'পুনঃসংযোগের পর বার্তা যাচাই করা যায়নি। খসড়াটি সংরক্ষিত আছে।'
                : 'The pending message could not be verified after reconnect. Its draft is preserved.');
            }
          });
      }
      if (selectedId) {
        loadLatestMessages(selectedId)
          .then((history) => {
            const pending = pendingMessageRef.current;
            if (pending?.conversationId === selectedId) {
              const wasPersisted = history.some((message) =>
                message.ownMessage && message.content === pending.content
                && new Date(message.createdAt).getTime() >= pending.sentAt - 5000);
              pendingMessageRef.current = null;
              setSending(false);
              if (wasPersisted) {
                setDraft((current) => current === pending.content ? '' : current);
              } else {
                setNotice(bn
                  ? 'সংযোগ বিচ্ছিন্ন হওয়ার আগে বার্তাটি নিশ্চিত হয়নি। খসড়াটি রাখা হয়েছে—আবার পাঠাতে পারেন।'
                  : 'The message was not confirmed before the connection dropped. Your draft is preserved; send it again when ready.');
              }
            }
            sendRealtimeCommand(selectedId, 'read', {});
          })
          .catch((requestError) => setError(requestError?.message || (bn ? 'পুনঃসংযোগের পর বার্তা sync করা যায়নি।' : 'Could not sync messages after reconnect.')));
      }
    };
    window.addEventListener('rg:messaging-message', updateConversationFromMessage);
    window.addEventListener('rg:messaging-typing', updateTyping);
    window.addEventListener('rg:messaging-read', updateReadReceipt);
    window.addEventListener('rg:messaging-presence', updatePresence);
    window.addEventListener('rg:messaging-status', updateStatus);
    window.addEventListener('rg:messaging-error', handleError);
    window.addEventListener('rg:messaging-connected', syncAfterReconnect);
    const currentRealtimeStatus = getRealtimeMessagingStatus();
    setRealtimeStatus(currentRealtimeStatus);
    if (currentRealtimeStatus === 'connected') {
      syncRealtimeMessagingPresence();
      // The app-wide socket may have connected before this page mounted.
      // Ensure opening a thread still publishes its read state immediately.
      if (selectedId) sendRealtimeCommand(selectedId, 'read', {});
    }
    return () => {
      window.removeEventListener('rg:messaging-message', updateConversationFromMessage);
      window.removeEventListener('rg:messaging-typing', updateTyping);
      window.removeEventListener('rg:messaging-read', updateReadReceipt);
      window.removeEventListener('rg:messaging-presence', updatePresence);
      window.removeEventListener('rg:messaging-status', updateStatus);
      window.removeEventListener('rg:messaging-error', handleError);
      window.removeEventListener('rg:messaging-connected', syncAfterReconnect);
      if (typingDisplayTimeoutRef.current) window.clearTimeout(typingDisplayTimeoutRef.current);
      if (typingSendTimeoutRef.current) {
        window.clearTimeout(typingSendTimeoutRef.current);
        if (selectedId) sendRealtimeCommand(selectedId, 'typing', { typing: false });
      }
      lastTypingSentAtRef.current = 0;
    };
  }, [selectedId, currentUserId, loadConversations, loadLatestMessages, setDraft, bn]);

  const handleDraftChange = (value) => {
    setDraft(value);
    if (!selectedId) return;
    const now = Date.now();
    if (now - lastTypingSentAtRef.current > 900) {
      sendRealtimeCommand(selectedId, 'typing', { typing: true });
      lastTypingSentAtRef.current = now;
    }
    if (typingSendTimeoutRef.current) window.clearTimeout(typingSendTimeoutRef.current);
    typingSendTimeoutRef.current = window.setTimeout(() => {
      sendRealtimeCommand(selectedId, 'typing', { typing: false });
      lastTypingSentAtRef.current = 0;
    }, 1200);
  };

  const loadOlderMessages = async () => {
    if (!selectedId || !hasOlderMessages || loadingOlder) return;
    const targetPage = Math.max(0, messagePage - 1);
    setLoadingOlder(true);
    setError('');
    try {
      const result = await api.getConversationMessages(selectedId, {
        page: targetPage,
        size: MESSAGE_PAGE_SIZE,
      });
      setMessages((current) => [...(result?.content || []), ...current]);
      setMessagePage(targetPage);
      setHasOlderMessages(targetPage > 0);
    } catch (requestError) {
      setError(requestError?.message || (bn ? 'পুরোনো বার্তা লোড করা যায়নি।' : 'Could not load earlier messages.'));
    } finally {
      setLoadingOlder(false);
    }
  };

  const sendMessage = async () => {
    const content = draft.trim();
    if (!selectedId || !content || content.length > 5000 || sending || pendingMessageRef.current) return;
    setSending(true);
    setError('');
    setNotice('');
    const clientMessageId = window.crypto?.randomUUID?.()
      || 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (token) => {
        const random = Math.floor(Math.random() * 16);
        return (token === 'x' ? random : (random & 0x3) | 0x8).toString(16);
      });
    pendingMessageRef.current = { clientMessageId, conversationId: selectedId, content, sentAt: Date.now() };
    try {
      const accepted = sendRealtimeCommand(selectedId, 'send', { clientMessageId, content });
      if (!accepted) {
        pendingMessageRef.current = null;
        throw new Error(bn
          ? 'Real-time connection পুনঃসংযোগ হচ্ছে। সংযোগ ফিরে এলে আবার পাঠান।'
          : 'The real-time connection is reconnecting. Send again when it is connected.');
      }
      sendRealtimeCommand(selectedId, 'typing', { typing: false });
      if (typingSendTimeoutRef.current) window.clearTimeout(typingSendTimeoutRef.current);
      lastTypingSentAtRef.current = 0;
      // Keep the draft until the server broadcasts the persisted message acknowledgement.
    } catch (requestError) {
      pendingMessageRef.current = null;
      setError(requestError?.message || (bn ? 'বার্তা পাঠানো যায়নি।' : 'Could not send this message.'));
      setSending(false);
    }
  };

  return (
    <section className="rgm-page">
      <header className="rgm-heading">
        <div>
          <span className="rgm-eyebrow">PRIVATE COLLABORATION</span>
          <h1>{bn ? 'বার্তা' : 'Messages'}</h1>
          <p>{bn ? 'গৃহীত Project invitation বা accepted Opportunity collaboration-এর সদস্যদের সঙ্গে ব্যক্তিগতভাবে কথা বলুন।' : 'Private conversations with active Project teammates and accepted Opportunity collaborators.'}</p>
        </div>
        <div className="rgm-heading-actions">
          <span className={`rgm-realtime-status is-${realtimeStatus}`} role="status">
            <i/> {realtimeStatus === 'connected' ? (bn ? 'লাইভ সংযুক্ত' : 'Live') : realtimeStatus === 'reconnecting' ? (bn ? 'পুনঃসংযোগ হচ্ছে' : 'Reconnecting') : (bn ? 'সংযোগ হচ্ছে' : 'Connecting')}
          </span>
          <button type="button" className="rgm-refresh" onClick={() => loadConversations(selectedConversation)} disabled={loadingConversations}>
            {loadingConversations ? (bn ? 'লোড হচ্ছে…' : 'Loading…') : (bn ? 'Refresh' : 'Refresh')}
          </button>
        </div>
      </header>

      {error && <div className="rgm-alert rgm-alert-error" role="alert">{error}</div>}
      {notice && <div className="rgm-alert" role="status">{notice}</div>}

      <div className={`rgm-layout ${showList ? 'show-list' : ''}`}>
        <aside className="rgm-conversation-panel">
          <div className="rgm-panel-heading">
            <label className="rgm-search">
              <svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/></svg>
              <input type="search" value={search} onChange={(event) => setSearch(event.target.value)}
                placeholder={bn ? 'নাম বা project খুঁজুন' : 'Search people or projects'}
                aria-label={bn ? 'কথোপকথন খুঁজুন' : 'Search conversations'}/>
            </label>
            <div className="rgm-filters">
              <button type="button" aria-pressed={!unreadOnly} onClick={() => setUnreadOnly(false)}>{bn ? 'সব' : 'All'}</button>
              <button type="button" aria-pressed={unreadOnly} onClick={() => setUnreadOnly(true)}>
                {bn ? 'অপঠিত' : 'Unread'}{unreadTotal > 0 && <span className="rgm-count">{unreadTotal}</span>}
              </button>
            </div>
          </div>

          {loadingConversations && !conversations.length ? (
            <div className="rgm-conversation-skeleton" aria-busy="true"><i/><i/><i/></div>
          ) : conversations.length ? (
            <div className="rgm-conversation-list">
              {!visibleConversations.length && <p className="rgm-no-match" role="status">{bn ? 'কিছু পাওয়া যায়নি।' : 'No matching conversations.'}</p>}
              {visibleConversations.map((conversation) => (
                <button
                  type="button"
                  key={conversation.id}
                  className={`rgm-conversation ${conversation.id === selectedId ? 'is-active' : ''} ${Number(conversation.unreadCount) > 0 ? 'has-unread' : ''}`}
                  onClick={() => openConversation(conversation.id)}
                  aria-current={conversation.id === selectedId ? 'true' : undefined}
                >
                  <span className={`rgm-avatar tone-${avatarTone(conversation.otherParticipantUsername)} ${presenceByUsername[conversation.otherParticipantUsername] ? 'is-online' : ''}`}>{initials(conversation.otherParticipantUsername)}<i/></span>
                  <span className="rgm-conversation-copy">
                    <strong>@{conversation.otherParticipantUsername}</strong>
                    <small>{conversation.projectTitle || conversation.opportunityTitle || (bn ? 'Project conversation' : 'Project conversation')}</small>
                    <span>{conversation.lastMessagePreview || (bn ? 'এখনো কোনো বার্তা নেই' : 'No messages yet')}</span>
                  </span>
                  <span className="rgm-conversation-meta">
                    <small>{formatListTime(conversation.lastMessageAt || conversation.createdAt, language)}</small>
                    {Number(conversation.unreadCount) > 0 && <b>{conversation.unreadCount}</b>}
                  </span>
                </button>
              ))}
            </div>
          ) : (
            <div className="rgm-empty-list">
              <span className="rgm-empty-icon">✉</span>
              <strong>{bn ? 'কোনো conversation নেই' : 'No conversations yet'}</strong>
              <p>{bn ? 'Project invitation গ্রহণ করার পর Project Team থেকে owner বা member-কে Message করুন। Accepted Opportunity conversation-ও এখানে থাকবে।' : 'Accept a Project invitation, then open Messages from the Project Team panel. Existing accepted Opportunity conversations also appear here.'}</p>
              <button type="button" onClick={() => onNavigate?.('projects')}>{bn ? 'Projects দেখুন' : 'Open projects'}</button>
            </div>
          )}
          {conversationTotalPages > 1 && <div className="rgm-list-footer">{bn ? `পৃষ্ঠা ${conversationPage + 1} / ${conversationTotalPages}` : `Page ${conversationPage + 1} of ${conversationTotalPages}`}</div>}
        </aside>

        <section className="rgm-thread-panel" aria-label={bn ? 'বার্তার thread' : 'Message thread'}>
          {selectedConversation ? <>
            <header className="rgm-thread-header">
              <button type="button" className="rgm-back" onClick={backToList} aria-label={bn ? 'তালিকায় ফিরুন' : 'Back to conversations'}>
                <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m15 18-6-6 6-6"/></svg>
              </button>
              <span className={`rgm-avatar tone-${avatarTone(selectedConversation.otherParticipantUsername)}`}>{initials(selectedConversation.otherParticipantUsername)}</span>
              <div className="rgm-thread-person">
                <strong>@{selectedConversation.otherParticipantUsername}</strong>
                <small>{selectedConversation.projectTitle || selectedConversation.opportunityTitle || (bn ? 'Project conversation' : 'Project conversation')}</small>
                <span className={`rgm-presence-label ${presenceByUsername[selectedConversation.otherParticipantUsername] ? 'is-online' : ''}`}>{presenceByUsername[selectedConversation.otherParticipantUsername] ? (bn ? 'অনলাইন' : 'Online') : (bn ? 'অফলাইন' : 'Offline')}</span>
              </div>
              <span className="rgm-private-label">{bn ? 'ব্যক্তিগত' : 'Private'}</span>
            </header>

            <div className="rgm-message-list" aria-live="polite" ref={listRef} onScroll={handleScroll}>
              {hasOlderMessages && <button type="button" className="rgm-load-older" onClick={loadOlderMessages} disabled={loadingOlder}>
                {loadingOlder ? (bn ? 'লোড হচ্ছে…' : 'Loading…') : (bn ? 'আগের বার্তা দেখুন' : 'Load earlier messages')}
              </button>}
              {loadingMessages && !messages.length ? <div className="rgm-message-skeleton" aria-busy="true"><i/><i/><i/></div> : messages.length ? messages.map((message, index) => {
                const previous = messages[index - 1];
                const next = messages[index + 1];
                const newDay = !previous || dayKey(previous.createdAt) !== dayKey(message.createdAt);
                const joins = (first, second) => first && second && first.ownMessage === second.ownMessage
                  && dayKey(first.createdAt) === dayKey(second.createdAt)
                  && new Date(second.createdAt) - new Date(first.createdAt) < 5 * 60 * 1000;
                const startsGroup = !joins(previous, message);
                const endsGroup = !joins(message, next);
                return (
                  <React.Fragment key={message.id}>
                    {newDay && <div className="rgm-day"><span>{formatDay(message.createdAt, language)}</span></div>}
                    <article className={`rgm-message-row ${message.ownMessage ? 'is-own' : ''} ${startsGroup ? 'starts-group' : ''} ${endsGroup ? 'ends-group' : ''}`}>
                      <div className="rgm-message-bubble" title={formatTime(message.createdAt, language)}>
                        <p>{message.content}</p>
                      </div>
                      {endsGroup && <small className="rgm-message-meta">
                        {formatClock(message.createdAt, language)}{message.ownMessage && message.readAt ? <span className="rgm-read"> ✓✓ {bn ? 'পড়া হয়েছে' : 'Read'}</span> : ''}
                      </small>}
                    </article>
                  </React.Fragment>
                );
              }) : !loadingMessages ? <div className="rgm-thread-empty">{bn ? 'কথোপকথন শুরু করতে প্রথম বার্তাটি পাঠান।' : 'Send the first message to start this conversation.'}</div> : null}
            </div>
            {showJump && <div className="rgm-jump-anchor">
              <button type="button" className="rgm-jump" onClick={() => scrollToLatest('smooth')}>↓ {bn ? 'সর্বশেষ বার্তা' : 'Latest'}</button>
            </div>}
            {typingUsername && <div className="rgm-typing-indicator" role="status" aria-live="polite">
              <span>@{typingUsername} {bn ? 'লিখছেন' : 'is typing'}</span>
              <i/><i/><i/>
            </div>}

            <form className="rgm-composer" onSubmit={(event) => { event.preventDefault(); sendMessage(); }}>
              <div className="rgm-composer-box">
              <textarea
                ref={textareaRef}
                value={draft}
                onChange={(event) => handleDraftChange(event.target.value)}
                maxLength={5000}
                rows={1}
                placeholder={bn ? 'আপনার বার্তা লিখুন…' : 'Write a message…'}
                aria-label={bn ? 'বার্তার লেখা' : 'Message content'}
                onKeyDown={(event) => {
                  if (event.key === 'Enter' && !event.shiftKey) {
                    event.preventDefault();
                    sendMessage();
                  }
                }}
              />
                <button type="submit" className="rgm-send" disabled={!draft.trim() || draft.trim().length > 5000 || sending || Boolean(pendingMessageRef.current)}
                  aria-label={sending || pendingMessageRef.current ? (bn ? 'পাঠানো হচ্ছে' : 'Sending') : (bn ? 'পাঠান' : 'Send')}>
                  {sending || pendingMessageRef.current
                    ? <span className="rgm-spinner" aria-hidden="true"/>
                    : <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 19V5M5.5 11.5 12 5l6.5 6.5"/></svg>}
                </button>
              </div>
              <div className="rgm-composer-footer">
                <small>{bn ? 'Enter পাঠাবে · Shift+Enter নতুন লাইন' : 'Enter to send · Shift+Enter for a new line'}</small>
                {(sending || pendingMessageRef.current) && realtimeStatus !== 'connected' && <small role="status">{bn ? 'সংযোগের অপেক্ষায়…' : 'Waiting for connection…'}</small>}
                {draft.length > 4500 && <small>{draft.length}/5000</small>}
              </div>
            </form>
          </> : (
            <div className="rgm-no-selection">
              <span className="rgm-empty-icon">✉</span>
              <strong>{bn ? 'একটি conversation নির্বাচন করুন' : 'Select a conversation'}</strong>
              <p>{bn ? 'বাম পাশের তালিকা থেকে collaborator নির্বাচন করুন।' : 'Choose a collaborator from the conversation list.'}</p>
            </div>
          )}
        </section>
      </div>
      <p className="rgm-footnote">{bn ? 'Project conversation শুধু owner এবং active member দেখতে পারবেন। Accepted Opportunity conversation-এর access-ও backend নিয়ন্ত্রণ করে।' : 'Project conversations are limited to the owner and active member. The backend also enforces access to legacy accepted-Opportunity conversations.'}</p>
    </section>
  );
}
