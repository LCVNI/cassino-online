import { CommonModule, DatePipe, DecimalPipe } from '@angular/common';
import { ChangeDetectorRef, Component, inject, OnInit } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Evento, Opcao } from '../api.models';
import { AuthService } from '../auth/auth.service';
import { CassinoService } from '../cassino.service';
import { BilheteService } from '../shared/bilhete.service';
import { ConfirmDialogService } from '../shared/confirm-dialog.service';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { ActivatedRoute, Router } from '@angular/router';
import {
  extrairErroMensagem,
  formatCountdown,
  getSportMeta,
  isEventoAoVivo,
} from '../shared/sport-meta';
import { ToastService } from '../shared/toast.service';

@Component({
  standalone: true,
  imports: [CommonModule, DatePipe, DecimalPipe, ReactiveFormsModule, MatProgressSpinnerModule, MatPaginatorModule],
  templateUrl: './eventos.component.html',
  styleUrl: './eventos.component.scss',
})
export class EventosComponent implements OnInit {
  protected readonly cassino = inject(CassinoService);
  protected readonly auth = inject(AuthService);
  protected readonly bilhete = inject(BilheteService);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmDialogService);
  private readonly fb = inject(FormBuilder);
  private readonly cdr = inject(ChangeDetectorRef);
  private readonly route = inject(ActivatedRoute);
  protected readonly router = inject(Router);

  eventos: Evento[] = [];
  opcoesPorEvento = new Map<number, Opcao[]>();
  carregandoOpcoesIds = new Set<number>();
  opcoesErroIds = new Set<number>();

  status = '';
  modalidade = '';
  busca = '';
  page = 0;
  pageSize = 12;
  totalElements = 0;
  totalPages = 0;

  carregando = true;
  enviandoAposta = false;
  erro = '';

  // Modais admin
  modalEventoAberto = false;
  eventoEditando: Evento | null = null;
  eventoOpcoesModal: Evento | null = null;
  opcaoEditando: Opcao | null = null;
  eventoEncerrandoModal: Evento | null = null;
  opcaoVencedoraId = 0;

  readonly modalidades = [
    { value: '', label: 'Todos', icon: '🔥' },
    { value: 'Futebol', label: 'Futebol', icon: '⚽' },
    { value: 'Basquete', label: 'Basquete', icon: '🏀' },
    { value: 'Esports', label: 'Esports', icon: '🎮' },
    { value: 'Tênis', label: 'Tênis', icon: '🎾' },
    { value: 'MMA', label: 'MMA', icon: '🥊' },
    { value: 'Vôlei', label: 'Vôlei', icon: '🏐' },
    { value: 'Automobilismo', label: 'Automobilismo', icon: '🏎️' },
  ];

  readonly eventoForm = this.fb.nonNullable.group({
    participantes: ['', [Validators.required, Validators.maxLength(200)]],
    modalidade: ['Futebol', [Validators.required, Validators.maxLength(50)]],
    dataHoraInicio: ['', Validators.required],
  });

  readonly opcaoForm = this.fb.nonNullable.group({
    descricao: ['', [Validators.required, Validators.maxLength(100)]],
    odd: [2.0, [Validators.required, Validators.min(1.01)]],
  });

  readonly apostaForm = this.fb.nonNullable.group({
    valor: [25, [Validators.required, Validators.min(1), Validators.max(1000)]],
  });

  ngOnInit(): void {
    this.carregar();
    this.route.data.subscribe((data) => {
      const evento = data['evento'] as Evento | null;
      if (evento) {
        this.abrirEditarEvento(evento);
      } else if (this.route.snapshot.url.some((segment) => segment.path === 'new')) {
        this.abrirNovoEvento();
      }
    });
  }

  get eventosFiltrados(): Evento[] {
    const termo = this.busca.trim().toLowerCase();
    if (!termo) return this.eventos;
    return this.eventos.filter(
      (e) =>
        e.participantes.toLowerCase().includes(termo) ||
        e.modalidade.toLowerCase().includes(termo),
    );
  }

  get destaque(): Evento | null {
    return (
      this.eventos.find((e) => this.podeApostarNoEvento(e)) ??
      this.eventos.find((e) => e.status === 'ABERTO') ??
      null
    );
  }

  get qtdAbertosFuturos(): number {
    return this.eventos.filter((e) => this.podeApostarNoEvento(e)).length;
  }

  get qtdAoVivo(): number {
    return this.eventos.filter((e) => this.isAoVivo(e)).length;
  }

  sportMeta(modalidade: string) {
    return getSportMeta(modalidade);
  }

  isAoVivo(evento: Evento): boolean {
    return isEventoAoVivo(evento.dataHoraInicio, evento.status);
  }

  podeApostarNoEvento(evento: Evento): boolean {
    return evento.status === 'ABERTO' && new Date(evento.dataHoraInicio).getTime() > Date.now();
  }

  countdown(evento: Evento): string {
    return formatCountdown(evento.dataHoraInicio, evento.status);
  }

  opcoesDoEvento(eventoId: number): Opcao[] {
    return this.opcoesPorEvento.get(eventoId) ?? [];
  }

  filtrarStatus(novoStatus: string): void {
    this.status = novoStatus;
    this.page = 0;
    this.carregar();
  }

  filtrarModalidade(novaModalidade: string): void {
    this.modalidade = novaModalidade;
    this.page = 0;
    this.carregar();
  }

  irPagina(novaPagina: number): void {
    this.page = novaPagina;
    this.carregar();
  }

  onPageChange(event: PageEvent): void {
    this.page = event.pageIndex;
    this.pageSize = event.pageSize;
    this.carregar();
  }

  carregar(): void {
    this.carregando = true;
    this.erro = '';
    this.cassino.listarEventos(this.status, this.modalidade, this.page, this.pageSize).subscribe({
      next: (res) => {
        this.eventos = res.content;
        this.totalElements = res.totalElements;
        this.totalPages = res.totalPages;
        this.carregando = false;
        this.eventos.forEach((ev) => this.carregarOpcoesEvento(ev.id));
        this.cdr.markForCheck();
      },
      error: (error) => {
        this.erro = extrairErroMensagem(error, 'Não foi possível carregar os eventos.');
        this.carregando = false;
        this.cdr.markForCheck();
      },
    });
  }

  carregarOpcoesEvento(eventoId: number): void {
    this.carregandoOpcoesIds.add(eventoId);
    this.opcoesErroIds.delete(eventoId);
    this.cassino.listarOpcoes(eventoId).subscribe({
      next: (opcoes) => {
        this.opcoesPorEvento.set(eventoId, opcoes);
        this.carregandoOpcoesIds.delete(eventoId);
        this.cdr.markForCheck();
      },
      error: () => {
        this.carregandoOpcoesIds.delete(eventoId);
        this.opcoesErroIds.add(eventoId);
        this.toast.error('Erro ao carregar opções', 'Tente atualizar o evento.');
        this.cdr.markForCheck();
      },
    });
  }

  onToggleOdd(evento: Evento, opcao: Opcao): void {
    if (this.auth.usuario()?.role !== 'USER' || !this.podeApostarNoEvento(evento)) return;
    const acao = this.bilhete.toggleSelecao({
      eventoId: evento.id,
      eventoParticipantes: evento.participantes,
      modalidade: evento.modalidade,
      opcaoId: opcao.id,
      opcaoDescricao: opcao.descricao,
      odd: opcao.odd,
    });
    if (acao === 'replaced') {
      this.toast.info('Seleção atualizada', `${evento.participantes}: ${opcao.descricao}`);
    }
  }

  setStake(valor: number): void {
    this.apostaForm.controls.valor.setValue(valor);
  }

  setMaxStake(): void {
    const saldo = this.cassino.saldoAtual() ?? 0;
    const max = Math.min(1000, Math.max(1, Math.floor(saldo * 100) / 100));
    this.apostaForm.controls.valor.setValue(max);
  }

  retornoPotencial(): number {
    const valor = Number(this.apostaForm.controls.valor.value) || 0;
    return valor * this.bilhete.oddCombinada();
  }

  saldoInsuficiente(): boolean {
    const saldo = this.cassino.saldoAtual();
    const valor = Number(this.apostaForm.controls.valor.value) || 0;
    return saldo !== null && valor > saldo;
  }

  confirmarAposta(): void {
    if (this.apostaForm.invalid || !this.bilhete.quantidade()) return;
    const valor = Number(this.apostaForm.getRawValue().valor);
    const selecoes = this.bilhete.selecoes();
    this.enviandoAposta = true;

    const obs$ =
      selecoes.length === 1
        ? this.cassino.registrarAposta(selecoes[0].opcaoId, valor)
        : this.cassino.registrarApostaMultipla(
            selecoes.map((s) => s.opcaoId),
            valor,
          );

    obs$.subscribe({
      next: (aposta) => {
        this.enviandoAposta = false;
        this.bilhete.limpar();
        this.toast.success(
          aposta.multipla ? 'Aposta múltipla registrada!' : 'Aposta registrada!',
          `Retorno potencial: R$ ${aposta.retornoPotencial.toFixed(2).replace('.', ',')}`,
        );
        this.cdr.markForCheck();
      },
      error: (error) => {
        this.enviandoAposta = false;
        this.toast.error('Aposta não realizada', extrairErroMensagem(error, 'Verifique as regras e seu saldo.'));
        this.cdr.markForCheck();
      },
    });
  }

  // ---------- Admin: Eventos ----------
  abrirNovoEvento(): void {
    this.eventoEditando = null;
    const amanha = new Date(Date.now() + 86400000 * 2);
    const pad = (n: number) => String(n).padStart(2, '0');
    const localIso = `${amanha.getFullYear()}-${pad(amanha.getMonth() + 1)}-${pad(amanha.getDate())}T20:00`;
    this.eventoForm.reset({ participantes: '', modalidade: 'Futebol', dataHoraInicio: localIso });
    this.modalEventoAberto = true;
  }

  abrirEditarEvento(evento: Evento): void {
    this.eventoEditando = evento;
    this.eventoForm.setValue({
      participantes: evento.participantes,
      modalidade: evento.modalidade,
      dataHoraInicio: evento.dataHoraInicio.slice(0, 16),
    });
    this.modalEventoAberto = true;
  }

  fecharModalEvento(): void {
    this.modalEventoAberto = false;
    if (this.route.snapshot.url.some((segment) => segment.path === 'new' || segment.path === 'edit')) {
      void this.router.navigate(['/eventos']);
    }
  }

  salvarEvento(): void {
    if (this.eventoForm.invalid) return;
    const payload = this.eventoForm.getRawValue();
    const obs$ = this.eventoEditando
      ? this.cassino.atualizarEvento(this.eventoEditando.id, payload)
      : this.cassino.criarEvento(payload);

    obs$.subscribe({
      next: () => {
        this.modalEventoAberto = false;
        this.toast.success(this.eventoEditando ? 'Evento atualizado!' : 'Evento criado!');
        this.carregar();
        if (this.route.snapshot.url.length) {
          void this.router.navigate(['/eventos']);
        }
        this.cdr.markForCheck();
      },
      error: (error) => {
        this.toast.error('Erro ao salvar evento', extrairErroMensagem(error, 'Verifique os dados informados.'));
        this.cdr.markForCheck();
      },
    });
  }

  async confirmarExcluirEvento(evento: Evento): Promise<void> {
    const ok = await this.confirm.confirm({
      title: 'Excluir evento',
      message: `Deseja realmente excluir "${evento.participantes}"? Esta ação não pode ser desfeita.`,
      confirmLabel: 'Excluir',
      tone: 'danger',
    });
    if (!ok) return;

    this.cassino.excluirEvento(evento.id).subscribe({
      next: () => {
        this.toast.success('Evento excluído!', evento.participantes);
        this.carregar();
        this.cdr.markForCheck();
      },
      error: (error) => {
        this.toast.error('Não foi possível excluir', extrairErroMensagem(error, 'Tente novamente.'));
        this.cdr.markForCheck();
      },
    });
  }

  // ---------- Admin: Opções ----------
  abrirGerenciarOpcoes(evento: Evento): void {
    this.eventoOpcoesModal = evento;
    this.cancelarEdicaoOpcao();
    this.carregarOpcoesEvento(evento.id);
  }

  iniciarEdicaoOpcao(opcao: Opcao): void {
    this.opcaoEditando = opcao;
    this.opcaoForm.setValue({ descricao: opcao.descricao, odd: opcao.odd });
  }

  cancelarEdicaoOpcao(): void {
    this.opcaoEditando = null;
    this.opcaoForm.reset({ descricao: '', odd: 2.0 });
  }

  salvarOpcao(): void {
    if (!this.eventoOpcoesModal || this.opcaoForm.invalid) return;
    const eventoId = this.eventoOpcoesModal.id;
    const body = this.opcaoForm.getRawValue();
    const obs$ = this.opcaoEditando
      ? this.cassino.atualizarOpcao(this.opcaoEditando.id, body)
      : this.cassino.criarOpcao(eventoId, body);

    obs$.subscribe({
      next: () => {
        this.toast.success(this.opcaoEditando ? 'Opção atualizada!' : 'Opção adicionada!');
        this.cancelarEdicaoOpcao();
        this.carregarOpcoesEvento(eventoId);
        this.cdr.markForCheck();
      },
      error: (error) => {
        this.toast.error('Erro ao salvar opção', extrairErroMensagem(error, 'Odd deve ser maior que 1,00.'));
        this.cdr.markForCheck();
      },
    });
  }

  async confirmarExcluirOpcao(eventoId: number, opcao: Opcao): Promise<void> {
    const ok = await this.confirm.confirm({
      title: 'Excluir opção',
      message: `Remover a opção "${opcao.descricao}" (${opcao.odd.toFixed(2)})?`,
      confirmLabel: 'Excluir',
      tone: 'danger',
    });
    if (!ok) return;

    this.cassino.excluirOpcao(opcao.id).subscribe({
      next: () => {
        this.toast.success('Opção excluída!');
        this.carregarOpcoesEvento(eventoId);
        this.cdr.markForCheck();
      },
      error: (error) => {
        this.toast.error('Não foi possível excluir', extrairErroMensagem(error, 'Opção possui apostas vinculadas?'));
        this.cdr.markForCheck();
      },
    });
  }

  // ---------- Admin: Encerrar / Cancelar ----------
  abrirEncerrar(evento: Evento): void {
    this.eventoEncerrandoModal = evento;
    this.opcaoVencedoraId = this.opcoesDoEvento(evento.id)[0]?.id ?? 0;
  }

  confirmarEncerramento(): void {
    if (!this.eventoEncerrandoModal || !this.opcaoVencedoraId) return;
    const evento = this.eventoEncerrandoModal;
    this.cassino.encerrarEvento(evento.id, this.opcaoVencedoraId).subscribe({
      next: (resumo) => {
        this.eventoEncerrandoModal = null;
        this.bilhete.removerPorEvento(evento.id);
        this.toast.success(
          'Evento encerrado e liquidado!',
          `${resumo.ganhas} ganha(s) · ${resumo.perdidas} perdida(s) · Pago: R$ ${resumo.totalPago.toFixed(2)}`,
        );
        this.carregar();
        this.cdr.markForCheck();
      },
      error: (error) => {
        this.toast.error('Erro ao encerrar evento', extrairErroMensagem(error, 'Tente novamente.'));
        this.cdr.markForCheck();
      },
    });
  }

  async confirmarCancelar(evento: Evento): Promise<void> {
    const ok = await this.confirm.confirm({
      title: 'Cancelar evento e estornar apostas',
      message: `Ao cancelar "${evento.participantes}", todas as apostas simples pendentes serão estornadas automaticamente.`,
      confirmLabel: 'Cancelar evento',
      tone: 'danger',
    });
    if (!ok) return;

    this.cassino.cancelarEvento(evento.id).subscribe({
      next: (resumo) => {
        this.bilhete.removerPorEvento(evento.id);
        this.toast.warning(
          'Evento cancelado',
          `${resumo.anuladas} aposta(s) anulada(s) · Estornado: R$ ${resumo.totalEstornado.toFixed(2)}`,
        );
        this.carregar();
        this.cdr.markForCheck();
      },
      error: (error) => {
        this.toast.error('Erro ao cancelar evento', extrairErroMensagem(error, 'Tente novamente.'));
        this.cdr.markForCheck();
      },
    });
  }
}
