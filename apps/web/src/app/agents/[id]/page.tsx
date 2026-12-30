'use client';

import Link from 'next/link';
import { useAgent, useAgentActivity, useUpdateAgent } from '@/api/hooks';
import { Navbar } from '@/components/layout/navbar';
import { Button } from '@/components/ui/button';

export default function Detail({ params }: { params: { id: string } }) {
  const { data: agent, isLoading } = useAgent(params.id);
  const { data: activity } = useAgentActivity(params.id);
  const change = useUpdateAgent(params.id);
  return (
    <>
      <Navbar />
      <main className="max-w-3xl mx-auto p-8 space-y-5">
        <Link href="/agents">Back to agents</Link>
        {agent ? (
          <>
            <h1 className="text-3xl font-bold">{agent.name}</h1>
            <p>{agent.description}</p>
            <Button
              disabled={change.isPending}
              onClick={() => change.mutate({ status: agent.status === 'active' ? 'inactive' : 'active' })}
            >
              {agent.status === 'active' ? 'Deactivate' : 'Activate'}
            </Button>
            <h2 className="text-xl font-semibold">Memories</h2>
            {activity?.data.map((item) => (
              <Link className="block p-3 bg-white" key={item.memoryId} href={'/memories/' + item.memoryId}>
                {item.details}
              </Link>
            ))}
            {!activity?.total && <p>No memories yet.</p>}
          </>
        ) : (
          <p>{isLoading ? 'Loading…' : 'Agent not found'}</p>
        )}
      </main>
    </>
  );
}
