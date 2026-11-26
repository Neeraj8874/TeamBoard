import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { QRCodeSVG } from 'qrcode.react';
import { useState, type FormEvent } from 'react';
import { useAuth } from '@/shared/auth/AuthContext';
import { useSudo } from '@/shared/auth/sudo';
import { Alert } from '@/shared/components/Alert';
import { Button } from '@/shared/components/Button';
import { FormError } from '@/shared/components/FormError';
import { Spinner } from '@/shared/components/Layout';
import { TextField } from '@/shared/components/TextField';
import { accountApi, accountKeys } from '../api';

function BackupCodes({ codes, onDone }: { codes: string[]; onDone: () => void }) {
  return (
    <Alert tone="warning">
      <p className="mb-2">
        Store these backup codes somewhere safe. Each works once, and they will not be shown again.
      </p>
      <ul className="mb-2 grid grid-cols-2 gap-1 font-mono text-sm">
        {codes.map((code) => (
          <li key={code}>{code}</li>
        ))}
      </ul>
      <Button variant="secondary" onClick={onDone}>
        I have saved them
      </Button>
    </Alert>
  );
}

/** TOTP two-factor sign-in: enrol with a QR code, confirm with a code, manage backup codes. */
export function MfaSettings() {
  const { reloadUser } = useAuth();
  const withSudo = useSudo();
  const queryClient = useQueryClient();
  const status = useQuery({ queryKey: accountKeys.mfa, queryFn: accountApi.mfaStatus });
  const [code, setCode] = useState('');
  const [codes, setCodes] = useState<string[] | null>(null);
  const refresh = async () => {
    await queryClient.invalidateQueries({ queryKey: accountKeys.mfa });
    await reloadUser();
  };
  const enroll = useMutation({ mutationFn: () => withSudo(accountApi.startEnrollment) });
  const confirm = useMutation({
    mutationFn: (value: string) => withSudo(() => accountApi.confirmEnrollment(value)),
    onSuccess: async (result) => {
      setCodes(result.backupCodes);
      enroll.reset();
      setCode('');
      await refresh();
    },
  });
  const regenerate = useMutation({
    mutationFn: () => withSudo(accountApi.regenerateBackupCodes),
    onSuccess: async (result) => {
      setCodes(result.backupCodes);
      await refresh();
    },
  });
  const disable = useMutation({
    mutationFn: () => withSudo(accountApi.disableMfa),
    onSuccess: refresh,
  });

  if (codes) {
    return <BackupCodes codes={codes} onDone={() => setCodes(null)} />;
  }
  if (status.isPending) {
    return <Spinner />;
  }
  if (status.data?.enabled) {
    return (
      <div className="flex flex-col gap-3">
        <Alert tone="success">
          Two-factor sign-in is on. {status.data.backupCodesRemaining} backup codes left.
        </Alert>
        <FormError error={regenerate.error ?? disable.error} />
        <div className="flex gap-2">
          <Button
            variant="secondary"
            busy={regenerate.isPending}
            onClick={() => regenerate.mutate()}
          >
            New backup codes
          </Button>
          <Button variant="danger" busy={disable.isPending} onClick={() => disable.mutate()}>
            Turn off
          </Button>
        </div>
      </div>
    );
  }
  if (enroll.data) {
    const submit = (event: FormEvent) => {
      event.preventDefault();
      confirm.mutate(code.trim());
    };
    return (
      <form onSubmit={submit} className="flex flex-col gap-3">
        <p className="text-sm text-slate-600">
          Scan this code with an authenticator app, then enter the 6-digit code it shows.
        </p>
        <div className="self-start rounded bg-white p-2">
          <QRCodeSVG
            value={enroll.data.otpauthUri}
            size={180}
            title="Authenticator setup QR code"
          />
        </div>
        <p className="text-xs text-slate-500">
          Can&apos;t scan? Enter this key:{' '}
          <code className="break-all font-mono">{enroll.data.secret}</code>
        </p>
        <FormError error={confirm.error} />
        <TextField
          label="Code from the app"
          autoComplete="one-time-code"
          inputMode="numeric"
          value={code}
          onChange={(event) => setCode(event.target.value)}
        />
        <Button
          type="submit"
          busy={confirm.isPending}
          disabled={code.trim().length < 6}
          className="self-start"
        >
          Turn on
        </Button>
      </form>
    );
  }
  return (
    <div className="flex flex-col gap-3">
      <p className="text-sm text-slate-600">
        Add a second step to sign-in with an authenticator app.
      </p>
      <FormError error={enroll.error} />
      <Button busy={enroll.isPending} onClick={() => enroll.mutate()} className="self-start">
        Set up two-factor sign-in
      </Button>
    </div>
  );
}
