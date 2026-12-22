import { getJson, postJson, putJson } from './client.ts';

export interface GameInstallReport {
  chosenFolder: string | null;
  dataDir: string;
  modsDir: string;
  gameDataFound: boolean;
  enabledModCount: number | null;
  problems: string[];
}

export type GameInstallAnswer = { ok: true; report: GameInstallReport } | { ok: false; message: string };

const GAME_INSTALL_URL = '/api/game-install';

export async function fetchGameInstall(): Promise<GameInstallReport> {
  return getJson<GameInstallReport>(GAME_INSTALL_URL);
}

function answerOf(result: { ok: boolean; message: string; data: GameInstallReport }): GameInstallAnswer {
  return result.ok ? { ok: true, report: result.data } : { ok: false, message: result.message };
}

export async function checkGameInstall(folder: string): Promise<GameInstallAnswer> {
  return answerOf(await postJson<GameInstallReport>(`${GAME_INSTALL_URL}/check`, { folder }));
}

export async function saveGameInstall(folder: string): Promise<GameInstallAnswer> {
  return answerOf(await putJson<GameInstallReport>(GAME_INSTALL_URL, { folder }));
}

export function sameInstall(first: GameInstallReport, second: GameInstallReport): boolean {
  return first.dataDir === second.dataDir && first.modsDir === second.modsDir;
}
