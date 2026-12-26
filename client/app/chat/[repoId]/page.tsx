"use client";

import { Suspense, use } from "react";

import { ChatView } from "@/components/chat/chat-view";
import { RequireAuth } from "@/components/providers/require-auth";
import { Spinner } from "@/components/ui/spinner";

function ChatPageContent({
  params,
}: {
  params: Promise<{ repoId: string }>;
}) {
  const { repoId } = use(params);

  return (
    <RequireAuth>
      <ChatView repoId={repoId} />
    </RequireAuth>
  );
}

function ChatPageFallback() {
  return (
    <div className="flex min-h-svh items-center justify-center">
      <Spinner className="size-6" />
    </div>
  );
}

export default function ChatPage({ params }: PageProps<"/chat/[repoId]">) {
  return (
    <Suspense fallback={<ChatPageFallback />}>
      <ChatPageContent params={params} />
    </Suspense>
  );
}
