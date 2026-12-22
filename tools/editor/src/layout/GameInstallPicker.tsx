import { Button, Group, Modal, Stack, Text, TextInput } from '@mantine/core';
import { IconFolder } from '@tabler/icons-react';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { checkGameInstall, fetchGameInstall, sameInstall, saveGameInstall, type GameInstallReport } from '../api/gameInstall.ts';
import { confirmAction } from '../shared/dialogs.tsx';
import { confirmUnload, hasUnsavedWork } from '../shared/unsavedChanges.ts';

const GAME_INSTALL_QUERY_KEY = ['gameInstall'];
const FOLDER_HINT =
  'The folder Starsector is installed in: the one holding starsector-core and mods on Windows, data and mods on Linux, or Starsector.app on macOS. ' +
  'Leave it empty to use the default folders.';

type Busy = 'checking' | 'saving' | null;

function lastFolderName(folder: string): string {
  return folder.split(/[\\/]/).filter((part) => part !== '').pop() ?? folder;
}

function statusLine(report: GameInstallReport): { text: string; problem: boolean } {
  if (!report.gameDataFound) {
    return { text: 'No game data found', problem: true };
  }
  const installName = report.chosenFolder ? lastFolderName(report.chosenFolder) : 'Default folders';
  const enabledMods = report.enabledModCount === null ? 'no enabled mods list' : `${report.enabledModCount} mods enabled`;
  return { text: `${installName}, ${enabledMods}`, problem: report.problems.length > 0 };
}

function InstallReportLines({ report }: { report: GameInstallReport }) {
  return (
    <Stack gap={2} aria-label="Install report">
      {report.gameDataFound ? <Text size="xs">Game data: {report.dataDir}</Text> : null}
      <Text size="xs">Mods folder: {report.modsDir}</Text>
      {report.enabledModCount !== null ? <Text size="xs">Enabled mods: {report.enabledModCount}</Text> : null}
      {report.problems.map((problem) => (
        <Text key={problem} size="xs" c="red">
          {problem}
        </Text>
      ))}
    </Stack>
  );
}

export function GameInstallPicker({ reloadPage = () => window.location.reload() }: { reloadPage?: () => void }) {
  const install = useQuery({ queryKey: GAME_INSTALL_QUERY_KEY, queryFn: fetchGameInstall });
  const [opened, setOpened] = useState(false);
  const [folder, setFolder] = useState('');
  const [shownReport, setShownReport] = useState<GameInstallReport | null>(null);
  const [problem, setProblem] = useState<string | null>(null);
  const [busy, setBusy] = useState<Busy>(null);

  const open = () => {
    setFolder(install.data?.chosenFolder ?? '');
    setShownReport(install.data ?? null);
    setProblem(null);
    setOpened(true);
  };

  const check = async (): Promise<GameInstallReport | null> => {
    const answer = await checkGameInstall(folder);
    setShownReport(answer.ok ? answer.report : null);
    setProblem(answer.ok ? null : answer.message);
    return answer.ok ? answer.report : null;
  };

  const runCheck = async () => {
    setBusy('checking');
    await check();
    setBusy(null);
  };

  const save = async () => {
    setBusy('saving');
    const checked = await check();
    const current = install.data;
    const changesInstall = checked !== null && (!current || !sameInstall(checked, current));
    if (
      !checked ||
      (changesInstall &&
        hasUnsavedWork() &&
        !(await confirmAction({
          title: 'Unsaved changes',
          message: 'Changing the Starsector install reloads the editor. Discard the unsaved changes?',
          confirmLabel: 'Discard and change',
          danger: true,
        })))
    ) {
      setBusy(null);
      return;
    }
    const saved = await saveGameInstall(folder);
    if (!saved.ok) {
      setProblem(saved.message);
      setBusy(null);
      return;
    }
    if (changesInstall) {
      confirmUnload();
      reloadPage();
      return;
    }
    await install.refetch();
    setBusy(null);
    setOpened(false);
  };

  const status = install.data ? statusLine(install.data) : null;
  return (
    <Stack gap={4} px="xs">
      <Button size="xs" variant="default" leftSection={<IconFolder size={14} />} onClick={open} disabled={!install.data}>
        Starsector install
      </Button>
      <Text size="xs" c={install.isError || status?.problem ? 'red' : 'dimmed'} data-testid="game-install-status">
        {install.isError ? install.error.message : (status?.text ?? 'Checking the Starsector install...')}
      </Text>
      <Modal opened={opened} onClose={() => setOpened(false)} title="Starsector install" size="lg">
        <Stack gap="sm">
          <TextInput
            label="Install folder"
            description={FOLDER_HINT}
            placeholder="Default folders"
            value={folder}
            onChange={(event) => setFolder(event.currentTarget.value)}
          />
          {problem ? (
            <Text size="sm" c="red" aria-label="Install problem">
              {problem}
            </Text>
          ) : null}
          {shownReport ? <InstallReportLines report={shownReport} /> : null}
          <Group justify="flex-end">
            <Button variant="default" onClick={() => void runCheck()} loading={busy === 'checking'} disabled={busy !== null}>
              Check
            </Button>
            <Button onClick={() => void save()} loading={busy === 'saving'} disabled={busy !== null}>
              Save
            </Button>
          </Group>
        </Stack>
      </Modal>
    </Stack>
  );
}
