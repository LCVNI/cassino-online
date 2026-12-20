import { CommonModule, DecimalPipe } from '@angular/common';
import { Component, inject, OnInit } from '@angular/core';
import { RankingItem } from '../api.models';
import { CassinoService } from '../cassino.service';

@Component({
  standalone: true,
  imports: [CommonModule, DecimalPipe],
  template: `
    <section class="page">
      <p class="eyebrow">Competição</p><h1>Ranking por lucro</h1>
      @if (carregando) { <p class="estado">Carregando ranking...</p> }
      @else if (!itens.length) { <p class="estado">Nenhum apostador com apostas.</p> }
      @else {
        <div class="table">
          <div class="row header"><b>Posição</b><b>Apostador</b><b>Apostado</b><b>Prêmios</b><b>Lucro</b></div>
          @for (item of itens; track item.apostadorId) {
            <div class="row"><span>#{{ item.posicao }}</span><strong>{{ item.apostadorNome }}</strong><span>R$ {{ item.totalApostado | number:'1.2-2' }}</span><span>R$ {{ item.totalPremios | number:'1.2-2' }}</span><span [class.positivo]="item.lucro >= 0">R$ {{ item.lucro | number:'1.2-2' }}</span></div>
          }
        </div>
      }
    </section>
  `,
  styles: `.page{max-width:1100px;margin:auto;padding:48px 24px}.eyebrow{color:#9a8cff;text-transform:uppercase;font-size:.78rem;font-weight:800}.table{border:1px solid #20283c;border-radius:12px;overflow:hidden}.row{display:grid;grid-template-columns:90px 1fr repeat(3,150px);gap:10px;padding:14px;border-bottom:1px solid #20283c}.header{background:#111729}.positivo{color:#67d9a0}.estado{border:1px dashed #303a57;border-radius:12px;padding:32px;text-align:center}@media(max-width:800px){.row{grid-template-columns:60px 1fr 120px}.row>*:nth-child(3),.row>*:nth-child(4){display:none}}`,
})
export class RankingComponent implements OnInit {
  private readonly cassino = inject(CassinoService);
  itens: RankingItem[] = [];
  carregando = true;
  ngOnInit() {
    this.cassino.listarRanking().subscribe({
      next: (page) => { this.itens = page.content; this.carregando = false; },
      error: () => this.carregando = false,
    });
  }
}
