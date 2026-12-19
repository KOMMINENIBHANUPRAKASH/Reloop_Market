import React, { useState } from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from './context/AuthContext';
import Navbar from './components/Navbar';
import ProtectedRoute from './components/ProtectedRoute';
import LandingPage from './pages/LandingPage';
import LoginPage from './pages/LoginPage';
import RegisterPage from './pages/RegisterPage';
import DashboardPage from './pages/DashboardPage';
import ProfilePage from './pages/ProfilePage';
import MarketplacePage from './pages/MarketplacePage';
import ListingEditorPage from './pages/ListingEditorPage';
import ListingDetailPage from './pages/ListingDetailPage';
import NegotiationsPage from './pages/NegotiationsPage';
import ExchangesPage from './pages/ExchangesPage';
import VerifierQueuePage from './pages/VerifierQueuePage';
import NotificationsPage from './pages/NotificationsPage';
import CircularityDashboardPage from './pages/CircularityDashboardPage';

function AppRoutes({ unreadCount, setUnreadCount }) {
  const { user } = useAuth();
  return (
    <>
      <Navbar unreadCount={unreadCount} setUnreadCount={setUnreadCount} />
      <main className="reloop-main pb-4">
        <Routes>
          <Route path="/" element={<LandingPage />} />
          <Route path="/login" element={<LoginPage key="ORGANIZATION" portal="ORGANIZATION" />} />
          <Route path="/reviewer/login" element={<LoginPage key="VERIFIER" portal="VERIFIER" />} />
          <Route path="/verifier/login" element={<Navigate to="/reviewer/login" replace />} />
          <Route path="/register" element={<RegisterPage />} />

          <Route
            path="/dashboard"
            element={
              <ProtectedRoute>
                <DashboardPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/profile"
            element={
              <ProtectedRoute>
                <ProfilePage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/notifications"
            element={
              <ProtectedRoute>
                <NotificationsPage onInboxChange={setUnreadCount} userRole={user?.role} />
              </ProtectedRoute>
            }
          />
          <Route
            path="/marketplace"
            element={
              <ProtectedRoute>
                <MarketplacePage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/listings/new"
            element={
              <ProtectedRoute allowedRoles={['ORGANIZATION']}>
                <ListingEditorPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/listings/:id/edit"
            element={
              <ProtectedRoute allowedRoles={['ORGANIZATION']}>
                <ListingEditorPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/listings/:id"
            element={
              <ProtectedRoute>
                <ListingDetailPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/requests"
            element={
              <ProtectedRoute allowedRoles={['ORGANIZATION']}>
                <NegotiationsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/exchanges"
            element={
              <ProtectedRoute allowedRoles={['ORGANIZATION']}>
                <ExchangesPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/verifier"
            element={
              <ProtectedRoute allowedRoles={['VERIFIER']}>
                <VerifierQueuePage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/circularity"
            element={
              <ProtectedRoute allowedRoles={['ORGANIZATION', 'VERIFIER']}>
                <CircularityDashboardPage />
              </ProtectedRoute>
            }
          />
        </Routes>
      </main>
      <footer className="reloop-footer py-3">
        <div className="container d-flex flex-wrap justify-content-between align-items-center gap-2">
          <span>
            <i className="bi bi-recycle text-success me-2"></i>
            <strong>ReLoop Market</strong> — Reusable Materials Marketplace
          </span>
          <span className="small">Circular B2B Exchange • SDG 9 &amp; SDG 12</span>
        </div>
      </footer>
    </>
  );
}

function App() {
  const [unreadCount, setUnreadCount] = useState(0);

  return (
    <AuthProvider>
      <BrowserRouter>
        <AppRoutes unreadCount={unreadCount} setUnreadCount={setUnreadCount} />
      </BrowserRouter>
    </AuthProvider>
  );
}

export default App;
