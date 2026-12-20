import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Aposta, Apostador, Evento, Opcao, Page, RankingItem, Transacao } from './api.models';

@Injectable({ providedIn: 'root' })
export class CassinoService {
  private readonly http = inject(HttpClient);

  listarEventos(status = '', page = 0, size = 50): Observable<Page<Evento>> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (status) params = params.set('status', status);
    return this.http.get<Page<Evento>>('/api/eventos', { params, withCredentials: true });
  }

  criarEvento(body: { participantes: string; modalidade: string; dataHoraInicio: string }) {
    return this.http.post<Evento>('/api/eventos', body, { withCredentials: true });
  }

  atualizarEvento(id: number, body: { participantes: string; modalidade: string; dataHoraInicio: string }) {
    return this.http.put<Evento>(`/api/eventos/${id}`, body, { withCredentials: true });
  }

  cancelarEvento(id: number) {
    return this.http.post(`/api/eventos/${id}/cancelamento`, {}, { withCredentials: true });
  }

  encerrarEvento(id: number, opcaoVencedoraId: number) {
    return this.http.post(`/api/eventos/${id}/encerramento`, { opcaoVencedoraId }, { withCredentials: true });
  }

  listarOpcoes(eventoId: number) {
    return this.http.get<Opcao[]>(`/api/eventos/${eventoId}/opcoes`, { withCredentials: true });
  }

  criarOpcao(eventoId: number, body: { descricao: string; odd: number }) {
    return this.http.post<Opcao>(`/api/eventos/${eventoId}/opcoes`, body, { withCredentials: true });
  }

  listarApostas(status = '', page = 0, size = 20) {
    let params = new HttpParams().set('page', page).set('size', size);
    if (status) params = params.set('status', status);
    return this.http.get<Page<Aposta>>('/api/apostas', { params, withCredentials: true });
  }

  registrarAposta(opcaoId: number, valor: number) {
    return this.http.post<Aposta>('/api/apostas', { opcaoId, valor }, { withCredentials: true });
  }

  depositar(id: number, valor: number) {
    return this.http.post<Transacao>(`/api/apostadores/${id}/depositos`, { valor }, { withCredentials: true });
  }

  listarExtrato(id: number, tipo = '', page = 0, size = 20) {
    let params = new HttpParams().set('page', page).set('size', size);
    if (tipo) params = params.set('tipo', tipo);
    return this.http.get<Page<Transacao>>(`/api/apostadores/${id}/transacoes`, { params, withCredentials: true });
  }

  listarApostadores(page = 0, size = 50, nome = '') {
    let params = new HttpParams().set('page', page).set('size', size);
    if (nome) params = params.set('nome', nome);
    return this.http.get<Page<Apostador>>('/api/apostadores', { params, withCredentials: true });
  }

  criarApostador(body: { nome: string; email: string; dataNascimento: string }) {
    return this.http.post<Apostador>('/api/apostadores', body, { withCredentials: true });
  }

  buscarApostador(id: number) {
    return this.http.get<Apostador>(`/api/apostadores/${id}`, { withCredentials: true });
  }

  listarRanking(page = 0, size = 50) {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<Page<RankingItem>>('/api/ranking', { params, withCredentials: true });
  }
}
