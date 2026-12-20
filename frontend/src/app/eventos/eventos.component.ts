import { CommonModule, DatePipe } from '@angular/common';
import { Component, inject, OnInit } from '@angular/core';
import { ReactiveFormsModule, FormBuilder, Validators } from '@angular/forms';
import { AuthService } from '../auth/auth.service';
import { Evento, Opcao } from '../api.models';
import { CassinoService } from '../cassino.service';

@Component({
  standalone: true,
  imports: [CommonModule, DatePipe, ReactiveFormsModule],
  template: `
    <section class="eventos-page">
      <div class="heading">
        <div>
          <p class="eyebrow">Mercado esportivo</p>
          <h1>Eventos disponíveis</h1>
        </div>
        <select [value]="status" (change)="carregar(($any($event.target)).value)">
          <option value="">Todos os status</option>
          <option value="ABERTO">Abertos</option>
          <option value="ENCERRADO">Encerrados</option>
          <option value="CANCELADO">Cancelados</option>
        </select>
      </div>

      @if (carregando) {
        <p class="estado">Carregando eventos...</p>
      } @else if (erro) {
        <p class="estado erro" role="alert">{{ erro }}</p>
      } @else if (!eventos.length) {
        <p class="estado">Nenhum evento encontrado.</p>
      } @else {
        @if (auth.usuario()?.role === 'ADMIN') {
          <details class="admin-form">
            <summary>Criar evento</summary>
            <form [formGroup]="eventoForm" (ngSubmit)="criarEvento()">
              <input formControlName="participantes" placeholder="Participantes" />
              <input formControlName="modalidade" placeholder="Modalidade" />
              <input formControlName="dataHoraInicio" type="datetime-local" />
              <button type="submit" [disabled]="eventoForm.invalid">Criar evento</button>
            </form>
          </details>
        }
        <div class="grid">
          @for (evento of eventos; track evento.id) {
            <article class="card">
              <div class="card-top">
                <span class="modalidade">{{ evento.modalidade }}</span>
                <span class="status" [class]="evento.status.toLowerCase()">{{ evento.status }}</span>
              </div>
              <h2>{{ evento.participantes }}</h2>
              <time>{{ evento.dataHoraInicio | date:'dd/MM/yyyy · HH:mm' }}</time>
              <button type="button" class="card-action" (click)="abrirOpcoes(evento)">Ver opções</button>
              @if (eventoSelecionado?.id === evento.id) {
                <div class="opcoes">
                  @if (carregandoOpcoes) {
                    <p>Carregando opções...</p>
                  } @else if (!opcoes.length) {
                    <p>Nenhuma opção cadastrada.</p>
                  } @else {
                    @for (opcao of opcoes; track opcao.id) {
                      <button type="button" class="opcao" (click)="selecionarOpcao(opcao)">
                        <span>{{ opcao.descricao }}</span><strong>{{ opcao.odd | number:'1.2-2' }}</strong>
                      </button>
                    }
                  }
                  @if (opcaoSelecionada) {
                    <form class="aposta-form" [formGroup]="apostaForm" (ngSubmit)="apostar()">
                      <p><b>{{ opcaoSelecionada.descricao }}</b> · Odd {{ opcaoSelecionada.odd | number:'1.2-2' }}</p>
                      <input type="number" min="1" max="1000" step="0.01" formControlName="valor" placeholder="Valor da aposta" />
                      @if (apostaForm.value.valor) {
                        <strong>Retorno potencial: R$ {{ apostaForm.value.valor * opcaoSelecionada.odd | number:'1.2-2' }}</strong>
                      }
                      <button type="submit" [disabled]="apostaForm.invalid">Confirmar aposta</button>
                    </form>
                  }
                  @if (auth.usuario()?.role === 'ADMIN') {
                    <div class="admin-actions">
                      @if (evento.status === 'ABERTO') {
                        <form [formGroup]="opcaoForm" (ngSubmit)="criarOpcao(evento.id)">
                          <input formControlName="descricao" placeholder="Nova opção" />
                          <input formControlName="odd" type="number" step="0.01" placeholder="Odd" />
                          <button type="submit" [disabled]="opcaoForm.invalid">Adicionar opção</button>
                        </form>
                        <button type="button" class="danger" (click)="cancelarEvento(evento.id)">Cancelar evento</button>
                        @if (opcoes.length) {
                          <select [value]="opcaoVencedoraId" (change)="opcaoVencedoraId = +($any($event.target).value)">
                            <option [value]="0">Escolha a vencedora</option>
                            @for (opcao of opcoes; track opcao.id) { <option [value]="opcao.id">{{ opcao.descricao }}</option> }
                          </select>
                          <button type="button" (click)="encerrarEvento(evento.id)" [disabled]="!opcaoVencedoraId">Encerrar evento</button>
                        }
                      }
                    </div>
                  }
                </div>
              }
            </article>
          }
        </div>
      }
    </section>
  `,
  styles: `
    .eventos-page { max-width:1180px; margin:auto; padding:48px 24px; }
    .heading { display:flex; align-items:end; justify-content:space-between; gap:20px; margin-bottom:28px; }
    .eyebrow { color:#9a8cff; font-size:.78rem; font-weight:800; text-transform:uppercase; letter-spacing:.12em; margin:0 0 8px; }
    h1 { margin:0; } select { border:1px solid #303a57; border-radius:8px; background:#111729; color:#fff; padding:10px 36px 10px 12px; }
    .grid { display:grid; grid-template-columns:repeat(auto-fill,minmax(260px,1fr)); gap:16px; }
    .card { min-height:150px; border:1px solid #20283c; border-radius:14px; background:#111729; padding:20px; }
    .card-top { display:flex; justify-content:space-between; align-items:center; } .modalidade { color:#aeb5ca; font-size:.85rem; }
    .status { border-radius:999px; padding:5px 8px; font-size:.68rem; font-weight:800; background:#26334e; }
    .status.aberto { color:#67d9a0; background:#173629; } .status.encerrado { color:#ffcf70; background:#3a3118; } .status.cancelado { color:#ff9b9b; background:#402328; }
    h2 { font-size:1.1rem; margin:24px 0 10px; } time { color:#9fa7bb; font-size:.88rem; }
    .estado { border:1px dashed #303a57; border-radius:12px; padding:32px; color:#aeb5ca; text-align:center; } .erro { color:#ff9b9b; }
    .card-action,.opcao,.aposta-form button,.admin-actions button,.admin-form button { border:1px solid #303a57; border-radius:8px; background:#1a2238; color:#fff; padding:8px 10px; cursor:pointer; }
    .card-action { margin-top:18px; width:100%; }
    .opcoes { margin-top:14px; display:grid; gap:8px; } .opcao { display:flex; justify-content:space-between; }
    .aposta-form { display:grid; gap:8px; border-top:1px solid #303a57; padding-top:10px; }
    input,select { border:1px solid #303a57; border-radius:8px; background:#090d1a; color:#fff; padding:10px; }
    .admin-form { margin-bottom:16px; border:1px solid #303a57; border-radius:10px; padding:12px; }
    .admin-form form,.admin-actions form { display:grid; grid-template-columns:repeat(auto-fit,minmax(160px,1fr)); gap:8px; }
    .admin-actions { display:grid; gap:8px; } .danger { border-color:#7f3540!important; color:#ff9b9b!important; }
    @media (max-width:600px) { .heading { align-items:start; flex-direction:column; } select { width:100%; } }
  `,
})
export class EventosComponent implements OnInit {
  private readonly cassino = inject(CassinoService);
  protected readonly auth = inject(AuthService);
  private readonly fb = inject(FormBuilder);
  eventos: Evento[] = [];
  status = '';
  carregando = true;
  erro = '';
  eventoSelecionado: Evento | null = null;
  opcoes: Opcao[] = [];
  carregandoOpcoes = false;
  opcaoSelecionada: Opcao | null = null;
  opcaoVencedoraId = 0;

  readonly eventoForm = this.fb.nonNullable.group({
    participantes: ['', Validators.required],
    modalidade: ['', Validators.required],
    dataHoraInicio: ['', Validators.required],
  });
  readonly opcaoForm = this.fb.nonNullable.group({
    descricao: ['', Validators.required],
    odd: [1.01, [Validators.required, Validators.min(1.01)]],
  });
  readonly apostaForm = this.fb.nonNullable.group({
    valor: [1, [Validators.required, Validators.min(1), Validators.max(1000)]],
  });

  ngOnInit(): void {
    this.carregar('');
  }

  carregar(status: string): void {
    this.status = status;
    this.carregando = true;
    this.erro = '';
    this.cassino.listarEventos(status).subscribe({
      next: (page) => {
        this.eventos = page.content;
        this.carregando = false;
      },
      error: (error) => {
        this.erro = error.error?.mensagem ?? 'Não foi possível carregar os eventos.';
        this.carregando = false;
      },
    });
  }

  abrirOpcoes(evento: Evento): void {
    if (this.eventoSelecionado?.id === evento.id) {
      this.eventoSelecionado = null;
      return;
    }
    this.eventoSelecionado = evento;
    this.opcaoSelecionada = null;
    this.opcaoVencedoraId = 0;
    this.carregandoOpcoes = true;
    this.cassino.listarOpcoes(evento.id).subscribe({
      next: (opcoes) => {
        this.opcoes = opcoes;
        this.carregandoOpcoes = false;
      },
      error: (error) => {
        this.erro = error.error?.mensagem ?? 'Não foi possível carregar as opções.';
        this.carregandoOpcoes = false;
      },
    });
  }

  selecionarOpcao(opcao: Opcao): void {
    if (this.eventoSelecionado?.status !== 'ABERTO') return;
    this.opcaoSelecionada = opcao;
  }

  apostar(): void {
    if (!this.opcaoSelecionada || this.apostaForm.invalid) return;
    this.cassino.registrarAposta(this.opcaoSelecionada.id, this.apostaForm.getRawValue().valor).subscribe({
      next: () => {
        this.erro = '';
        alert('Aposta registrada com sucesso.');
        this.apostaForm.reset({ valor: 1 });
      },
      error: (error) => alert(error.error?.mensagem ?? 'Não foi possível registrar a aposta.'),
    });
  }

  criarEvento(): void {
    if (this.eventoForm.invalid) return;
    this.cassino.criarEvento(this.eventoForm.getRawValue()).subscribe({
      next: () => {
        this.eventoForm.reset();
        this.carregar(this.status);
      },
      error: (error) => alert(error.error?.mensagem ?? 'Não foi possível criar o evento.'),
    });
  }

  criarOpcao(eventoId: number): void {
    if (this.opcaoForm.invalid) return;
    this.cassino.criarOpcao(eventoId, this.opcaoForm.getRawValue()).subscribe({
      next: () => {
        this.opcaoForm.reset({ descricao: '', odd: 1.01 });
        this.cassino.listarOpcoes(eventoId).subscribe((opcoes) => this.opcoes = opcoes);
      },
      error: (error) => alert(error.error?.mensagem ?? 'Não foi possível criar a opção.'),
    });
  }

  encerrarEvento(eventoId: number): void {
    if (!this.opcaoVencedoraId) return;
    this.cassino.encerrarEvento(eventoId, this.opcaoVencedoraId).subscribe({
      next: () => this.carregar(this.status),
      error: (error) => alert(error.error?.mensagem ?? 'Não foi possível encerrar o evento.'),
    });
  }

  cancelarEvento(eventoId: number): void {
    this.cassino.cancelarEvento(eventoId).subscribe({
      next: () => this.carregar(this.status),
      error: (error) => alert(error.error?.mensagem ?? 'Não foi possível cancelar o evento.'),
    });
  }
}
