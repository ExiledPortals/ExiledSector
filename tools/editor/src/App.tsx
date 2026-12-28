import { MantineProvider } from '@mantine/core';
import { ModalsProvider } from '@mantine/modals';
import { Notifications } from '@mantine/notifications';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { createBrowserRouter, Navigate, RouterProvider } from 'react-router';
import { EditorLayout } from './layout/EditorLayout.tsx';
import { AtlasTreePage } from './pages/atlasTree/AtlasTreePage.tsx';
import { FactionTechPage } from './pages/factionTech/FactionTechPage.tsx';
import { ImagesPage } from './pages/images/ImagesPage.tsx';
import { ItemsPage } from './pages/items/ItemsPage.tsx';
import { NpcPlansPage } from './pages/npcPlans/NpcPlansPage.tsx';
import { TextPage } from './pages/text/TextPage.tsx';
import { TreePage } from './pages/tree/TreePage.tsx';
import { editorTheme } from './theme.ts';

const queryClient = new QueryClient({
  defaultOptions: { queries: { refetchOnWindowFocus: false, retry: false, staleTime: Infinity } },
});

const router = createBrowserRouter([
  {
    element: <EditorLayout />,
    children: [
      { index: true, element: <Navigate to="/tree" replace /> },
      { path: '/tree', element: <TreePage /> },
      { path: '/atlas-tree', element: <AtlasTreePage /> },
      { path: '/images', element: <ImagesPage /> },
      { path: '/items', element: <ItemsPage /> },
      { path: '/hull-items', element: <Navigate to="/items" replace /> },
      { path: '/npc-plans', element: <NpcPlansPage /> },
      { path: '/faction-tech', element: <FactionTechPage /> },
      { path: '/text', element: <TextPage /> },
      { path: '*', element: <Navigate to="/tree" replace /> },
    ],
  },
]);

export function App() {
  return (
    <MantineProvider theme={editorTheme} defaultColorScheme="dark">
      <QueryClientProvider client={queryClient}>
        <ModalsProvider>
          <Notifications position="bottom-right" />
          <RouterProvider router={router} />
        </ModalsProvider>
      </QueryClientProvider>
    </MantineProvider>
  );
}
