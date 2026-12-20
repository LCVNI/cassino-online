import { CommonModule, DecimalPipe } from '@angular/common';
import { ChangeDetectorRef, Component, inject, OnInit } from '@angular/core';
import { RankingItem } from '../api.models';
import { CassinoService } from '../cassino.service';
import { extrairErroMensagem, getIniciais } from '../shared/sport-meta';

@Component({
  standalone: true,
  imports: [CommonModule, DecimalPipe],
  template: `
    <section class="page-shell page-shell-narrow">
      <div class="page-header">
        <div>
          <p class="page-eyebrow">🏆 Hall da Fama</p>
          <h1 class="page-title">Ranking por Lucro</h1>
          <p class="page-subtitle">Os melhores apostadores considerando prêmios menos valores apostados no período.</p>
        </div>

        <div class="period-bar">
          <div class="pill-bar">
            <button type="button" class="pill" [class.active]="atalho === 'mes'" (click)="aplicarAtalho('mes')">Este mês</button>
            <button type="button" class="pill" [class.active]="atalho === '7d'" (click)="aplicarAtalho('7d')">Últimos 7 dias</button>
            <button type="button" class="pill" [class.active]="atalho === 'ano'" (click)="aplicarAtalho('ano')">Este ano</button>
          </div>
          <div class="date-inputs">
            <input class="input" type="date" [value]="inicio" (change)="inicio = $any($event.target).value; atalho = 'custom'; page = 0; carregar()" aria-label="Início" />
            <input class="input" type="date" [value]="fim" (change)="fim = $any($event.target).value; atalho = 'custom'; page = 0; carregar()" aria-label="Fim" />
          </div>
        </div>
      </div>

      @if (carregando) {
        <div class="skeleton" style="height: 220px; margin-bottom: 18px;"></div>
        <div class="skeleton" style="height: 240px;"></div>
      } @else if (erro) {
        <div class="state-box erro" role="alert">
          <span class="state-icon">⚠️</span>
          <h3>Erro ao carregar ranking</h3>
          <p>{{ erro }}</p>
        </div>
      } @else if (!itens.length) {
        <div class="state-box">
          <span class="state-icon">🏆</span>
          <h3>Nenhum resultado no período</h3>
          <p>Apostas liquidadas (ganhas ou perdidas) no período selecionado aparecem aqui.</p>
        </div>
      } @else {
        <!-- Podium Top 3 -->
        @if (page === 0 && itens.length > 0) {
          <div class="podium">
            @for (pos of [1, 0, 2]; track pos) {
              @if (itens[pos]; as item) {
                <article class="podium-card" [class]="'rank-' + item.posicao">
                  <div class="medal">
                    {{ item.posicao === 1 ? '🥇' : item.posicao === 2 ? '🥈' : '🥉' }}
                  </div>
                  <div class="podium-avatar">{{ iniciais(item.apostadorNome) }}</div>
                  <h3>{{ item.apostadorNome }}</h3>
                  <strong class="mono podium-lucro" [class.text-emerald]="item.lucro >= 0" [class.text-rose]="item.lucro < 0">
                    {{ item.lucro >= 0 ? '+' : '' }} R$ {{ item.lucro | number:'1.2-2' }}
                  </strong>
                  <div class="podium-stats mono">
                    <span>{{ item.quantidadeApostas }} aposta(s)</span>
                    <span>Prêmios R$ {{ item.totalPremios | number:'1.2-2' }}</span>
                  </div>
                </article>
              }
            }
          </div>
        }

        <!-- Full Table -->
        <div class="panel table-wrap">
          <div class="lb-row lb-head">
            <span>Pos.</span>
            <span>Apostador</span>
            <span>Apostas</span>
            <span>Apostado</span>
            <span>Prêmios</span>
            <span style="text-align: right;">Lucro</span>
          </div>
          @for (item of itens; track item.apostadorId) {
            <div class="lb-row">
              <span class="mono pos-badge" [class.top]="item.posicao <= 3">#{{ item.posicao }}</span>
              <div class="player-cell">
                <span class="mini-avatar">{{ iniciais(item.apostadorNome) }}</span>
                <strong>{{ item.apostadorNome }}</strong>
              </div>
              <span class="mono text-muted">{{ item.quantidadeApostas }}</span>
              <span class="mono">R$ {{ item.totalApostado | number:'1.2-2' }}</span>
              <span class="mono">R$ {{ item.totalPremios | number:'1.2-2' }}</span>
              <span style="text-align: right;">
                <span class="badge" [class.ganha]="item.lucro >= 0" [class.perdida]="item.lucro < 0">
                  <span class="mono">{{ item.lucro >= 0 ? '+' : '' }} R$ {{ item.lucro | number:'1.2-2' }}</span>
                </span>
              </span>
            </div>
          }
        </div>

        @if (totalPages > 1) {
          <div class="pagination">
            <span>Página <strong>{{ page + 1 }}</strong> de <strong>{{ totalPages }}</strong> · {{ totalElements }} apostadores</span>
            <div class="pagination-controls">
              <button type="button" class="btn btn-ghost btn-sm" [disabled]="page === 0" (click)="page = page - 1; carregar()">Anterior</button>
              <button type="button" class="btn btn-ghost btn-sm" [disabled]="page + 1 >= totalPages" (click)="page = page + 1; carregar()">Próxima</button>
            </div>
          </div>
        }
      }
    </section>
  `,
  styles: `
    .period-bar { display: grid; gap: 10px; justify-items: end; }
    .date-inputs { display: flex; gap: 8px; flex-wrap: wrap; }
    .date-inputs .input { width: auto; }
    .podium {
      display: grid;
      grid-template-columns: repeat(3, minmax(0, 1fr));
      gap: 16px;
      align-items: end;
      margin-bottom: 24px;
    }
    .podium-card {
      padding: 24px 18px;
      border-radius: var(--radius-lg);
      border: 1px solid var(--border-strong);
      background: linear-gradient(180deg, rgba(22, 30, 56, 0.92), rgba(10, 14, 28, 0.96));
      text-align: center;
      display: grid;
      justify-items: center;
      gap: 10px;
    }
    .podium-card.rank-1 {
      padding-top: 34px;
      padding-bottom: 30px;
      border-color: rgba(245, 185, 66, 0.58);
      box-shadow: var(--shadow-glow-gold);
      background: radial-gradient(circle at 50% 0%, rgba(245, 185, 66, 0.2), transparent 60%), linear-gradient(180deg, #1b2442, #0d1326);
    }
    .podium-card.rank-2 { border-color: rgba(203, 213, 225, 0.42); }
    .podium-card.rank-3 { border-color: rgba(217, 119, 6, 0.42); }
    .medal { font-size: 2rem; line-height: 1; }
    .podium-avatar {
      width: 56px; height: 56px; border-radius: 50%; display: grid; place-items: center;
      background: linear-gradient(135deg, var(--violet), var(--emerald)); color: #051610;
      font-weight: 800; font-size: 1.15rem;
    }
    .podium-card h3 { margin: 0; font-size: 1.05rem; }
    .podium-lucro { font-size: 1.35rem; font-weight: 800; }
    .podium-stats { display: flex; gap: 10px; flex-wrap: wrap; justify-content: center; color: var(--text-muted); font-size: 0.74rem; }
    .table-wrap { overflow-x: auto; }
    .lb-row {
      display: grid;
      grid-template-columns: 64px minmax(180px, 1fr) 80px 130px 130px 150px;
      gap: 12px;
      align-items: center;
      padding: 14px 18px;
      border-bottom: 1px solid var(--border);
      min-width: 720px;
    }
    .lb-row:last-child { border-bottom: 0; }
    .lb-head { background: rgba(6, 9, 19, 0.65); color: var(--text-muted); font-size: 0.72rem; font-weight: 800; text-transform: uppercase; letter-spacing: 0.08em; }
    .pos-badge { font-weight: 800; color: var(--text-secondary); }
    .pos-badge.top { color: var(--gold); }
    .player-cell { display: flex; align-items: center; gap: 10px; }
    .mini-avatar { width: 32px; height: 32px; border-radius: 50%; display: grid; place-items: center; background: var(--violet-soft); color: #c9bcff; font-size: 0.72rem; font-weight: 800; }
    @media (max-width: 820px) {
      .period-bar { justify-items: start; }
      .podium { grid-template-columns: 1fr; }
    }
  `,
})
export class RankingComponent implements OnInit {
  private readonly cassino = inject(CassinoService);
  private readonly cdr = inject(ChangeDetectorRef);

  itens: RankingItem[] = [];
  atalho: 'mes' | '7d' | 'ano' | 'custom' = 'mes';
  inicio = '';
  fim = '';
  page = 0;
  readonly size = 20;
  totalElements = 0;
  totalPages = 0;
  carregando = true;
  erro = '';

  ngOnInit(): void {
    this.aplicarAtalho('mes');
  }

  iniciais(nome: string): string {
    return getIniciais(nome);
  }

  aplicarAtalho(tipo: 'mes' | '7d' | 'ano'): void {
    this.atalho = tipo;
    const hoje = new Date();
    const fmt = (d: Date) =>
      `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
    if (tipo === 'mes') {
      this.inicio = '';
      this.fim = '';
    } else if (tipo === '7d') {
      const inicio = new Date(hoje.getTime() - 6 * 86400000);
      this.inicio = fmt(inicio);
      this.fim = fmt(hoje);
    } else {
      this.inicio = `${hoje.getFullYear()}-01-01`;
      this.fim = `${hoje.getFullYear()}-12-31`;
    }
    this.page = 0;
    this.carregar();
  }

  carregar(): void {
    this.carregando = true;
    this.erro = '';
    this.cassino
      .listarRanking({ inicio: this.inicio, fim: this.fim, page: this.page, size: this.size })
      .subscribe({
        next: (res) => {
          this.itens = res.content;
          this.totalElements = res.totalElements;
          this.totalPages = res.totalPages;
          this.carregando = false;
          this.cdr.markForCheck();
        },
        error: (err) => {
          this.erro = extrairErroMensagem(err, 'Não foi possível carregar o ranking.');
          this.carregando = false;
          this.cdr.markForCheck();
        },
      });
  }
}
