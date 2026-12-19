import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import api from '../services/api';
import { formatDateTime } from '../constants/materials';

function getReferenceLink(referenceType, referenceId, userRole) {
  if (!referenceType || !referenceId) return null;
  switch (referenceType) {
    case 'MATERIAL_LISTING':
      return `/listings/${referenceId}`;
    case 'EXCHANGE_REQUEST':
      return '/requests';
    case 'EXCHANGE':
      return userRole === 'VERIFIER' ? '/verifier' : '/exchanges';
    case 'LISTING_FLAG':
      return '/verifier';
    default:
      return null;
  }
}

function NotificationsPage({ onInboxChange, userRole }) {
  const [inbox, setInbox] = useState({ unreadCount: 0, items: [] });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadInbox = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const { data } = await api.get('/notifications');
      setInbox(data);
      if (onInboxChange) onInboxChange(data.unreadCount);
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to load notifications.');
    } finally {
      setLoading(false);
    }
  }, [onInboxChange]);

  useEffect(() => {
    loadInbox();
  }, [loadInbox]);

  const handleMarkRead = async (id) => {
    try {
      const { data } = await api.patch(`/notifications/${id}/read`);
      setInbox((prev) => {
        const nextItems = prev.items.map((n) => (n.id === id ? data : n));
        const nextUnread = nextItems.filter((n) => !n.isRead).length;
        if (onInboxChange) onInboxChange(nextUnread);
        return { unreadCount: nextUnread, items: nextItems };
      });
    } catch {
      // ignore transient errors
    }
  };

  const handleMarkAllRead = async () => {
    try {
      await api.patch('/notifications/read-all');
      setInbox((prev) => ({
        unreadCount: 0,
        items: prev.items.map((n) => ({ ...n, isRead: true })),
      }));
      if (onInboxChange) onInboxChange(0);
    } catch {
      // ignore transient errors
    }
  };

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center mb-3 gap-2">
        <div>
          <h2 className="fw-bold mb-1">Notifications</h2>
          <p className="text-muted small mb-0">
            Unread alerts: <strong>{inbox.unreadCount}</strong>
          </p>
        </div>
        {inbox.unreadCount > 0 && (
          <button type="button" className="btn btn-outline-success btn-sm" onClick={handleMarkAllRead}>
            <i className="bi bi-check2-all me-1"></i>
            Mark All Read
          </button>
        )}
      </div>

      {error && <div className="alert alert-danger py-2 small">{error}</div>}

      {loading ? (
        <div className="text-center py-5">
          <div className="spinner-border text-success" role="status"></div>
        </div>
      ) : inbox.items.length === 0 ? (
        <div className="card border-0 shadow-sm text-center py-5">
          <div className="card-body">
            <i className="bi bi-bell fs-1 text-muted d-block mb-2"></i>
            <h5 className="fw-bold">No notifications yet</h5>
            <p className="text-muted small mb-0">
              Updates about requests, counter-offers, schedules, handovers, and flags appear here.
            </p>
          </div>
        </div>
      ) : (
        <div className="list-group shadow-sm">
          {inbox.items.map((n) => {
            const targetLink = getReferenceLink(n.referenceType, n.referenceId, userRole);
            return (
              <div
                key={n.id}
                className={`list-group-item ${!n.isRead ? 'border-start border-success border-4 bg-success-subtle' : 'bg-white'}`}
              >
                <div className="d-flex justify-content-between align-items-start gap-2">
                  <div>
                    <div className="d-flex align-items-center gap-2 mb-1">
                      {!n.isRead && <span className="badge bg-success">NEW</span>}
                      <span className="badge bg-secondary-subtle text-secondary">{n.type}</span>
                      <span className="fw-bold small">{n.title}</span>
                    </div>
                    <p className="small text-secondary mb-1">{n.message}</p>
                    <div className="text-muted" style={{ fontSize: '0.78rem' }}>
                      {formatDateTime(n.createdAt)}
                      {targetLink && (
                        <Link to={targetLink} className="ms-3 text-decoration-none fw-semibold">
                          Open Related View →
                        </Link>
                      )}
                    </div>
                  </div>
                  {!n.isRead && (
                    <button
                      type="button"
                      className="btn btn-outline-success btn-sm flex-shrink-0"
                      onClick={() => handleMarkRead(n.id)}
                    >
                      Mark Read
                    </button>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}

export default NotificationsPage;
