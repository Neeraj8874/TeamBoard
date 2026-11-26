import { QueryClientProvider } from '@tanstack/react-query';
import { useState } from 'react';
import { RouterProvider } from 'react-router';
import { AuthProvider } from '@/shared/auth/AuthContext';
import { SudoProvider } from '@/shared/auth/sudo';
import { createQueryClient } from './queryClient';
import { router } from './router';

export function App() {
  const [queryClient] = useState(createQueryClient);
  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <SudoProvider>
          <RouterProvider router={router} />
        </SudoProvider>
      </AuthProvider>
    </QueryClientProvider>
  );
}
