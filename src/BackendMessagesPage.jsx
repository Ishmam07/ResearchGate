import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { researchGateApi as api } from './api.js';
import './backend-messages.css';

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

export default function BackendMessagesPage({
  language = 'en',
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
  const [draft, setDraft] = useState('');
  const [loadingConversations, setLoadingConversations] = useState(true);
  const [loadingMessages, setLoadingMessages] = useState(false);
  const [loadingOlder, setLoadingOlder] = useState(false);
  const [sending, setSending] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const selectedConversation = useMemo(
    () => conversations.find((conversation) => conversation.id === selectedId) || null,
    [conversations, selectedId],
  );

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
    if (!selectedId) {
      setMessages([]);
      setHasOlderMessages(false);
      return undefined;
    }
    let active = true;
    setLoadingMessages(true);
    setError('');
    setNotice('');

    const loadLatestMessages = async () => {
      const firstPage = await api.getConversationMessages(selectedId, { page: 0, size: MESSAGE_PAGE_SIZE });
      const lastPage = Math.max(0, Number(firstPage?.totalPages || 1) - 1);
      const latestPage = lastPage === 0
        ? firstPage
        : await api.getConversationMessages(selectedId, { page: lastPage, size: MESSAGE_PAGE_SIZE });
      if (!active) return;
      setMessages(Array.isArray(latestPage?.content) ? latestPage.content : []);
      setMessagePage(Number.isInteger(latestPage?.page) ? latestPage.page : lastPage);
      setHasOlderMessages(lastPage > 0);
      try {
        await api.markConversationRead(selectedId);
        if (active) {
          await loadConversations();
        }
      } catch (readError) {
        if (active) setNotice(readError?.message || (bn ? 'পড়া হয়েছে হিসেবে চিহ্নিত করা যায়নি।' : 'Could not update the read state.'));
      }
    };

    loadLatestMessages()
      .catch((requestError) => {
        if (active) setError(requestError?.message || (bn ? 'বার্তা লোড করা যায়নি।' : 'Could not load messages.'));
      })
      .finally(() => {
        if (active) setLoadingMessages(false);
      });

    return () => { active = false; };
  }, [selectedId, loadConversations, bn]);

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
    if (!selectedId || !content || content.length > 5000 || sending) return;
    setSending(true);
    setError('');
    setNotice('');
    try {
      const saved = await api.sendConversationMessage(selectedId, content);
      setMessages((current) => [...current, saved]);
      setDraft('');
      await loadConversations();
    } catch (requestError) {
      setError(requestError?.message || (bn ? 'বার্তা পাঠানো যায়নি।' : 'Could not send this message.'));
    } finally {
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
        <button type="button" className="rgm-refresh" onClick={() => loadConversations(selectedConversation)} disabled={loadingConversations}>
          {loadingConversations ? (bn ? 'লোড হচ্ছে…' : 'Loading…') : (bn ? 'Refresh' : 'Refresh')}
        </button>
      </header>

      {error && <div className="rgm-alert rgm-alert-error" role="alert">{error}</div>}
      {notice && <div className="rgm-alert" role="status">{notice}</div>}

      <div className="rgm-layout">
        <aside className="rgm-conversation-panel">
          <div className="rgm-panel-heading">
            <div><strong>{bn ? 'কথোপকথন' : 'Conversations'}</strong><small>{conversations.length} {bn ? 'টি দেখানো হচ্ছে' : 'shown'}</small></div>
            <span className="rgm-count">{conversations.reduce((sum, item) => sum + Number(item.unreadCount || 0), 0)}</span>
          </div>

          {loadingConversations && !conversations.length ? (
            <div className="rgm-conversation-skeleton" aria-busy="true"><i/><i/><i/></div>
          ) : conversations.length ? (
            <div className="rgm-conversation-list">
              {conversations.map((conversation) => (
                <button
                  type="button"
                  key={conversation.id}
                  className={`rgm-conversation ${conversation.id === selectedId ? 'is-active' : ''}`}
                  onClick={() => setSelectedId(conversation.id)}
                  aria-current={conversation.id === selectedId ? 'true' : undefined}
                >
                  <span className="rgm-avatar">{initials(conversation.otherParticipantUsername)}</span>
                  <span className="rgm-conversation-copy">
                    <strong>@{conversation.otherParticipantUsername}</strong>
                    <small>{conversation.projectTitle || conversation.opportunityTitle || (bn ? 'Project conversation' : 'Project conversation')}</small>
                    <span>{conversation.lastMessagePreview || (bn ? 'এখনো কোনো বার্তা নেই' : 'No messages yet')}</span>
                  </span>
                  <span className="rgm-conversation-meta">
                    <small>{formatTime(conversation.lastMessageAt || conversation.createdAt, language)}</small>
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
              <span className="rgm-avatar rgm-avatar-large">{initials(selectedConversation.otherParticipantUsername)}</span>
              <div><strong>@{selectedConversation.otherParticipantUsername}</strong><small>{selectedConversation.projectTitle || selectedConversation.opportunityTitle || (bn ? 'Project conversation' : 'Project conversation')}</small></div>
              <span className="rgm-private-label">{bn ? 'ব্যক্তিগত' : 'Private'}</span>
            </header>

            <div className="rgm-message-list" aria-live="polite">
              {hasOlderMessages && <button type="button" className="rgm-load-older" onClick={loadOlderMessages} disabled={loadingOlder}>
                {loadingOlder ? (bn ? 'লোড হচ্ছে…' : 'Loading…') : (bn ? 'আগের বার্তা দেখুন' : 'Load earlier messages')}
              </button>}
              {loadingMessages && !messages.length ? <div className="rgm-message-skeleton" aria-busy="true"><i/><i/><i/></div> : messages.length ? messages.map((message) => (
                <article className={`rgm-message-row ${message.ownMessage ? 'is-own' : ''}`} key={message.id}>
                  {!message.ownMessage && <span className="rgm-message-avatar">{initials(selectedConversation.otherParticipantUsername)}</span>}
                  <div className="rgm-message-bubble">
                    <p>{message.content}</p>
                    <small>{formatTime(message.createdAt, language)}{message.ownMessage && message.readAt ? ` · ${bn ? 'পড়া হয়েছে' : 'Read'}` : ''}</small>
                  </div>
                </article>
              )) : !loadingMessages ? <div className="rgm-thread-empty">{bn ? 'কথোপকথন শুরু করতে প্রথম বার্তাটি পাঠান।' : 'Send the first message to start this conversation.'}</div> : null}
            </div>

            <form className="rgm-composer" onSubmit={(event) => { event.preventDefault(); sendMessage(); }}>
              <textarea
                value={draft}
                onChange={(event) => setDraft(event.target.value)}
                maxLength={5000}
                rows={2}
                placeholder={bn ? 'আপনার বার্তা লিখুন…' : 'Write a message…'}
                aria-label={bn ? 'বার্তার লেখা' : 'Message content'}
                onKeyDown={(event) => {
                  if (event.key === 'Enter' && !event.shiftKey) {
                    event.preventDefault();
                    sendMessage();
                  }
                }}
              />
              <div className="rgm-composer-footer">
                <small>{draft.length}/5000 · {bn ? 'Enter পাঠাবে, Shift+Enter নতুন লাইন' : 'Enter to send · Shift+Enter for a new line'}</small>
                <button type="submit" disabled={!draft.trim() || draft.trim().length > 5000 || sending}>
                  {sending ? (bn ? 'পাঠানো হচ্ছে…' : 'Sending…') : (bn ? 'পাঠান' : 'Send')}
                </button>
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
