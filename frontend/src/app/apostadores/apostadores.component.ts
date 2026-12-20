import { CommonModule, DatePipe, DecimalPipe } from '@angular/common';
import { ChangeDetectorRef, Component, inject, OnInit } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Apostador, Transacao } from '../api.models';
import { CassinoService } from '../cassino.service';
import { ConfirmDialogService } from '../shared/confirm-dialog.service';
import { extrairErroMensagem, getIniciais } from '../shared/sport-meta';
import { ToastService } from '../shared/toast.service';

@Component({
  standalone: true,
  imports: [CommonModule, DatePipe, DecimalPipe, ReactiveFormsModule],
  template: `
    <section class="page-shell page-shell-narrow">
      <div class="page-header">
        <div>
          <p class="page-eyebrow">🛡️ Administração</p>
          <h1 class="page-title">Gestão de Apostadores</h1>
          <p class="page-subtitle">CRUD completo, limite diário (RF08) e consulta de extrato por jogador.</p>
        </div>
        <button type="button" class="btn btn-primary" (click)="abrirNovo()">+ Novo Apostador</button>
      </div>

      <div class="kpi-grid">
        <div class="kpi-card">
          <span class="kpi-label">Total Cadastrados</span>
          <span class="kpi-value">{{ totalElements }}</span>
        </div>
        <div class="kpi-card">
          <span class="kpi-label">Com Limite Diário</span>
          <span class="kpi-value violet">{{ qtdComLimite }}</span>
        </div>
        <div class="kpi-card">
          <span class="kpi-label">Saldo Total na Página</span>
          <span class="kpi-value emerald">R$ {{ somaSaldos | number:'1.2-2' }}</span>
        </div>
      </div>

      <div class="panel search-bar">
        <input
          class="input"
          type="search"
          placeholder="Buscar apostador por nome..."
          [value]="nomeBusca"
          (input)="nomeBusca = $any($event.target).value; page = 0; carregar()" />
      </div>

      @if (carregando) {
        <div style="display: grid; gap: 10px;">
          @for (i of [1, 2, 3, 4]; track i) {
            <div class="skeleton" style="height: 76px;"></div>
          }
        </div>
      } @else if (erro) {
        <div class="state-box erro" role="alert">
          <span class="state-icon">⚠️</span>
          <h3>Erro ao carregar apostadores</h3>
          <p>{{ erro }}</p>
        </div>
      } @else if (!apostadores.length) {
        <div class="state-box">
          <span class="state-icon">👥</span>
          <h3>Nenhum apostador encontrado</h3>
          <p>Altere o filtro de busca ou cadastre um novo apostador.</p>
        </div>
      } @else {
        <div class="list-grid">
          @for (a of apostadores; track a.id) {
            <article class="panel player-card">
              <div class="player-info">
                <span class="player-avatar">{{ iniciais(a.nome) }}</span>
                <div>
                  <strong>{{ a.nome }} <span class="mono text-muted" style="font-size: 0.74rem;">#{{ a.id }}</span></strong>
                  <small>{{ a.email }} · Nasc. {{ a.dataNascimento | date:'dd/MM/yyyy' }}</small>
                </div>
              </div>

              <div class="player-stat">
                <small>Saldo</small>
                <strong class="mono text-emerald">R$ {{ a.saldo | number:'1.2-2' }}</strong>
              </div>

              <div class="player-stat">
                <small>Limite Diário</small>
                <strong class="mono" [class.text-gold]="a.limiteDiario" [class.text-muted]="!a.limiteDiario">
                  {{ a.limiteDiario ? ('R$ ' + (a.limiteDiario | number:'1.2-2')) : 'Não definido' }}
                </strong>
              </div>

              <div class="player-actions">
                <button type="button" class="btn btn-ghost btn-sm" (click)="abrirExtrato(a)">Extrato</button>
                <button type="button" class="btn btn-ghost btn-sm" (click)="abrirLimite(a)">Limite</button>
                <button type="button" class="btn btn-ghost btn-sm" (click)="abrirEditar(a)">Editar</button>
                <button type="button" class="btn btn-danger btn-sm" (click)="confirmarExcluir(a)">Excluir</button>
              </div>
            </article>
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

    <!-- Modal: Criar / Editar Apostador -->
    @if (modalFormAberto) {
      <div class="modal-backdrop" (click)="modalFormAberto = false">
        <div class="modal-card" role="dialog" aria-modal="true" (click)="$event.stopPropagation()">
          <div class="modal-header">
            <h2>{{ editando ? 'Editar Apostador' : 'Novo Apostador' }}</h2>
            <button type="button" class="btn btn-ghost btn-sm" (click)="modalFormAberto = false">×</button>
          </div>
          <form [formGroup]="form" (ngSubmit)="salvar()" style="display: grid; gap: 14px;">
            <div class="field">
              <label for="ap-nome">Nome completo</label>
              <input id="ap-nome" class="input" formControlName="nome" />
            </div>
            <div class="field">
              <label for="ap-email">E-mail</label>
              <input id="ap-email" class="input" type="email" formControlName="email" />
            </div>
            <div class="field">
              <label for="ap-nasc">Data de nascimento (mín. 18 anos · RN01)</label>
              <input id="ap-nasc" class="input" type="date" formControlName="dataNascimento" />
            </div>
            <div class="modal-actions">
              <button type="button" class="btn btn-ghost" (click)="modalFormAberto = false">Cancelar</button>
              <button type="submit" class="btn btn-primary" [disabled]="form.invalid">Salvar</button>
            </div>
          </form>
        </div>
      </div>
    }

    <!-- Modal: Limite Diário -->
    @if (apostadorLimite; as a) {
      <div class="modal-backdrop" (click)="apostadorLimite = null">
        <div class="modal-card" role="dialog" aria-modal="true" (click)="$event.stopPropagation()">
          <div class="modal-header">
            <h2>Limite Diário · {{ a.nome }}</h2>
            <button type="button" class="btn btn-ghost btn-sm" (click)="apostadorLimite = null">×</button>
          </div>
          <form [formGroup]="limiteForm" (ngSubmit)="salvarLimite()" style="display: grid; gap: 14px;">
            <div class="field">
              <label for="lim-val">Valor máximo diário (R$)</label>
              <input id="lim-val" class="input mono" type="number" min="1" step="0.01" formControlName="valor" />
            </div>
            <div class="modal-actions">
              @if (a.limiteDiario) {
                <button type="button" class="btn btn-danger" (click)="removerLimite()">Remover limite</button>
              }
              <button type="button" class="btn btn-ghost" (click)="apostadorLimite = null">Cancelar</button>
              <button type="submit" class="btn btn-primary" [disabled]="limiteForm.invalid">Salvar</button>
            </div>
          </form>
        </div>
      </div>
    }

    <!-- Modal: Extrato -->
    @if (apostadorExtrato; as a) {
      <div class="modal-backdrop" (click)="apostadorExtrato = null">
        <div class="modal-card modal-card-wide" role="dialog" aria-modal="true" (click)="$event.stopPropagation()">
          <div class="modal-header">
            <div>
              <h2>Extrato · {{ a.nome }}</h2>
              <p class="page-subtitle">Saldo atual: R$ {{ a.saldo | number:'1.2-2' }}</p>
            </div>
            <button type="button" class="btn btn-ghost btn-sm" (click)="apostadorExtrato = null">×</button>
          </div>
          @if (!extrato.length) {
            <p class="text-muted" style="text-align: center; padding: 20px 0;">Nenhuma movimentação registrada.</p>
          } @else {
            <div style="display: grid; gap: 8px;">
              @for (t of extrato; track t.id) {
                <div class="extrato-row">
                  <span class="badge" [class]="t.tipo.toLowerCase()">{{ t.tipo }}</span>
                  <span class="text-muted" style="font-size: 0.78rem;">{{ t.dataHora | date:'dd/MM/yyyy HH:mm' }}</span>
                  <strong class="mono" [class.text-emerald]="t.tipo !== 'APOSTA'" [class.text-rose]="t.tipo === 'APOSTA'">
                    {{ t.tipo === 'APOSTA' ? '-' : '+' }} R$ {{ t.valor | number:'1.2-2' }}
                  </strong>
                  <small class="mono text-muted">Após: R$ {{ t.saldoApos | number:'1.2-2' }}</small>
                </div>
              }
            </div>
          }
        </div>
      </div>
    }
  `,
  styles: `
    .search-bar { padding: 12px; margin-bottom: 18px; }
    .list-grid { display: grid; gap: 10px; }
    .player-card {
      padding: 16px 18px;
      display: grid;
      grid-template-columns: minmax(220px, 1.4fr) 130px 140px auto;
      gap: 16px;
      align-items: center;
    }
    .player-info { display: flex; align-items: center; gap: 12px; }
    .player-avatar {
      width: 40px; height: 40px; border-radius: 50%; display: grid; place-items: center;
      background: linear-gradient(135deg, var(--violet), #3e2bb8); color: #fff; font-weight: 800; font-size: 0.85rem; flex-shrink: 0;
    }
    .player-info strong { display: block; font-size: 0.94rem; }
    .player-info small { color: var(--text-muted); font-size: 0.78rem; }
    .player-stat small { display: block; color: var(--text-muted); font-size: 0.7rem; text-transform: uppercase; letter-spacing: 0.05em; }
    .player-stat strong { display: block; margin-top: 2px; font-size: 0.94rem; }
    .player-actions { display: flex; gap: 6px; flex-wrap: wrap; justify-content: flex-end; }
    .extrato-row {
      display: grid; grid-template-columns: 96px 1fr auto auto; gap: 12px; align-items: center;
      padding: 10px 12px; border-radius: 10px; border: 1px solid var(--border); background: rgba(6,9,19,0.6);
    }
    @media (max-width: 960px) {
      .player-card { grid-template-columns: 1fr; align-items: start; }
      .player-actions { justify-content: flex-start; }
    }
  `,
})
export class ApostadoresComponent implements OnInit {
  private readonly cassino = inject(CassinoService);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmDialogService);
  private readonly fb = inject(FormBuilder);
  private readonly cdr = inject(ChangeDetectorRef);

  apostadores: Apostador[] = [];
  nomeBusca = '';
  page = 0;
  readonly size = 10;
  totalElements = 0;
  totalPages = 0;
  carregando = true;
  erro = '';

  modalFormAberto = false;
  editando: Apostador | null = null;
  apostadorLimite: Apostador | null = null;
  apostadorExtrato: Apostador | null = null;
  extrato: Transacao[] = [];

  readonly form = this.fb.nonNullable.group({
    nome: ['', [Validators.required, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(150)]],
    dataNascimento: ['', Validators.required],
  });

  readonly limiteForm = this.fb.nonNullable.group({
    valor: [500, [Validators.required, Validators.min(1)]],
  });

  ngOnInit(): void {
    this.carregar();
  }

  get qtdComLimite(): number {
    return this.apostadores.filter((a) => a.limiteDiario !== null).length;
  }

  get somaSaldos(): number {
    return this.apostadores.reduce((acc, a) => acc + a.saldo, 0);
  }

  iniciais(nome: string): string {
    return getIniciais(nome);
  }

  carregar(): void {
    this.carregando = true;
    this.erro = '';
    this.cassino.listarApostadores(this.page, this.size, this.nomeBusca).subscribe({
      next: (res) => {
        this.apostadores = res.content;
        this.totalElements = res.totalElements;
        this.totalPages = res.totalPages;
        this.carregando = false;
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.erro = extrairErroMensagem(err, 'Não foi possível carregar os apostadores.');
        this.carregando = false;
        this.cdr.markForCheck();
      },
    });
  }

  abrirNovo(): void {
    this.editando = null;
    this.form.reset();
    this.modalFormAberto = true;
  }

  abrirEditar(a: Apostador): void {
    this.editando = a;
    this.form.setValue({ nome: a.nome, email: a.email, dataNascimento: a.dataNascimento });
    this.modalFormAberto = true;
  }

  salvar(): void {
    if (this.form.invalid) return;
    const body = this.form.getRawValue();
    const obs$ = this.editando
      ? this.cassino.atualizarApostador(this.editando.id, body)
      : this.cassino.criarApostador(body);
    obs$.subscribe({
      next: () => {
        this.modalFormAberto = false;
        this.toast.success(this.editando ? 'Apostador atualizado!' : 'Apostador cadastrado!');
        this.carregar();
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.toast.error('Erro ao salvar', extrairErroMensagem(err, 'Verifique os dados (RN01).'));
        this.cdr.markForCheck();
      },
    });
  }

  abrirLimite(a: Apostador): void {
    this.apostadorLimite = a;
    this.limiteForm.setValue({ valor: a.limiteDiario ?? 500 });
  }

  salvarLimite(): void {
    if (!this.apostadorLimite || this.limiteForm.invalid) return;
    const id = this.apostadorLimite.id;
    this.cassino.definirLimiteDiario(id, this.limiteForm.getRawValue().valor).subscribe({
      next: () => {
        this.apostadorLimite = null;
        this.toast.success('Limite diário atualizado!');
        this.carregar();
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.toast.error('Erro ao salvar limite', extrairErroMensagem(err, 'Tente novamente.'));
        this.cdr.markForCheck();
      },
    });
  }

  removerLimite(): void {
    if (!this.apostadorLimite) return;
    this.cassino.definirLimiteDiario(this.apostadorLimite.id, null).subscribe({
      next: () => {
        this.apostadorLimite = null;
        this.toast.info('Limite diário removido.');
        this.carregar();
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.toast.error('Erro ao remover limite', extrairErroMensagem(err, 'Tente novamente.'));
        this.cdr.markForCheck();
      },
    });
  }

  abrirExtrato(a: Apostador): void {
    this.apostadorExtrato = a;
    this.extrato = [];
    this.cassino.listarExtrato(a.id, { page: 0, size: 20 }).subscribe({
      next: (res) => {
        this.extrato = res.content;
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.toast.error('Erro ao carregar extrato', extrairErroMensagem(err, 'Tente novamente.'));
        this.cdr.markForCheck();
      },
    });
  }

  async confirmarExcluir(a: Apostador): Promise<void> {
    const ok = await this.confirm.confirm({
      title: 'Excluir apostador',
      message: `Deseja realmente excluir "${a.nome}"? Apostadores com apostas ou transações vinculadas não podem ser excluídos (409).`,
      confirmLabel: 'Excluir',
      tone: 'danger',
    });
    if (!ok) return;
    this.cassino.excluirApostador(a.id).subscribe({
      next: () => {
        this.toast.success('Apostador excluído!', a.nome);
        this.carregar();
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.toast.error('Exclusão bloqueada', extrairErroMensagem(err, 'Possui registros vinculados.'));
        this.cdr.markForCheck();
      },
    });
  }
}
