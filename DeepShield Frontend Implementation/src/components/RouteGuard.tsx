import { Navigate } from 'react-router-dom';
import { useAuthStore } from '../store/authStore';

interface Props {
  children: React.ReactNode;
  requireAdmin?: boolean;
  requireIndividual?: boolean;
  disallowInvestigator?: boolean;
}

export default function RouteGuard({ children, requireAdmin = false, requireIndividual = false, disallowInvestigator = false }: Props) {
  const { isAuthenticated, user, userType } = useAuthStore();

  if (!isAuthenticated) return <Navigate to="/get-started" replace />;
  if (requireAdmin && user?.role !== 'ADMIN') return <Navigate to="/app/dashboard" replace />;
  if (requireIndividual && userType !== 'individual') return <Navigate to="/app/dashboard" replace />;
  if (disallowInvestigator && user?.role === 'INVESTIGATOR') {
    return (
      <Navigate
        to="/app/cases"
        state={{ notice: 'Analysis access is limited to Analysts and Admins — you can still review cases here.' }}
        replace
      />
    );
  }
  return <>{children}</>;
}
