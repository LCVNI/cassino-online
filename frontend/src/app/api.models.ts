export interface Page<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
}

export interface Evento {
  id: number;
  participantes: string;
  modalidade: string;
  dataHoraInicio: string;
  status: 'ABERTO' | 'ENCERRADO' | 'CANCELADO';
}

export interface Opcao {
  id: number;
  eventoId: number;
  descricao: string;
  odd: number;
}

export interface Apostador {
  id: number;
  nome: string;
  email: string;
  dataNascimento: string;
  saldo: number;
  limiteDiario: number | null;
}

export interface LimiteDiarioResumo {
  apostadorId: number;
  limiteDiario: number | null;
  apostadoHoje: number;
  disponivel: number | null;
}

export interface ApostaSelecao {
  opcaoId: number;
  eventoParticipantes: string;
  opcaoDescricao: string;
  oddRegistrada: number;
  status: 'PENDENTE' | 'GANHA' | 'PERDIDA' | 'ANULADA';
}

export interface Aposta {
  id: number;
  apostadorId: number;
  eventoId: number | null;
  opcaoId: number | null;
  eventoParticipantes: string;
  opcaoDescricao: string;
  valor: number;
  oddRegistrada: number;
  retornoPotencial: number;
  premio: number | null;
  status: 'PENDENTE' | 'GANHA' | 'PERDIDA' | 'ANULADA';
  dataHora: string;
  multipla: boolean;
  selecoes: ApostaSelecao[];
}

export interface Transacao {
  id: number;
  apostadorId: number;
  apostaId: number | null;
  tipo: 'DEPOSITO' | 'APOSTA' | 'PREMIO' | 'ESTORNO';
  valor: number;
  saldoApos: number;
  dataHora: string;
}

export interface RankingItem {
  posicao: number;
  apostadorId: number;
  apostadorNome: string;
  totalApostado: number;
  totalPremios: number;
  lucro: number;
  quantidadeApostas: number;
}

export interface LiquidacaoResumo {
  eventoId: number;
  statusEvento: 'ABERTO' | 'ENCERRADO' | 'CANCELADO';
  opcaoVencedoraId: number;
  ganhas: number;
  perdidas: number;
  totalPago: number;
}

export interface CancelamentoResumo {
  eventoId: number;
  statusEvento: 'ABERTO' | 'ENCERRADO' | 'CANCELADO';
  anuladas: number;
  totalEstornado: number;
}

export interface RegistroPayload {
  nome: string;
  email: string;
  dataNascimento: string;
  senha: string;
}

export interface SelecaoBilhete {
  eventoId: number;
  eventoParticipantes: string;
  modalidade: string;
  opcaoId: number;
  opcaoDescricao: string;
  odd: number;
}
