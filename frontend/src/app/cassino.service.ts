import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import {
  Aposta,
  Apostador,
  CancelamentoResumo,
  Evento,
  LimiteDiarioResumo,
  LiquidacaoResumo,
  Opcao,
  Page,
  RankingItem,
  Transacao,
} from './api.models';

@Injectable({ providedIn: 'root' })
export class CassinoService {
  private readonly http = inject(HttpClient);
  private readonly API = '/api';

  readonly saldoAtual = signal<number | null>(null);
  readonly nomeApostador = signal<string | null>(null);

  limparCarteira(): void {
    this.saldoAtual.set(null);
    this.nomeApostador.set(null);
  }

  atualizarSaldo(apostadorId: number | null | undefined): void {
    if (!apostadorId) {
      this.limparCarteira();
      return;
    }
    this.buscarApostador(apostadorId).subscribe({
      next: (apostador) => {
        this.saldoAtual.set(apostador.saldo);
        this.nomeApostador.set(apostador.nome);
      },
      error: () => {
        // Mantém estado atual em falha transitória
      },
    });
  }

  // ---------- Eventos ----------
  listarEventos(status = '', modalidade = '', page = 0, size = 50): Observable<Page<Evento>> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (status) params = params.set('status', status);
    if (modalidade) params = params.set('modalidade', modalidade);
    return this.http.get<Page<Evento>>(`${this.API}/eventos`, { params, withCredentials: true });
  }

  buscarEvento(id: number): Observable<Evento> {
    return this.http.get<Evento>(`${this.API}/eventos/${id}`, { withCredentials: true });
  }

  criarEvento(body: { participantes: string; modalidade: string; dataHoraInicio: string }): Observable<Evento> {
    return this.http.post<Evento>(`${this.API}/eventos`, body, { withCredentials: true });
  }

  atualizarEvento(
    id: number,
    body: { participantes: string; modalidade: string; dataHoraInicio: string },
  ): Observable<Evento> {
    return this.http.put<Evento>(`${this.API}/eventos/${id}`, body, { withCredentials: true });
  }

  excluirEvento(id: number): Observable<void> {
    return this.http.delete<void>(`${this.API}/eventos/${id}`, { withCredentials: true });
  }

  cancelarEvento(id: number): Observable<CancelamentoResumo> {
    return this.http.post<CancelamentoResumo>(
      `${this.API}/eventos/${id}/cancelamento`,
      {},
      { withCredentials: true },
    );
  }

  encerrarEvento(id: number, opcaoVencedoraId: number): Observable<LiquidacaoResumo> {
    return this.http.post<LiquidacaoResumo>(
      `${this.API}/eventos/${id}/encerramento`,
      { opcaoVencedoraId },
      { withCredentials: true },
    );
  }

  // ---------- Opções ----------
  listarOpcoes(eventoId: number): Observable<Opcao[]> {
    return this.http.get<Opcao[]>(`${this.API}/eventos/${eventoId}/opcoes`, { withCredentials: true });
  }

  criarOpcao(eventoId: number, body: { descricao: string; odd: number }): Observable<Opcao> {
    return this.http.post<Opcao>(`${this.API}/eventos/${eventoId}/opcoes`, body, {
      withCredentials: true,
    });
  }

  atualizarOpcao(id: number, body: { descricao: string; odd: number }): Observable<Opcao> {
    return this.http.put<Opcao>(`${this.API}/opcoes/${id}`, body, { withCredentials: true });
  }

  excluirOpcao(id: number): Observable<void> {
    return this.http.delete<void>(`${this.API}/opcoes/${id}`, { withCredentials: true });
  }

  // ---------- Apostas (Simples e Múltiplas) ----------
  listarApostas(status = '', page = 0, size = 10): Observable<Page<Aposta>> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (status) params = params.set('status', status);
    return this.http.get<Page<Aposta>>(`${this.API}/apostas`, { params, withCredentials: true });
  }

  registrarAposta(opcaoId: number, valor: number): Observable<Aposta> {
    return this.http
      .post<Aposta>(`${this.API}/apostas`, { opcaoId, valor }, { withCredentials: true })
      .pipe(tap((aposta) => this.atualizarSaldo(aposta.apostadorId)));
  }

  registrarApostaMultipla(opcaoIds: number[], valor: number): Observable<Aposta> {
    return this.http
      .post<Aposta>(`${this.API}/apostas`, { opcaoIds, valor }, { withCredentials: true })
      .pipe(tap((aposta) => this.atualizarSaldo(aposta.apostadorId)));
  }

  // ---------- Carteira & Limite Diário ----------
  depositar(id: number, valor: number): Observable<Transacao> {
    return this.http
      .post<Transacao>(`${this.API}/apostadores/${id}/depositos`, { valor }, { withCredentials: true })
      .pipe(tap((tx) => this.saldoAtual.set(tx.saldoApos)));
  }

  listarExtrato(
    id: number,
    filtros: { tipo?: string; inicio?: string; fim?: string; page?: number; size?: number } = {},
  ): Observable<Page<Transacao>> {
    let params = new HttpParams()
      .set('page', filtros.page ?? 0)
      .set('size', filtros.size ?? 10);
    if (filtros.tipo) params = params.set('tipo', filtros.tipo);
    if (filtros.inicio) params = params.set('inicio', filtros.inicio);
    if (filtros.fim) params = params.set('fim', filtros.fim);
    return this.http.get<Page<Transacao>>(`${this.API}/apostadores/${id}/transacoes`, {
      params,
      withCredentials: true,
    });
  }

  consultarLimiteDiario(id: number): Observable<LimiteDiarioResumo> {
    return this.http.get<LimiteDiarioResumo>(`${this.API}/apostadores/${id}/limite-diario`, {
      withCredentials: true,
    });
  }

  definirLimiteDiario(id: number, valor: number | null): Observable<Apostador> {
    return this.http.put<Apostador>(
      `${this.API}/apostadores/${id}/limite-diario`,
      { valor },
      { withCredentials: true },
    );
  }

  // ---------- Apostadores (Admin / Perfil) ----------
  listarApostadores(page = 0, size = 10, nome = ''): Observable<Page<Apostador>> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (nome) params = params.set('nome', nome);
    return this.http.get<Page<Apostador>>(`${this.API}/apostadores`, { params, withCredentials: true });
  }

  buscarApostador(id: number): Observable<Apostador> {
    return this.http.get<Apostador>(`${this.API}/apostadores/${id}`, { withCredentials: true });
  }

  criarApostador(body: { nome: string; email: string; dataNascimento: string }): Observable<Apostador> {
    return this.http.post<Apostador>(`${this.API}/apostadores`, body, { withCredentials: true });
  }

  atualizarApostador(
    id: number,
    body: { nome: string; email: string; dataNascimento: string },
  ): Observable<Apostador> {
    return this.http.put<Apostador>(`${this.API}/apostadores/${id}`, body, { withCredentials: true });
  }

  excluirApostador(id: number): Observable<void> {
    return this.http.delete<void>(`${this.API}/apostadores/${id}`, { withCredentials: true });
  }

  // ---------- Ranking ----------
  listarRanking(
    filtros: { inicio?: string; fim?: string; page?: number; size?: number } = {},
  ): Observable<Page<RankingItem>> {
    let params = new HttpParams()
      .set('page', filtros.page ?? 0)
      .set('size', filtros.size ?? 20);
    if (filtros.inicio) params = params.set('inicio', filtros.inicio);
    if (filtros.fim) params = params.set('fim', filtros.fim);
    return this.http.get<Page<RankingItem>>(`${this.API}/ranking`, { params, withCredentials: true });
  }
}
