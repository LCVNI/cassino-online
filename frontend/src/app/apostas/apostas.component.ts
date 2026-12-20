import { CommonModule, DatePipe, DecimalPipe } from '@angular/common';
import { Component, inject, OnInit } from '@angular/core';
import { ReactiveFormsModule, FormBuilder } from '@angular/forms';
import { Aposta } from '../api.models';
import { CassinoService } from '../cassino.service';

@Component({
  standalone: true,
  imports: [CommonModule, DatePipe, DecimalPipe, ReactiveFormsModule],
  template: `
    <section class="page">
      <div class="heading">
        <div><p class="eyebrow">Extrato esportivo</p><h1>Minhas apostas</h1></div>
        <select [value]="status" (change)="carregar(($any($event.target)).value)">
          <option value="">Todos os status</option>
          <option value="PENDENTE">Pendentes</option>
          <option value="GANHA">Ganhas</option>
          <option value="PERDIDA">Perdidas</option>
          <option value="ANULADA">Anuladas</option>
        </select>
      </div>
      @if (carregando) { <p class="estado">Carregando histórico...</p> }
      @else if (erro) { <p class="estado erro">{{ erro }}</p> }
      @else if (!apostas.length) { <p class="estado">Nenhuma aposta encontrada.</p> }
      @else {
        <div class="lista">
          @for (aposta of apostas; track aposta.id) {
            <article class="card">
              <div><span class="status" [class]="aposta.status.toLowerCase()">{{ aposta.status }}</span><small>{{ aposta.dataHora | date:'dd/MM/yyyy HH:mm' }}</small></div>
              <h2>{{ aposta.eventoParticipantes || 'Aposta múltipla' }}</h2>
              @if (aposta.multipla) {
                <ul>@for (selecao of aposta.selecoes; track selecao.opcaoId) { <li>{{ selecao.eventoParticipantes }} — {{ selecao.opcaoDescricao }} ({{ selecao.oddRegistrada }})</li> }</ul>
              } @else {
                <p>{{ aposta.opcaoDescricao }}</p>
              }
              <div class="numbers">
                <span>Valor <strong>R$ {{ aposta.valor | number:'1.2-2' }}</strong></span>
                <span>Odd <strong>{{ aposta.oddRegistrada | number:'1.2-2' }}</strong></span>
                <span>Retorno <strong>R$ {{ aposta.retornoPotencial | number:'1.2-2' }}</strong></span>
                @if (aposta.premio) { <span>Prêmio <strong>R$ {{ aposta.premio | number:'1.2-2' }}</strong></span> }
              </div>
            </article>
          }
        </div>
      }
    </section>
  `,
  styles: `
    .page{max-width:1180px;margin:auto;padding:48px 24px}.heading{display:flex;justify-content:space-between;align-items:end}.eyebrow{color:#9a8cff;text-transform:uppercase;font-size:.78rem;font-weight:800}.lista{display:grid;gap:12px}.card{border:1px solid #20283c;border-radius:14px;background:#111729;padding:18px}.card>div:first-child{display:flex;justify-content:space-between}.card h2{font-size:1.05rem;margin:16px 0 8px}.status{padding:5px 8px;border-radius:999px;font-size:.68rem;font-weight:800}.pendente{background:#3a3118;color:#ffcf70}.ganha{background:#173629;color:#67d9a0}.perdida,.anulada{background:#402328;color:#ff9b9b}.numbers{display:flex;gap:18px;flex-wrap:wrap;color:#aeb5ca}.numbers strong{display:block;color:#fff}.estado{border:1px dashed #303a57;border-radius:12px;padding:32px;text-align:center}.erro{color:#ff9b9b}small{color:#9fa7bb}select{border:1px solid #303a57;border-radius:8px;background:#111729;color:#fff;padding:10px}@media(max-width:600px){.heading{align-items:start;flex-direction:column;gap:12px}.numbers{display:grid}}
  `,
})
export class ApostasComponent implements OnInit {
  private readonly cassino = inject(CassinoService);
  private readonly fb = inject(FormBuilder);
  apostas: Aposta[] = [];
  status = '';
  carregando = true;
  erro = '';

  ngOnInit() { this.carregar(''); }

  carregar(status: string) {
    this.status = status;
    this.carregando = true;
    this.cassino.listarApostas(status).subscribe({
      next: (page) => { this.apostas = page.content; this.carregando = false; },
      error: (error) => { this.erro = error.error?.mensagem ?? 'Não foi possível carregar as apostas.'; this.carregando = false; },
    });
  }
}
