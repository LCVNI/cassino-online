import { CommonModule, DatePipe } from '@angular/common';
import { Component, inject, OnInit } from '@angular/core';
import { HttpClient } from '@angular/common/http';

interface Evento {
  id: number;
  participantes: string;
  modalidade: string;
  dataHoraInicio: string;
  status: 'ABERTO' | 'ENCERRADO' | 'CANCELADO';
}

interface Page<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
}

@Component({
  standalone: true,
  imports: [CommonModule, DatePipe],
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
        <div class="grid">
          @for (evento of eventos; track evento.id) {
            <article class="card">
              <div class="card-top">
                <span class="modalidade">{{ evento.modalidade }}</span>
                <span class="status" [class]="evento.status.toLowerCase()">{{ evento.status }}</span>
              </div>
              <h2>{{ evento.participantes }}</h2>
              <time>{{ evento.dataHoraInicio | date:'dd/MM/yyyy · HH:mm' }}</time>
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
    @media (max-width:600px) { .heading { align-items:start; flex-direction:column; } select { width:100%; } }
  `,
})
export class EventosComponent implements OnInit {
  private readonly http = inject(HttpClient);
  eventos: Evento[] = [];
  status = '';
  carregando = true;
  erro = '';

  ngOnInit(): void {
    this.carregar('');
  }

  carregar(status: string): void {
    this.status = status;
    this.carregando = true;
    this.erro = '';
    let url = '/api/eventos?page=0&size=50';
    if (status) url += `&status=${status}`;

    this.http.get<Page<Evento>>(url, { withCredentials: true }).subscribe({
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
}
