import { Component, inject } from '@angular/core';
import { ReactiveFormsModule, FormBuilder, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from './auth.service';

@Component({
  standalone: true,
  imports: [ReactiveFormsModule],
  template: `
    <section class="login-page">
      <form class="login-card" [formGroup]="form" (ngSubmit)="entrar()">
        <p class="eyebrow">Área do apostador</p>
        <h1>Entrar no Cassino</h1>
        <p class="subtitle">Use uma conta cadastrada para acessar os eventos.</p>

        <label>
          Usuário ou e-mail
          <input type="text" formControlName="username" autocomplete="username" />
        </label>

        <label>
          Senha
          <input type="password" formControlName="password" autocomplete="current-password" />
        </label>

        @if (erro) {
          <p class="erro" role="alert">{{ erro }}</p>
        }

        <button type="submit" [disabled]="carregando || form.invalid">
          {{ carregando ? 'Entrando...' : 'Entrar' }}
        </button>
      </form>
    </section>
  `,
  styles: `
    .login-page { min-height: calc(100dvh - 72px); display:grid; place-items:center; padding:24px; }
    .login-card { width:min(420px, 100%); padding:36px; border:1px solid #20283c; border-radius:16px; background:#111729; box-shadow:0 24px 60px rgba(0,0,0,.28); }
    .eyebrow { color:#9a8cff; font-size:.78rem; font-weight:800; text-transform:uppercase; letter-spacing:.12em; }
    h1 { margin:8px 0; } .subtitle { color:#aeb5ca; margin:0 0 24px; }
    label { display:grid; gap:8px; color:#dfe3ef; margin-top:16px; font-size:.9rem; }
    input { width:100%; border:1px solid #303a57; border-radius:8px; background:#090d1a; color:#fff; padding:12px; outline:none; }
    input:focus { border-color:#7357ff; box-shadow:0 0 0 3px rgba(115,87,255,.15); }
    button { width:100%; margin-top:24px; border:0; border-radius:8px; background:#7357ff; color:#fff; padding:12px; font-weight:800; cursor:pointer; }
    button:disabled { opacity:.55; cursor:not-allowed; } .erro { color:#ff9b9b; margin:16px 0 0; }
  `,
})
export class LoginComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly fb = inject(FormBuilder);

  readonly form = this.fb.nonNullable.group({
    username: ['', Validators.required],
    password: ['', Validators.required],
  });
  carregando = false;
  erro = '';

  entrar(): void {
    if (this.form.invalid) return;
    this.carregando = true;
    this.erro = '';
    const { username, password } = this.form.getRawValue();

    this.auth.login(username, password).subscribe({
      next: () => this.router.navigate(['/eventos']),
      error: (error) => {
        this.erro = error.error?.mensagem ?? 'Não foi possível entrar.';
        this.carregando = false;
      },
    });
  }
}
