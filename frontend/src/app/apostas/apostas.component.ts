import { CommonModule, DatePipe, DecimalPipe } from '@angular/common';
import { ChangeDetectorRef, Component, inject, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Aposta } from '../api.models';
import { AuthService } from '../auth/auth.service';
import { CassinoService } from '../cassino.service';
import { extrairErroMensagem } from '../shared/sport-meta';

@Component({
  standalone: true,
  imports: [CommonModule, DatePipe, DecimalPipe, RouterLink],
  template: `
    <section class="page-shell page-shell-narrow">
      <div class="page-header">
        <div>
          <p class="page-eyebrow">🎟️ Histórico de Bilhetes</p>
          <h1 class="page-title">Minhas Apostas</h1>
          <p class="page-subtitle">Acompanhe bilhetes simples e múltiplos, odds registradas e prêmios liquidados.</p>
        </div>
        <a routerLink="/eventos" class="btn btn-primary">+ Nova Aposta</a>
      </div>

      @if (auth.usuario()?.role !== 'USER') {
        <div class="state-box">
          <span class="state-icon">🛡️</span>
          <h3>Área exclusiva de apostadores</h3>
          <p>Contas administrativas gerenciam eventos, opções e liquidações pelo lobby.</p>
          <a routerLink="/eventos" class="btn btn-primary btn-sm" style="margin-top: 16px;">Ir para o Lobby</a>
        </div>
      } @else {
        <div class="kpi-grid">
          <div class="kpi-card">
            <span class="kpi-label">Total no Filtro</span>
            <span class="kpi-value">{{ totalElements }}</span>
          </div>
          <div class="kpi-card">
            <span class="kpi-label">Pendentes</span>
            <span class="kpi-value gold">{{ contar('PENDENTE') }}</span>
          </div>
          <div class="kpi-card">
            <span class="kpi-label">Ganhas</span>
            <span class="kpi-value emerald">{{ contar('GANHA') }}</span>
          </div>
          <div class="kpi-card">
            <span class="kpi-label">Prêmios na Página</span>
            <span class="kpi-value emerald">R$ {{ somaPremios | number:'1.2-2' }}</span>
          </div>
        </div>

        <div class="pill-bar" style="margin-bottom: 18px;" role="tablist" aria-label="Filtrar apostas por status">
          @for (st of filtrosStatus; track st.value) {
            <button
              type="button"
              class="pill"
              [class.active]="status === st.value"
              (click)="filtrar(st.value)">
              <span>{{ st.icon }}</span> {{ st.label }}
            </button>
          }
        </div>

        @if (carregando) {
          <div style="display: grid; gap: 12px;">
            @for (i of [1, 2, 3]; track i) {
              <div class="skeleton" style="height: 120px;"></div>
            }
          </div>
        } @else if (erro) {
          <div class="state-box erro" role="alert">
            <span class="state-icon">⚠️</span>
            <h3>Erro ao carregar apostas</h3>
            <p>{{ erro }}</p>
          </div>
        } @else if (!apostas.length) {
          <div class="state-box">
            <span class="state-icon">🎟️</span>
            <h3>Nenhuma aposta encontrada</h3>
            <p>Explore o lobby de eventos e faça sua primeira aposta simples ou múltipla.</p>
            <a routerLink="/eventos" class="btn btn-primary btn-sm" style="margin-top: 16px;">Explorar Eventos</a>
          </div>
        } @else {
          <div class="tickets-list">
            @for (aposta of apostas; track aposta.id) {
              <article class="ticket panel" [class]="'ticket-' + aposta.status.toLowerCase()">
                <div class="ticket-top">
                  <div class="ticket-badges">
                    <span class="badge" [class]="aposta.status.toLowerCase()">
                      <span class="badge-dot"></span> {{ aposta.status }}
                    </span>
                    <span class="badge" [class.multipla]="aposta.multipla" [class.aberto]="!aposta.multipla">
                      {{ aposta.multipla ? 'MÚLTIPLA · ' + aposta.selecoes.length + ' seleções' : 'SIMPLES' }}
                    </span>
                    <span class="mono text-muted" style="font-size: 0.74rem;">#{{ aposta.id }}</span>
                  </div>
                  <time class="text-muted" style="font-size: 0.78rem;">
                    {{ aposta.dataHora | date:'dd/MM/yyyy · HH:mm' }}
                  </time>
                </div>

                @if (aposta.multipla) {
                  <h2 class="ticket-title">Bilhete Múltiplo</h2>
                  <div class="legs-list">
                    @for (sel of aposta.selecoes; track sel.opcaoId) {
                      <div class="leg-row">
                        <span class="badge" [class]="sel.status.toLowerCase()">{{ sel.status }}</span>
                        <div class="leg-info">
                          <strong>{{ sel.eventoParticipantes }}</strong>
                          <small>{{ sel.opcaoDescricao }}</small>
                        </div>
                        <span class="mono leg-odd">{{ sel.oddRegistrada | number:'1.2-2' }}</span>
                      </div>
                    }
                  </div>
                } @else {
                  <h2 class="ticket-title">{{ aposta.eventoParticipantes }}</h2>
                  <p class="ticket-pick">Palpite: <strong>{{ aposta.opcaoDescricao }}</strong></p>
                }

                <div class="ticket-stats">
                  <div>
                    <small>Valor Apostado</small>
                    <strong class="mono">R$ {{ aposta.valor | number:'1.2-2' }}</strong>
                  </div>
                  <div>
                    <small>Odd Registrada</small>
                    <strong class="mono text-gold">{{ aposta.oddRegistrada | number:'1.2-2' }}</strong>
                  </div>
                  <div>
                    <small>Retorno Potencial</small>
                    <strong class="mono">R$ {{ aposta.retornoPotencial | number:'1.2-2' }}</strong>
                  </div>
                  @if (aposta.premio) {
                    <div>
                      <small>Prêmio Pago</small>
                      <strong class="mono text-emerald">+ R$ {{ aposta.premio | number:'1.2-2' }}</strong>
                    </div>
                  }
                </div>
              </article>
            }
          </div>

          @if (totalPages > 1) {
            <div class="pagination">
              <span>Página <strong>{{ page + 1 }}</strong> de <strong>{{ totalPages }}</strong> · {{ totalElements }} apostas</span>
              <div class="pagination-controls">
                <button type="button" class="btn btn-ghost btn-sm" [disabled]="page === 0" (click)="irPagina(page - 1)">Anterior</button>
                <button type="button" class="btn btn-ghost btn-sm" [disabled]="page + 1 >= totalPages" (click)="irPagina(page + 1)">Próxima</button>
              </div>
            </div>
          }
        }
      }
    </section>
  `,
  styles: `
    .tickets-list { display: grid; gap: 14px; }
    .ticket { padding: 18px 20px; display: grid; gap: 14px; border-left: 3px solid var(--border-strong); }
    .ticket.ticket-ganha { border-left-color: var(--emerald); }
    .ticket.ticket-pendente { border-left-color: var(--gold); }
    .ticket.ticket-perdida, .ticket.ticket-anulada { border-left-color: var(--rose); }
    .ticket-top { display: flex; justify-content: space-between; align-items: center; gap: 10px; flex-wrap: wrap; }
    .ticket-badges { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
    .ticket-title { margin: 0; font-size: 1.12rem; font-weight: 800; }
    .ticket-pick { margin: -6px 0 0; color: var(--text-secondary); font-size: 0.88rem; }
    .ticket-pick strong { color: var(--text-primary); }
    .legs-list { display: grid; gap: 8px; padding: 10px; border-radius: 10px; background: rgba(6, 9, 19, 0.55); border: 1px solid var(--border); }
    .leg-row { display: grid; grid-template-columns: auto 1fr auto; gap: 10px; align-items: center; }
    .leg-info strong { display: block; font-size: 0.86rem; }
    .leg-info small { color: var(--text-muted); font-size: 0.78rem; }
    .leg-odd { font-weight: 800; color: var(--gold); font-size: 0.86rem; }
    .ticket-stats {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(130px, 1fr));
      gap: 12px;
      border-top: 1px solid var(--border);
      padding-top: 12px;
    }
    .ticket-stats small { display: block; color: var(--text-muted); font-size: 0.72rem; text-transform: uppercase; letter-spacing: 0.05em; }
    .ticket-stats strong { display: block; margin-top: 3px; font-size: 1rem; }
  `,
})
export class ApostasComponent implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly cassino = inject(CassinoService);
  private readonly cdr = inject(ChangeDetectorRef);

  apostas: Aposta[] = [];
  status = '';
  page = 0;
  readonly size = 10;
  totalElements = 0;
  totalPages = 0;
  carregando = true;
  erro = '';

  readonly filtrosStatus = [
    { value: '', label: 'Todas', icon: '📋' },
    { value: 'PENDENTE', label: 'Pendentes', icon: '⏳' },
    { value: 'GANHA', label: 'Ganhas', icon: '🏆' },
    { value: 'PERDIDA', label: 'Perdidas', icon: '✖️' },
    { value: 'ANULADA', label: 'Anuladas', icon: '↩️' },
  ];

  ngOnInit(): void {
    if (this.auth.usuario()?.role === 'USER') {
      this.carregar();
    } else {
      this.carregando = false;
    }
  }

  get somaPremios(): number {
    return this.apostas.reduce((acc, a) => acc + (a.premio ?? 0), 0);
  }

  contar(status: string): number {
    return this.apostas.filter((a) => a.status === status).length;
  }

  filtrar(novoStatus: string): void {
    this.status = novoStatus;
    this.page = 0;
    this.carregar();
  }

  irPagina(novaPagina: number): void {
    this.page = novaPagina;
    this.carregar();
  }

  carregar(): void {
    this.carregando = true;
    this.erro = '';
    this.cassino.listarApostas(this.status, this.page, this.size).subscribe({
      next: (res) => {
        this.apostas = res.content;
        this.totalElements = res.totalElements;
        this.totalPages = res.totalPages;
        this.carregando = false;
        this.cdr.markForCheck();
      },
      error: (error) => {
        this.erro = extrairErroMensagem(error, 'Não foi possível carregar o histórico.');
        this.carregando = false;
        this.cdr.markForCheck();
      },
    });
  }
}
