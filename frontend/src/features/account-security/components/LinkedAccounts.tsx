import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useSudo } from '@/shared/auth/sudo';
import { Button } from '@/shared/components/Button';
import { FormError } from '@/shared/components/FormError';
import { Table } from '@/shared/components/Table';
import { formatDateTime } from '@/shared/utils/format';
import { accountApi, accountKeys } from '../api';

export function LinkedAccounts() {
  const withSudo = useSudo();
  const queryClient = useQueryClient();
  const { data } = useQuery({ queryKey: accountKeys.linked, queryFn: accountApi.linkedAccounts });
  const unlink = useMutation({
    mutationFn: (provider: string) => withSudo(() => accountApi.unlink(provider)),
    onSettled: () => queryClient.invalidateQueries({ queryKey: accountKeys.linked }),
  });
  return (
    <div className="flex flex-col gap-3">
      <FormError error={unlink.error} />
      <Table
        caption="Linked sign-in providers"
        rows={data ?? []}
        rowKey={(account) => account.provider}
        empty="No linked providers."
        columns={[
          { header: 'Provider', cell: (account) => account.provider },
          { header: 'Email', cell: (account) => account.email },
          { header: 'Linked', cell: (account) => formatDateTime(account.linkedAt) },
          {
            header: 'Actions',
            cell: (account) => (
              <Button variant="link" onClick={() => unlink.mutate(account.provider)}>
                Unlink
              </Button>
            ),
          },
        ]}
      />
    </div>
  );
}
