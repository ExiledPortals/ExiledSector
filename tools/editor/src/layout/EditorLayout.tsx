import { ActionIcon, AppShell, Group, NavLink, Stack, Text, Tooltip, useMantineColorScheme } from '@mantine/core';
import { IconBinaryTree, IconCpu, IconFlag, IconLanguage, IconMoon, IconPhoto, IconPlanet, IconSun, IconUsersGroup } from '@tabler/icons-react';
import { useEffect, type ComponentType } from 'react';
import { NavLink as RouterNavLink, Outlet, useBlocker } from 'react-router';
import { confirmAction } from '../shared/dialogs.tsx';
import { hasUnsavedChanges, shouldWarnBeforeUnload } from '../shared/unsavedChanges.ts';
import { CheckoutPicker } from './CheckoutPicker.tsx';
import { GameInstallPicker } from './GameInstallPicker.tsx';
import { TooltipCodeButton } from './TooltipCodeButton.tsx';

interface EditorPageLink {
  path: string;
  label: string;
  description: string;
  icon: ComponentType<{ size?: number; stroke?: number }>;
}

const PAGE_LINKS: EditorPageLink[] = [
  { path: '/tree', label: 'Skill tree', description: 'Nodes, types and layout', icon: IconBinaryTree },
  { path: '/atlas-tree', label: 'Atlas Tree', description: 'Atlas nodes, types and volumes', icon: IconPlanet },
  { path: '/images', label: 'Images', description: 'Browse, recolour and crop', icon: IconPhoto },
  { path: '/items', label: 'Items', description: 'Hull items, star charts, socketables', icon: IconCpu },
  { path: '/npc-plans', label: 'NPC plans', description: 'Fleet build plans and their slots', icon: IconUsersGroup },
  { path: '/faction-tech', label: 'Faction tech', description: 'Where every faction sits from low tech to high tech', icon: IconFlag },
  { path: '/text', label: 'Text', description: 'English wording and tooltips', icon: IconLanguage },
];

export const NAVBAR_WIDTH = 230;

function ColorSchemeToggle() {
  const { colorScheme, toggleColorScheme } = useMantineColorScheme();
  const dark = colorScheme === 'dark';
  return (
    <Tooltip label={dark ? 'Light theme' : 'Dark theme'}>
      <ActionIcon variant="subtle" color="gray" onClick={toggleColorScheme} aria-label="Toggle colour theme">
        {dark ? <IconSun size={18} /> : <IconMoon size={18} />}
      </ActionIcon>
    </Tooltip>
  );
}

function useUnsavedChangesGuard() {
  const blocker = useBlocker(({ currentLocation, nextLocation }) => currentLocation.pathname !== nextLocation.pathname && hasUnsavedChanges());

  useEffect(() => {
    if (blocker.state !== 'blocked') {
      return;
    }
    void confirmAction({
      title: 'Unsaved changes',
      message: 'This page has unsaved changes. Leave and discard them?',
      confirmLabel: 'Discard and leave',
      danger: true,
    }).then((leave) => (leave ? blocker.proceed() : blocker.reset()));
  }, [blocker]);

  useEffect(() => {
    const warnBeforeUnload = (event: BeforeUnloadEvent) => {
      if (shouldWarnBeforeUnload()) {
        event.preventDefault();
      }
    };
    window.addEventListener('beforeunload', warnBeforeUnload);
    return () => window.removeEventListener('beforeunload', warnBeforeUnload);
  }, []);
}

export function EditorLayout() {
  useUnsavedChangesGuard();
  return (
    <AppShell navbar={{ width: NAVBAR_WIDTH, breakpoint: 0 }} padding={0}>
      <AppShell.Navbar p="sm">
        <Stack gap="xs" h="100%">
          <Group justify="space-between" px="xs" pb="xs">
            <Text fw={700} size="sm">
              Exiled Sector Editor
            </Text>
            <ColorSchemeToggle />
          </Group>
          <CheckoutPicker />
          <GameInstallPicker />
          <TooltipCodeButton />
          {PAGE_LINKS.map((link) => (
            <NavLink
              key={link.path}
              component={RouterNavLink}
              to={link.path}
              label={link.label}
              description={link.description}
              leftSection={<link.icon size={20} stroke={1.6} />}
            />
          ))}
        </Stack>
      </AppShell.Navbar>
      <AppShell.Main h="100dvh">
        <Outlet />
      </AppShell.Main>
    </AppShell>
  );
}
