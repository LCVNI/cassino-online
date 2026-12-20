import { CommonModule } from '@angular/common';
import { ChangeDetectorRef, Component, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from './auth.service';
import { ToastService } from '../shared/toast.service';
import { extrairErroMensagem } from '../shared/sport-meta';

interface ContaDemo {
  label: string;
  username: string;
  password: string;
  badge: string;
  desc: string;
}

@Component({
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  template: `
    <section class="auth-page">
      <div class="auth-hero">
        <div class="hero-badge">
          <span class="badge-dot"></span> Créditos fictícios · Ambiente acadêmico
        </div>
        <h1>
          Sinta a emoção de um
          <span class="gradient-text">cassino esportivo</span>
          de verdade.
        </h1>
        <p class="hero-copy">
          Monte apostas simples ou múltiplas, acompanhe odds em tempo real, gerencie sua
          carteira com limite diário de jogo responsável e dispute o topo do ranking.
        </p>

        <div class="feature-grid">
          <div class="feature-card">
            <span>🎟️</span>
            <div>
              <strong>Apostas Múltiplas</strong>
              <small>Combine seleções de vários eventos</small>
            </div>
          </div>
          <div class="feature-card">
            <span>⚡</span>
            <div>
              <strong>Liquidação Atômica</strong>
              <small>Prêmios e estornos instantâneos</small>
            </div>
          </div>
          <div class="feature-card">
            <span>🛡️</span>
            <div>
              <strong>Jogo Responsável</strong>
              <small>Limite diário e controle total</small>
            </div>
          </div>
          <div class="feature-card">
            <span>🏆</span>
            <div>
              <strong>Ranking Mensal</strong>
              <small>Dispute o pódio por lucro</small>
            </div>
          </div>
        </div>
      </div>

      <div class="auth-card panel">
        <div class="tab-bar" role="tablist">
          <button
            type="button"
            role="tab"
            [attr.aria-selected]="modo === 'login'"
            [class.active]="modo === 'login'"
            (click)="trocarModo('login')">
            Entrar
          </button>
          <button
            type="button"
            role="tab"
            [attr.aria-selected]="modo === 'registro'"
            [class.active]="modo === 'registro'"
            (click)="trocarModo('registro')">
            Criar conta
          </button>
        </div>

        @if (modo === 'login') {
          <form class="auth-form" [formGroup]="loginForm" (ngSubmit)="entrar()">
            <div>
              <h2>Bem-vindo de volta</h2>
              <p class="form-sub">Acesse o lobby de eventos e sua carteira.</p>
            </div>

            <div class="field">
              <label for="login-user">Usuário ou e-mail</label>
              <input id="login-user" class="input" type="text" formControlName="username" autocomplete="username" placeholder="ex.: joao.santos@email.com" />
            </div>

            <div class="field">
              <label for="login-pass">Senha</label>
              <input id="login-pass" class="input" type="password" formControlName="password" autocomplete="current-password" placeholder="••••••" />
            </div>

            @if (erro) {
              <p class="alert-erro" role="alert">{{ erro }}</p>
            }

            <button type="submit" class="btn btn-primary submit-btn" [disabled]="carregando || loginForm.invalid">
              {{ carregando ? 'Entrando...' : 'Entrar no Cassino' }}
            </button>

            <div class="demo-box">
              <small class="demo-title">Acesso rápido (contas de demonstração)</small>
              <div class="demo-grid">
                @for (conta of contasDemo; track conta.username) {
                  <button type="button" class="demo-chip" (click)="preencherDemo(conta)">
                    <div class="demo-head">
                      <strong>{{ conta.label }}</strong>
                      <span>{{ conta.badge }}</span>
                    </div>
                    <small>{{ conta.desc }}</small>
                  </button>
                }
              </div>
            </div>
          </form>
        } @else {
          <form class="auth-form" [formGroup]="registroForm" (ngSubmit)="cadastrar()">
            <div>
              <h2>Crie sua conta</h2>
              <p class="form-sub">Cadastro exclusivo para maiores de 18 anos (RN01).</p>
            </div>

            <div class="field">
              <label for="reg-nome">Nome completo</label>
              <input id="reg-nome" class="input" type="text" formControlName="nome" placeholder="Seu nome completo" />
            </div>

            <div class="field">
              <label for="reg-email">E-mail</label>
              <input id="reg-email" class="input" type="email" formControlName="email" placeholder="voce@email.com" />
            </div>

            <div class="field-row">
              <div class="field">
                <label for="reg-nasc">Data de nascimento</label>
                <input id="reg-nasc" class="input" type="date" formControlName="dataNascimento" />
              </div>
              <div class="field">
                <label for="reg-senha">Senha</label>
                <input id="reg-senha" class="input" type="password" formControlName="senha" placeholder="Mínimo 6 caracteres" />
              </div>
            </div>

            @if (erro) {
              <p class="alert-erro" role="alert">{{ erro }}</p>
            }

            <button type="submit" class="btn btn-violet submit-btn" [disabled]="carregando || registroForm.invalid">
              {{ carregando ? 'Criando conta...' : 'Cadastrar e entrar' }}
            </button>
          </form>
        }
      </div>
    </section>
  `,
  styles: `
    .auth-page {
      min-height: calc(100dvh - 140px);
      max-width: 1220px;
      margin: 0 auto;
      padding: 40px clamp(16px, 3vw, 32px);
      display: grid;
      grid-template-columns: 1.15fr 0.95fr;
      gap: 44px;
      align-items: center;
    }
    .hero-badge {
      display: inline-flex;
      align-items: center;
      gap: 8px;
      padding: 6px 12px;
      border-radius: 999px;
      background: var(--emerald-soft);
      border: 1px solid rgba(0, 231, 133, 0.3);
      color: var(--emerald);
      font-size: 0.74rem;
      font-weight: 800;
      text-transform: uppercase;
      letter-spacing: 0.1em;
    }
    .hero-badge .badge-dot { animation: pulseEmerald 2s infinite; }
    h1 {
      margin: 18px 0 14px;
      font-size: clamp(2rem, 4vw, 3.2rem);
      font-weight: 800;
      line-height: 1.08;
      letter-spacing: -0.03em;
    }
    .gradient-text {
      background: linear-gradient(120deg, var(--emerald), #7c5cff 65%, var(--gold));
      -webkit-background-clip: text;
      -webkit-text-fill-color: transparent;
    }
    .hero-copy {
      color: var(--text-secondary);
      font-size: 1rem;
      line-height: 1.65;
      max-width: 520px;
      margin: 0 0 28px;
    }
    .feature-grid {
      display: grid;
      grid-template-columns: repeat(2, minmax(0, 1fr));
      gap: 12px;
    }
    .feature-card {
      display: flex;
      gap: 12px;
      align-items: center;
      padding: 14px;
      border-radius: 14px;
      border: 1px solid var(--border);
      background: rgba(16, 22, 40, 0.65);
    }
    .feature-card > span { font-size: 1.4rem; }
    .feature-card strong { display: block; font-size: 0.88rem; }
    .feature-card small { color: var(--text-muted); font-size: 0.76rem; }
    .auth-card { padding: 28px; }
    .tab-bar {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 6px;
      padding: 5px;
      border-radius: 12px;
      background: rgba(6, 9, 19, 0.7);
      border: 1px solid var(--border);
      margin-bottom: 22px;
    }
    .tab-bar button {
      border: 0;
      border-radius: 9px;
      padding: 10px;
      background: transparent;
      color: var(--text-secondary);
      font-weight: 700;
      cursor: pointer;
    }
    .tab-bar button.active {
      background: var(--bg-surface-hover);
      color: var(--text-primary);
      box-shadow: 0 2px 10px rgba(0,0,0,.25);
    }
    .auth-form { display: grid; gap: 15px; }
    .auth-form h2 { margin: 0; font-size: 1.35rem; }
    .form-sub { margin: 4px 0 0; color: var(--text-secondary); font-size: 0.86rem; }
    .field-row { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
    .submit-btn { width: 100%; padding: 12px; margin-top: 4px; }
    .alert-erro {
      margin: 0;
      padding: 10px 12px;
      border-radius: 10px;
      background: var(--rose-soft);
      border: 1px solid rgba(255, 93, 122, 0.35);
      color: #ff9aab;
      font-size: 0.84rem;
      font-weight: 600;
    }
    .demo-box {
      border-top: 1px solid var(--border);
      padding-top: 16px;
      margin-top: 6px;
    }
    .demo-title {
      display: block;
      color: var(--text-muted);
      font-size: 0.72rem;
      font-weight: 700;
      text-transform: uppercase;
      letter-spacing: 0.08em;
      margin-bottom: 10px;
    }
    .demo-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }
    .demo-chip {
      text-align: left;
      padding: 9px 10px;
      border-radius: 10px;
      border: 1px solid var(--border);
      background: rgba(6, 9, 19, 0.55);
      color: var(--text-primary);
      cursor: pointer;
      transition: all 0.14s ease;
    }
    .demo-chip:hover {
      border-color: var(--emerald);
      background: rgba(0, 231, 133, 0.07);
    }
    .demo-head { display: flex; justify-content: space-between; gap: 6px; align-items: center; }
    .demo-head strong { font-size: 0.8rem; }
    .demo-head span {
      font-size: 0.62rem;
      font-weight: 800;
      padding: 2px 6px;
      border-radius: 99px;
      background: var(--violet-soft);
      color: #c2b3ff;
    }
    .demo-chip small { display: block; margin-top: 3px; color: var(--text-muted); font-size: 0.72rem; }
    @media (max-width: 960px) {
      .auth-page { grid-template-columns: 1fr; gap: 28px; }
      .feature-grid, .field-row, .demo-grid { grid-template-columns: 1fr; }
    }
  `,
})
export class LoginComponent {
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);
  private readonly router = inject(Router);
  private readonly fb = inject(FormBuilder);
  private readonly cdr = inject(ChangeDetectorRef);

  modo: 'login' | 'registro' = 'login';
  carregando = false;
  erro = '';

  readonly contasDemo: ContaDemo[] = [
    { label: 'João Santos', username: 'joao.santos@email.com', password: 'aposta123', badge: 'VIP', desc: 'Saldo R$ 920 · Limite R$ 500' },
    { label: 'Administrador', username: 'admin', password: 'admin123', badge: 'ADMIN', desc: 'Gerencia eventos e liquidações' },
    { label: 'Carlos Souza', username: 'carlos.souza@email.com', password: 'aposta123', badge: 'TOP 1', desc: 'Saldo R$ 590 · Lucro +R$ 90' },
    { label: 'Ana Oliveira', username: 'ana.oliveira@email.com', password: 'aposta123', badge: 'USER', desc: 'Saldo R$ 210 · Múltipla aberta' },
  ];

  readonly loginForm = this.fb.nonNullable.group({
    username: ['', Validators.required],
    password: ['', Validators.required],
  });

  readonly registroForm = this.fb.nonNullable.group({
    nome: ['', [Validators.required, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(150)]],
    dataNascimento: ['', Validators.required],
    senha: ['', [Validators.required, Validators.minLength(6), Validators.maxLength(100)]],
  });

  trocarModo(novo: 'login' | 'registro'): void {
    this.modo = novo;
    this.erro = '';
  }

  preencherDemo(conta: ContaDemo): void {
    this.loginForm.setValue({ username: conta.username, password: conta.password });
    this.erro = '';
    this.entrar();
  }

  entrar(): void {
    if (this.loginForm.invalid) {
      this.loginForm.markAllAsTouched();
      return;
    }
    this.carregando = true;
    this.erro = '';
    const { username, password } = this.loginForm.getRawValue();

    this.auth.login(username, password).subscribe({
      next: (user) => {
        this.toast.success('Login realizado!', `Bem-vindo, ${user.username}.`);
        void this.router.navigate(['/eventos']);
      },
      error: (error) => {
        this.erro = extrairErroMensagem(error, 'Não foi possível entrar.');
        this.carregando = false;
        this.cdr.markForCheck();
      },
    });
  }

  cadastrar(): void {
    if (this.registroForm.invalid) {
      this.registroForm.markAllAsTouched();
      return;
    }
    this.carregando = true;
    this.erro = '';
    const payload = this.registroForm.getRawValue();

    this.auth.registro(payload).subscribe({
      next: () => {
        this.auth.login(payload.email, payload.senha).subscribe({
          next: () => {
            this.toast.success('Conta criada com sucesso!', 'Deposite créditos fictícios para começar.');
            void this.router.navigate(['/carteira']);
          },
          error: () => {
            this.carregando = false;
            this.modo = 'login';
            this.loginForm.patchValue({ username: payload.email });
            this.toast.success('Conta criada!', 'Faça login para acessar.');
            this.cdr.markForCheck();
          },
        });
      },
      error: (error) => {
        this.erro = extrairErroMensagem(error, 'Não foi possível concluir o cadastro.');
        this.carregando = false;
        this.cdr.markForCheck();
      },
    });
  }
}
