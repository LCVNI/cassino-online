import { CommonModule, DecimalPipe } from '@angular/common';
import { Component, inject, OnInit } from '@angular/core';
import { ReactiveFormsModule, FormBuilder, Validators } from '@angular/forms';
import { Apostador } from '../api.models';
import { CassinoService } from '../cassino.service';

@Component({
  standalone: true,
  imports: [CommonModule, DecimalPipe, ReactiveFormsModule],
  template: `
    <section class="page">
      <p class="eyebrow">Área administrativa</p><h1>Apostadores</h1>
      <details class="form-card">
        <summary>Cadastrar apostador</summary>
        <form [formGroup]="form" (ngSubmit)="criar()">
          <input formControlName="nome" placeholder="Nome completo" />
          <input formControlName="email" type="email" placeholder="E-mail" />
          <input formControlName="dataNascimento" type="date" />
          <button type="submit" [disabled]="form.invalid">Cadastrar</button>
        </form>
      </details>
      @if (carregando) { <p class="estado">Carregando apostadores...</p> }
      @else if (erro) { <p class="estado erro">{{ erro }}</p> }
      @else if (!apostadores.length) { <p class="estado">Nenhum apostador encontrado.</p> }
      @else {
        <div class="lista">
          @for (a of apostadores; track a.id) {
            <article><div><strong>{{ a.nome }}</strong><small>{{ a.email }}</small></div><span>Saldo <b>R$ {{ a.saldo | number:'1.2-2' }}</b></span><span>Limite <b>{{ a.limiteDiario ? ('R$ ' + (a.limiteDiario | number:'1.2-2')) : 'Não definido' }}</b></span></article>
          }
        </div>
      }
    </section>
  `,
  styles: `
    .page{max-width:1000px;margin:auto;padding:48px 24px}.eyebrow{color:#9a8cff;text-transform:uppercase;font-size:.78rem;font-weight:800}.form-card{border:1px solid #303a57;border-radius:12px;padding:14px;margin-bottom:18px}.form-card form{display:grid;grid-template-columns:repeat(3,1fr) auto;gap:8px;margin-top:12px}.form-card input,.form-card button{border:1px solid #303a57;border-radius:8px;padding:10px;background:#090d1a;color:#fff}.form-card button{background:#7357ff;border:0}.lista{display:grid;gap:8px}.lista article{display:grid;grid-template-columns:1fr repeat(2,180px);align-items:center;border:1px solid #20283c;border-radius:10px;background:#111729;padding:14px}.lista small,.lista span{display:block;color:#9fa7bb}.lista span b{display:block;color:#fff}.estado{border:1px dashed #303a57;border-radius:12px;padding:32px;text-align:center}.erro{color:#ff9b9b}@media(max-width:800px){.form-card form{grid-template-columns:1fr}.lista article{grid-template-columns:1fr}}
  `,
})
export class ApostadoresComponent implements OnInit {
  private readonly cassino = inject(CassinoService);
  private readonly fb = inject(FormBuilder);
  apostadores: Apostador[] = [];
  carregando = true;
  erro = '';
  readonly form = this.fb.nonNullable.group({
    nome: ['', [Validators.required, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email]],
    dataNascimento: ['', Validators.required],
  });

  ngOnInit() { this.carregar(); }

  carregar() {
    this.carregando = true;
    this.cassino.listarApostadores().subscribe({
      next: (page) => { this.apostadores = page.content; this.carregando = false; },
      error: (error) => { this.erro = error.error?.mensagem ?? 'Não foi possível carregar os apostadores.'; this.carregando = false; },
    });
  }

  criar() {
    if (this.form.invalid) return;
    this.cassino.criarApostador(this.form.getRawValue()).subscribe({
      next: () => { this.form.reset(); this.carregar(); },
      error: (error) => alert(error.error?.mensagem ?? 'Não foi possível cadastrar o apostador.'),
    });
  }
}
