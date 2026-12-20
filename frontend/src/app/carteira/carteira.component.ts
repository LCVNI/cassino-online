import { CommonModule, DatePipe, DecimalPipe } from '@angular/common';
import { Component, inject, OnInit } from '@angular/core';
import { ReactiveFormsModule, FormBuilder, Validators } from '@angular/forms';
import { AuthService } from '../auth/auth.service';
import { Apostador, Transacao } from '../api.models';
import { CassinoService } from '../cassino.service';

@Component({
  standalone: true,
  imports: [CommonModule, DatePipe, DecimalPipe, ReactiveFormsModule],
  template: `
    <section class="page">
      <div class="heading"><div><p class="eyebrow">Créditos fictícios</p><h1>Minha carteira</h1></div></div>
      @if (apostador) {
        <div class="saldo"><span>Saldo disponível</span><strong>R$ {{ apostador.saldo | number:'1.2-2' }}</strong></div>
      }
      <form class="deposito" [formGroup]="form" (ngSubmit)="depositar()">
        <h2>Depositar créditos</h2>
        <input type="number" min="0.01" max="10000" step="0.01" formControlName="valor" placeholder="Valor do depósito" />
        <button type="submit" [disabled]="form.invalid">Depositar</button>
      </form>
      <h2>Extrato</h2>
      @if (carregando) { <p class="estado">Carregando extrato...</p> }
      @else if (!transacoes.length) { <p class="estado">Nenhuma movimentação encontrada.</p> }
      @else {
        <div class="lista">
          @for (t of transacoes; track t.id) {
            <article><div><b>{{ t.tipo }}</b><small>{{ t.dataHora | date:'dd/MM/yyyy HH:mm' }}</small></div><strong [class.entrada]="t.tipo !== 'APOSTA'">R$ {{ t.valor | number:'1.2-2' }}</strong><span>Saldo após R$ {{ t.saldoApos | number:'1.2-2' }}</span></article>
          }
        </div>
      }
      @if (mensagem) { <p class="mensagem" role="status">{{ mensagem }}</p> }
    </section>
  `,
  styles: `
    .page{max-width:900px;margin:auto;padding:48px 24px}.eyebrow{color:#9a8cff;text-transform:uppercase;font-size:.78rem;font-weight:800}.saldo{border:1px solid #303a57;border-radius:14px;background:linear-gradient(135deg,#7357ff,#2e3b72);padding:24px}.saldo span{display:block;color:#dfe3ef}.saldo strong{display:block;font-size:2rem;margin-top:8px}.deposito{display:grid;grid-template-columns:1fr 180px;gap:12px;border:1px solid #20283c;border-radius:14px;background:#111729;padding:18px;margin:18px 0}.deposito h2{grid-column:1/-1;margin:0}input,button{border:1px solid #303a57;border-radius:8px;padding:11px}.deposito input{background:#090d1a;color:#fff}.deposito button{background:#7357ff;color:#fff;border:0}.lista{display:grid;gap:8px}.lista article{display:grid;grid-template-columns:1fr auto;gap:4px;border:1px solid #20283c;border-radius:10px;background:#111729;padding:14px}.lista small,.lista span{display:block;color:#9fa7bb}.lista article>strong{grid-row:1/3}.entrada{color:#67d9a0}.estado{border:1px dashed #303a57;border-radius:12px;padding:32px;text-align:center}.mensagem{color:#67d9a0}@media(max-width:600px){.deposito{grid-template-columns:1fr}}
  `,
})
export class CarteiraComponent implements OnInit {
  private readonly cassino = inject(CassinoService);
  private readonly auth = inject(AuthService);
  private readonly fb = inject(FormBuilder);
  apostador: Apostador | null = null;
  transacoes: Transacao[] = [];
  carregando = true;
  mensagem = '';
  readonly form = this.fb.nonNullable.group({ valor: [100, [Validators.required, Validators.min(0.01), Validators.max(10000)]] });

  ngOnInit() {
    const id = this.auth.usuario()?.apostadorId;
    if (!id) { this.carregando = false; return; }
    this.carregar(id);
  }

  carregar(id: number) {
    this.cassino.buscarApostador(id).subscribe({
      next: (apostador) => this.apostador = apostador,
      error: () => this.mensagem = 'Não foi possível carregar o saldo.',
    });
    this.cassino.listarExtrato(id).subscribe({
      next: (page) => { this.transacoes = page.content; this.carregando = false; },
      error: () => this.carregando = false,
    });
  }

  depositar() {
    const id = this.auth.usuario()?.apostadorId;
    if (!id || this.form.invalid) return;
    this.cassino.depositar(id, this.form.getRawValue().valor).subscribe({
      next: () => {
        this.mensagem = 'Depósito realizado com sucesso.';
        this.carregar(id);
      },
      error: (error) => this.mensagem = error.error?.mensagem ?? 'Não foi possível realizar o depósito.',
    });
  }
}
