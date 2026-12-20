import { Injectable, computed, signal } from '@angular/core';
import { SelecaoBilhete } from '../api.models';

@Injectable({ providedIn: 'root' })
export class BilheteService {
  readonly selecoes = signal<SelecaoBilhete[]>([]);
  readonly abertoMobile = signal(false);

  readonly quantidade = computed(() => this.selecoes().length);
  readonly isMultipla = computed(() => this.selecoes().length >= 2);
  readonly oddCombinada = computed(() => {
    const lista = this.selecoes();
    if (!lista.length) return 0;
    const produto = lista.reduce((acc, item) => acc * Number(item.odd), 1);
    return Math.round(produto * 100) / 100;
  });

  estaSelecionada(opcaoId: number): boolean {
    return this.selecoes().some((s) => s.opcaoId === opcaoId);
  }

  toggleSelecao(item: SelecaoBilhete): 'added' | 'replaced' | 'removed' {
    const atual = this.selecoes();
    if (atual.some((s) => s.opcaoId === item.opcaoId)) {
      this.selecoes.set(atual.filter((s) => s.opcaoId !== item.opcaoId));
      return 'removed';
    }
    if (atual.some((s) => s.eventoId === item.eventoId)) {
      this.selecoes.set(atual.map((s) => (s.eventoId === item.eventoId ? item : s)));
      return 'replaced';
    }
    this.selecoes.set([...atual, item]);
    return 'added';
  }

  removerOpcao(opcaoId: number): void {
    this.selecoes.set(this.selecoes().filter((s) => s.opcaoId !== opcaoId));
  }

  removerPorEvento(eventoId: number): void {
    this.selecoes.set(this.selecoes().filter((s) => s.eventoId !== eventoId));
  }

  limpar(): void {
    this.selecoes.set([]);
    this.abertoMobile.set(false);
  }
}
