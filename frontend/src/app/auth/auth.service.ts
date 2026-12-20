import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, switchMap, tap } from 'rxjs';
import { Apostador, RegistroPayload } from '../api.models';

export interface AuthUser {
  autenticado: boolean;
  username: string | null;
  role: 'ADMIN' | 'USER' | null;
  apostadorId: number | null;
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  readonly usuario = signal<AuthUser | null>(null);

  me(): Observable<AuthUser> {
    return this.http
      .get<AuthUser>('/api/auth/me', { withCredentials: true })
      .pipe(tap((usuario) => this.usuario.set(usuario)));
  }

  login(username: string, password: string): Observable<AuthUser> {
    const body = new HttpParams().set('username', username).set('password', password);
    return this.http
      .get<{ token: string }>('/api/auth/csrf', { withCredentials: true })
      .pipe(
        switchMap(() =>
          this.http.post<AuthUser>('/api/auth/login', body, {
            withCredentials: true,
            headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          }),
        ),
        tap((usuario) => this.usuario.set(usuario)),
      );
  }

  registro(payload: RegistroPayload): Observable<Apostador> {
    return this.http
      .get<{ token: string }>('/api/auth/csrf', { withCredentials: true })
      .pipe(
        switchMap(() =>
          this.http.post<Apostador>('/api/auth/registro', payload, {
            withCredentials: true,
          }),
        ),
      );
  }

  logout(): Observable<void> {
    return this.http
      .post<void>('/api/auth/logout', null, { withCredentials: true })
      .pipe(tap(() => this.usuario.set(null)));
  }
}
