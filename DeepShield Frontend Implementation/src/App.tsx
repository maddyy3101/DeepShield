import { useEffect } from 'react';
import { BrowserRouter, Routes, Route, Navigate, Outlet } from 'react-router-dom';
import { useAuthStore } from './store/authStore';

import PublicNav from './components/PublicNav';
import Footer from './components/Footer';
import AppNav from './components/AppNav';
import AdminNav from './components/AdminNav';
import RouteGuard from './components/RouteGuard';

import Landing from './pages/Landing';
import Technology from './pages/Technology';
import Documentation from './pages/Documentation';
import FAQ from './pages/FAQ';
import Login from './pages/Login';
import ForgotPassword from './pages/ForgotPassword';

import UserDashboard from './pages/app/UserDashboard';
import NewAnalysis from './pages/app/NewAnalysis';
import Cases from './pages/app/Cases';
import AnalysisReport from './pages/app/AnalysisReport';
import FrameAnalysis from './pages/app/FrameAnalysis';
import Profile from './pages/app/Profile';

import AdminDashboard from './pages/admin/AdminDashboard';
import AdminUsers from './pages/admin/AdminUsers';
import AdminCases from './pages/admin/AdminCases';
import AdminAuditLog from './pages/admin/AdminAuditLog';

function PublicLayout() {
  return (
    <>
      <PublicNav />
      <main>
        <Outlet />
      </main>
      <Footer />
    </>
  );
}

function AppLayout() {
  return (
    <RouteGuard>
      <div className="min-h-screen bg-bg-base">
        <AppNav />
        <main>
          <Outlet />
        </main>
      </div>
    </RouteGuard>
  );
}

function AdminLayout() {
  return (
    <RouteGuard requireAdmin>
      <div className="min-h-screen bg-bg-base">
        <AdminNav />
        <main>
          <Outlet />
        </main>
      </div>
    </RouteGuard>
  );
}

export default function App() {
  const { hydrate } = useAuthStore();

  useEffect(() => {
    hydrate();
  }, [hydrate]);

  return (
    <BrowserRouter>
      <Routes>
        {/* Public */}
        <Route element={<PublicLayout />}>
          <Route path="/" element={<Landing />} />
          <Route path="/technology" element={<Technology />} />
          <Route path="/documentation" element={<Documentation />} />
          <Route path="/faq" element={<FAQ />} />
        </Route>
        <Route path="/login" element={<Login />} />
        <Route path="/forgot-password" element={<ForgotPassword />} />

        {/* User area */}
        <Route element={<AppLayout />}>
          <Route path="/app/dashboard" element={<UserDashboard />} />
          <Route path="/app/new-analysis" element={<RouteGuard disallowInvestigator><NewAnalysis /></RouteGuard>} />
          <Route path="/app/cases" element={<Cases />} />
          <Route path="/app/cases/:id" element={<AnalysisReport />} />
          <Route path="/app/cases/:id/frames" element={<FrameAnalysis />} />
          <Route path="/app/profile" element={<Profile />} />
        </Route>

        {/* Admin area */}
        <Route element={<AdminLayout />}>
          <Route path="/admin/dashboard" element={<AdminDashboard />} />
          <Route path="/admin/users" element={<AdminUsers />} />
          <Route path="/admin/cases" element={<AdminCases />} />
          <Route path="/admin/audit-log" element={<AdminAuditLog />} />
        </Route>

        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </BrowserRouter>
  );
}
