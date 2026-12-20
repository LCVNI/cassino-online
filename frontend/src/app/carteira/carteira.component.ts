import { CommonModule, DatePipe, DecimalPipe } from '@angular/common';
import { ChangeDetectorRef, Component, inject, OnInit } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Apostador, LimiteDiarioResumo, Transacao } from '../api.models';
import { AuthService } from '../auth/auth.service';
import { CassinoService } from '../cassino.service';
import { ConfirmDialogService } from '../shared/confirm-dialog.service';
import { extrairErroMensagem } from '../shared/sport-meta';
import { ToastService } from '../shared/toast.service';

@Component({
  standalone: true,
  imports: [CommonModule, DatePipe, DecimalPipe, ReactiveFormsModule, RouterLink],
  template: `
    <section class="page-shell page-shell-narrow">
      <div class="page-header">
        <div>
          <p class="page-eyebrow">💳 Créditos Fictícios</p>
          <h1 class="page-title">Minha Carteira</h1>
          <p class="page-subtitle">Deposite créditos, acompanhe seu extrato e controle seu limite diário (RF06 & RF08).</p>
        </div>
        <a routerLink="/eventos" class="btn btn-ghost">Ir para o Lobby</a>
      </div>

      @if (!apostadorId) {
        <div class="state-box">
          <span class="state-icon">🛡️</span>
          <h3>Carteira disponível apenas para apostadores</h3>
          <p>Como administrador, você pode visualizar e gerenciar os saldos na aba Apostadores.</p>
          <a routerLink="/apostadores" class="btn btn-primary btn-sm" style="margin-top: 16px;">Gerenciar Apostadores</a>
        </div>
      } @else {
        <div class="wallet-grid">
          <!-- Virtual Casino Card -->
          <div class="balance-card">
            <div class="balance-card-top">
              <span class="card-brand">ROYALBET · VIP</span>
              <span class="card-chip">FICTÍCIO</span>
            </div>
            <div class="balance-amount">
              <small>Saldo disponível</small>
              <strong class="mono">R$ {{ (apostador?.saldo ?? 0) | number:'1.2-2' }}</strong>
            </div>
            <div class="balance-card-bottom">
              <span>{{ apostador?.nome || auth.usuario()?.username }}</span>
              <span class="mono">ID #{{ apostadorId }}</span>
            </div>
          </div>

          <!-- Deposit Box -->
          <form class="panel action-card" [formGroup]="depositoForm" (ngSubmit)="depositar()">
            <h2>⚡ Depositar Créditos</h2>
            <p class="card-sub">Valor entre R$ 0,01 e R$ 10.000,00 por operação.</p>

            <div class="preset-row">
              @for (preset of [50, 100, 250, 500, 1000]; track preset) {
                <button type="button" class="pill mono" (click)="depositoForm.controls.valor.setValue(preset)">
                  +R$ {{ preset }}
                </button>
              }
            </div>

            <div class="deposit-input-row">
              <input class="input mono" type="number" min="0.01" max="10000" step="0.01" formControlName="valor" placeholder="Valor" />
              <button type="submit" class="btn btn-primary" [disabled]="depositoForm.invalid || depositando">
                {{ depositando ? 'Creditando...' : 'Depositar' }}
              </button>
            </div>
          </form>
        </div>

        <!-- Responsible Gaming: Limite Diário (RF08) -->
        <div class="panel limit-card">
          <div class="limit-head">
            <div>
              <h2>🛡️ Limite Diário · Jogo Responsável</h2>
              <p class="card-sub">
                Apostado hoje:
                <strong class="mono text-primary">R$ {{ (resumoLimite?.apostadoHoje ?? 0) | number:'1.2-2' }}</strong>
                @if (resumoLimite?.limiteDiario) {
                  de <strong class="mono text-gold">R$ {{ resumoLimite!.limiteDiario! | number:'1.2-2' }}</strong>
                  · Disponível: <strong class="mono text-emerald">R$ {{ (resumoLimite?.disponivel ?? 0) | number:'1.2-2' }}</strong>
                } @else {
                  · Sem limite diário ativo
                }
              </p>
            </div>
          </div>

          @if (resumoLimite?.limiteDiario) {
            <div class="progress-track" aria-label="Uso do limite diário">
              <div
                class="progress-fill"
                [class.warn]="percentualLimite() >= 80"
                [style.width.%]="percentualLimite()">
              </div>
            </div>
          }

          <form class="limit-form" [formGroup]="limiteForm" (ngSubmit)="salvarLimite()">
            <input class="input mono" type="number" min="1" step="0.01" formControlName="valor" placeholder="Definir novo limite diário (R$)" />
            <button type="submit" class="btn btn-violet" [disabled]="limiteForm.invalid">Salvar limite</button>
            @if (resumoLimite?.limiteDiario) {
              <button type="button" class="btn btn-danger" (click)="removerLimite()">Remover limite</button>
            }
          </form>
        </div>

        <!-- Extrato -->
        <div class="panel extrato-card">
          <div class="extrato-head">
            <h2>📊 Extrato de Movimentações</h2>
            <div class="extrato-filters">
              <select class="select" [value]="tipo" (change)="tipo = $any($event.target).value; page = 0; carregarExtrato()">
                <option value="">Todos os tipos</option>
                <option value="DEPOSITO">Depósito</option>
                <option value="APOSTA">Aposta</option>
                <option value="PREMIO">Prêmio</option>
                <option value="ESTORNO">Estorno</option>
              </select>
              <input class="input" type="date" [value]="inicio" (change)="inicio = $any($event.target).value; page = 0; carregarExtrato()" aria-label="Data inicial" />
              <input class="input" type="date" [value]="fim" (change)="fim = $any($event.target).value; page = 0; carregarExtrato()" aria-label="Data final" />
            </div>
          </div>

          @if (carregando) {
            <div style="display: grid; gap: 8px;">
              @for (i of [1, 2, 3, 4]; track i) {
                <div class="skeleton" style="height: 54px;"></div>
              }
            </div>
          } @else if (!transacoes.length) {
            <div class="state-box" style="margin-top: 8px;">
              <span class="state-icon">🧾</span>
              <h3>Nenhuma movimentação encontrada</h3>
              <p>Ajuste os filtros ou realize seu primeiro depósito de créditos fictícios.</p>
            </div>
          } @else {
            <div class="tx-list">
              @for (t of transacoes; track t.id) {
                <div class="tx-row">
                  <div class="tx-left">
                    <span class="badge" [class]="t.tipo.toLowerCase()">{{ t.tipo }}</span>
                    <div>
                      <strong>
                        {{ descricaoTipo(t.tipo) }}
                        @if (t.apostaId) { <span class="mono text-muted">· Aposta #{{ t.apostaId }}</span> }
                      </strong>
                      <small>{{ t.dataHora | date:'dd/MM/yyyy · HH:mm' }}</small>
                    </div>
                  </div>
                  <div class="tx-right">
                    <strong class="mono" [class.text-emerald]="t.tipo !== 'APOSTA'" [class.text-rose]="t.tipo === 'APOSTA'">
                      {{ t.tipo === 'APOSTA' ? '-' : '+' }} R$ {{ t.valor | number:'1.2-2' }}
                    </strong>
                    <small class="mono">Saldo após: R$ {{ t.saldoApos | number:'1.2-2' }}</small>
                  </div>
                </div>
              }
            </div>

            @if (totalPages > 1) {
              <div class="pagination">
                <span>Página <strong>{{ page + 1 }}</strong> de <strong>{{ totalPages }}</strong> · {{ totalElements }} registros</span>
                <div class="pagination-controls">
                  <button type="button" class="btn btn-ghost btn-sm" [disabled]="page === 0" (click)="page = page - 1; carregarExtrato()">Anterior</button>
                  <button type="button" class="btn btn-ghost btn-sm" [disabled]="page + 1 >= totalPages" (click)="page = page + 1; carregarExtrato()">Próxima</button>
                </div>
              </div>
            }
          }
        </div>
      }
    </section>
  `,
  styles: `
    .wallet-grid { display: grid; grid-template-columns: 1.05fr 1fr; gap: 18px; margin-bottom: 18px; }
    .balance-card {
      padding: 26px;
      border-radius: var(--radius-lg);
      background:
        radial-gradient(circle at 90% 10%, rgba(245, 185, 66, 0.24), transparent 50%),
        linear-gradient(135deg, #16302a, #0e172d 55%, #2b1d59);
      border: 1px solid rgba(0, 231, 133, 0.35);
      box-shadow: 0 22px 48px rgba(0, 0, 0, 0.42);
      display: flex;
      flex-direction: column;
      justify-content: space-between;
      min-height: 205px;
    }
    .balance-card-top, .balance-card-bottom { display: flex; justify-content: space-between; align-items: center; }
    .card-brand { font-size: 0.78rem; font-weight: 800; letter-spacing: 0.14em; color: var(--gold); }
    .card-chip { font-size: 0.64rem; font-weight: 800; padding: 3px 8px; border-radius: 99px; background: rgba(255,255,255,0.1); color: #fff; }
    .balance-amount small { display: block; color: #b8c4dc; font-size: 0.82rem; }
    .balance-amount strong { display: block; font-size: clamp(1.9rem, 3.5vw, 2.6rem); color: var(--emerald); margin-top: 4px; }
    .balance-card-bottom { color: #d6dff2; font-size: 0.84rem; font-weight: 600; }
    .action-card, .limit-card, .extrato-card { padding: 22px; }
    .action-card h2, .limit-card h2, .extrato-card h2 { margin: 0; font-size: 1.08rem; }
    .card-sub { margin: 6px 0 0; color: var(--text-secondary); font-size: 0.84rem; }
    .preset-row { display: flex; flex-wrap: wrap; gap: 7px; margin: 16px 0 12px; }
    .deposit-input-row { display: grid; grid-template-columns: 1fr auto; gap: 10px; }
    .limit-card { margin-bottom: 18px; display: grid; gap: 14px; }
    .progress-track { height: 10px; border-radius: 99px; background: rgba(6, 9, 19, 0.8); border: 1px solid var(--border); overflow: hidden; }
    .progress-fill { height: 100%; background: linear-gradient(90deg, var(--emerald), #38bdf8); transition: width 0.3s ease; }
    .progress-fill.warn { background: linear-gradient(90deg, var(--gold), var(--rose)); }
    .limit-form { display: grid; grid-template-columns: 1fr auto auto; gap: 10px; }
    .extrato-head { display: flex; justify-content: space-between; align-items: center; gap: 12px; flex-wrap: wrap; margin-bottom: 16px; }
    .extrato-filters { display: flex; gap: 8px; flex-wrap: wrap; }
    .extrato-filters .select, .extrato-filters .input { width: auto; min-width: 140px; }
    .tx-list { display: grid; gap: 8px; }
    .tx-row { display: flex; justify-content: space-between; align-items: center; gap: 14px; padding: 13px 15px; border-radius: 12px; border: 1px solid var(--border); background: rgba(6, 9, 19, 0.6); }
    .tx-left { display: flex; align-items: center; gap: 12px; }
    .tx-left strong { display: block; font-size: 0.88rem; }
    .tx-left small, .tx-right small { display: block; color: var(--text-muted); font-size: 0.76rem; }
    .tx-right { text-align: right; }
    .tx-right strong { font-size: 0.96rem; }
    .text-primary { color: var(--text-primary); }
    @media (max-width: 860px) {
      .wallet-grid { grid-template-columns: 1fr; }
      .limit-form { grid-template-columns: 1fr; }
      .tx-row { flex-direction: column; align-items: flex-start; }
      .tx-right { text-align: left; }
    }
  `,
})
export class CarteiraComponent implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly cassino = inject(CassinoService);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmDialogService);
  private readonly fb = inject(FormBuilder);
  private readonly cdr = inject(ChangeDetectorRef);

  apostadorId: number | null = null;
  apostador: Apostador | null = null;
  resumoLimite: LimiteDiarioResumo | null = null;
  transacoes: Transacao[] = [];
  tipo = '';
  inicio = '';
  fim = '';
  page = 0;
  readonly size = 10;
  totalElements = 0;
  totalPages = 0;
  carregando = true;
  depositando = false;

  readonly depositoForm = this.fb.nonNullable.group({
    valor: [100, [Validators.required, Validators.min(0.01), Validators.max(10000)]],
  });

  readonly limiteForm = this.fb.nonNullable.group({
    valor: [500, [Validators.required, Validators.min(1)]],
  });

  ngOnInit(): void {
    this.apostadorId = this.auth.usuario()?.apostadorId ?? null;
    if (!this.apostadorId) {
      this.carregando = false;
      return;
    }
    this.carregarTudo();
  }

  carregarTudo(): void {
    if (!this.apostadorId) return;
    this.cassino.buscarApostador(this.apostadorId).subscribe({
      next: (a) => {
        this.apostador = a;
        this.cassino.saldoAtual.set(a.saldo);
        this.cassino.nomeApostador.set(a.nome);
        if (a.limiteDiario) {
          this.limiteForm.controls.valor.setValue(a.limiteDiario);
        }
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.toast.error('Erro ao carregar saldo', extrairErroMensagem(err, 'Tente novamente.'));
        this.cdr.markForCheck();
      },
    });
    this.cassino.consultarLimiteDiario(this.apostadorId).subscribe({
      next: (resumo) => {
        this.resumoLimite = resumo;
        this.cdr.markForCheck();
      },
    });
    this.carregarExtrato();
  }

  carregarExtrato(): void {
    if (!this.apostadorId) return;
    this.carregando = true;
    this.cassino
      .listarExtrato(this.apostadorId, {
        tipo: this.tipo,
        inicio: this.inicio,
        fim: this.fim,
        page: this.page,
        size: this.size,
      })
      .subscribe({
        next: (res) => {
          this.transacoes = res.content;
          this.totalElements = res.totalElements;
          this.totalPages = res.totalPages;
          this.carregando = false;
          this.cdr.markForCheck();
        },
        error: (err) => {
          this.carregando = false;
          this.toast.error('Erro no extrato', extrairErroMensagem(err, 'Verifique o período informado.'));
          this.cdr.markForCheck();
        },
      });
  }

  depositar(): void {
    if (!this.apostadorId || this.depositoForm.invalid) return;
    this.depositando = true;
    const valor = this.depositoForm.getRawValue().valor;
    this.cassino.depositar(this.apostadorId, valor).subscribe({
      next: () => {
        this.depositando = false;
        this.toast.success('Depósito creditado!', `+ R$ ${Number(valor).toFixed(2)} na sua carteira.`);
        this.page = 0;
        this.carregarTudo();
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.depositando = false;
        this.toast.error('Depósito recusado', extrairErroMensagem(err, 'Não foi possível realizar o depósito.'));
        this.cdr.markForCheck();
      },
    });
  }

  salvarLimite(): void {
    if (!this.apostadorId || this.limiteForm.invalid) return;
    const valor = this.limiteForm.getRawValue().valor;
    this.cassino.definirLimiteDiario(this.apostadorId, valor).subscribe({
      next: () => {
        this.toast.success('Limite diário salvo!', `Novo limite: R$ ${Number(valor).toFixed(2)}/dia.`);
        this.carregarTudo();
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.toast.error('Erro ao salvar limite', extrairErroMensagem(err, 'Tente novamente.'));
        this.cdr.markForCheck();
      },
    });
  }

  async removerLimite(): Promise<void> {
    if (!this.apostadorId) return;
    const ok = await this.confirm.confirm({
      title: 'Remover limite diário',
      message: 'Deseja desativar seu limite diário de apostas?',
      confirmLabel: 'Remover',
      tone: 'danger',
    });
    if (!ok) return;
    this.cassino.definirLimiteDiario(this.apostadorId, null).subscribe({
      next: () => {
        this.toast.info('Limite diário removido.');
        this.carregarTudo();
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.toast.error('Erro ao remover limite', extrairErroMensagem(err, 'Tente novamente.'));
        this.cdr.markForCheck();
      },
    });
  }

  percentualLimite(): number {
    const limite = this.resumoLimite?.limiteDiario;
    if (!limite || limite <= 0) return 0;
    return Math.min(100, Math.round(((this.resumoLimite?.apostadoHoje ?? 0) / limite) * 100));
  }

  descricaoTipo(tipo: Transacao['tipo']): string {
    switch (tipo) {
      case 'DEPOSITO': return 'Depósito de créditos';
      case 'APOSTA': return 'Aposta registrada';
      case 'PREMIO': return 'Prêmio recebido';
      case 'ESTORNO': return 'Estorno de aposta';
    }
  }
}
