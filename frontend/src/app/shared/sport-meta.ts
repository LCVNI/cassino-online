export interface SportMeta {
  icon: string;
  color: string;
  softBg: string;
  label: string;
}

const SPORT_MAP: Record<string, SportMeta> = {
  futebol: {
    icon: '⚽',
    color: '#00e785',
    softBg: 'rgba(0, 231, 133, 0.14)',
    label: 'Futebol',
  },
  basquete: {
    icon: '🏀',
    color: '#ff9f43',
    softBg: 'rgba(255, 159, 67, 0.16)',
    label: 'Basquete',
  },
  esports: {
    icon: '🎮',
    color: '#a78bfa',
    softBg: 'rgba(167, 139, 250, 0.18)',
    label: 'Esports',
  },
  'tênis': {
    icon: '🎾',
    color: '#d4fc3f',
    softBg: 'rgba(212, 252, 63, 0.14)',
    label: 'Tênis',
  },
  tenis: {
    icon: '🎾',
    color: '#d4fc3f',
    softBg: 'rgba(212, 252, 63, 0.14)',
    label: 'Tênis',
  },
  automobilismo: {
    icon: '🏎️',
    color: '#ff5d7a',
    softBg: 'rgba(255, 93, 122, 0.16)',
    label: 'Automobilismo',
  },
  mma: {
    icon: '🥊',
    color: '#f5b942',
    softBg: 'rgba(245, 185, 66, 0.16)',
    label: 'MMA',
  },
  'vôlei': {
    icon: '🏐',
    color: '#38bdf8',
    softBg: 'rgba(56, 189, 248, 0.16)',
    label: 'Vôlei',
  },
  volei: {
    icon: '🏐',
    color: '#38bdf8',
    softBg: 'rgba(56, 189, 248, 0.16)',
    label: 'Vôlei',
  },
};

export function getSportMeta(modalidade: string): SportMeta {
  const key = (modalidade || '').trim().toLowerCase();
  return (
    SPORT_MAP[key] ?? {
      icon: '🎲',
      color: '#a8b2cc',
      softBg: 'rgba(168, 178, 204, 0.14)',
      label: modalidade || 'Esporte',
    }
  );
}

export function isEventoAoVivo(dataHoraInicio: string, status: string): boolean {
  if (status !== 'ABERTO') return false;
  return new Date(dataHoraInicio).getTime() <= Date.now();
}

export function formatCountdown(dataHoraInicio: string, status: string): string {
  if (status === 'ENCERRADO') return 'Finalizado';
  if (status === 'CANCELADO') return 'Cancelado';
  const diffMs = new Date(dataHoraInicio).getTime() - Date.now();
  if (diffMs <= 0) return 'Em andamento';

  const totalMin = Math.floor(diffMs / 60000);
  const dias = Math.floor(totalMin / 1440);
  const horas = Math.floor((totalMin % 1440) / 60);
  const mins = totalMin % 60;

  if (dias > 0) return `Em ${dias}d ${horas}h`;
  if (horas > 0) return `Em ${horas}h ${mins}min`;
  return `Em ${Math.max(1, mins)}min`;
}

export function extrairErroMensagem(error: unknown, fallback: string): string {
  const err = error as { status?: number; error?: { mensagem?: string; campos?: { campo: string; mensagem: string }[] } };
  if (err?.status === 0) {
    return 'Não foi possível conectar ao servidor. Verifique se o backend está rodando.';
  }
  const campos = err?.error?.campos;
  if (campos && campos.length > 0) {
    return campos.map((c) => `${c.campo}: ${c.mensagem}`).join(' · ');
  }
  return err?.error?.mensagem ?? fallback;
}

export function getIniciais(nome: string | null | undefined): string {
  if (!nome) return '?';
  const limpo = nome.trim();
  const partes = limpo.split(/[\s.@]+/).filter(Boolean);
  if (partes.length === 1) return partes[0].slice(0, 2).toUpperCase();
  return (partes[0][0] + partes[1][0]).toUpperCase();
}
