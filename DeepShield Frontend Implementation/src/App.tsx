import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';

import PublicNav from './components/PublicNav';
import Footer from './components/Footer';
import AppNav from './components/AppNav';
import AdminNav from './components/AdminNav';
import IndividualNav from './components/IndividualNav';
import RouteGuard from './components/RouteGuard';
import PageTransition from './components/PageTransition';

import Landing from './pages/Landing';
import Technology from './pages/Technology';
import Documentation from './pages/Documentation';
import FAQ from './pages/FAQ';
import Login from './pages/Login';
import ForgotPassword from './pages/ForgotPassword';
import GetStarted from './pages/GetStarted';
import LoginIndividual from './pages/LoginIndividual';
import AdminLogin from './pages/AdminLogin';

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
import IndividualHome from './pages/individual/IndividualHome';
import IndividualAnalysis from './pages/individual/IndividualAnalysis';
import IndividualReports from './pages/individual/IndividualReports';

function PublicLayout() {
  return (
    <>
      <PublicNav />
      <main>
        <PageTransition />
      </main>
      <Footer />
    </>
  );
}

function AuthLayout() {
  return <PageTransition />;
}

function AppLayout() {
  return (
    <RouteGuard>
      <div className="min-h-screen bg-bg-base">
        <AppNav />
        <main>
          <PageTransition />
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
          <PageTransition />
        </main>
      </div>
    </RouteGuard>
  );
}

function IndividualLayout() {
  return (
    <RouteGuard requireIndividual>
      <div className="min-h-screen bg-bg-base">
        <IndividualNav />
        <main>
          <PageTransition />
        </main>
      </div>
    </RouteGuard>
  );
}

export default function App() {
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
        <Route element={<AuthLayout />}>
          <Route path="/get-started" element={<GetStarted />} />
          <Route path="/login" element={<Login />} />
          <Route path="/login-individual" element={<LoginIndividual />} />
          <Route path="/forgot-password" element={<ForgotPassword />} />
          <Route path="/admin/login" element={<AdminLogin />} />
        </Route>

        {/* User area */}
        <Route element={<AppLayout />}>
          <Route path="/app/dashboard" element={<UserDashboard />} />
          <Route path="/app/new-analysis" element={<NewAnalysis />} />
          <Route path="/app/cases" element={<Cases />} />
          <Route path="/app/cases/:id" element={<AnalysisReport />} />
          <Route path="/app/cases/:id/frames" element={<FrameAnalysis />} />
          <Route path="/app/profile" element={<Profile />} />
        </Route>

        {/* Individual area */}
        <Route element={<IndividualLayout />}>
          <Route path="/individual/home" element={<IndividualHome />} />
          <Route path="/individual/analysis" element={<IndividualAnalysis />} />
          <Route path="/individual/reports" element={<IndividualReports />} />
          <Route path="/individual/reports/:id" element={<IndividualReports />} />
          <Route path="/individual/reports/:id/frames" element={<FrameAnalysis individual />} />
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
