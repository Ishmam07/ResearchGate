/**
 * Compare the newest inbox notification with a per-user observation marker.
 * A first fetch establishes a baseline (including an empty inbox); only a later
 * notification produces a prompt. This also detects notices created while logged out.
 */
export function getNotificationArrivalDecision(
  latestNotification, previousMarker, now = new Date().toISOString(), hasUnreadNotifications = false,
) {
  const hasLatest = Boolean(latestNotification?.id && latestNotification?.createdAt);

  if (!previousMarker?.createdAt) {
    return {
      // On the first login after this feature is introduced, surface existing
      // unread activity once; old read history should not trigger a prompt.
      notification: hasUnreadNotifications && hasLatest ? latestNotification : null,
      marker: hasLatest
        ? { id: latestNotification.id, createdAt: latestNotification.createdAt }
        : { id: null, createdAt: now },
    };
  }

  if (!hasLatest) return { notification: null, marker: previousMarker };

  const latestTime = Date.parse(latestNotification.createdAt);
  const previousTime = Date.parse(previousMarker.createdAt);
  if (!Number.isFinite(latestTime) || !Number.isFinite(previousTime)) {
    return { notification: null, marker: previousMarker };
  }

  const isDifferent = latestNotification.id !== previousMarker.id;
  // A null id is the watermark for an empty inbox, so a notification created
  // in the same timestamp tick must still be treated as a new arrival.
  const isNewer = latestTime > previousTime || (latestTime === previousTime && isDifferent);
  if (!isDifferent || !isNewer) {
    return { notification: null, marker: previousMarker };
  }

  return {
    notification: latestNotification,
    marker: { id: latestNotification.id, createdAt: latestNotification.createdAt },
  };
}
