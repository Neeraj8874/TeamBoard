import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import { useSudo } from '@/shared/auth/sudo';
import { Alert } from '@/shared/components/Alert';
import { Button } from '@/shared/components/Button';
import { FormError } from '@/shared/components/FormError';
import { TextField } from '@/shared/components/TextField';
import { accountApi } from '../api';

const passwordSchema = z
  .object({
    password: z.string().min(12, 'Use at least 12 characters.').max(128),
    confirm: z.string(),
  })
  .refine((values) => values.password === values.confirm, {
    error: 'The passwords do not match.',
    path: ['confirm'],
  });

export function ChangePasswordForm() {
  const withSudo = useSudo();
  const { register, handleSubmit, formState, reset } = useForm<z.infer<typeof passwordSchema>>({
    resolver: zodResolver(passwordSchema),
  });
  const change = useMutation({
    mutationFn: (password: string) => withSudo(() => accountApi.changePassword(password)),
    onSuccess: () => reset({ password: '', confirm: '' }),
  });
  return (
    <form
      onSubmit={(event) => void handleSubmit((values) => change.mutate(values.password))(event)}
      className="flex flex-col gap-3"
      noValidate
    >
      <FormError error={change.error} />
      {change.isSuccess ? (
        <Alert tone="success">Password changed. Your other sessions were signed out.</Alert>
      ) : null}
      <TextField
        label="New password"
        type="password"
        autoComplete="new-password"
        error={formState.errors.password?.message}
        {...register('password')}
      />
      <TextField
        label="Repeat the new password"
        type="password"
        autoComplete="new-password"
        error={formState.errors.confirm?.message}
        {...register('confirm')}
      />
      <Button type="submit" busy={change.isPending} className="self-start">
        Change password
      </Button>
    </form>
  );
}

const emailSchema = z.object({
  email: z.email('Enter a valid email address.').max(254),
});

export function ChangeEmailForm({ current }: { current: string }) {
  const withSudo = useSudo();
  const { register, handleSubmit, formState, reset } = useForm<z.infer<typeof emailSchema>>({
    resolver: zodResolver(emailSchema),
  });
  const change = useMutation({
    mutationFn: (email: string) => withSudo(() => accountApi.changeEmail(email)),
    onSuccess: () => reset({ email: '' }),
  });
  return (
    <form
      onSubmit={(event) => void handleSubmit((values) => change.mutate(values.email))(event)}
      className="flex flex-col gap-3"
      noValidate
    >
      <p className="text-sm text-slate-600">
        Current address: <strong>{current}</strong>. The change takes effect only after you follow
        the link sent to the new address.
      </p>
      <FormError error={change.error} />
      {change.isSuccess ? (
        <Alert tone="success">Check the new address for a confirmation link.</Alert>
      ) : null}
      <TextField
        label="New email address"
        type="email"
        autoComplete="email"
        error={formState.errors.email?.message}
        {...register('email')}
      />
      <Button type="submit" busy={change.isPending} className="self-start">
        Change email
      </Button>
    </form>
  );
}
