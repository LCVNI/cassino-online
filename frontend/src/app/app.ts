import { CommonModule, DecimalPipe } from '@angular/common';
import { Component, effect, inject, OnInit } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from './auth/auth.service';
import { CassinoService } from './cassino.service';
import { ConfirmDialogService } from './shared/confirm-dialog.service';
import { getIniciais } from './shared/sport-meta';
import { ToastService } from './shared/toast.service';

@Component({
  imports: [CommonModule, DecimalPipe, RouterOutlet, RouterLink, RouterLinkActive],
  selector: 'app-root',
  styleUrl: './app.scss',
  templateUrl: './app.html',
})
export class App implements OnInit {
  protected readonly auth = inject(AuthService);
  protected readonly cassino = inject(CassinoService);
  protected readonly toast = inject(ToastService);
  protected readonly confirmDialog = inject(ConfirmDialogService);
  private readonly router = inject(Router);

  constructor() {
    effect(() => {
      const usuario = this.auth.usuario();
      if (usuario?.autenticado && usuario.apostadorId) {
        this.cassino.atualizarSaldo(usuario.apostadorId);
      } else {
        this.cassino.limparCarteira();
      }
    });
  }

  ngOnInit(): void {
    this.auth.me().subscribe();
  }

  iniciaisUsuario(): string {
    return getIniciais(this.cassino.nomeApostador() || this.auth.usuario()?.username);
  }

  logout(): void {
    this.auth.logout().subscribe({
      next: () => {
        this.cassino.limparCarteira();
        this.toast.info('Sessão encerrada', 'Até a próxima!');
        void this.router.navigate(['/login']);
      },
      error: () => {
        void this.router.navigate(['/login']);
      },
    });
  }
}
