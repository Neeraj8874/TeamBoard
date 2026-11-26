import { zodResolver } from '@hookform/resolvers/zod';
import {
  createContext,
  useCallback,
  useContext,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from 'react';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import { api } from '../api/http';
import { ApiError } from '../api/problem';
import { Button } from '../components/Button';
import { FormError } from '../components/FormError';
import { Modal } from '../components/Modal';
import { TextField } from '../components/TextField';
import { useAuth } from './AuthContext';

type Confirm = () => Promise<boolean>;

const SudoContext = createContext<Confirm | null>(null);

const schema = z.object({ password: z.string().max(128), code: z.string().max(32) });
type Form = z.infer<typeof schema>;

/**
 * Sudo mode for the SPA. Sensitive endpoints answer `403 reauthentication-required`; {@link
 * useSudo} catches that, asks for the password (and a code when MFA is on), calls
 * `POST /api/sessions/current/reauthenticate` and retries the action once.
 */
export function SudoProvider({ children }: { children: ReactNode }) {
  const { user } = useAuth();
  const [open, setOpen] = useState(false);
  const resolver = useRef<((confirmed: boolean) => void) | null>(null);
  const [failure, setFailure] = useState<unknown>(null);
  const { register, handleSubmit, reset, formState } = useForm<Form>({
    resolver: zodResolver(schema),
    defaultValues: { password: '', code: '' },
  });

  const confirm = useCallback<Confirm>(
    () =>
      new Promise<boolean>((resolve) => {
        resolver.current = resolve;
        setFailure(null);
        reset();
        setOpen(true);
      }),
    [reset],
  );

  const finish = (confirmed: boolean) => {
    setOpen(false);
    resolver.current?.(confirmed);
    resolver.current = null;
  };

  const submit = handleSubmit(async (values) => {
    try {
      await api('POST', '/api/sessions/current/reauthenticate', {
        body: { password: values.password || undefined, code: values.code || undefined },
      });
      finish(true);
    } catch (error) {
      setFailure(error);
    }
  });

  return (
    <SudoContext.Provider value={confirm}>
      {children}
      <Modal title="Confirm it's you" open={open} onClose={() => finish(false)}>
        <form onSubmit={(event) => void submit(event)} className="flex flex-col gap-3" noValidate>
          <p className="text-sm text-slate-600">
            This action needs a recent check of your credentials.
          </p>
          <FormError error={failure} />
          {user?.hasPassword !== false ? (
            <TextField
              label="Password"
              type="password"
              autoComplete="current-password"
              {...register('password')}
            />
          ) : null}
          {user?.mfaEnabled ? (
            <TextField
              label="Authenticator or backup code"
              autoComplete="one-time-code"
              inputMode="text"
              {...register('code')}
            />
          ) : null}
          <div className="flex justify-end gap-2">
            <Button variant="secondary" onClick={() => finish(false)}>
              Cancel
            </Button>
            <Button type="submit" busy={formState.isSubmitting}>
              Confirm
            </Button>
          </div>
        </form>
      </Modal>
    </SudoContext.Provider>
  );
}

/** Wraps an action so that a sudo-mode refusal prompts for credentials and retries once. */
export function useSudo() {
  const confirm = useContext(SudoContext);
  if (confirm === null) {
    throw new Error('useSudo must be used inside <SudoProvider>');
  }
  return useMemo(
    () =>
      async function withSudo<T>(action: () => Promise<T>): Promise<T> {
        try {
          return await action();
        } catch (error) {
          if (!(error instanceof ApiError) || !error.is('reauthentication-required')) {
            throw error;
          }
          if (!(await confirm())) {
            throw error;
          }
          return action();
        }
      },
    [confirm],
  );
}
